package com.quillshelf.reader.data.saf

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import com.quillshelf.reader.data.preferences.ReaderPreferencesDataStore
import com.quillshelf.reader.di.IoDispatcher
import com.quillshelf.reader.domain.model.BookFormat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.security.MessageDigest
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

interface SafDocumentScanner {
    suspend fun scanTree(treeUriString: String): List<DiscoveredDocument>

    suspend fun scanTreeProgressive(
        treeUriString: String,
        existingMetadata: Map<String, Pair<Long, Long>> = emptyMap(),
        existingHashes: Map<String, String> = emptyMap(),
        onBatchDiscovered: suspend (List<DiscoveredDocument>) -> Unit
    ): List<DiscoveredDocument> {
        val all = scanTree(treeUriString)
        if (all.isNotEmpty()) {
            onBatchDiscovered(all)
        }
        return all
    }
}

@Singleton
class SafDocumentScannerImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val readerPreferencesDataStore: ReaderPreferencesDataStore
) : SafDocumentScanner {

    override suspend fun scanTree(treeUriString: String): List<DiscoveredDocument> =
        scanTreeProgressive(treeUriString = treeUriString, onBatchDiscovered = {})

    override suspend fun scanTreeProgressive(
        treeUriString: String,
        existingMetadata: Map<String, Pair<Long, Long>>,
        existingHashes: Map<String, String>,
        onBatchDiscovered: suspend (List<DiscoveredDocument>) -> Unit
    ): List<DiscoveredDocument> = withContext(ioDispatcher) {
        val settings = readerPreferencesDataStore.settings.first()
        val scanHiddenFiles = settings.scanHiddenFiles
        val scanExclusions = settings.scanExclusions

        val allDiscovered = mutableListOf<DiscoveredDocument>()
        val pendingBatch = mutableListOf<DiscoveredDocument>()

        suspend fun emitDoc(doc: DiscoveredDocument) {
            allDiscovered.add(doc)
            pendingBatch.add(doc)
            if (pendingBatch.size >= BATCH_SIZE) {
                val batchCopy = pendingBatch.toList()
                pendingBatch.clear()
                onBatchDiscovered(batchCopy)
            }
        }

        if (treeUriString == SafLibraryManager.FULL_DEVICE_SCAN_URI) {
            val storageManager = runCatching {
                context.getSystemService(StorageManager::class.java)
            }.getOrNull()
            val volumeDirs = runCatching {
                storageManager?.storageVolumes
                    ?.mapNotNull { volume -> runCatching { volume.directory }.getOrNull() }
                    ?.filter { dir -> runCatching { dir.exists() && dir.canRead() }.getOrDefault(false) }
                    .orEmpty()
            }.getOrDefault(emptyList())

            val fallbackRoot = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
            val roots = volumeDirs.ifEmpty { listOfNotNull(fallbackRoot) }
            val seenFiles = HashSet<String>()
            val visitedDirs = HashSet<String>()

            for (rootDir in roots) {
                currentCoroutineContext().ensureActive()
                try {
                    scanFileDirectoryProgressive(
                        rootDir = rootDir,
                        scanHiddenFiles = scanHiddenFiles,
                        scanExclusions = scanExclusions,
                        existingMetadata = existingMetadata,
                        existingHashes = existingHashes,
                        visitedDirs = visitedDirs,
                        seenFiles = seenFiles,
                        skipDefaultMediaFolders = true,
                        onDiscovered = ::emitDoc
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    // Continue scanning remaining storage volumes on per-root error
                }
            }

            if (pendingBatch.isNotEmpty()) {
                onBatchDiscovered(pendingBatch.toList())
                pendingBatch.clear()
            }
            return@withContext allDiscovered
        }

        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull()
            ?: return@withContext emptyList()
        val rootDocumentId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext emptyList()

        try {
            scanSafDirectory(
                treeUri = treeUri,
                parentDocumentId = rootDocumentId,
                relativePrefix = "",
                scanHiddenFiles = scanHiddenFiles,
                scanExclusions = scanExclusions,
                existingMetadata = existingMetadata,
                existingHashes = existingHashes,
                onDiscovered = ::emitDoc
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Preserve already-emitted documents on SAF traversal error
        }
        if (pendingBatch.isNotEmpty()) {
            onBatchDiscovered(pendingBatch.toList())
            pendingBatch.clear()
        }
        allDiscovered
    }

    private suspend fun scanSafDirectory(
        treeUri: Uri,
        parentDocumentId: String,
        relativePrefix: String,
        scanHiddenFiles: Boolean,
        scanExclusions: Set<String>,
        existingMetadata: Map<String, Pair<Long, Long>>,
        existingHashes: Map<String, String>,
        onDiscovered: suspend (DiscoveredDocument) -> Unit
    ) {
        currentCoroutineContext().ensureActive()
        val childrenUri = runCatching {
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)
        }.getOrNull() ?: return

        try {
            context.contentResolver.query(
                childrenUri,
                DOCUMENT_PROJECTION,
                null,
                null,
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modifiedCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    val docId = if (idCol >= 0) cursor.getString(idCol) else continue
                    val displayName = if (nameCol >= 0) cursor.getString(nameCol) else continue
                    if (!scanHiddenFiles && displayName.startsWith(".")) continue

                    val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol) else ""
                    val relativePath = if (relativePrefix.isEmpty()) {
                        displayName
                    } else {
                        "$relativePrefix/$displayName"
                    }
                    if (isPathExcluded(relativePath, scanExclusions)) continue

                    if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                        scanSafDirectory(
                            treeUri = treeUri,
                            parentDocumentId = docId,
                            relativePrefix = relativePath,
                            scanHiddenFiles = scanHiddenFiles,
                            scanExclusions = scanExclusions,
                            existingMetadata = existingMetadata,
                            existingHashes = existingHashes,
                            onDiscovered = onDiscovered
                        )
                    } else {
                        val format = BookFormat.fromFileName(displayName) ?: continue
                        val sizeBytes = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) {
                            cursor.getLong(sizeCol)
                        } else {
                            0L
                        }
                        val lastModified = if (modifiedCol >= 0 && !cursor.isNull(modifiedCol)) {
                            cursor.getLong(modifiedCol)
                        } else {
                            0L
                        }
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        val docUriString = docUri.toString()
                        val cachedMeta = existingMetadata[docUriString]
                        val cachedHash = existingHashes[docUriString]
                        val metadataChanged = cachedMeta == null ||
                            cachedMeta.first != sizeBytes ||
                            cachedMeta.second != lastModified
                        val contentHash = if (!metadataChanged && !cachedHash.isNullOrBlank()) {
                            cachedHash
                        } else if (sizeBytes > 0L) {
                            computeSafContentHash(docUri, sizeBytes) ?: cachedHash
                        } else {
                            cachedHash
                        }
                        onDiscovered(
                            DiscoveredDocument(
                                documentUri = docUriString,
                                displayName = displayName,
                                format = format,
                                sizeBytes = sizeBytes,
                                lastModified = lastModified,
                                relativePath = relativePath,
                                contentHash = contentHash
                            )
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Skip unreadable SAF directory
        }
    }

    private fun computeSafContentHash(docUri: Uri, sizeBytes: Long): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        if (sizeBytes <= FULL_HASH_THRESHOLD_BYTES) {
            val buffer = ByteArray(HASH_BUFFER_SIZE)
            return@runCatching context.contentResolver.openInputStream(docUri)?.use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
                digest.digest().joinToString(separator = "") { byte -> "%02x".format(byte) }
            }
        }

        // Match ContentHashCalculator layout for files > 256 KB: size header + first/middle/last 64 KB.
        val sampledHash = runCatching {
            context.contentResolver.openFileDescriptor(docUri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { fis ->
                    val channel = fis.channel
                    val length = runCatching { channel.size() }.getOrDefault(0L)
                        .takeIf { it > 0L } ?: sizeBytes
                    digest.update(ByteBuffer.allocate(8).putLong(length).array())
                    val chunk = ByteBuffer.allocate(SAMPLE_CHUNK_BYTES)

                    // First 64 KB
                    readChannelAtOffset(channel, 0L, chunk, digest)

                    // Middle 64 KB
                    val midOffset = ((length - SAMPLE_CHUNK_BYTES) / 2L).coerceAtLeast(0L)
                    readChannelAtOffset(channel, midOffset, chunk, digest)

                    // Last 64 KB
                    val endOffset = (length - SAMPLE_CHUNK_BYTES).coerceAtLeast(0L)
                    readChannelAtOffset(channel, endOffset, chunk, digest)

                    digest.digest().joinToString(separator = "") { byte -> "%02x".format(byte) }
                }
            }
        }.getOrNull()
        if (sampledHash != null) return@runCatching sampledHash

        // Fallback for non-seekable providers: size header + first 256 KB streamed.
        digest.reset()
        val buffer = ByteArray(HASH_BUFFER_SIZE)
        context.contentResolver.openInputStream(docUri)?.use { input ->
            digest.update(ByteBuffer.allocate(8).putLong(sizeBytes).array())
            var remaining = FULL_HASH_THRESHOLD_BYTES
            while (remaining > 0L) {
                val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                val read = input.read(buffer, 0, toRead)
                if (read <= 0) break
                digest.update(buffer, 0, read)
                remaining -= read
            }
            digest.digest().joinToString(separator = "") { byte -> "%02x".format(byte) }
        }
    }.getOrNull()

    private fun readChannelAtOffset(
        channel: FileChannel,
        offset: Long,
        buffer: ByteBuffer,
        digest: MessageDigest
    ) {
        channel.position(offset)
        buffer.clear()
        while (buffer.hasRemaining()) {
            val read = channel.read(buffer)
            if (read <= 0) break
        }
        val bytesRead = buffer.position()
        if (bytesRead > 0) {
            buffer.flip()
            digest.update(buffer)
        }
    }

    internal companion object {
        private const val BATCH_SIZE = 20
        private const val FULL_HASH_THRESHOLD_BYTES = 256L * 1024L
        private const val SAMPLE_CHUNK_BYTES = 64 * 1024
        private const val HASH_BUFFER_SIZE = 32 * 1024

        val DOCUMENT_PROJECTION = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        private val PRIORITY_DOCUMENT_PATHS = listOf(
            "Download",
            "Downloads",
            "Documents",
            "Books",
            "eBooks",
            "PDF",
            "PDFs",
            "WhatsApp/Media/WhatsApp Documents",
            "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents",
            "Telegram/Telegram Documents",
            "Android/media/org.telegram.messenger/Telegram/Telegram Documents"
        )

        private val SKIPPED_MEDIA_AND_CACHE_DIRS = setOf(
            "dcim",
            "pictures",
            "movies",
            "music",
            "alarms",
            "ringtones",
            "notifications",
            "podcasts",
            "recordings",
            "audiobooks",
            "screenshots",
            "camera",
            "miui",
            "lost.dir",
            "thumbnails",
            ".thumbnails",
            "cache",
            "caches",
            "whatsapp images",
            "whatsapp video",
            "whatsapp audio",
            "whatsapp voice notes",
            "whatsapp animated gifs",
            "whatsapp stickers",
            "whatsapp profile photos",
            "statuses",
            ".statuses",
            "telegram images",
            "telegram video",
            "telegram audio",
            "telegram stories",
            "sent",
            "databases",
            "backups"
        )

        private val SKIPPED_SYSTEM_PREFIXES = setOf(
            "android/data",
            "android/obb",
            "android/obj"
        )

        suspend fun scanFileDirectoryProgressive(
            rootDir: File,
            scanHiddenFiles: Boolean = false,
            scanExclusions: Set<String> = emptySet(),
            existingMetadata: Map<String, Pair<Long, Long>> = emptyMap(),
            existingHashes: Map<String, String> = emptyMap(),
            visitedDirs: MutableSet<String> = HashSet(),
            seenFiles: MutableSet<String> = HashSet(),
            skipDefaultMediaFolders: Boolean = true,
            onDiscovered: suspend (DiscoveredDocument) -> Unit
        ) {
            currentCoroutineContext().ensureActive()
            val canScan = runCatching { rootDir.exists() && rootDir.isDirectory }.getOrDefault(false)
            if (!canScan) return

            // Pass 1: priority document locations first so main books surface immediately.
            for (priorityRel in PRIORITY_DOCUMENT_PATHS) {
                currentCoroutineContext().ensureActive()
                if (isPathExcluded(priorityRel, scanExclusions)) continue
                val priorityDir = File(rootDir, priorityRel)
                val readable = runCatching {
                    priorityDir.exists() && priorityDir.isDirectory && priorityDir.canRead()
                }.getOrDefault(false)
                if (readable) {
                    walkFileSystemProgressive(
                        dir = priorityDir,
                        relativePrefix = priorityRel,
                        scanHiddenFiles = scanHiddenFiles,
                        scanExclusions = scanExclusions,
                        existingMetadata = existingMetadata,
                        existingHashes = existingHashes,
                        visitedDirs = visitedDirs,
                        seenFiles = seenFiles,
                        skipDefaultMediaFolders = skipDefaultMediaFolders,
                        onDiscovered = onDiscovered
                    )
                }
            }

            // Pass 2: walk remaining directories while skipping images, audio, video, and caches.
            walkFileSystemProgressive(
                dir = rootDir,
                relativePrefix = "",
                scanHiddenFiles = scanHiddenFiles,
                scanExclusions = scanExclusions,
                existingMetadata = existingMetadata,
                existingHashes = existingHashes,
                visitedDirs = visitedDirs,
                seenFiles = seenFiles,
                skipDefaultMediaFolders = skipDefaultMediaFolders,
                onDiscovered = onDiscovered
            )
        }

        private suspend fun walkFileSystemProgressive(
            dir: File,
            relativePrefix: String,
            scanHiddenFiles: Boolean,
            scanExclusions: Set<String>,
            existingMetadata: Map<String, Pair<Long, Long>>,
            existingHashes: Map<String, String>,
            visitedDirs: MutableSet<String>,
            seenFiles: MutableSet<String>,
            skipDefaultMediaFolders: Boolean,
            onDiscovered: suspend (DiscoveredDocument) -> Unit
        ) {
            currentCoroutineContext().ensureActive()
            val dirCanonical = runCatching { dir.canonicalPath }.getOrElse { dir.absolutePath }
            if (!visitedDirs.add(dirCanonical)) return

            val children = runCatching { dir.listFiles() }.getOrNull() ?: return
            for (child in children) {
                currentCoroutineContext().ensureActive()
                val name = runCatching { child.name }.getOrNull() ?: continue
                if (!scanHiddenFiles && name.startsWith(".")) continue

                val relativePath = if (relativePrefix.isEmpty()) name else "$relativePrefix/$name"
                val lowerRel = relativePath.lowercase(Locale.ROOT)
                val lowerName = name.lowercase(Locale.ROOT)

                val isDir = runCatching { child.isDirectory }.getOrDefault(false)
                if (isDir) {
                    if (lowerRel in SKIPPED_SYSTEM_PREFIXES) continue
                    if (skipDefaultMediaFolders && lowerName in SKIPPED_MEDIA_AND_CACHE_DIRS) continue
                    if (isPathExcluded(relativePath, scanExclusions)) continue
                    walkFileSystemProgressive(
                        dir = child,
                        relativePrefix = relativePath,
                        scanHiddenFiles = scanHiddenFiles,
                        scanExclusions = scanExclusions,
                        existingMetadata = existingMetadata,
                        existingHashes = existingHashes,
                        visitedDirs = visitedDirs,
                        seenFiles = seenFiles,
                        skipDefaultMediaFolders = skipDefaultMediaFolders,
                        onDiscovered = onDiscovered
                    )
                } else {
                    val isFile = runCatching { child.isFile }.getOrDefault(false)
                    if (!isFile) continue
                    val format = BookFormat.fromFileName(name) ?: continue
                    val realPath = runCatching { child.canonicalPath }.getOrElse { child.absolutePath }
                    if (isPathExcluded(relativePath, scanExclusions) || isPathExcluded(realPath, scanExclusions)) {
                        continue
                    }
                    if (!seenFiles.add(realPath)) continue

                    val sizeBytes = runCatching { child.length() }.getOrDefault(0L)
                    val lastModified = runCatching { child.lastModified() }.getOrDefault(0L)
                    val cachedMeta = existingMetadata[realPath]
                    val cachedHash = existingHashes[realPath]
                    val hash = if (
                        cachedMeta != null &&
                        cachedMeta.first == sizeBytes &&
                        cachedMeta.second == lastModified &&
                        !cachedHash.isNullOrBlank()
                    ) {
                        cachedHash
                    } else {
                        ContentHashCalculator.computeSha256(child)
                    }

                    onDiscovered(
                        DiscoveredDocument(
                            documentUri = realPath,
                            displayName = name,
                            format = format,
                            sizeBytes = sizeBytes,
                            lastModified = lastModified,
                            relativePath = relativePath,
                            contentHash = hash
                        )
                    )
                }
            }
        }

        fun scanFileDirectory(
            rootDir: File,
            scanHiddenFiles: Boolean = false,
            scanExclusions: Set<String> = emptySet(),
            existingMetadata: Map<String, Pair<Long, Long>> = emptyMap(),
            existingHashes: Map<String, String> = emptyMap(),
            visitedDirs: MutableSet<String> = HashSet(),
            seenFiles: MutableSet<String> = HashSet(),
            skipDefaultMediaFolders: Boolean = true
        ): List<DiscoveredDocument> {
            val canScan = runCatching { rootDir.exists() && rootDir.isDirectory }.getOrDefault(false)
            if (!canScan) return emptyList()

            val discovered = mutableListOf<DiscoveredDocument>()

            // Pass 1: priority document locations first so main books surface immediately.
            for (priorityRel in PRIORITY_DOCUMENT_PATHS) {
                if (isPathExcluded(priorityRel, scanExclusions)) continue
                val priorityDir = File(rootDir, priorityRel)
                val readable = runCatching {
                    priorityDir.exists() && priorityDir.isDirectory && priorityDir.canRead()
                }.getOrDefault(false)
                if (readable) {
                    walkFileSystem(
                        dir = priorityDir,
                        relativePrefix = priorityRel,
                        scanHiddenFiles = scanHiddenFiles,
                        scanExclusions = scanExclusions,
                        existingMetadata = existingMetadata,
                        existingHashes = existingHashes,
                        visitedDirs = visitedDirs,
                        seenFiles = seenFiles,
                        skipDefaultMediaFolders = skipDefaultMediaFolders,
                        out = discovered
                    )
                }
            }

            // Pass 2: walk remaining directories while skipping images, audio, video, and caches.
            walkFileSystem(
                dir = rootDir,
                relativePrefix = "",
                scanHiddenFiles = scanHiddenFiles,
                scanExclusions = scanExclusions,
                existingMetadata = existingMetadata,
                existingHashes = existingHashes,
                visitedDirs = visitedDirs,
                seenFiles = seenFiles,
                skipDefaultMediaFolders = skipDefaultMediaFolders,
                out = discovered
            )

            return discovered
        }

        private fun walkFileSystem(
            dir: File,
            relativePrefix: String,
            scanHiddenFiles: Boolean,
            scanExclusions: Set<String>,
            existingMetadata: Map<String, Pair<Long, Long>>,
            existingHashes: Map<String, String>,
            visitedDirs: MutableSet<String>,
            seenFiles: MutableSet<String>,
            skipDefaultMediaFolders: Boolean,
            out: MutableList<DiscoveredDocument>
        ) {
            val dirCanonical = runCatching { dir.canonicalPath }.getOrElse { dir.absolutePath }
            if (!visitedDirs.add(dirCanonical)) return

            val children = runCatching { dir.listFiles() }.getOrNull() ?: return
            for (child in children) {
                val name = runCatching { child.name }.getOrNull() ?: continue
                if (!scanHiddenFiles && name.startsWith(".")) continue

                val relativePath = if (relativePrefix.isEmpty()) name else "$relativePrefix/$name"
                val lowerRel = relativePath.lowercase(Locale.ROOT)
                val lowerName = name.lowercase(Locale.ROOT)

                val isDir = runCatching { child.isDirectory }.getOrDefault(false)
                if (isDir) {
                    if (lowerRel in SKIPPED_SYSTEM_PREFIXES) continue
                    if (skipDefaultMediaFolders && lowerName in SKIPPED_MEDIA_AND_CACHE_DIRS) continue
                    if (isPathExcluded(relativePath, scanExclusions)) continue
                    walkFileSystem(
                        dir = child,
                        relativePrefix = relativePath,
                        scanHiddenFiles = scanHiddenFiles,
                        scanExclusions = scanExclusions,
                        existingMetadata = existingMetadata,
                        existingHashes = existingHashes,
                        visitedDirs = visitedDirs,
                        seenFiles = seenFiles,
                        skipDefaultMediaFolders = skipDefaultMediaFolders,
                        out = out
                    )
                } else {
                    val isFile = runCatching { child.isFile }.getOrDefault(false)
                    if (!isFile) continue
                    val format = BookFormat.fromFileName(name) ?: continue
                    val realPath = runCatching { child.canonicalPath }.getOrElse { child.absolutePath }
                    if (isPathExcluded(relativePath, scanExclusions) || isPathExcluded(realPath, scanExclusions)) {
                        continue
                    }
                    if (!seenFiles.add(realPath)) continue

                    val sizeBytes = runCatching { child.length() }.getOrDefault(0L)
                    val lastModified = runCatching { child.lastModified() }.getOrDefault(0L)
                    val cachedMeta = existingMetadata[realPath]
                    val cachedHash = existingHashes[realPath]
                    val hash = if (
                        cachedMeta != null &&
                        cachedMeta.first == sizeBytes &&
                        cachedMeta.second == lastModified &&
                        !cachedHash.isNullOrBlank()
                    ) {
                        cachedHash
                    } else {
                        ContentHashCalculator.computeSha256(child)
                    }

                    out.add(
                        DiscoveredDocument(
                            documentUri = realPath,
                            displayName = name,
                            format = format,
                            sizeBytes = sizeBytes,
                            lastModified = lastModified,
                            relativePath = relativePath,
                            contentHash = hash
                        )
                    )
                }
            }
        }

        internal fun isPathExcluded(path: String, exclusions: Set<String>): Boolean {
            if (exclusions.isEmpty()) return false
            val normalizedPath = path.replace('\\', '/').trim('/')
            val segments = normalizedPath.split('/').filter { it.isNotEmpty() }
            return exclusions.any { rawPattern ->
                val pattern = rawPattern.trim().replace('\\', '/').trim('/')
                if (pattern.isEmpty()) {
                    false
                } else if (pattern.contains('/')) {
                    normalizedPath.equals(pattern, ignoreCase = true) ||
                        normalizedPath.startsWith("$pattern/", ignoreCase = true) ||
                        normalizedPath.contains("/$pattern/", ignoreCase = true)
                } else {
                    // Match directory/file segment exactly so e.g. "temp" never hides "The Tempest.epub".
                    segments.any { segment -> segment.equals(pattern, ignoreCase = true) }
                }
            }
        }
    }
}
