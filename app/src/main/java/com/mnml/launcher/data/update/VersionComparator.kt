package com.mnml.launcher.data.update

/**
 * Pure semantic version comparator supporting optional leading 'v'/'V' and pre-release suffixes.
 */
object VersionComparator {

    fun normalizeTag(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V")

    /**
     * Returns true if [remoteVersion] is strictly newer than [currentVersion].
     * Follows SemVer rules for prereleases:
     * `0.8.0 > 0.8.0-beta.2 > 0.8.0-beta.1 > 0.7.0`.
     */
    fun isNewer(remoteVersion: String, currentVersion: String): Boolean =
        compare(remoteVersion, currentVersion) > 0

    fun compare(a: String, b: String): Int {
        val aParts = parseNumericParts(a)
        val bParts = parseNumericParts(b)
        if (aParts.isEmpty() || bParts.isEmpty()) return 0

        val maxLen = maxOf(aParts.size, bParts.size)
        for (i in 0 until maxLen) {
            val av = aParts.getOrElse(i) { 0 }
            val bv = bParts.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }

        val aPre = parsePreRelease(a)
        val bPre = parsePreRelease(b)
        return when {
            aPre == null && bPre == null -> 0
            aPre == null -> 1 // Stable release beats pre-release of same core version
            bPre == null -> -1
            else -> comparePreRelease(aPre, bPre)
        }
    }

    private fun parseNumericParts(raw: String): List<Int> {
        val core = normalizeTag(raw)
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (core.isEmpty()) return emptyList()
        return core.split('.').mapNotNull { segment ->
            segment.takeWhile { it.isDigit() }.toIntOrNull()
        }
    }

    private fun parsePreRelease(raw: String): String? {
        val clean = normalizeTag(raw).substringBefore('+').trim()
        val dashIdx = clean.indexOf('-')
        if (dashIdx == -1 || dashIdx == clean.lastIndex) return null
        return clean.substring(dashIdx + 1).trim().ifEmpty { null }
    }

    private fun comparePreRelease(a: String, b: String): Int {
        val aIds = a.split('.', '-')
        val bIds = b.split('.', '-')
        val maxLen = maxOf(aIds.size, bIds.size)
        for (i in 0 until maxLen) {
            val ai = aIds.getOrNull(i) ?: return -1
            val bi = bIds.getOrNull(i) ?: return 1
            val aNum = ai.toIntOrNull()
            val bNum = bi.toIntOrNull()
            val cmp = when {
                aNum != null && bNum != null -> aNum.compareTo(bNum)
                aNum != null -> -1
                bNum != null -> 1
                else -> ai.lowercase().compareTo(bi.lowercase())
            }
            if (cmp != 0) return cmp
        }
        return 0
    }
}
