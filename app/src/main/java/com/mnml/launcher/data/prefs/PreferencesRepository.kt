package com.mnml.launcher.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mnml.launcher.data.icons.IconStyle
import com.mnml.launcher.data.weather.WeatherSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mnml_launcher_prefs")

/**
 * Async Jetpack DataStore repository for favorites, hidden apps, calendar filter,
 * weather settings/cache, icon pack config, and visual preferences.
 */
class PreferencesRepository(private val context: Context) {

    private object Keys {
        val FAVORITES_ORDERED = stringPreferencesKey("favorites_ordered")
        val HIDDEN_APPS = stringSetPreferencesKey("hidden_apps")
        val SELECTED_CALENDAR_IDS = stringSetPreferencesKey("selected_calendar_ids")
        val WEATHER_MODE = stringPreferencesKey("weather_mode")
        val MANUAL_CITY_NAME = stringPreferencesKey("manual_city_name")
        val MANUAL_LAT = doublePreferencesKey("manual_lat")
        val MANUAL_LON = doublePreferencesKey("manual_lon")
        val TEMPERATURE_UNIT = stringPreferencesKey("temperature_unit")
        val USE_24_HOUR_CLOCK = booleanPreferencesKey("use_24_hour_clock")
        val WALLPAPER_SCRIM_ALPHA = floatPreferencesKey("wallpaper_scrim_alpha")
        val DISMISSED_HOME_BANNER = booleanPreferencesKey("dismissed_home_banner")
        val LANGUAGE = stringPreferencesKey("language")
        val ICON_STYLE = stringPreferencesKey("icon_style")
        val AUTO_MONOCHROME_UNTHEMED = booleanPreferencesKey("auto_monochrome_unthemed")
        val CIRCULAR_ICONS = booleanPreferencesKey("circular_icons")

        // Weather cache keys
        val CACHED_WEATHER_TEMP_C = doublePreferencesKey("cached_weather_temp_c")
        val CACHED_WEATHER_CODE = intPreferencesKey("cached_weather_code")
        val CACHED_WEATHER_IS_DAY = booleanPreferencesKey("cached_weather_is_day")
        val CACHED_WEATHER_LOCATION = stringPreferencesKey("cached_weather_location")
        val CACHED_WEATHER_UPDATED_AT = longPreferencesKey("cached_weather_updated_at")
    }

    private companion object {
        const val LIST_SEPARATOR = "\n"
    }

    val preferencesFlow: Flow<LauncherPreferences> = context.dataStore.data.map { prefs ->
        val rawFavs = prefs[Keys.FAVORITES_ORDERED].orEmpty()
        val favorites = if (rawFavs.isBlank()) {
            emptyList()
        } else {
            rawFavs.split(LIST_SEPARATOR).filter { it.isNotBlank() }
        }

        val calIds = prefs[Keys.SELECTED_CALENDAR_IDS]
            .orEmpty()
            .mapNotNull { it.toLongOrNull() }
            .toSet()

        val weatherMode = prefs[Keys.WEATHER_MODE]
            ?.let { runCatching { WeatherMode.valueOf(it) }.getOrNull() }
            ?: WeatherMode.AUTO_GPS

        val tempUnit = prefs[Keys.TEMPERATURE_UNIT]
            ?.let { runCatching { TemperatureUnit.valueOf(it) }.getOrNull() }
            ?: TemperatureUnit.CELSIUS

        val language = prefs[Keys.LANGUAGE]
            ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
            ?: AppLanguage.ENGLISH

        val iconStyle = IconStyle.deserialize(prefs[Keys.ICON_STYLE])

        LauncherPreferences(
            favoriteApps = favorites,
            hiddenApps = prefs[Keys.HIDDEN_APPS].orEmpty(),
            selectedCalendarIds = calIds,
            weatherMode = weatherMode,
            manualCityName = prefs[Keys.MANUAL_CITY_NAME].orEmpty(),
            manualLat = prefs[Keys.MANUAL_LAT],
            manualLon = prefs[Keys.MANUAL_LON],
            temperatureUnit = tempUnit,
            use24HourClock = prefs[Keys.USE_24_HOUR_CLOCK] ?: true,
            wallpaperScrimAlpha = (prefs[Keys.WALLPAPER_SCRIM_ALPHA] ?: 0.14f).coerceIn(0f, 0.5f),
            dismissedHomeBanner = prefs[Keys.DISMISSED_HOME_BANNER] ?: false,
            language = language,
            iconStyle = iconStyle,
            autoMonochromeUnthemed = prefs[Keys.AUTO_MONOCHROME_UNTHEMED] ?: true,
            circularIcons = prefs[Keys.CIRCULAR_ICONS] ?: true
        )
    }

