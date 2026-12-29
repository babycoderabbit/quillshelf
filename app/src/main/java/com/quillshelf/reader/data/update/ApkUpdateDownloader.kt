package com.quillshelf.reader.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.quillshelf.reader.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApkUpdateDownloader @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    private val isDownloading = AtomicBoolean(false)

    suspend fun cleanupCachedUpdateApks(): Int = withContext(ioDispatcher) {
        var deletedCount = 0
        val candidateDirs = listOfNotNull(
            File(context.cacheDir, "updates"),
            File(context.filesDir, "updates"),
            context.externalCacheDir?.let { File(it, "updates") }
        )
        candidateDirs.forEach { dir ->
            if (dir.exists() && dir.isDirectory) {
                dir.listFiles()?.forEach { file ->
                    if (file.isFile && file.name.endsWith(".apk", ignoreCase = true)) {
                        if (file.delete()) deletedCount++
                    }
                }
            }
        }
        deletedCount
    }

    suspend fun downloadAndInstall(
        apkUrl: String,
        onProgress: (Float) -> Unit
    ): Boolean {
        val trimmedUrl = apkUrl.trim()
        val parsedUrl = runCatching { URL(trimmedUrl) }.getOrNull()
        if (parsedUrl == null ||
            !parsedUrl.protocol.equals("https", ignoreCase = true) ||
            parsedUrl.host.isNullOrBlank()
        ) {
            throw IllegalArgumentException("Update URL must use HTTPS.")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(settingsIntent)
            throw IllegalStateException(
                "Allow installing unknown apps for Quillshelf, then try updating again."
            )
        }
        if (!isDownloading.compareAndSet(false, true)) {
            return false
        }
        try {
            val apkFile = withContext(ioDispatcher) {
                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                updatesDir.listFiles()?.forEach { existing ->
                    if (existing.isFile && existing.name.endsWith(".apk", ignoreCase = true)) {
                        existing.delete()
                    }
                }
                val targetFile = File(updatesDir, SAFE_UPDATE_APK_NAME)
                val canonicalDir = updatesDir.canonicalPath + File.separator
                require(targetFile.canonicalPath.startsWith(canonicalDir)) {
                    "Invalid update APK cache path."
                }

                val connection = (parsedUrl.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "Quillshelf-Android")
                }

                try {
                    if (connection.responseCode !in 200..299) {
                        error("Download failed with HTTP ${connection.responseCode}")
                    }
                    if (!connection.url.protocol.equals("https", ignoreCase = true)) {
                        error("Update download redirected to a non-HTTPS URL.")
                    }
                    val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: -1L
                    if (totalBytes > MAX_APK_BYTES) {
                        error("Update package exceeds maximum allowed size.")
                    }
                    var downloaded = 0L
                    val buffer = ByteArray(16 * 1024)

                    connection.inputStream.use { input ->
                        FileOutputStream(targetFile).use { output ->
                            while (true) {
                                coroutineContext.ensureActive()
                                val read = input.read(buffer)
                                if (read <= 0) break
                                downloaded += read
                                if (downloaded > MAX_APK_BYTES) {
                                    output.close()
                                    targetFile.delete()
                                    error("Update package exceeds maximum allowed size.")
                                }
                                output.write(buffer, 0, read)
                                if (totalBytes > 0L) {
                                    onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                                }
                            }
                        }
                    }
                } catch (t: Throwable) {
                    targetFile.delete()
                    throw t
                } finally {
                    connection.disconnect()
                }
                if (!targetFile.exists() || targetFile.length() <= 0L) {
                    targetFile.delete()
                    error("Downloaded update package is empty.")
                }
                targetFile
            }

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
            return true
        } finally {
            isDownloading.set(false)
        }
    }

    companion object {
        private const val SAFE_UPDATE_APK_NAME = "Quillshelf-update.apk"
        private const val MAX_APK_BYTES = 150L * 1024L * 1024L
    }
}
