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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

interface SafDocumentScanner {
    suspend fun scanTree(treeUriString: String): List<DiscoveredDocument>
}

@Singleton
class SafDocumentScannerImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val readerPreferencesDataStore: ReaderPreferencesDataStore
) : SafDocumentScanner {

    override suspend fun scanTree(treeUriString: String): List<DiscoveredDocument> =
        withContext(ioDispatcher) {
            val settings = readerPreferencesDataStore.settings.first()
            val scanHiddenFiles = settings.scanHiddenFiles
            val scanExclusions = settings.scanExclusions

            if (treeUriString == SafLibraryManager.FULL_DEVICE_SCAN_URI) {
                val storageManager = context.getSystemService(StorageManager::class.java)
                val volumeDirs = storageManager?.storageVolumes
                    ?.mapNotNull { it.directory }
                    ?.filter { it.exists() && it.canRead() }
                    .orEmpty()
                val roots = volumeDirs.ifEmpty {
                    listOf(Environment.getExternalStorageDirectory())
                }
                val seenUris = HashSet<String>()
                val allDiscovered = mutableListOf<DiscoveredDocument>()
                for (rootDir in roots) {
                    for (doc in scanFileDirectory(rootDir, scanHiddenFiles, scanExclusions)) {
                        if (seenUris.add(doc.documentUri)) {
                            allDiscovered.add(doc)
                        }
                    }
                }
                return@withContext allDiscovered
            }

            val treeUri = Uri.parse(treeUriString)
            val rootDocumentId = DocumentsContract.getTreeDocumentId(treeUri)
            val discovered = mutableListOf<DiscoveredDocument>()
            scanSafDirectory(
                treeUri = treeUri,
                parentDocumentId = rootDocumentId,
                relativePrefix = "",
                scanHiddenFiles = scanHiddenFiles,
                scanExclusions = scanExclusions,
                out = discovered
            )
            discovered
        }

    private fun scanSafDirectory(
        treeUri: Uri,
        parentDocumentId: String,
        relativePrefix: String,
        scanHiddenFiles: Boolean,
        scanExclusions: Set<String>,
        out: MutableList<DiscoveredDocument>
    ) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri,
            parentDocumentId
        )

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
                        out = out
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
                    out.add(
                        DiscoveredDocument(
                            documentUri = docUri.toString(),
                            displayName = displayName,
                            format = format,
                            sizeBytes = sizeBytes,
                            lastModified = lastModified,
                            relativePath = relativePath
                        )
                    )
                }
            }
        }
    }

    internal companion object {
        val DOCUMENT_PROJECTION = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        fun scanFileDirectory(
            rootDir: File,
            scanHiddenFiles: Boolean = false,
            scanExclusions: Set<String> = emptySet()
        ): List<DiscoveredDocument> {
            if (!rootDir.exists() || !rootDir.isDirectory) return emptyList()
            val discovered = mutableListOf<DiscoveredDocument>()
            walkFileSystem(
                dir = rootDir,
                relativePrefix = "",
                scanHiddenFiles = scanHiddenFiles,
                scanExclusions = scanExclusions,
                out = discovered
            )
            return discovered
        }

        private fun walkFileSystem(
            dir: File,
            relativePrefix: String,
            scanHiddenFiles: Boolean,
            scanExclusions: Set<String>,
            out: MutableList<DiscoveredDocument>
        ) {
            val children = dir.listFiles() ?: return
            for (child in children) {
                val name = child.name
                if (!scanHiddenFiles && name.startsWith(".")) continue

                val relativePath = if (relativePrefix.isEmpty()) name else "$relativePrefix/$name"
                val realPath = runCatching { child.canonicalPath }.getOrElse { child.absolutePath }
                if (isPathExcluded(relativePath, scanExclusions) || isPathExcluded(realPath, scanExclusions)) {
                    continue
                }
                if (child.isDirectory) {
                    if (relativePath == "Android/data" || relativePath == "Android/obb") continue
                    walkFileSystem(child, relativePath, scanHiddenFiles, scanExclusions, out)
                } else if (child.isFile) {
                    val format = BookFormat.fromFileName(name) ?: continue
                    out.add(
                        DiscoveredDocument(
                            documentUri = realPath,
                            displayName = name,
                            format = format,
                            sizeBytes = child.length(),
                            lastModified = child.lastModified(),
                            relativePath = relativePath,
                            contentHash = ContentHashCalculator.computeSha256(child)
                        )
                    )
                }
            }
        }

        private fun isPathExcluded(path: String, exclusions: Set<String>): Boolean {
            if (exclusions.isEmpty()) return false
            return exclusions.any { exclusion ->
                exclusion.isNotBlank() && path.contains(exclusion, ignoreCase = true)
            }
        }
    }
}
