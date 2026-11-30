package com.mnml.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import com.mnml.launcher.data.prefs.AppLanguage

object MnmlColors {
    val PureWhite = Color(0xFFF7F7F9)
    val SoftWhite = Color(0xD9F7F7F9)
    val MutedWhite = Color(0x99F7F7F9)
    val FrostedCard = Color(0xB81E1C22)
    val FrostedCardStrong = Color(0xD919181D)
    val SheetSurface = Color(0xF216151A)
    val SubtleBorder = Color(0x26FFFFFF)
    val BatteryGood = Color(0xFF4ADE80)
    val BatteryMedium = Color(0xFFFACC15)
    val BatteryLow = Color(0xFFF87171)
}

val WallpaperTextShadow = Shadow(
    color = Color(0x88000000),
    offset = Offset(0f, 2f),
    blurRadius = 8f
)

private val MnmlDarkScheme = darkColorScheme(
    primary = Color(0xFFF4F4F6),
    onPrimary = Color(0xFF141418),
    secondary = Color(0xFFB4B4BE),
    onSecondary = Color(0xFF141418),
    background = Color.Transparent,
    onBackground = MnmlColors.PureWhite,
    surface = Color(0xFF18171C),
    onSurface = MnmlColors.PureWhite,
    surfaceVariant = Color(0xFF26242C),
    onSurfaceVariant = Color(0xFFB8B6C2)
)

@Composable
fun MnmlTheme(
    language: AppLanguage,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalStrings provides stringsFor(language)) {
        MaterialTheme(
            colorScheme = MnmlDarkScheme,
            content = content
        )
    }
}
