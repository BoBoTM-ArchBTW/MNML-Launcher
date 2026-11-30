package com.mnml.launcher.data.prefs

import androidx.compose.runtime.Immutable
import com.mnml.launcher.data.icons.IconStyle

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

@Immutable
data class LauncherPreferences(
    val favoriteApps: List<String> = emptyList(),
    val hiddenApps: Set<String> = emptySet(),
    val selectedCalendarIds: Set<Long> = emptySet(),
    val weatherMode: WeatherMode = WeatherMode.AUTO_GPS,
    val manualCityName: String = "",
    val manualLat: Double? = null,
    val manualLon: Double? = null,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val use24HourClock: Boolean = true,
    val wallpaperScrimAlpha: Float = 0.14f,
    val dismissedHomeBanner: Boolean = false,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val iconStyle: IconStyle = IconStyle.System,
    val autoMonochromeUnthemed: Boolean = true,
    val circularIcons: Boolean = true
) {
    val iconCacheKey: String
        get() = "${iconStyle.serialize()}|$autoMonochromeUnthemed"
}
