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
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.ProtocolException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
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
            val interruptedPacks = cleanupInterruptedDownloads()
            val diskStates = buildInitialStates()
            _downloadStates.update { current ->
                diskStates.mapValues { (packId, diskState) ->
                    val existing = current[packId]
                    when {
                        existing != null && existing != TtsModelDownloadState.Idle -> existing
                        diskState == TtsModelDownloadState.Downloaded -> diskState
                        packId in interruptedPacks -> TtsModelDownloadState.Error(
                            "Previous download was interrupted. Temporary files were cleared. Tap Retry to download again."
                        )
                        else -> diskState
                    }
                }
            }
        }
    }

    private val jobLock = Any()
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private fun cleanupInterruptedDownloads(): Set<String> {
        val interrupted = mutableSetOf<String>()
        val root = modelsRootDir
        val activePackIds = synchronized(jobLock) { activeJobs.keys.toSet() }
        val entries = root.listFiles()?.toList().orEmpty()
        // Reclaim storage from legacy removed Kokoro pack without showing an error.
        val legacyKokoroDir = File(root, "kokoro_en")
        if (legacyKokoroDir.exists()) {
            runCatching { legacyKokoroDir.deleteRecursively() }
        }
        for (entry in entries) {
            val name = entry.name
            if (name.startsWith("kokoro_en.")) {
                runCatching {
                    if (entry.isDirectory) entry.deleteRecursively() else entry.delete()
                }
                continue
            }
            val isTempPart = name.endsWith(".tar.bz2.part") || name.endsWith(".extracting")
            if (isTempPart) {
                val matchingPack = TtsVoiceCatalog.downloadablePacks.firstOrNull { pack ->
                    name.startsWith("${pack.id}.")
                }
                if (matchingPack != null && matchingPack.id in activePackIds) continue
                runCatching {
                    if (entry.isDirectory) entry.deleteRecursively() else entry.delete()
                }
                if (matchingPack != null) {
                    interrupted.add(matchingPack.id)
                }
            }
        }
        for (pack in TtsVoiceCatalog.downloadablePacks) {
            if (pack.id in activePackIds) continue
            val packDir = packDirFor(pack.id)
            if (packDir.exists() && !hasValidPackFiles(packDir, pack.engineType)) {
                runCatching { packDir.deleteRecursively() }
                interrupted.add(pack.id)
            }
        }
        return interrupted
    }

    private fun buildInitialStates(): Map<String, TtsModelDownloadState> =
        TtsVoiceCatalog.downloadablePacks.associate { pack ->
            pack.id to if (hasValidPackFiles(packDirFor(pack.id), pack.engineType)) {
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
        return hasValidPackFiles(packDirFor(packId), pack.engineType)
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
                    val requiredBytes = PIPER_REQUIRED_FREE_BYTES
                    val availableBytes = modelsRootDir.usableSpace
                    if (availableBytes in 1L until requiredBytes) {
                        val neededMb = requiredBytes / (1024L * 1024L)
                        throw IOException(
                            "Not enough free storage. Need about $neededMb MB free to install ${pack.displayName}."
                        )
                    }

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
                    if (!hasRequiredModelFiles(sourceDir, pack.engineType)) {
                        throw IllegalStateException("Downloaded voice pack is incomplete or missing required files.")
                    }

                    coroutineContext.ensureActive()
                    finalDir.deleteRecursively()
                    if (!sourceDir.renameTo(finalDir)) {
                        coroutineContext.ensureActive()
                        val copied = sourceDir.copyRecursively(finalDir, overwrite = true)
                        if (!copied || !hasRequiredModelFiles(finalDir, pack.engineType)) {
                            finalDir.deleteRecursively()
                            throw IOException("Not enough storage or failed to install voice pack.")
                        }
                    }
                    coroutineContext.ensureActive()
                    File(finalDir, READY_MARKER_FILE).writeText("ok")
                    if (!hasValidPackFiles(finalDir, pack.engineType)) {
                        finalDir.deleteRecursively()
                        throw IOException("Voice pack verification failed after extraction.")
                    }
                    updateState(packId, TtsModelDownloadState.Downloaded)
                } catch (ce: CancellationException) {
                    updateState(
                        packId,
                        if (isPackDownloaded(packId)) TtsModelDownloadState.Downloaded else TtsModelDownloadState.Idle
                    )
                    throw ce
                } catch (t: Throwable) {
                    if (finalDir.exists() && !hasValidPackFiles(finalDir, pack.engineType)) {
                        runCatching { finalDir.deleteRecursively() }
                    }
                    updateState(
                        packId,
                        TtsModelDownloadState.Error(friendlyErrorMessage(t))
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

    private fun hasValidPackFiles(dir: File, engineType: TtsEngineType): Boolean {
        if (!dir.exists() || !dir.isDirectory) return false
        if (!File(dir, READY_MARKER_FILE).exists()) return false
        return hasRequiredModelFiles(unwrapSingleChildDir(dir), engineType)
    }

    private fun hasRequiredModelFiles(dir: File, @Suppress("UNUSED_PARAMETER") engineType: TtsEngineType): Boolean {
        if (!dir.exists() || !dir.isDirectory) return false
        val files = dir.listFiles()?.toList().orEmpty()
        val hasOnnx = files.any {
            it.isFile && it.name.endsWith(".onnx", ignoreCase = true) && it.length() > 0L
        }
        val hasTokens = files.any {
            it.isFile && it.name.equals("tokens.txt", ignoreCase = true) && it.length() > 0L
        }
        if (!hasOnnx || !hasTokens) return false
        val espeakDir = File(dir, "espeak-ng-data")
        if (!espeakDir.exists() || !espeakDir.isDirectory || espeakDir.list().isNullOrEmpty()) {
            return false
        }
        return true
    }

    private fun friendlyErrorMessage(t: Throwable): String {
        val msg = t.message.orEmpty()
        return when {
            t is UnknownHostException || t is ConnectException || t is NoRouteToHostException ->
                "No internet connection. Connect to Wi-Fi or mobile data and tap Retry."
            t is SocketTimeoutException ->
                "Download timed out. Check your connection and tap Retry."
            t is EOFException || t is ProtocolException ->
                "Download was interrupted. Tap Retry to start again."
            t is OutOfMemoryError ->
                "Not enough memory to extract this voice pack. Close other apps and tap Retry."
            t is IOException && (msg.contains("ENOSPC", ignoreCase = true) || msg.contains("No space", ignoreCase = true)) ->
                "Not enough free storage on your device. Free up space and tap Retry."
            msg.isNotBlank() -> msg
            else -> "Voice download failed. Tap Retry to try again."
        }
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
        private const val PIPER_REQUIRED_FREE_BYTES = 180L * 1024L * 1024L
    }
}
