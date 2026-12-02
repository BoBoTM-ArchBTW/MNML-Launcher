package com.mnml.launcher.data.pages

import kotlin.math.abs

enum class LauncherPage(
    val id: String,
    val labelEn: String,
    val labelCs: String,
    val hintEn: String,
    val hintCs: String,
    val isAlwaysEnabled: Boolean = false
) {
    WIDGETS(
        id = "widgets",
        labelEn = "Widgets",
        labelCs = "Widgety",
        hintEn = "Android widgets canvas",
        hintCs = "Plocha pro Android widgety"
    ),
    HOME(
        id = "home",
        labelEn = "Home",
        labelCs = "Domů",
        hintEn = "Main launcher screen (always on)",
        hintCs = "Hlavní obrazovka (vždy zapnutá)",
        isAlwaysEnabled = true
    ),
    NOTES(
        id = "notes",
        labelEn = "Notes",
        labelCs = "Poznámky",
        hintEn = "Quick notes & checklists",
        hintCs = "Rychlé poznámky a úkoly"
    ),
    CALCULATOR(
        id = "calculator",
        labelEn = "Calculator",
        labelCs = "Kalkulačka",
        hintEn = "Minimalist calculator with history",
        hintCs = "Minimalistická kalkulačka s historií"
    ),
    GAMES(
        id = "games",
        labelEn = "Mini Games",
        labelCs = "Mini hry",
        hintEn = "2048, Snake, Minesweeper, Tic-Tac-Toe",
        hintCs = "2048, Had, Miny, Piškvorky"
    ),
    TIMER(
        id = "timer",
        labelEn = "Timer & Stopwatch",
        labelCs = "Časovač a stopky",
        hintEn = "Pomodoro presets, laps & vibration",
        hintCs = "Pomodoro předvolby, mezičasy a vibrace"
    ),
    HABITS(
        id = "habits",
        labelEn = "Daily Habits",
        labelCs = "Denní návyky",
        hintEn = "Daily checklist & streak tracker",
        hintCs = "Denní odškrtávání a série dnů"
    ),
    CONVERTER(
        id = "converter",
        labelEn = "Unit Converter",
        labelCs = "Převodník jednotek",
        hintEn = "Offline length, mass, temp, speed & volume",
        hintCs = "Offline délka, váha, teplota, rychlost a objem"
    ),
    COMPASS(
        id = "compass",
        labelEn = "Compass & Level",
        labelCs = "Kompas a vodováha",
        hintEn = "Azimuth dial & 2D bubble level",
        hintCs = "Kompas a 2D vodováha ze senzorů"
    );

    fun label(isCzech: Boolean): String = if (isCzech) labelCs else labelEn

    fun hint(isCzech: Boolean): String = if (isCzech) hintCs else hintEn

    companion object {
        val DEFAULT_PAGES: List<LauncherPage> = listOf(
            WIDGETS,
            HOME,
            NOTES
        )

        fun fromId(id: String): LauncherPage? = entries.firstOrNull { it.id == id }

        /**
         * Decodes persisted page order and always guarantees [HOME] is present.
         */
        fun decodeList(raw: String?): List<LauncherPage> {
            if (raw.isNullOrBlank()) return DEFAULT_PAGES
            val parsed = raw.split(",")
                .mapNotNull { fromId(it.trim()) }
                .distinct()
                .toMutableList()
            if (parsed.isEmpty()) return DEFAULT_PAGES
            if (HOME !in parsed) {
                parsed.add(parsed.size / 2, HOME)
            }
            return parsed
        }

        fun encodeList(pages: List<LauncherPage>): String {
            val normalized = pages.distinct().toMutableList()
            if (HOME !in normalized) {
                normalized.add(normalized.size / 2, HOME)
            }
            return normalized.joinToString(",") { it.id }
        }
    }
}

/**
 * Pure mapping math for finite and circular (looping) HorizontalPager layouts.
 */
object PagerLoopMath {
    const val LOOP_VIRTUAL_COUNT = 100_000

    fun isLoopActive(pageCount: Int, loopRequested: Boolean): Boolean =
        loopRequested && pageCount >= 2

    fun pagerCount(pageCount: Int, loopRequested: Boolean): Int =
        if (isLoopActive(pageCount, loopRequested)) LOOP_VIRTUAL_COUNT else pageCount.coerceAtLeast(1)

    fun initialVirtualIndex(pages: List<LauncherPage>, loopRequested: Boolean): Int {
        val count = pages.size.coerceAtLeast(1)
        val homeIdx = pages.indexOf(LauncherPage.HOME).coerceAtLeast(0)
        if (!isLoopActive(count, loopRequested)) return homeIdx
        val mid = LOOP_VIRTUAL_COUNT / 2
        val base = mid - (mid % count)
        return base + homeIdx
    }

    fun actualIndex(virtualIndex: Int, pageCount: Int): Int {
        if (pageCount <= 1) return 0
        return Math.floorMod(virtualIndex, pageCount)
    }

    fun actualPage(virtualIndex: Int, pages: List<LauncherPage>): LauncherPage {
        if (pages.isEmpty()) return LauncherPage.HOME
        return pages[actualIndex(virtualIndex, pages.size)]
    }

    /**
     * Finds the closest virtual index matching [targetPage] relative to [currentVirtualIndex]
     * so Home-button reset or cross-page navigation always takes the shortest swipe path.
     */
    fun nearestVirtualIndexFor(
        currentVirtualIndex: Int,
        pages: List<LauncherPage>,
        targetPage: LauncherPage,
        loopRequested: Boolean
    ): Int? {
        val targetActual = pages.indexOf(targetPage)
        if (targetActual < 0) return null
        val count = pages.size
        if (!isLoopActive(count, loopRequested)) return targetActual

        val currentActual = actualIndex(currentVirtualIndex, count)
        var delta = targetActual - currentActual
        val half = count / 2
        if (delta > half) delta -= count
        if (delta < -half) delta += count

        val candidate = currentVirtualIndex + delta
        return if (candidate in 0 until LOOP_VIRTUAL_COUNT) {
            candidate
        } else {
            val mid = LOOP_VIRTUAL_COUNT / 2
            val base = mid - (mid % count)
            val fallback = base + targetActual
            if (abs(fallback - currentVirtualIndex) < count) fallback else base + targetActual
        }
    }
}
