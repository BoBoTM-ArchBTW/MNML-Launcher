package com.mnml.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import com.mnml.launcher.data.prefs.AppLanguage

/**
 * Unified MNML Pure B&W Minimal Design Language (OLED black canvas, neutral obsidian cards,
 * crisp white active pills & monochrome controls across the entire launcher).
 */
object MnmlColors {
    val OledBlack = Color(0xFF000000)
    val CanvasDark = Color(0xFF0A0A0C)
    val CardSurface = Color(0xFF151517)
    val ElevatedSurface = Color(0xFF212124)
    val PureWhite = Color(0xFFFFFFFF)
    val SoftWhite = Color(0xFFE4E4E7)
    val MutedWhite = Color(0xFF8E8E93)
    val OnLight = Color(0xFF0B0B0D)
    val FrostedCard = Color(0xA6111113)
    val FrostedCardStrong = Color(0xD4141416)
    val SheetSurface = Color(0xF5121214)
    val SubtleBorder = Color(0x1EFFFFFF)
    val Divider = Color(0x16FFFFFF)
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
    primary = MnmlColors.PureWhite,
    onPrimary = MnmlColors.OnLight,
    secondary = MnmlColors.SoftWhite,
    onSecondary = MnmlColors.OnLight,
    background = Color.Transparent,
    onBackground = MnmlColors.PureWhite,
    surface = MnmlColors.CardSurface,
    onSurface = MnmlColors.PureWhite,
    surfaceVariant = MnmlColors.ElevatedSurface,
    onSurfaceVariant = MnmlColors.MutedWhite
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
