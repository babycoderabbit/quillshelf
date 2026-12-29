package com.quillshelf.reader.data.tts

import android.content.Context
import com.quillshelf.reader.di.ApplicationScope
import com.quillshelf.reader.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

@Singleton
class TtsModelDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @ApplicationScope private val applicationScope: CoroutineScope
) {

    private val modelsRootDir: File
        get() = File(context.filesDir, MODELS_DIR_NAME).apply { mkdirs() }

    private val _downloadStates = MutableStateFlow<Map<String, TtsModelDownloadState>>(
        TtsVoiceCatalog.downloadablePacks.associate { pack -> pack.id to TtsModelDownloadState.Idle }
    )
    val downloadStates: StateFlow<Map<String, TtsModelDownloadState>> = _downloadStates.asStateFlow()

    init {
        applicationScope.launch(ioDispatcher) {
            val diskStates = buildInitialStates()
            _downloadStates.update { current ->
                diskStates.mapValues { (packId, diskState) ->
                    val existing = current[packId]
                    if (existing != null && existing != TtsModelDownloadState.Idle) existing else diskState
                }
            }
        }
    }

    private val jobLock = Any()
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private fun buildInitialStates(): Map<String, TtsModelDownloadState> =
        TtsVoiceCatalog.downloadablePacks.associate { pack ->
            pack.id to if (hasValidPackFiles(packDirFor(pack.id))) {
                TtsModelDownloadState.Downloaded
            } else {
                TtsModelDownloadState.Idle
            }
        }

    fun getPackDir(packId: String): File {
        val rawDir = packDirFor(packId)
        val children = rawDir.listFiles()?.filter { it.name != READY_MARKER_FILE }.orEmpty()
        return if (children.size == 1 && children[0].isDirectory) {
            children[0]
        } else {
            rawDir
        }
    }

    fun isPackDownloaded(packId: String): Boolean {
        val pack = TtsVoiceCatalog.findPack(packId) ?: return false
        if (pack.engineType == TtsEngineType.SYSTEM) return true
        return hasValidPackFiles(packDirFor(packId))
    }

    fun isVoiceAvailable(voiceId: String): Boolean {
        val voice = TtsVoiceCatalog.findVoice(voiceId) ?: return false
        if (voice.engineType == TtsEngineType.SYSTEM) return true
        return isPackDownloaded(voice.packId)
    }

    fun refreshStates() {
        _downloadStates.value = buildInitialStates()
    }

    fun downloadPack(packId: String) {
        val pack = TtsVoiceCatalog.findPack(packId) ?: return
        if (pack.engineType == TtsEngineType.SYSTEM) return

        synchronized(jobLock) {
            if (activeJobs[packId]?.isActive == true) return
            if (isPackDownloaded(packId)) {
                updateState(packId, TtsModelDownloadState.Downloaded)
                return
            }

            val runId = UUID.randomUUID().toString()
            val job = applicationScope.launch(ioDispatcher) {
                val archiveFile = File(modelsRootDir, "${pack.id}.${runId}.tar.bz2.part")
                val extractTempDir = File(modelsRootDir, "${pack.id}.${runId}.extracting")
                val finalDir = packDirFor(pack.id)

                try {
                    updateState(
                        packId,
                        TtsModelDownloadState.Downloading(
                            progress = 0f,
                            bytesDownloaded = 0L,
                            totalBytes = pack.approxSizeBytes
                        )
                    )

                    downloadArchive(pack, archiveFile)
                    coroutineContext.ensureActive()

                    updateState(packId, TtsModelDownloadState.Extracting)
                    extractTempDir.deleteRecursively()
                    extractTempDir.mkdirs()

                    extractTarBz2Safely(archiveFile, extractTempDir)
                    coroutineContext.ensureActive()

                    val sourceDir = unwrapSingleChildDir(extractTempDir)
                    if (!hasModelFiles(sourceDir)) {
                        throw IllegalStateException("Downloaded voice pack is missing required model files.")
                    }

                    coroutineContext.ensureActive()
                    finalDir.deleteRecursively()
                    if (!sourceDir.renameTo(finalDir)) {
                        coroutineContext.ensureActive()
                        val copied = sourceDir.copyRecursively(finalDir, overwrite = true)
                        if (!copied || !hasModelFiles(finalDir)) {
                            finalDir.deleteRecursively()
                            throw IOException("Insufficient storage or failed to install voice pack.")
                        }
                    }
                    coroutineContext.ensureActive()
                    File(finalDir, READY_MARKER_FILE).writeText("ok")
                    updateState(packId, TtsModelDownloadState.Downloaded)
                } catch (ce: CancellationException) {
                    updateState(
                        packId,
                        if (isPackDownloaded(packId)) TtsModelDownloadState.Downloaded else TtsModelDownloadState.Idle
                    )
                    throw ce
                } catch (e: Exception) {
                    updateState(
                        packId,
                        TtsModelDownloadState.Error(
                            e.message?.takeIf { it.isNotBlank() } ?: "Failed to download voice pack."
                        )
                    )
                } finally {
                    archiveFile.delete()
                    extractTempDir.deleteRecursively()
                    coroutineContext[Job]?.let { currentJob ->
                        synchronized(jobLock) {
                            activeJobs.remove(packId, currentJob)
                        }
                    }
                }
            }
            activeJobs[packId] = job
        }
    }

    fun cancelDownload(packId: String) {
        val job = synchronized(jobLock) { activeJobs.remove(packId) }
        job?.cancel()
        val state = if (isPackDownloaded(packId)) {
            TtsModelDownloadState.Downloaded
        } else {
            TtsModelDownloadState.Idle
        }
        updateState(packId, state)
    }

    suspend fun deletePack(packId: String): Boolean = withContext(ioDispatcher) {
        val job = synchronized(jobLock) { activeJobs.remove(packId) }
        job?.cancelAndJoin()
        val dir = packDirFor(packId)
        val deleted = !dir.exists() || dir.deleteRecursively()
        updateState(packId, TtsModelDownloadState.Idle)
        deleted
    }

    suspend fun getDownloadedPackSizeBytes(packId: String): Long = withContext(ioDispatcher) {
        val dir = packDirFor(packId)
        if (!dir.exists()) return@withContext 0L
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private suspend fun downloadArchive(pack: TtsVoicePack, destination: File) {
        val parsedUrl = URL(pack.archiveUrl.trim())
        require(parsedUrl.protocol.equals("https", ignoreCase = true) && !parsedUrl.host.isNullOrBlank()) {
            "Voice pack URL must use HTTPS."
        }

        val connection = (parsedUrl.openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 20_000
            readTimeout = 45_000
            setRequestProperty("User-Agent", "Quillshelf-Android")
        }

        try {
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                throw IllegalStateException("Download failed with HTTP $statusCode")
            }
            if (!connection.url.protocol.equals("https", ignoreCase = true)) {
                throw IllegalStateException("Voice download redirected to a non-HTTPS URL.")
            }

            val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: pack.approxSizeBytes
            var downloadedBytes = 0L
            var lastReportedProgress = -1f
            val buffer = ByteArray(16 * 1024)

            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (downloadedBytes > MAX_ARCHIVE_BYTES) {
                            throw IllegalStateException("Voice pack archive exceeds allowed size limit.")
                        }
                        val progress = if (totalBytes > 0L) {
                            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        if (progress - lastReportedProgress >= 0.01f || downloadedBytes == totalBytes) {
                            lastReportedProgress = progress
                            updateState(
                                pack.id,
                                TtsModelDownloadState.Downloading(
                                    progress = progress,
                                    bytesDownloaded = downloadedBytes,
                                    totalBytes = totalBytes
                                )
                            )
                        }
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun extractTarBz2Safely(archiveFile: File, targetDir: File) {
        val canonicalTarget = targetDir.canonicalPath + File.separator
        var entryCount = 0
        var totalUncompressedBytes = 0L
        val buffer = ByteArray(16 * 1024)

        BufferedInputStream(FileInputStream(archiveFile)).use { bufferedIn ->
            BZip2CompressorInputStream(bufferedIn).use { bzIn ->
                TarArchiveInputStream(bzIn).use { tarIn ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val entry: TarArchiveEntry = tarIn.nextEntry ?: break
                        entryCount++
                        if (entryCount > MAX_ARCHIVE_ENTRIES) {
                            throw IllegalStateException("Voice pack contains too many files.")
                        }
                        if (entry.isSymbolicLink || entry.isLink) {
                            throw SecurityException("Refusing to extract link entry: ${entry.name}")
                        }
                        val outFile = File(targetDir, entry.name)
                        val outCanonical = outFile.canonicalPath
                        if (!outCanonical.startsWith(canonicalTarget) && outCanonical != targetDir.canonicalPath) {
                            throw SecurityException("Blocked unsafe archive path: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else if (entry.isFile) {
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { out ->
                                while (true) {
                                    coroutineContext.ensureActive()
                                    val read = tarIn.read(buffer)
                                    if (read <= 0) break
                                    totalUncompressedBytes += read
                                    if (totalUncompressedBytes > MAX_UNCOMPRESSED_BYTES) {
                                        throw IllegalStateException("Extracted voice pack exceeds size limit.")
                                    }
                                    out.write(buffer, 0, read)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun unwrapSingleChildDir(dir: File): File {
        val children = dir.listFiles()?.toList().orEmpty()
        return if (children.size == 1 && children[0].isDirectory) children[0] else dir
    }

    private fun hasValidPackFiles(dir: File): Boolean {
        if (!dir.exists() || !dir.isDirectory) return false
        if (File(dir, READY_MARKER_FILE).exists()) return true
        return hasModelFiles(unwrapSingleChildDir(dir))
    }

    private fun hasModelFiles(dir: File): Boolean {
        if (!dir.exists() || !dir.isDirectory) return false
        val files = dir.listFiles()?.toList().orEmpty()
        val hasOnnx = files.any { it.isFile && it.name.endsWith(".onnx", ignoreCase = true) }
        val hasTokens = files.any { it.isFile && it.name.equals("tokens.txt", ignoreCase = true) }
        return hasOnnx && hasTokens
    }

    private fun packDirFor(packId: String): File = File(modelsRootDir, packId)

    fun computeTotalStorageBytes(): Long {
        val root = File(context.filesDir, MODELS_DIR_NAME)
        if (!root.exists()) return 0L
        return root.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    private fun updateState(packId: String, state: TtsModelDownloadState) {
        _downloadStates.update { current -> current + (packId to state) }
    }

    companion object {
        private const val MODELS_DIR_NAME = "tts_models"
        private const val READY_MARKER_FILE = ".ready"
        private const val MAX_ARCHIVE_BYTES = 250L * 1024L * 1024L
        private const val MAX_UNCOMPRESSED_BYTES = 600L * 1024L * 1024L
        private const val MAX_ARCHIVE_ENTRIES = 10_000
    }
}
