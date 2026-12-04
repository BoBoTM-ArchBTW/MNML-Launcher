package com.mnml.launcher.data.apps

import java.text.Normalizer
import java.util.Locale

/**
 * Pure domain logic for alphabetical grouping, favorites ordering, and fuzzy/prefix search.
 * Separated from Android framework classes for fast, deterministic JVM unit testing.
 */
object AppListLogic {

    const val MAX_FAVORITES = 8

    private val DIACRITICS_REGEX = "\\p{InCombiningDiacriticalMarks}+".toRegex()

    /**
     * Strips diacritics (e.g. "Česká pošta" -> "ceska posta") and lowercases for sorting/search.
     */
    fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text.trim(), Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(decomposed, "").lowercase(Locale.ROOT)
    }

    /**
     * Returns uppercase A..Z for Latin starting letters, or '#' for digits/symbols.
     */
    fun sectionLetterFor(label: String): Char {
        val normalized = normalize(label)
        val first = normalized.firstOrNull() ?: return '#'
        val upper = first.uppercaseChar()
        return if (upper in 'A'..'Z') upper else '#'
    }

    /**
     * Builds ordered list of favorite apps from persisted keys (capped at [MAX_FAVORITES]),
     * skipping any uninstalled/hidden apps.
     */
    fun resolveFavorites(
        allApps: List<AppInfo>,
        favoriteKeys: List<String>,
        hiddenKeys: Set<String>
    ): List<AppInfo> {
        if (favoriteKeys.isEmpty()) return emptyList()
        val byKey = allApps.associateBy { it.key }
        return favoriteKeys.mapNotNull { key ->
            if (key in hiddenKeys) null else byKey[key]
        }.take(MAX_FAVORITES)
    }

    /**
     * Groups visible apps into sorted [AlphabetSection]s with A..Z followed by '#'.
     */
    fun buildAlphabetSections(
        allApps: List<AppInfo>,
        hiddenKeys: Set<String>
    ): List<AlphabetSection> {
        val visible = allApps
            .filterNot { it.key in hiddenKeys }
            .sortedWith(compareBy<AppInfo> { it.normalizedLabel }.thenBy { it.label })

        val grouped = visible.groupBy { it.sectionLetter }
        val orderedLetters = grouped.keys.sortedWith(
            compareBy<Char> { if (it == '#') 1 else 0 }.thenBy { it }
        )

        return orderedLetters.map { letter ->
            AlphabetSection(letter = letter, apps = grouped.getValue(letter))
        }
    }

    /**
     * Searches installed apps with prefix-first ranking, then word-boundary match,
     * then substring match. Within each match tier, frequently launched apps are prioritized
     * (e.g. typing "al" puts frequently opened "Alza" above "AliExpress").
     * Hidden apps are excluded when query is blank, but can still be found when explicitly typed.
     */
    fun searchApps(
        allApps: List<AppInfo>,
        hiddenKeys: Set<String>,
        rawQuery: String,
        launchCounts: Map<String, Int> = emptyMap()
    ): List<AppInfo> {
        val query = normalize(rawQuery)
        if (query.isEmpty()) {
            return allApps
                .filterNot { it.key in hiddenKeys }
                .sortedWith(
                    compareByDescending<AppInfo> { launchCounts[it.key] ?: 0 }
                        .thenBy { it.normalizedLabel }
                )
        }

        data class RankedApp(
            val tier: Int,
            val launches: Int,
            val normalizedLabel: String,
            val app: AppInfo
        )

        return allApps
            .mapNotNull { app ->
                val target = app.normalizedLabel
                val rank = when {
                    target == query -> 0
                    target.startsWith(query) -> 1
                    target.split(' ', '-', '_', '.').any { it.startsWith(query) } -> 2
                    target.contains(query) -> 3
                    else -> return@mapNotNull null
                }
                val hiddenPenalty = if (app.key in hiddenKeys) 10 else 0
                RankedApp(
                    tier = rank + hiddenPenalty,
                    launches = launchCounts[app.key] ?: 0,
                    normalizedLabel = app.normalizedLabel,
                    app = app
                )
            }
            .sortedWith(
                compareBy<RankedApp> { it.tier }
                    .thenByDescending { it.launches }
                    .thenBy { it.normalizedLabel }
            )
            .map { it.app }
    }
}
