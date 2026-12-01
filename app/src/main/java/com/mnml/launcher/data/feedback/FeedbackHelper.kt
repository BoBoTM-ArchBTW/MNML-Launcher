package com.mnml.launcher.data.feedback

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.mnml.launcher.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLEncoder

enum class FeedbackType(val githubLabel: String) {
    BUG("bug"),
    FEATURE("enhancement")
}

/**
 * Builds pre-filled GitHub Issues URLs targeting `BoBoTM-ArchBTW/MNML-Launcher`
 * without storing any credentials inside the public APK, and stages optional screenshots
 * onto the system clipboard via FileProvider for 1-tap pasting inside GitHub Issues.
 */
object FeedbackHelper {

    private const val NEW_ISSUE_BASE = "https://github.com/BoBoTM-ArchBTW/MNML-Launcher/issues/new"

    fun buildGitHubIssueUrl(
        type: FeedbackType,
        title: String,
        description: String,
        appVersion: String = BuildConfig.VERSION_NAME,
        androidVersion: String = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
        deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
        hasScreenshot: Boolean = false
    ): String {
        val cleanTitle = title.trim().ifBlank {
            if (type == FeedbackType.BUG) "Bug report" else "Feature request"
        }
        val prefix = if (type == FeedbackType.BUG) "[Bug] " else "[Feature] "
        val fullTitle = if (cleanTitle.startsWith("[")) cleanTitle else "$prefix$cleanTitle"

        val body = buildString {
            appendLine(if (type == FeedbackType.BUG) "### Bug Description" else "### Feature Request")
            appendLine(description.trim().ifBlank { "_(No description provided)_" })
            if (hasScreenshot) {
                appendLine()
                appendLine("### Screenshot")
                appendLine("_(Paste your copied screenshot here)_")
            }
            appendLine()
            appendLine("---")
            appendLine("**App:** MNML Launcher v$appVersion")
            appendLine("**System:** $androidVersion")
            appendLine("**Device:** $deviceModel")
        }

        val encTitle = URLEncoder.encode(fullTitle, "UTF-8")
        val encBody = URLEncoder.encode(body, "UTF-8")
        val encLabel = URLEncoder.encode(type.githubLabel, "UTF-8")
        return "$NEW_ISSUE_BASE?title=$encTitle&body=$encBody&labels=$encLabel"
    }

    /**
     * Copies an attached screenshot into our FileProvider cache directory and places it on the
     * Android clipboard so the user can paste it straight into the GitHub Issue editor.
     */
    suspend fun copyScreenshotToClipboard(context: Context, sourceUri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val appCtx = context.applicationContext
                val updatesDir = File(appCtx.cacheDir, "updates").apply { mkdirs() }
                val outFile = File(updatesDir, "feedback_screenshot.png")

                val source = ImageDecoder.createSource(appCtx.contentResolver, sourceUri)
                val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val maxDim = 1440
                    val w = info.size.width
                    val h = info.size.height
                    if (w > maxDim || h > maxDim) {
                        val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                try {
                    outFile.outputStream().use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                    }
                } finally {
                    bitmap.recycle()
                }

                val contentUri = FileProvider.getUriForFile(
                    appCtx,
                    "${appCtx.packageName}.fileprovider",
                    outFile
                )
                val clipboard = appCtx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    ?: return@runCatching false
                clipboard.setPrimaryClip(
                    ClipData.newUri(appCtx.contentResolver, "MNML Screenshot", contentUri)
                )
                true
            }.getOrDefault(false)
        }

    fun openGitHubIssueBrowser(context: Context, url: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
