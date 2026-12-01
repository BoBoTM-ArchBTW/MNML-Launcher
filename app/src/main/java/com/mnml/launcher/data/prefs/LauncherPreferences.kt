package com.mnml.launcher.data.prefs

import androidx.compose.runtime.Immutable
import com.mnml.launcher.data.icons.IconStyle
import com.mnml.launcher.data.weather.WeatherProvider
import com.mnml.launcher.data.widgets.PlacedWidget

enum class WeatherMode {
    AUTO_GPS,
    MANUAL_CITY
}

enum class TemperatureUnit {
    CELSIUS,
    FAHRENHEIT
}

enum class AppLanguage {
    ENGLISH,
    CZECH
}

enum class ClockStyle {
    MINIMAL,
    BOLD,
    STACKED,
    MONO
}

enum class UpdateChannel {
    STABLE,
    BETA
}

enum class AppFont(val displayName: String) {
    SYSTEM("System"),
    INTER("Inter"),
    SPACE_GROTESK("Space Grotesk"),
    OUTFIT("Outfit"),
    DM_SANS("DM Sans"),
    JETBRAINS_MONO("JetBrains Mono"),
    DOTO("Doto (Dot Matrix)")
}

enum class HomeAppDisplayMode {
    ICON_AND_TEXT,
    TEXT_ONLY,
    ICONS_ONLY
}

@Immutable
data class LauncherPreferences(
    val favoriteApps: List<String> = emptyList(),
    val hiddenApps: Set<String> = emptySet(),
    val selectedCalendarIds: Set<Long> = emptySet(),
    val weatherMode: WeatherMode = WeatherMode.AUTO_GPS,
    val weatherProvider: WeatherProvider = WeatherProvider.OPEN_METEO,
    val manualCityName: String = "",
    val manualLat: Double? = null,
    val manualLon: Double? = null,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val use24HourClock: Boolean = true,
    val clockStyle: ClockStyle = ClockStyle.MINIMAL,
    val clockScale: Float = 1.15f,
    val clockCentered: Boolean = false,
    val homeTopOffsetDp: Float = 112f,
    val iconSizeDp: Float = 40f,
    val appRowSpacingDp: Float = 2f,
    val showAppIcons: Boolean = true,
    val homeAppDisplayMode: HomeAppDisplayMode = HomeAppDisplayMode.ICON_AND_TEXT,
    val showQuickSettingsOnHome: Boolean = true,
    val quickSettingTiles: List<com.mnml.launcher.data.quicksettings.QuickSettingTile> =
        com.mnml.launcher.data.quicksettings.QuickSettingTile.DEFAULT_TILES,
    val showWeather: Boolean = true,
    val showCalendar: Boolean = true,
    val pinNotesOnHome: Boolean = false,
    val hideAlphabetOnHome: Boolean = false,
    val wallpaperScrimAlpha: Float = 0.14f,
    val dismissedHomeBanner: Boolean = false,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val appFont: AppFont = AppFont.SYSTEM,
    val iconStyle: IconStyle = IconStyle.Monochrome,
    val autoMonochromeUnthemed: Boolean = true,
    val circularIcons: Boolean = true,
    val placedWidgets: List<PlacedWidget> = emptyList(),
    val updateChannel: UpdateChannel = UpdateChannel.STABLE,
    val inAppSearchOrder: List<String> = emptyList(),
    val hasCustomInAppSearch: Boolean = false,
    val selectedWallpaperId: String? = null,
    val onboardingCompleted: Boolean = false,
    val onboardingPage: Int = 0
) {
    val iconCacheKey: String
        get() = "${iconStyle.serialize()}|$autoMonochromeUnthemed|v2"
}
