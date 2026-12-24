package com.quillshelf.reader.data.update

import com.quillshelf.reader.BuildConfig
import com.quillshelf.reader.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton

sealed class UpdateCheckResult {
    data object UpToDate : UpdateCheckResult()
    data class Available(val info: AppUpdateInfo) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

@Singleton
class GitHubUpdateChecker @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    suspend fun checkForUpdateResult(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(ioDispatcher) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Quillshelf-Android/${BuildConfig.VERSION_NAME}")
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error("GitHub returned HTTP $code")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val updateInfo = parseLatestRelease(body, currentVersion)
            if (updateInfo != null) {
                UpdateCheckResult.Available(updateInfo)
            } else {
                UpdateCheckResult.UpToDate
            }
        } catch (_: UnknownHostException) {
            UpdateCheckResult.Error("No internet connection")
        } catch (_: SocketTimeoutException) {
            UpdateCheckResult.Error("Connection timed out")
        } catch (e: IOException) {
            UpdateCheckResult.Error("Network error: ${e.message ?: "Unable to reach GitHub"}")
        } catch (e: Exception) {
            UpdateCheckResult.Error("Update check failed: ${e.message ?: "Unknown error"}")
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun checkForUpdate(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): AppUpdateInfo? = (checkForUpdateResult(currentVersion) as? UpdateCheckResult.Available)?.info

    internal fun parseLatestRelease(
        jsonBody: String,
        currentVersion: String
    ): AppUpdateInfo? {
        val root = JSONObject(jsonBody)
        if (root.optBoolean("draft", false)) return null

        val tagName = root.optString("tag_name", "").trim()
        if (tagName.isEmpty()) return null
        if (!SemanticVersionComparator.isNewerVersion(currentVersion, tagName)) {
            return null
        }

        val assets = root.optJSONArray("assets") ?: return null
        var apkUrl: String? = null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "")
            val downloadUrl = asset.optString("browser_download_url", "")
            if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                apkUrl = downloadUrl
                break
            }
        }
        if (apkUrl == null) return null

        return AppUpdateInfo(
            latestVersion = SemanticVersionComparator.normalizeVersion(tagName),
            tagName = tagName,
            releaseNotes = root.optString("body", "").trim(),
            apkDownloadUrl = apkUrl,
            releasePageUrl = root.optString("html_url", RELEASES_FALLBACK_URL)
        )
    }

    private companion object {
        const val LATEST_RELEASE_API =
            "https://api.github.com/repos/babycoderabbit/quillshelf/releases/latest"
        const val RELEASES_FALLBACK_URL =
            "https://github.com/babycoderabbit/quillshelf/releases"
    }
}
