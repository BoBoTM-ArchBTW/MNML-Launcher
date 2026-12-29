package com.mnml.launcher.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn

/**
 * Adaptive window class helper for auto-detecting Phone vs Tablet and Landscape vs Portrait.
 * Pure data model so layout decisions can be unit tested directly.
 */
@Immutable
data class MnmlWindowLayout(
    val screenWidthDp: Int,
    val screenHeightDp: Int,
    val smallestWidthDp: Int
) {
    /** Standard Android tablet threshold (sw600dp+). */
    val isTablet: Boolean
        get() = smallestWidthDp >= 600

    val isLandscape: Boolean
        get() = screenWidthDp > screenHeightDp

    /** Wide landscape layout (tablets & foldables in landscape) uses two-column layouts. */
    val isExpandedLandscape: Boolean
        get() = isLandscape && screenWidthDp >= 720

    /** Extra-wide tablets (10"+ landscape) can show 3 columns in Alphabet mode & 5 in Wallpapers. */
    val isUltraWide: Boolean
        get() = screenWidthDp >= 1000

    val alphabetGridColumns: Int
        get() = when {
            screenWidthDp >= 1000 -> 3
            screenWidthDp >= 680 -> 2
            else -> 1
        }

    val wallpaperGridColumns: Int
        get() = when {
            screenWidthDp >= 900 -> 5
            screenWidthDp >= 640 -> 4
            else -> 3
        }
}

@Composable
fun rememberMnmlWindowLayout(): MnmlWindowLayout {
    val config = LocalConfiguration.current
    val widthDp = config.screenWidthDp
    val heightDp = config.screenHeightDp
    val smallestDp = config.smallestScreenWidthDp
    return remember(widthDp, heightDp, smallestDp) {
        MnmlWindowLayout(
            screenWidthDp = widthDp,
            screenHeightDp = heightDp,
            smallestWidthDp = smallestDp
        )
    }
}

fun Modifier.mnmlReadableWidth(maxWidth: Dp = 680.dp): Modifier =
    this.widthIn(max = maxWidth).fillMaxWidth()
