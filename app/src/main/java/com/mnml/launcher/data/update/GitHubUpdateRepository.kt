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
 * Checks GitHub Releases for `BoBoTM-ArchBTW/MNML-Launcher`, supporting both Stable and Beta
 * (prerelease) channels.
 *
 * Uses GitHub's public `releases.atom` feed + `raw.githubusercontent.com` as the primary source
 * so users on shared 5G/CGNAT IPs never hit `api.github.com`'s 60 req/hr unauthenticated HTTP 403
 * rate limit, with `api.github.com` kept as an automatic secondary fallback.
 */
class GitHubUpdateRepository(private val context: Context) {

    companion object {
        const val REPO_OWNER = "BoBoTM-ArchBTW"
        const val REPO_NAME = "MNML-Launcher"
        const val RELEASES_ATOM_URL =
            "https://github.com/$REPO_OWNER/$REPO_NAME/releases.atom"
        const val RELEASES_LIST_URL =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases?per_page=15"

        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val BUFFER_SIZE = 16 * 1024

        private val ATOM_ENTRY_REGEX = Regex("<entry>(.*?)</entry>", setOf(RegexOption.DOT_MATCHES_ALL))
        private val ATOM_TAG_LINK_REGEX = Regex("""href="[^"]*/releases/tag/([^"&?]+)"""")
        private val ATOM_CONTENT_REGEX = Regex("""<content[^>]*>(.*?)</content>""", setOf(RegexOption.DOT_MATCHES_ALL))
        private val HTML_TAG_REGEX = Regex("<[^>]+>")

        internal data class AtomReleaseCandidate(
            val tagName: String,
            val versionName: String,
            val isPrerelease: Boolean,
            val htmlUrl: String,
            val apkFileName: String,
            val apkDownloadUrl: String,
            val fallbackNotes: String
        )

        internal fun parseReleasesAtom(
            atomXml: String,
            channel: UpdateChannel
        ): List<AtomReleaseCandidate> {
            val includePre = channel == UpdateChannel.BETA
            val seenTags = HashSet<String>()
            val candidates = ArrayList<AtomReleaseCandidate>()

            for (match in ATOM_ENTRY_REGEX.findAll(atomXml)) {
                val entryXml = match.groupValues[1]
                val rawTag = ATOM_TAG_LINK_REGEX.find(entryXml)?.groupValues?.getOrNull(1)?.trim()
                    ?: continue
                val tagName = decodeBasicXmlEntities(rawTag)
                if (tagName.isBlank() || !seenTags.add(tagName)) continue

                val versionName = VersionComparator.normalizeTag(tagName)
                if (versionName.isBlank()) continue
                val isPre = versionName.contains('-')
                if (isPre && !includePre) continue

                val rawContent = ATOM_CONTENT_REGEX.find(entryXml)?.groupValues?.getOrNull(1).orEmpty()
                val decodedHtml = decodeBasicXmlEntities(rawContent)
                val plainNotes = decodedHtml
                    .replace(Regex("(?i)<li[^>]*>"), "\n- ")
                    .replace(Regex("(?i)</(p|div|li|br|h[1-6])\\s*/?>"), "\n")
                    .replace(HTML_TAG_REGEX, "")
                    .lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString("\n")

                val apkFileName = "MNML-$tagName.apk"
                candidates += AtomReleaseCandidate(
                    tagName = tagName,
                    versionName = versionName,
                    isPrerelease = isPre,
                    htmlUrl = "https://github.com/$REPO_OWNER/$REPO_NAME/releases/tag/$tagName",
                    apkFileName = apkFileName,
                    apkDownloadUrl = "https://github.com/$REPO_OWNER/$REPO_NAME/releases/download/$tagName/$apkFileName",
                    fallbackNotes = plainNotes
                )
            }

            return candidates.sortedWith { a, b ->
                VersionComparator.compare(b.versionName, a.versionName)
            }
        }

        private fun decodeBasicXmlEntities(input: String): String = input
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&amp;", "&")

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
            val atomResult = runCatching { fetchLatestReleaseViaAtom(channel) }
            if (atomResult.isSuccess) {
                val fromAtom = atomResult.getOrNull()
                if (fromAtom != null) return@withContext fromAtom
            }
            // Secondary fallback to GitHub REST API if Atom feed didn't yield an APK asset
            fetchLatestReleaseViaApi(channel)
        }

    private fun fetchLatestReleaseViaAtom(channel: UpdateChannel): ReleaseInfo? {
        val connection = (URL(RELEASES_ATOM_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/atom+xml, application/xml, text/xml")
            setRequestProperty("User-Agent", "MNML-Launcher")
        }
        val xml = try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("GitHub Feed HTTP $code")
            }
            BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
        } finally {
            connection.disconnect()
        }

        val candidates = parseReleasesAtom(xml, channel)
        for (candidate in candidates.take(4)) {
            val apkSize = probeApkAssetSize(candidate.apkDownloadUrl)
            if (apkSize != null) {
                val notes = fetchRawReleaseNotes(candidate.tagName)
                    ?.takeIf { it.isNotBlank() }
                    ?: candidate.fallbackNotes
                return ReleaseInfo(
                    tagName = candidate.tagName,
                    versionName = candidate.versionName,
                    releaseNotes = notes,
                    apkDownloadUrl = candidate.apkDownloadUrl,
                    apkFileName = candidate.apkFileName,
                    apkSizeBytes = apkSize,
                    htmlUrl = candidate.htmlUrl,
                    isPrerelease = candidate.isPrerelease
                )
            }
        }
        return null
    }

    /**
     * Issues a lightweight HEAD request following redirects to confirm the release APK asset
     * actually exists (so tags still building in GitHub Actions are skipped) and returns its size.
     */
    private fun probeApkAssetSize(apkUrl: String): Long? = runCatching {
        val conn = openFollowingRedirects(apkUrl, method = "HEAD")
        try {
            val code = conn.responseCode
            if (code in 200..299) {
                conn.contentLengthLong.coerceAtLeast(0L)
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun fetchRawReleaseNotes(tagName: String): String? = runCatching {
        val notesUrl =
            "https://raw.githubusercontent.com/$REPO_OWNER/$REPO_NAME/$tagName/release-notes/$tagName.md"
        val conn = (URL(notesUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "MNML-Launcher")
        }
        try {
            if (conn.responseCode in 200..299) {
                BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText().trim() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun fetchLatestReleaseViaApi(channel: UpdateChannel): ReleaseInfo? {
        val connection = (URL(RELEASES_LIST_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "MNML-Launcher")
        }
        return try {
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return null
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

        val connection = openFollowingRedirects(release.apkDownloadUrl, method = "GET")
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

    private fun openFollowingRedirects(
        startUrl: String,
        method: String = "GET",
        maxRedirects: Int = 5
    ): HttpURLConnection {
        var currentUrl = startUrl
        repeat(maxRedirects) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = method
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
        throw IllegalStateException("Too many redirects while contacting GitHub")
    }
}
