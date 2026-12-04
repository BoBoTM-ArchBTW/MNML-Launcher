package com.mnml.launcher

import com.mnml.launcher.data.apps.AppInfo
import com.mnml.launcher.data.apps.AppListLogic
import org.junit.Assert.assertEquals
import org.junit.Test

class AppListLogicTest {

    private fun app(pkg: String, label: String): AppInfo = AppInfo(
        packageName = pkg,
        activityName = "$pkg.Main",
        label = label,
        sectionLetter = AppListLogic.sectionLetterFor(label),
        normalizedLabel = AppListLogic.normalize(label)
    )

    @Test
    fun sectionLetterNormalizesDiacriticsAndDigits() {
        assertEquals('C', AppListLogic.sectionLetterFor("Česká pošta"))
        assertEquals('S', AppListLogic.sectionLetterFor("Škoda"))
        assertEquals('O', AppListLogic.sectionLetterFor("Opera"))
        assertEquals('#', AppListLogic.sectionLetterFor("1Password"))
        assertEquals('#', AppListLogic.sectionLetterFor("   "))
    }

    @Test
    fun buildAlphabetSectionsSortsAZThenHashAndExcludesHidden() {
        val apps = listOf(
            app("p1", "YouTube"),
            app("p2", "1Password"),
            app("p3", "Opera"),
            app("p4", "Beeper"),
            app("p5", "HiddenApp")
        )
        val sections = AppListLogic.buildAlphabetSections(apps, hiddenKeys = setOf("p5/p5.Main"))
        assertEquals(listOf('B', 'O', 'Y', '#'), sections.map { it.letter })
        assertEquals(listOf("Beeper"), sections[0].apps.map { it.label })
        assertEquals(listOf("1Password"), sections[3].apps.map { it.label })
    }

    @Test
    fun resolveFavoritesPreservesOrderAndDropsHiddenOrMissing() {
        val opera = app("op", "Opera")
        val yt = app("yt", "YouTube")
        val tesla = app("ts", "Tesla")
        val favs = AppListLogic.resolveFavorites(
            allApps = listOf(opera, yt, tesla),
            favoriteKeys = listOf(tesla.key, "missing/Main", opera.key, yt.key),
            hiddenKeys = setOf(yt.key)
        )
        assertEquals(listOf("Tesla", "Opera"), favs.map { it.label })
    }

    @Test
    fun searchAppsPrioritizesExactThenPrefixThenWordThenSubstringAndHandlesDiacritics() {
        val apps = listOf(
            app("a1", "My YouTube Tools"),
            app("a2", "YouTube Music"),
            app("a3", "YouTube"),
            app("a4", "Česká spořitelna"),
            app("a5", "SecretTube")
        )

        val ytResults = AppListLogic.searchApps(apps, hiddenKeys = setOf("a5/a5.Main"), rawQuery = "youtube")
        assertEquals(listOf("YouTube", "YouTube Music", "My YouTube Tools"), ytResults.map { it.label })

        val czResults = AppListLogic.searchApps(apps, hiddenKeys = emptySet(), rawQuery = "ceska")
        assertEquals(listOf("Česká spořitelna"), czResults.map { it.label })

        // Hidden app still findable when explicitly typed
        val hiddenHit = AppListLogic.searchApps(apps, hiddenKeys = setOf("a5/a5.Main"), rawQuery = "secret")
        assertEquals(listOf("SecretTube"), hiddenHit.map { it.label })
    }

    @Test
    fun resolveFavoritesCapsAtEightApps() {
        val apps = (1..12).map { i -> app("pkg$i", "App $i") }
        val resolved = AppListLogic.resolveFavorites(
            allApps = apps,
            favoriteKeys = apps.map { it.key },
            hiddenKeys = emptySet()
        )
        assertEquals(AppListLogic.MAX_FAVORITES, resolved.size)
        assertEquals(8, resolved.size)
        assertEquals("App 8", resolved.last().label)
    }

    @Test
    fun searchAppsPrioritizesFrequentlyLaunchedApps() {
        val ali = app("com.aliexpress", "AliExpress")
        val alza = app("cz.alza", "Alza")
        val calendar = app("com.cal", "Calendar")

        val results = AppListLogic.searchApps(
            allApps = listOf(ali, alza, calendar),
            hiddenKeys = emptySet(),
            rawQuery = "al",
            launchCounts = mapOf(
                alza.key to 12,
                ali.key to 1,
                calendar.key to 50
            )
        )
        // Prefix matches (Alza, AliExpress) beat substring match (Calendar),
        // and within prefix matches, more frequently used Alza ranks above AliExpress.
        assertEquals(listOf("Alza", "AliExpress", "Calendar"), results.map { it.label })
    }
}
