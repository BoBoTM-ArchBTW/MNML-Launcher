package com.mnml.launcher.data.update

/**
 * Extracts localized release notes from GitHub Release body formatted with
 * `[EN]` and `[CS]` sections, and strips raw markdown symbols for clean mobile display.
 */
object ReleaseNotesFormatter {

    fun formatForLanguage(rawBody: String, isCzech: Boolean): String {
        val trimmed = rawBody.trim()
        if (trimmed.isEmpty()) return ""

        val targetMarker = if (isCzech) "[CS]" else "[EN]"
        val otherMarker = if (isCzech) "[EN]" else "[CS]"

        val extracted = extractSection(trimmed, targetMarker, otherMarker)
            ?: extractSection(trimmed, otherMarker, targetMarker)
            ?: trimmed

        return cleanMarkdown(extracted)
    }

    private fun extractSection(body: String, startMarker: String, endMarker: String): String? {
        val startIdx = body.indexOf(startMarker, ignoreCase = true)
        if (startIdx == -1) return null

        val afterStart = startIdx + startMarker.length
        val endIdx = body.indexOf(endMarker, startIndex = afterStart, ignoreCase = true)
        val rawSection = if (endIdx != -1) {
            body.substring(afterStart, endIdx)
        } else {
            body.substring(afterStart)
        }
        return rawSection.trim().takeIf { it.isNotEmpty() }
    }

    private fun cleanMarkdown(text: String): String {
        return text
            .lines()
            .map { line ->
                val t = line.trim()
                when {
                    t.startsWith("### ") -> t.removePrefix("### ")
                    t.startsWith("## ") -> t.removePrefix("## ")
                    t.startsWith("# ") -> t.removePrefix("# ")
                    t.startsWith("- ") -> "• ${t.removePrefix("- ")}"
                    t.startsWith("* ") -> "• ${t.removePrefix("* ")}"
                    else -> t
                }.replace("**", "").replace("`", "")
            }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }
}
