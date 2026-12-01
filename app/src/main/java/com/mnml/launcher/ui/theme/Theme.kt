package com.mnml.launcher.ui.theme

import androidx.annotation.FontRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.mnml.launcher.R
import com.mnml.launcher.data.prefs.AppFont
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

val LocalAppFontFamily = staticCompositionLocalOf<FontFamily> { FontFamily.Default }

@OptIn(ExperimentalTextApi::class)
private fun variableFontFamily(@FontRes resId: Int): FontFamily = FontFamily(
    Font(resId, FontWeight.Light, variationSettings = FontVariation.Settings(FontVariation.weight(300))),
    Font(resId, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(resId, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(resId, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(resId, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700)))
)

private val InterFamily by lazy { variableFontFamily(R.font.inter_regular) }
private val SpaceGroteskFamily by lazy { variableFontFamily(R.font.space_grotesk_regular) }
private val OutfitFamily by lazy { variableFontFamily(R.font.outfit_regular) }
private val DmSansFamily by lazy { variableFontFamily(R.font.dm_sans_regular) }
private val JetBrainsMonoFamily by lazy { variableFontFamily(R.font.jetbrains_mono_regular) }
private val DotoFamily by lazy { variableFontFamily(R.font.doto_regular) }

fun fontFamilyFor(appFont: AppFont): FontFamily = when (appFont) {
    AppFont.SYSTEM -> FontFamily.Default
    AppFont.INTER -> InterFamily
    AppFont.SPACE_GROTESK -> SpaceGroteskFamily
    AppFont.OUTFIT -> OutfitFamily
    AppFont.DM_SANS -> DmSansFamily
    AppFont.JETBRAINS_MONO -> JetBrainsMonoFamily
    AppFont.DOTO -> DotoFamily
}

private fun mnmlTypography(ff: FontFamily): Typography {
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = ff),
        displayMedium = base.displayMedium.copy(fontFamily = ff),
        displaySmall = base.displaySmall.copy(fontFamily = ff),
        headlineLarge = base.headlineLarge.copy(fontFamily = ff),
        headlineMedium = base.headlineMedium.copy(fontFamily = ff),
        headlineSmall = base.headlineSmall.copy(fontFamily = ff),
        titleLarge = base.titleLarge.copy(fontFamily = ff),
        titleMedium = base.titleMedium.copy(fontFamily = ff),
        titleSmall = base.titleSmall.copy(fontFamily = ff),
        bodyLarge = base.bodyLarge.copy(fontFamily = ff),
        bodyMedium = base.bodyMedium.copy(fontFamily = ff),
        bodySmall = base.bodySmall.copy(fontFamily = ff),
        labelLarge = base.labelLarge.copy(fontFamily = ff),
        labelMedium = base.labelMedium.copy(fontFamily = ff),
        labelSmall = base.labelSmall.copy(fontFamily = ff)
    )
}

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
    appFont: AppFont = AppFont.SYSTEM,
    content: @Composable () -> Unit
) {
    val fontFamily = remember(appFont) { fontFamilyFor(appFont) }
    val typography = remember(fontFamily) { mnmlTypography(fontFamily) }
    CompositionLocalProvider(
        LocalStrings provides stringsFor(language),
        LocalAppFontFamily provides fontFamily
    ) {
        MaterialTheme(
            colorScheme = MnmlDarkScheme,
            typography = typography,
            content = content
        )
    }
}
