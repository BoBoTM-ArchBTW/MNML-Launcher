package com.mnml.launcher.data.apps

import androidx.compose.runtime.Immutable

/**
 * Immutable representation of an installed launchable application.
 * [key] uniquely identifies an activity (`packageName/activityName`) so multi-launcher
 * packages are handled cleanly and favorites stay stable across restarts.
 */
@Immutable
data class AppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    val sectionLetter: Char,
    val normalizedLabel: String
) {
    val key: String get() = "$packageName/$activityName"
}

/**
 * Grouped section for the alphabetical app list.
 */
@Immutable
data class AlphabetSection(
    val letter: Char,
    val apps: List<AppInfo>
)
