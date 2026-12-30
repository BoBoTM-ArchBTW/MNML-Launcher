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
import com.mnml.launcher.data.widgets.PlacedWidget
import com.mnml.launcher.data.widgets.WidgetCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mnml_launcher_prefs")

/**
 * Async Jetpack DataStore repository for favorites, hidden apps, calendar filter,
 * weather settings/cache, clock/home layout, icon packs, and placed widgets.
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
        val CLOCK_STYLE = stringPreferencesKey("clock_style")
        val CLOCK_SCALE = floatPreferencesKey("clock_scale")
        val CLOCK_CENTERED = booleanPreferencesKey("clock_centered")
        val HOME_TOP_OFFSET_DP = floatPreferencesKey("home_top_offset_dp")
        val ICON_SIZE_DP = floatPreferencesKey("icon_size_dp")
        val APP_ROW_SPACING_DP = floatPreferencesKey("app_row_spacing_dp")
        val SHOW_APP_ICONS = booleanPreferencesKey("show_app_icons")
        val HOME_APP_DISPLAY_MODE = stringPreferencesKey("home_app_display_mode")
        val SHOW_QUICK_SETTINGS_ON_HOME = booleanPreferencesKey("show_quick_settings_on_home")
        val QUICK_SETTING_TILES = stringPreferencesKey("quick_setting_tiles")
        val ENABLED_PAGES = stringPreferencesKey("enabled_pages")
        val PAGES_LOOP_ENABLED = booleanPreferencesKey("pages_loop_enabled")
        val SHOW_WEATHER = booleanPreferencesKey("show_weather")
        val SHOW_CALENDAR = booleanPreferencesKey("show_calendar")
        val SHOW_BATTERY = booleanPreferencesKey("show_battery")
        val SHOW_NEXT_ALARM = booleanPreferencesKey("show_next_alarm")
        val HIDE_ALPHABET_ON_HOME = booleanPreferencesKey("hide_alphabet_on_home")
        val DISMISSED_HOME_BANNER = booleanPreferencesKey("dismissed_home_banner")
        val LANGUAGE = stringPreferencesKey("language")
        val APP_FONT = stringPreferencesKey("app_font")
        val ICON_STYLE = stringPreferencesKey("icon_style")
        val AUTO_MONOCHROME_UNTHEMED = booleanPreferencesKey("auto_monochrome_unthemed")
        val CIRCULAR_ICONS = booleanPreferencesKey("circular_icons")
        val PLACED_WIDGETS_JSON = stringPreferencesKey("placed_widgets_json")
        val UPDATE_CHANNEL = stringPreferencesKey("update_channel")
        val IN_APP_SEARCH_ORDER = stringPreferencesKey("in_app_search_order")
        val HAS_CUSTOM_IN_APP_SEARCH = booleanPreferencesKey("has_custom_in_app_search")
        val SELECTED_WALLPAPER_ID = stringPreferencesKey("selected_wallpaper_id")
        val APP_LAUNCH_COUNTS_JSON = stringPreferencesKey("app_launch_counts_json")
        val MEDIA_PLAYER_ENABLED = booleanPreferencesKey("media_player_enabled")
        val MEDIA_SHOW_VINYL = booleanPreferencesKey("media_show_vinyl")
        val MEDIA_SPIN_VINYL = booleanPreferencesKey("media_spin_vinyl")
        val MEDIA_SHOW_PROGRESS = booleanPreferencesKey("media_show_progress")
        val MEDIA_SHOW_CONTROLS = booleanPreferencesKey("media_show_controls")
        val MEDIA_SHOW_ARTIST = booleanPreferencesKey("media_show_artist")
        val MEDIA_HAS_CUSTOM_ALLOWED_APPS = booleanPreferencesKey("media_has_custom_allowed_apps")
        val MEDIA_ALLOWED_PACKAGES = stringSetPreferencesKey("media_allowed_packages")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ONBOARDING_PAGE = intPreferencesKey("onboarding_page")

        // Weather cache keys
        val CACHED_WEATHER_TEMP_C = doublePreferencesKey("cached_weather_temp_c")
        val CACHED_WEATHER_CODE = intPreferencesKey("cached_weather_code")
        val CACHED_WEATHER_IS_DAY = booleanPreferencesKey("cached_weather_is_day")
        val CACHED_WEATHER_LOCATION = stringPreferencesKey("cached_weather_location")
        val CACHED_WEATHER_UPDATED_AT = longPreferencesKey("cached_weather_updated_at")
        val CACHED_WEATHER_APPARENT_C = doublePreferencesKey("cached_weather_apparent_c")
        val CACHED_WEATHER_HOURLY = stringPreferencesKey("cached_weather_hourly")
        val CACHED_WEATHER_DAILY = stringPreferencesKey("cached_weather_daily")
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

        val clockStyle = prefs[Keys.CLOCK_STYLE]
            ?.let { runCatching { ClockStyle.valueOf(it) }.getOrNull() }
            ?: ClockStyle.MINIMAL

        val language = prefs[Keys.LANGUAGE]
            ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
            ?: AppLanguage.ENGLISH

        val appFont = prefs[Keys.APP_FONT]
            ?.let { runCatching { AppFont.valueOf(it) }.getOrNull() }
            ?: AppFont.SYSTEM

        val updateChannel = prefs[Keys.UPDATE_CHANNEL]
            ?.let { runCatching { UpdateChannel.valueOf(it) }.getOrNull() }
            ?: UpdateChannel.STABLE

        val rawSearchOrder = prefs[Keys.IN_APP_SEARCH_ORDER].orEmpty()
        val inAppSearchOrder = if (rawSearchOrder.isBlank()) {
            emptyList()
        } else {
            rawSearchOrder.split(LIST_SEPARATOR).filter { it.isNotBlank() }
        }

        val showAppIconsRaw = prefs[Keys.SHOW_APP_ICONS] ?: true
        val homeAppDisplayMode = prefs[Keys.HOME_APP_DISPLAY_MODE]
            ?.let { runCatching { HomeAppDisplayMode.valueOf(it) }.getOrNull() }
            ?: if (showAppIconsRaw) HomeAppDisplayMode.ICON_AND_TEXT else HomeAppDisplayMode.TEXT_ONLY

        val quickSettingTiles = com.mnml.launcher.data.quicksettings.QuickSettingTile.decodeList(
            prefs[Keys.QUICK_SETTING_TILES]
        )
        val enabledPages = com.mnml.launcher.data.pages.LauncherPage.decodeList(
            prefs[Keys.ENABLED_PAGES]
        )

        val iconStyle = IconStyle.deserialize(prefs[Keys.ICON_STYLE])
        val widgets = WidgetCodec.decode(prefs[Keys.PLACED_WIDGETS_JSON])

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
            clockStyle = clockStyle,
            clockScale = (prefs[Keys.CLOCK_SCALE] ?: 1.15f).coerceIn(0.85f, 1.55f),
            clockCentered = prefs[Keys.CLOCK_CENTERED] ?: false,
            homeTopOffsetDp = (prefs[Keys.HOME_TOP_OFFSET_DP] ?: 112f).coerceIn(36f, 220f),
            iconSizeDp = (prefs[Keys.ICON_SIZE_DP] ?: 40f).coerceIn(30f, 54f),
            appRowSpacingDp = (prefs[Keys.APP_ROW_SPACING_DP] ?: 2f).coerceIn(0f, 16f),
            showAppIcons = homeAppDisplayMode != HomeAppDisplayMode.TEXT_ONLY,
            homeAppDisplayMode = homeAppDisplayMode,
            showQuickSettingsOnHome = prefs[Keys.SHOW_QUICK_SETTINGS_ON_HOME] ?: true,
            quickSettingTiles = quickSettingTiles,
            enabledPages = enabledPages,
            pagesLoopEnabled = prefs[Keys.PAGES_LOOP_ENABLED] ?: false,
            showWeather = prefs[Keys.SHOW_WEATHER] ?: true,
            showCalendar = prefs[Keys.SHOW_CALENDAR] ?: true,
            showBattery = prefs[Keys.SHOW_BATTERY] ?: true,
            showNextAlarm = prefs[Keys.SHOW_NEXT_ALARM] ?: true,
            hideAlphabetOnHome = prefs[Keys.HIDE_ALPHABET_ON_HOME] ?: false,
            dismissedHomeBanner = prefs[Keys.DISMISSED_HOME_BANNER] ?: false,
            language = language,
            appFont = appFont,
            iconStyle = iconStyle,
            autoMonochromeUnthemed = prefs[Keys.AUTO_MONOCHROME_UNTHEMED] ?: true,
            circularIcons = prefs[Keys.CIRCULAR_ICONS] ?: true,
            placedWidgets = widgets,
            updateChannel = updateChannel,
            inAppSearchOrder = inAppSearchOrder,
            hasCustomInAppSearch = prefs[Keys.HAS_CUSTOM_IN_APP_SEARCH] ?: false,
            selectedWallpaperId = prefs[Keys.SELECTED_WALLPAPER_ID]?.takeIf { it.isNotBlank() },
            appLaunchCounts = decodeLaunchCounts(prefs[Keys.APP_LAUNCH_COUNTS_JSON]),
            mediaPlayerEnabled = prefs[Keys.MEDIA_PLAYER_ENABLED] ?: true,
            mediaShowVinyl = prefs[Keys.MEDIA_SHOW_VINYL] ?: true,
            mediaSpinVinyl = prefs[Keys.MEDIA_SPIN_VINYL] ?: true,
            mediaShowProgress = prefs[Keys.MEDIA_SHOW_PROGRESS] ?: true,
            mediaShowControls = prefs[Keys.MEDIA_SHOW_CONTROLS] ?: true,
            mediaShowArtist = prefs[Keys.MEDIA_SHOW_ARTIST] ?: true,
            mediaHasCustomAllowedApps = prefs[Keys.MEDIA_HAS_CUSTOM_ALLOWED_APPS] ?: false,
            mediaAllowedPackages = prefs[Keys.MEDIA_ALLOWED_PACKAGES].orEmpty(),
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            onboardingPage = (prefs[Keys.ONBOARDING_PAGE] ?: 0).coerceIn(0, 4)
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
            updatedAtMillis = updatedAt,
            apparentTemperatureCelsius = prefs[Keys.CACHED_WEATHER_APPARENT_C],
            hourlyForecast = com.mnml.launcher.data.weather.HourlyForecastCodec.decode(prefs[Keys.CACHED_WEATHER_HOURLY]),
            dailyForecast = com.mnml.launcher.data.weather.DailyForecastCodec.decode(prefs[Keys.CACHED_WEATHER_DAILY])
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
            val apparent = snapshot.apparentTemperatureCelsius
            if (apparent != null) {
                prefs[Keys.CACHED_WEATHER_APPARENT_C] = apparent
            } else {
                prefs.remove(Keys.CACHED_WEATHER_APPARENT_C)
            }
            prefs[Keys.CACHED_WEATHER_HOURLY] =
                com.mnml.launcher.data.weather.HourlyForecastCodec.encode(snapshot.hourlyForecast)
            prefs[Keys.CACHED_WEATHER_DAILY] =
                com.mnml.launcher.data.weather.DailyForecastCodec.encode(snapshot.dailyForecast)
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
            } else if (current.size < com.mnml.launcher.data.apps.AppListLogic.MAX_FAVORITES) {
                current.add(appKey)
            }
            prefs[Keys.FAVORITES_ORDERED] = current
                .take(com.mnml.launcher.data.apps.AppListLogic.MAX_FAVORITES)
                .joinToString(LIST_SEPARATOR)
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

    suspend fun saveFavoritesOrder(orderedKeys: List<String>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FAVORITES_ORDERED] = orderedKeys
                .filter { it.isNotBlank() }
                .take(com.mnml.launcher.data.apps.AppListLogic.MAX_FAVORITES)
                .joinToString(LIST_SEPARATOR)
        }
    }

    suspend fun setHideAlphabetOnHome(hidden: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.HIDE_ALPHABET_ON_HOME] = hidden }
    }

    suspend fun setAppHidden(appKey: String, hidden: Boolean) {
        context.dataStore.edit { prefs ->
            val updatedHidden = prefs[Keys.HIDDEN_APPS].orEmpty().toMutableSet()
            if (hidden) {
                updatedHidden.add(appKey)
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
        context.dataStore.edit { prefs -> prefs[Keys.TEMPERATURE_UNIT] = unit.name }
    }

    suspend fun setUse24HourClock(use24Hour: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.USE_24_HOUR_CLOCK] = use24Hour }
    }

    suspend fun setClockStyle(style: ClockStyle) {
        context.dataStore.edit { prefs -> prefs[Keys.CLOCK_STYLE] = style.name }
    }

    suspend fun setClockScale(scale: Float) {
        context.dataStore.edit { prefs -> prefs[Keys.CLOCK_SCALE] = scale.coerceIn(0.85f, 1.55f) }
    }

    suspend fun setClockCentered(centered: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.CLOCK_CENTERED] = centered }
    }

    suspend fun setHomeAppDisplayMode(mode: HomeAppDisplayMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HOME_APP_DISPLAY_MODE] = mode.name
            prefs[Keys.SHOW_APP_ICONS] = mode != HomeAppDisplayMode.TEXT_ONLY
        }
    }

    suspend fun setShowQuickSettingsOnHome(show: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOW_QUICK_SETTINGS_ON_HOME] = show
        }
    }

    suspend fun saveQuickSettingTiles(tiles: List<com.mnml.launcher.data.quicksettings.QuickSettingTile>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.QUICK_SETTING_TILES] =
                com.mnml.launcher.data.quicksettings.QuickSettingTile.encodeList(tiles)
        }
    }

    suspend fun saveEnabledPages(pages: List<com.mnml.launcher.data.pages.LauncherPage>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ENABLED_PAGES] =
                com.mnml.launcher.data.pages.LauncherPage.encodeList(pages)
        }
    }

    suspend fun setPagesLoopEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PAGES_LOOP_ENABLED] = enabled
        }
    }

    suspend fun setShowWeather(show: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.SHOW_WEATHER] = show }
    }

    suspend fun setShowCalendar(show: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.SHOW_CALENDAR] = show }
    }

    suspend fun setShowBattery(show: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.SHOW_BATTERY] = show }
    }

    suspend fun setShowNextAlarm(show: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.SHOW_NEXT_ALARM] = show }
    }

    suspend fun setDismissedHomeBanner(dismissed: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.DISMISSED_HOME_BANNER] = dismissed }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { prefs -> prefs[Keys.LANGUAGE] = language.name }
    }

    suspend fun setIconStyle(style: IconStyle) {
        context.dataStore.edit { prefs -> prefs[Keys.ICON_STYLE] = style.serialize() }
    }

    suspend fun setAutoMonochromeUnthemed(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.AUTO_MONOCHROME_UNTHEMED] = enabled }
    }

    suspend fun setCircularIcons(circular: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.CIRCULAR_ICONS] = circular }
    }

    suspend fun savePlacedWidgets(widgets: List<PlacedWidget>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PLACED_WIDGETS_JSON] = WidgetCodec.encode(widgets)
        }
    }

    suspend fun setUpdateChannel(channel: UpdateChannel) {
        context.dataStore.edit { prefs ->
            prefs[Keys.UPDATE_CHANNEL] = channel.name
        }
    }

    suspend fun saveInAppSearchOrder(orderedIds: List<String>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAS_CUSTOM_IN_APP_SEARCH] = true
            prefs[Keys.IN_APP_SEARCH_ORDER] = orderedIds.joinToString(LIST_SEPARATOR)
        }
    }

    suspend fun setSelectedWallpaperId(wallpaperId: String?) {
        context.dataStore.edit { prefs ->
            if (wallpaperId.isNullOrBlank()) {
                prefs.remove(Keys.SELECTED_WALLPAPER_ID)
            } else {
                prefs[Keys.SELECTED_WALLPAPER_ID] = wallpaperId
            }
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
            if (completed) {
                prefs[Keys.ONBOARDING_PAGE] = 0
            }
        }
    }

    suspend fun setOnboardingPage(page: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_PAGE] = page.coerceIn(0, 4)
        }
    }

    suspend fun setAppFont(font: AppFont) {
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_FONT] = font.name
        }
    }

    suspend fun incrementAppLaunchCount(appKey: String) {
        if (appKey.isBlank()) return
        context.dataStore.edit { prefs ->
            val counts = decodeLaunchCounts(prefs[Keys.APP_LAUNCH_COUNTS_JSON]).toMutableMap()
            counts[appKey] = (counts[appKey] ?: 0) + 1
            prefs[Keys.APP_LAUNCH_COUNTS_JSON] = encodeLaunchCounts(counts)
        }
    }

    suspend fun setMediaPlayerEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.MEDIA_PLAYER_ENABLED] = enabled }
    }

    suspend fun setMediaShowVinyl(show: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.MEDIA_SHOW_VINYL] = show }
    }

    suspend fun setMediaSpinVinyl(spin: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.MEDIA_SPIN_VINYL] = spin }
    }

    suspend fun setMediaShowProgress(show: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.MEDIA_SHOW_PROGRESS] = show }
    }

    suspend fun setMediaShowControls(show: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.MEDIA_SHOW_CONTROLS] = show }
    }

    suspend fun setMediaShowArtist(show: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.MEDIA_SHOW_ARTIST] = show }
    }

    suspend fun setMediaAllowAllApps() {
        context.dataStore.edit { prefs ->
            prefs[Keys.MEDIA_HAS_CUSTOM_ALLOWED_APPS] = false
            prefs[Keys.MEDIA_ALLOWED_PACKAGES] = emptySet()
        }
    }

    suspend fun toggleMediaAllowedPackage(packageName: String) {
        if (packageName.isBlank()) return
        context.dataStore.edit { prefs ->
            val hadCustom = prefs[Keys.MEDIA_HAS_CUSTOM_ALLOWED_APPS] ?: false
            val updated = if (hadCustom) {
                prefs[Keys.MEDIA_ALLOWED_PACKAGES].orEmpty().toMutableSet()
            } else {
                mutableSetOf()
            }
            if (packageName in updated) {
                updated.remove(packageName)
            } else {
                updated.add(packageName)
            }
            prefs[Keys.MEDIA_HAS_CUSTOM_ALLOWED_APPS] = true
            prefs[Keys.MEDIA_ALLOWED_PACKAGES] = updated
        }
    }

    private fun decodeLaunchCounts(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optInt(k, 0)
                    if (k.isNotBlank() && v > 0) put(k, v)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodeLaunchCounts(counts: Map<String, Int>): String {
        val obj = org.json.JSONObject()
        counts.forEach { (k, v) ->
            if (k.isNotBlank() && v > 0) obj.put(k, v)
        }
        return obj.toString()
    }
}