    val cachedWeatherFlow: Flow<WeatherSnapshot?> = context.dataStore.data.map { prefs ->
        val tempC = prefs[Keys.CACHED_WEATHER_TEMP_C] ?: return@map null
        val code = prefs[Keys.CACHED_WEATHER_CODE] ?: return@map null
        val updatedAt = prefs[Keys.CACHED_WEATHER_UPDATED_AT] ?: return@map null
        WeatherSnapshot(
            temperatureCelsius = tempC,
            weatherCode = code,
            isDay = prefs[Keys.CACHED_WEATHER_IS_DAY] ?: true,
            locationLabel = prefs[Keys.CACHED_WEATHER_LOCATION].orEmpty(),
            updatedAtMillis = updatedAt
        )
    }

    suspend fun getCachedWeather(): WeatherSnapshot? = cachedWeatherFlow.first()

    suspend fun saveCachedWeather(snapshot: WeatherSnapshot) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CACHED_WEATHER_TEMP_C] = snapshot.temperatureCelsius
            prefs[Keys.CACHED_WEATHER_CODE] = snapshot.weatherCode
            prefs[Keys.CACHED_WEATHER_IS_DAY] = snapshot.isDay
            prefs[Keys.CACHED_WEATHER_LOCATION] = snapshot.locationLabel
            prefs[Keys.CACHED_WEATHER_UPDATED_AT] = snapshot.updatedAtMillis
        }
    }

    suspend fun setFavorites(keys: List<String>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FAVORITES_ORDERED] = keys.distinct().joinToString(LIST_SEPARATOR)
        }
    }

    suspend fun toggleFavorite(appKey: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITES_ORDERED]
                .orEmpty()
                .split(LIST_SEPARATOR)
                .filter { it.isNotBlank() }
                .toMutableList()
            if (appKey in current) {
                current.remove(appKey)
            } else {
                current.add(appKey)
            }
            prefs[Keys.FAVORITES_ORDERED] = current.joinToString(LIST_SEPARATOR)
        }
    }

    suspend fun moveFavorite(appKey: String, delta: Int) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITES_ORDERED]
                .orEmpty()
                .split(LIST_SEPARATOR)
                .filter { it.isNotBlank() }
                .toMutableList()
            val index = current.indexOf(appKey)
            if (index == -1) return@edit
            val target = (index + delta).coerceIn(0, current.lastIndex)
            if (target != index) {
                val item = current.removeAt(index)
                current.add(target, item)
                prefs[Keys.FAVORITES_ORDERED] = current.joinToString(LIST_SEPARATOR)
            }
        }
    }

    suspend fun setAppHidden(appKey: String, hidden: Boolean) {
        context.dataStore.edit { prefs ->
            val updatedHidden = prefs[Keys.HIDDEN_APPS].orEmpty().toMutableSet()
            if (hidden) {
                updatedHidden.add(appKey)
                // Also remove from favorites when hiding
                val favs = prefs[Keys.FAVORITES_ORDERED]
                    .orEmpty()
                    .split(LIST_SEPARATOR)
                    .filter { it.isNotBlank() && it != appKey }
                prefs[Keys.FAVORITES_ORDERED] = favs.joinToString(LIST_SEPARATOR)
            } else {
                updatedHidden.remove(appKey)
            }
            prefs[Keys.HIDDEN_APPS] = updatedHidden
        }
    }

    suspend fun setSelectedCalendarIds(ids: Set<Long>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_CALENDAR_IDS] = ids.map { it.toString() }.toSet()
        }
    }

    suspend fun setWeatherModeAuto() {
        context.dataStore.edit { prefs ->
            prefs[Keys.WEATHER_MODE] = WeatherMode.AUTO_GPS.name
        }
    }

    suspend fun setManualCity(name: String, lat: Double, lon: Double) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WEATHER_MODE] = WeatherMode.MANUAL_CITY.name
            prefs[Keys.MANUAL_CITY_NAME] = name
            prefs[Keys.MANUAL_LAT] = lat
            prefs[Keys.MANUAL_LON] = lon
        }
    }

    suspend fun setTemperatureUnit(unit: TemperatureUnit) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TEMPERATURE_UNIT] = unit.name
        }
    }

    suspend fun setUse24HourClock(use24Hour: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USE_24_HOUR_CLOCK] = use24Hour
        }
    }

    suspend fun setWallpaperScrimAlpha(alpha: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WALLPAPER_SCRIM_ALPHA] = alpha.coerceIn(0f, 0.5f)
        }
    }

    suspend fun setDismissedHomeBanner(dismissed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DISMISSED_HOME_BANNER] = dismissed
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.name
        }
    }

    suspend fun setIconStyle(style: IconStyle) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ICON_STYLE] = style.serialize()
        }
    }

    suspend fun setAutoMonochromeUnthemed(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_MONOCHROME_UNTHEMED] = enabled
        }
    }

    suspend fun setCircularIcons(circular: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CIRCULAR_ICONS] = circular
        }
    }
}
