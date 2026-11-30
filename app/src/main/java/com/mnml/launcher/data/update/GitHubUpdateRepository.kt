package com.mnml.launcher.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.mnml.launcher.data.prefs.UpdateChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

/**
 * Queries GitHub Releases API for `BoBoTM-ArchBTW/MNML-Launcher`, supports both Stable and Beta
 * (prerelease) channels, downloads the latest signed `.apk` with live progress reporting, and
 * triggers Android's system package installer via [FileProvider].
 */
class GitHubUpdateRepository(private val context: Context) {

    companion object {
        const val REPO_OWNER = "BoBoTM-ArchBTW"
        const val REPO_NAME = "MNML-Launcher"
        const val RELEASES_LIST_URL =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases?per_page=15"

        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val BUFFER_SIZE = 16 * 1024

        internal fun parseReleaseJson(
            jsonBody: String,
            includePrereleases: Boolean = false
        ): ReleaseInfo? = parseReleaseObject(JSONObject(jsonBody), includePrereleases)

        internal fun parseReleasesListJson(
            jsonArrayBody: String,
            channel: UpdateChannel
        ): ReleaseInfo? {
            val includePre = channel == UpdateChannel.BETA
            val arr = JSONArray(jsonArrayBody)
            var best: ReleaseInfo? = null
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val parsed = parseReleaseObject(obj, includePrereleases = includePre) ?: continue
                if (best == null || VersionComparator.compare(parsed.versionName, best.versionName) > 0) {
                    best = parsed
                }
            }
            return best
        }

        private fun parseReleaseObject(
            root: JSONObject,
            includePrereleases: Boolean
        ): ReleaseInfo? {
            if (root.optBoolean("draft", false)) return null
            val isPre = root.optBoolean("prerelease", false)
            if (isPre && !includePrereleases) return null

            val tagName = root.optString("tag_name", "").trim()
            if (tagName.isBlank()) return null

            val assets = root.optJSONArray("assets") ?: return null
            var apkUrl: String? = null
            var apkName: String? = null
            var apkSize = 0L

            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val downloadUrl = asset.optString("browser_download_url", "")
                if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                    apkUrl = downloadUrl
                    apkName = name
                    apkSize = asset.optLong("size", 0L)
                    break
                }
            }

            if (apkUrl == null || apkName == null) return null

            return ReleaseInfo(
                tagName = tagName,
                versionName = VersionComparator.normalizeTag(tagName),
                releaseNotes = root.optString("body", "").trim(),
                apkDownloadUrl = apkUrl,
                apkFileName = apkName,
                apkSizeBytes = apkSize,
                htmlUrl = root.optString("html_url", ""),
                isPrerelease = isPre
            )
        }
    }

    suspend fun fetchLatestRelease(channel: UpdateChannel = UpdateChannel.STABLE): ReleaseInfo? =
        withContext(Dispatchers.IO) {
            val connection = (URL(RELEASES_LIST_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "MNML-Launcher")
            }
            try {
                val code = connection.responseCode
                if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext null
                }
                if (code !in 200..299) {
                    throw IllegalStateException("GitHub API HTTP $code")
                }
                val body = BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
                parseReleasesListJson(body, channel)
            } finally {
                connection.disconnect()
            }
        }

    suspend fun downloadApk(
        release: ReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean up older cached APKs to keep storage footprint tiny
        updatesDir.listFiles()?.forEach { old ->
            if (old.isFile && old.name != release.apkFileName) {
                runCatching { old.delete() }
            }
        }

        val targetFile = File(updatesDir, release.apkFileName)
        val tempFile = File(updatesDir, "${release.apkFileName}.part")
        if (tempFile.exists()) tempFile.delete()

        val connection = openFollowingRedirects(release.apkDownloadUrl)
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Download failed (HTTP $code)")
            }
            val headerLength = connection.contentLengthLong
            val totalBytes = if (headerLength > 0L) headerLength else release.apkSizeBytes

            BufferedInputStream(connection.inputStream, BUFFER_SIZE).use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    var downloaded = 0L
                    var lastReportTime = 0L

                    onProgress(0L, totalBytes)

                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read

                        val now = System.currentTimeMillis()
                        if (now - lastReportTime >= 80L || (totalBytes > 0L && downloaded >= totalBytes)) {
                            lastReportTime = now
                            onProgress(downloaded, totalBytes)
                        }
                    }
                    output.flush()
                    onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded)
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            targetFile
        } catch (t: Throwable) {
            runCatching { tempFile.delete() }
            throw t
        } finally {
            connection.disconnect()
        }
    }

    fun canRequestPackageInstalls(): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun openInstallUnknownAppsSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun launchApkInstaller(apkFilePath: String): Boolean {
        val file = File(apkFilePath)
        if (!file.exists()) return false
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun openFollowingRedirects(startUrl: String, maxRedirects: Int = 5): HttpURLConnection {
        var currentUrl = startUrl
        repeat(maxRedirects) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/octet-stream")
                setRequestProperty("User-Agent", "MNML-Launcher")
            }
            val code = conn.responseCode
            if (code in listOf(
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308
                )
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect missing Location header")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects while downloading APK")
    }
}
