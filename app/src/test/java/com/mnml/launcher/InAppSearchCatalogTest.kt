package com.mnml.launcher

import com.mnml.launcher.data.apps.AppInfo
import com.mnml.launcher.data.search.InAppSearchCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InAppSearchCatalogTest {

    private fun app(label: String, pkg: String) = AppInfo(
        packageName = pkg,
        activityName = "$pkg.MainActivity",
        label = label,
        sectionLetter = label.first().uppercaseChar(),
        normalizedLabel = label.lowercase()
    )

    @Test
    fun resolveInstalledTargetsReturnsOnlyInstalledAppsSortedByLabel() {
        val installed = listOf(
            app("YouTube", "com.google.android.youtube"),
            app("Drive", "com.google.android.apps.docs"),
            app("Spotify", "com.spotify.music"),
            app("Calculator", "com.android.calculator2")
        )

        val targets = InAppSearchCatalog.resolveInstalledTargets(installed)

        assertEquals(listOf("Drive", "Spotify", "YouTube"), targets.map { it.label })
        assertEquals("com.google.android.youtube", targets.last().packageName)
        assertEquals("YouTube", targets.last().appInfo?.label)
    }

    @Test
    fun resolveInstalledTargetsProvidesWebFallbackWhenNoneInstalled() {
        val installed = listOf(
            app("Calculator", "com.android.calculator2")
        )

        val targets = InAppSearchCatalog.resolveInstalledTargets(installed)

        assertEquals(1, targets.size)
        assertEquals("web_fallback", targets.first().id)
    }

    @Test
    fun buildSearchUriEncodesQueryPerTarget() {
        assertEquals(
            "https://www.youtube.com/results?search_query=lofi+beats",
            InAppSearchCatalog.buildSearchUri("youtube", "lofi beats")
        )
        assertEquals(
            "https://music.youtube.com/search?q=daft+punk",
            InAppSearchCatalog.buildSearchUri("yt_music", "daft punk")
        )
        assertEquals(
            "geo:0,0?q=Prague+Castle",
            InAppSearchCatalog.buildSearchUri("maps", "Prague Castle")
        )
        assertEquals(
            "market://search?q=mnml&c=apps",
            InAppSearchCatalog.buildSearchUri("play_store", "mnml")
        )
        assertTrue(
            InAppSearchCatalog.buildSearchUri("opera", "android launcher")
                .startsWith("https://www.google.com/search?q=android+launcher")
        )
    }

    @Test
    fun resolveConfiguredTargetsHonorsCustomOrderAndDisabledApps() {
        val installed = listOf(
            app("YouTube", "com.google.android.youtube"),
            app("Drive", "com.google.android.apps.docs"),
            app("Spotify", "com.spotify.music")
        )

        val custom = InAppSearchCatalog.resolveConfiguredTargets(
            allApps = installed,
            customOrder = listOf("youtube", "spotify"),
            hasCustomConfig = true
        )

        assertEquals(listOf("YouTube", "Spotify"), custom.map { it.label })
    }
}
