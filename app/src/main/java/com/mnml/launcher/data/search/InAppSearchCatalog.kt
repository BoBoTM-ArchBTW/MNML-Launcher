package com.mnml.launcher.data.search

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Immutable
import com.mnml.launcher.data.apps.AppInfo
import java.net.URLEncoder

@Immutable
data class SearchTarget(
    val id: String,
    val label: String,
    val packageName: String,
    val appInfo: AppInfo?
)

/**
 * Resolves installed apps that support direct in-app search (YouTube, YT Music, Maps,
 * Play Store, Drive, Gmail, Google, Opera, Chrome, Spotify, etc.) when a launcher search
 * has no matching local app name.
 */
object InAppSearchCatalog {

    private data class Spec(
        val id: String,
        val packageNames: List<String>,
        val fallbackLabel: String
    )

    private val SPECS = listOf(
        Spec("drive", listOf("com.google.android.apps.docs"), "Drive"),
        Spec("gmail", listOf("com.google.android.gm"), "Gmail"),
        Spec("google", listOf("com.google.android.googlequicksearchbox"), "Google"),
        Spec("maps", listOf("com.google.android.apps.maps"), "Maps"),
        Spec("opera", listOf("com.opera.browser", "com.opera.gx", "com.opera.mini.native"), "Opera"),
        Spec("chrome", listOf("com.android.chrome", "org.mozilla.firefox", "com.brave.browser"), "Browser"),
        Spec("play_store", listOf("com.android.vending"), "Play Store"),
        Spec("yt_music", listOf("com.google.android.apps.youtube.music"), "YT Music"),
        Spec("youtube", listOf("com.google.android.youtube", "app.revanced.android.youtube"), "YouTube"),
        Spec("spotify", listOf("com.spotify.music"), "Spotify"),
        Spec("reddit", listOf("com.reddit.frontpage"), "Reddit"),
        Spec("wikipedia", listOf("org.wikipedia"), "Wikipedia"),
        Spec("duckduckgo", listOf("com.duckduckgo.mobile.android"), "DuckDuckGo")
    )

    /**
     * Returns all supported search targets currently installed on the device, sorted alphabetically.
     */
    fun resolveInstalledTargets(allApps: List<AppInfo>): List<SearchTarget> {
        val byPkg = allApps.associateBy { it.packageName }
        val resolved = mutableListOf<SearchTarget>()

        for (spec in SPECS) {
            val matchedApp = spec.packageNames.firstNotNullOfOrNull { byPkg[it] } ?: continue
            resolved.add(
                SearchTarget(
                    id = spec.id,
                    label = matchedApp.label,
                    packageName = matchedApp.packageName,
                    appInfo = matchedApp
                )
            )
        }

        // Always keep a generic Google web search fallback if no browser/Google matched
        if (resolved.isEmpty()) {
            resolved.add(
                SearchTarget(
                    id = "web_fallback",
                    label = "Web Search",
                    packageName = "",
                    appInfo = null
                )
            )
        }
        return resolved.sortedBy { it.label.lowercase() }
    }

    /**
     * Returns only the user's enabled search targets in their exact customized order.
     * When [hasCustomConfig] is false, returns all installed targets sorted alphabetically.
     */
    fun resolveConfiguredTargets(
        allApps: List<AppInfo>,
        customOrder: List<String>,
        hasCustomConfig: Boolean
    ): List<SearchTarget> {
        val installed = resolveInstalledTargets(allApps)
        if (!hasCustomConfig) return installed
        val byId = installed.associateBy { it.id }
        return customOrder.mapNotNull { byId[it] }
    }

    internal fun buildSearchUri(targetId: String, query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return when (targetId) {
            "youtube" -> "https://www.youtube.com/results?search_query=$encoded"
            "yt_music" -> "https://music.youtube.com/search?q=$encoded"
            "maps" -> "geo:0,0?q=$encoded"
            "play_store" -> "market://search?q=$encoded&c=apps"
            "drive" -> "https://drive.google.com/drive/search?q=$encoded"
            "spotify" -> "spotify:search:$encoded"
            "reddit" -> "https://www.reddit.com/search/?q=$encoded"
            "wikipedia" -> "https://en.wikipedia.org/wiki/Special:Search?search=$encoded"
            "duckduckgo" -> "https://duckduckgo.com/?q=$encoded"
            else -> "https://www.google.com/search?q=$encoded"
        }
    }

    fun launchSearch(context: Context, target: SearchTarget, query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return false

        val primaryIntent: Intent = when (target.id) {
            "google" -> Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(SearchManager.QUERY, trimmed)
                if (target.packageName.isNotBlank()) setPackage(target.packageName)
            }

            "gmail", "drive" -> Intent(Intent.ACTION_SEARCH).apply {
                putExtra(SearchManager.QUERY, trimmed)
                if (target.packageName.isNotBlank()) setPackage(target.packageName)
            }

            "youtube", "yt_music", "maps", "play_store", "spotify", "reddit", "wikipedia", "duckduckgo" -> {
                Intent(Intent.ACTION_VIEW, Uri.parse(buildSearchUri(target.id, trimmed))).apply {
                    if (target.packageName.isNotBlank()) setPackage(target.packageName)
                }
            }

            "opera", "chrome" -> {
                Intent(Intent.ACTION_VIEW, Uri.parse(buildSearchUri(target.id, trimmed))).apply {
                    if (target.packageName.isNotBlank()) setPackage(target.packageName)
                }
            }

            else -> Intent(Intent.ACTION_VIEW, Uri.parse(buildSearchUri("web", trimmed)))
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val launchedPrimary = runCatching {
            context.startActivity(primaryIntent)
            true
        }.getOrDefault(false)
        if (launchedPrimary) return true

        // Fallback: open corresponding web search URL in default browser/app
        return runCatching {
            val fallback = Intent(
                Intent.ACTION_VIEW,
                Uri.parse(buildSearchUri(target.id, trimmed))
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
            true
        }.getOrDefault(false)
    }
}
