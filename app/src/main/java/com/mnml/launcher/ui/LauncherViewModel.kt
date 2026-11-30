package com.mnml.launcher.ui

import android.app.Application
import android.content.Intent
import android.provider.AlarmClock
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mnml.launcher.data.apps.AppInfo
import com.mnml.launcher.data.apps.AppListLogic
import com.mnml.launcher.data.apps.AppRepository
import com.mnml.launcher.data.battery.LocalBatteryRepository
import com.mnml.launcher.data.calendar.CalendarEvent
import com.mnml.launcher.data.calendar.CalendarRepository
import com.mnml.launcher.data.icons.IconStyle
import com.mnml.launcher.data.prefs.AppLanguage
import com.mnml.launcher.data.prefs.LauncherPreferences
import com.mnml.launcher.data.prefs.PreferencesRepository
import com.mnml.launcher.data.prefs.TemperatureUnit
import com.mnml.launcher.BuildConfig
import com.mnml.launcher.data.system.SystemActions
import com.mnml.launcher.data.update.GitHubUpdateRepository
import com.mnml.launcher.data.update.ReleaseInfo
import com.mnml.launcher.data.update.UpdateStatus
import com.mnml.launcher.data.update.VersionComparator
import com.mnml.launcher.data.weather.CitySearchResult
import com.mnml.launcher.data.weather.WeatherFetchResult
import com.mnml.launcher.data.weather.WeatherRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PreferencesRepository(application)
    private val appRepo = AppRepository(application, viewModelScope)
    private val weatherRepo = WeatherRepository(application, prefsRepo)
    private val calendarRepo = CalendarRepository(application)
    private val batteryRepo = LocalBatteryRepository(application)
    private val updateRepo = GitHubUpdateRepository(application)

    private val _uiState = MutableStateFlow(
        LauncherUiState(
            isDefaultHome = appRepo.isDefaultHomeApp(),
            isBatteryCloudSynced = batteryRepo.isCloudSynced
        )
    )
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    private var citySearchJob: Job? = null
    private var weatherJob: Job? = null
    private var updateJob: Job? = null

    init {
        observeAppsAndPreferences()
        observeIconPacks()
        observeWeatherCache()
        observeBatteries()
        observeCalendarProvider()
        refreshDynamicStatus()
    }

    private fun observeIconPacks() {
        viewModelScope.launch {
            appRepo.installedIconPacks.collect { packs ->
                _uiState.update { it.copy(installedIconPacks = packs) }
            }
        }
    }

    private fun observeAppsAndPreferences() {
        viewModelScope.launch {
            combine(appRepo.apps, prefsRepo.preferencesFlow) { apps, prefs ->
                Pair(apps, prefs)
            }.collect { (apps, prefs) ->
                val favorites = AppListLogic.resolveFavorites(apps, prefs.favoriteApps, prefs.hiddenApps)
                val sections = AppListLogic.buildAlphabetSections(apps, prefs.hiddenApps)
                val hidden = apps.filter { it.key in prefs.hiddenApps }

                _uiState.update { state ->
                    val updatedResults = AppListLogic.searchApps(apps, prefs.hiddenApps, state.searchQuery)
                    state.copy(
                        allApps = apps,
                        favoriteApps = favorites,
                        alphabetSections = sections,
                        hiddenApps = hidden,
                        searchResults = updatedResults,
                        preferences = prefs
                    )
                }

                // Refresh calendar when selected calendar IDs change
                refreshCalendar(prefs.selectedCalendarIds)
                // Refresh weather with current preferences (respects 30-min cache TTL)
                refreshWeather(prefs = prefs, force = false)
            }
        }
    }

    private fun observeWeatherCache() {
        viewModelScope.launch {
            weatherRepo.cachedWeatherFlow.collect { cached ->
                if (cached != null) {
                    _uiState.update { it.copy(weather = cached) }
                }
            }
        }
    }

    private fun observeBatteries() {
        viewModelScope.launch {
            batteryRepo.observeDevices().collect { devices ->
                _uiState.update { it.copy(batteryDevices = devices) }
            }
        }
    }

    private fun observeCalendarProvider() {
        viewModelScope.launch {
            calendarRepo.observeCalendarChanges().collectLatest {
                refreshCalendar(_uiState.value.preferences.selectedCalendarIds)
            }
        }
    }

    fun onResume() {
        refreshDynamicStatus()
    }

    fun onTimeTick() {
        _uiState.update { it.copy(nowMillis = System.currentTimeMillis()) }
        refreshCalendar(_uiState.value.preferences.selectedCalendarIds)
    }

    fun refreshDynamicStatus() {
        val prefs = _uiState.value.preferences
        _uiState.update {
            it.copy(
                nowMillis = System.currentTimeMillis(),
                isDefaultHome = appRepo.isDefaultHomeApp(),
                calendarNeedsPermission = !calendarRepo.hasCalendarPermission()
            )
        }
        refreshCalendar(prefs.selectedCalendarIds)
        refreshWeather(prefs = prefs, force = false)
        viewModelScope.launch { batteryRepo.refresh() }
    }

    fun onPermissionsUpdated() {
        val prefs = _uiState.value.preferences
        _uiState.update {
            it.copy(
                calendarNeedsPermission = !calendarRepo.hasCalendarPermission(),
                weatherNeedsPermission = false
            )
        }
        refreshCalendar(prefs.selectedCalendarIds)
        refreshWeather(prefs = prefs, force = true)
    }

    fun refreshWeather(
        prefs: LauncherPreferences = _uiState.value.preferences,
        force: Boolean = true
    ) {
        weatherJob?.cancel()
        weatherJob = viewModelScope.launch {
            if (force) _uiState.update { it.copy(isWeatherRefreshing = true) }
            when (val result = weatherRepo.refreshWeather(prefs, force = force)) {
                is WeatherFetchResult.Success -> {
                    _uiState.update {
                        it.copy(
                            weather = result.snapshot,
                            weatherNeedsPermission = false,
                            weatherNeedsManualCity = false,
                            isWeatherRefreshing = false
                        )
                    }
                }

                WeatherFetchResult.NeedsLocationPermission -> {
                    _uiState.update {
                        it.copy(
                            weatherNeedsPermission = true,
                            weatherNeedsManualCity = false,
                            isWeatherRefreshing = false
                        )
                    }
                }

                WeatherFetchResult.NeedsManualCity -> {
                    _uiState.update {
                        it.copy(
                            weatherNeedsPermission = false,
                            weatherNeedsManualCity = true,
                            isWeatherRefreshing = false
                        )
                    }
                }

                is WeatherFetchResult.Error -> {
                    _uiState.update { it.copy(isWeatherRefreshing = false) }
                }
            }
        }
    }

    private fun refreshCalendar(selectedCalendarIds: Set<Long>) {
        viewModelScope.launch {
            if (!calendarRepo.hasCalendarPermission()) {
                _uiState.update {
                    it.copy(
                        calendarNeedsPermission = true,
                        nextEvent = null,
                        availableCalendars = emptyList()
                    )
                }
                return@launch
            }
            val calendars = calendarRepo.loadCalendars()
            val next = calendarRepo.loadNextEvent(selectedCalendarIds)
            _uiState.update {
                it.copy(
                    calendarNeedsPermission = false,
                    availableCalendars = calendars,
                    nextEvent = next
                )
            }
        }
    }

    fun refreshBatteries() {
        viewModelScope.launch {
            batteryRepo.refresh()
            _uiState.update { it.copy(nowMillis = System.currentTimeMillis()) }
        }
    }

    // --- Navigation & Home Modes ---

    fun showFavorites() {
        _uiState.update {
            it.copy(
                homeMode = HomeMode.FAVORITES,
                activeLetter = null,
                isSearchOpen = false,
                searchQuery = ""
            )
        }
    }

    fun selectAlphabetLetter(letter: Char) {
        _uiState.update {
            it.copy(
                homeMode = HomeMode.ALPHABET,
                activeLetter = letter,
                isSearchOpen = false
            )
        }
    }

    fun openSearch() {
        _uiState.update { state ->
            state.copy(
                isSearchOpen = true,
                searchQuery = "",
                searchResults = AppListLogic.searchApps(
                    state.allApps,
                    state.preferences.hiddenApps,
                    ""
                )
            )
        }
    }

    fun closeSearch() {
        _uiState.update { it.copy(isSearchOpen = false, searchQuery = "") }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { state ->
            state.copy(
                searchQuery = query,
                searchResults = AppListLogic.searchApps(
                    state.allApps,
                    state.preferences.hiddenApps,
                    query
                )
            )
        }
    }

    fun openSettings() {
        refreshCalendar(_uiState.value.preferences.selectedCalendarIds)
        appRepo.refreshIconPacks()
        _uiState.update { it.copy(isSettingsOpen = true, isSearchOpen = false) }
        val status = _uiState.value.updateStatus
        if (status is UpdateStatus.Idle || status is UpdateStatus.Error) {
            checkForUpdates()
        }
    }

    fun checkForUpdates() {
        val current = _uiState.value.updateStatus
        if (current is UpdateStatus.Downloading) return
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            _uiState.update { it.copy(updateStatus = UpdateStatus.Checking) }
            runCatching {
                updateRepo.fetchLatestRelease()
            }.onSuccess { latest ->
                if (latest != null && VersionComparator.isNewer(latest.versionName, BuildConfig.VERSION_NAME)) {
                    _uiState.update { it.copy(updateStatus = UpdateStatus.Available(latest)) }
                } else {
                    _uiState.update { it.copy(updateStatus = UpdateStatus.UpToDate) }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(updateStatus = UpdateStatus.Error(err.message ?: "Update check failed"))
                }
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val release: ReleaseInfo = when (val status = _uiState.value.updateStatus) {
            is UpdateStatus.Available -> status.release
            is UpdateStatus.ReadyToInstall -> {
                installDownloadedUpdate()
                return
            }
            else -> return
        }

        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    updateStatus = UpdateStatus.Downloading(
                        release = release,
                        downloadedBytes = 0L,
                        totalBytes = release.apkSizeBytes
                    )
                )
            }
            runCatching {
                updateRepo.downloadApk(release) { downloaded, total ->
                    _uiState.update {
                        it.copy(
                            updateStatus = UpdateStatus.Downloading(
                                release = release,
                                downloadedBytes = downloaded,
                                totalBytes = total
                            )
                        )
                    }
                }
            }.onSuccess { apkFile ->
                val canInstall = updateRepo.canRequestPackageInstalls()
                _uiState.update {
                    it.copy(
                        updateStatus = UpdateStatus.ReadyToInstall(
                            release = release,
                            apkFilePath = apkFile.absolutePath,
                            needsInstallPermission = !canInstall
                        )
                    )
                }
                if (canInstall) {
                    updateRepo.launchApkInstaller(apkFile.absolutePath)
                } else {
                    updateRepo.openInstallUnknownAppsSettings()
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(updateStatus = UpdateStatus.Error(err.message ?: "Download failed"))
                }
            }
        }
    }

    fun installDownloadedUpdate() {
        val ready = _uiState.value.updateStatus as? UpdateStatus.ReadyToInstall ?: return
        if (!updateRepo.canRequestPackageInstalls()) {
            _uiState.update {
                it.copy(updateStatus = ready.copy(needsInstallPermission = true))
            }
            updateRepo.openInstallUnknownAppsSettings()
            return
        }
        _uiState.update {
            it.copy(updateStatus = ready.copy(needsInstallPermission = false))
        }
        updateRepo.launchApkInstaller(ready.apkFilePath)
    }

    fun closeSettings() {
        _uiState.update {
            it.copy(
                isSettingsOpen = false,
                citySearchQuery = "",
                citySearchResults = emptyList()
            )
        }
    }

    fun openFavoritesPicker() {
        _uiState.update { it.copy(isFavoritesPickerOpen = true) }
    }

    fun closeFavoritesPicker() {
        _uiState.update { it.copy(isFavoritesPickerOpen = false) }
    }

    fun openAppActions(app: AppInfo) {
        _uiState.update { it.copy(selectedAppForActions = app) }
    }

    fun closeAppActions() {
        _uiState.update { it.copy(selectedAppForActions = null) }
    }

    /**
     * Handles system Back / Home return cleanly. Returns true if consumed.
     */
    fun handleBackOrHome(): Boolean {
        val s = _uiState.value
        return when {
            s.selectedAppForActions != null -> {
                closeAppActions()
                true
            }
            s.isFavoritesPickerOpen -> {
                closeFavoritesPicker()
                true
            }
            s.isSettingsOpen -> {
                closeSettings()
                true
            }
            s.isSearchOpen -> {
                closeSearch()
                true
            }
            s.homeMode != HomeMode.FAVORITES -> {
                showFavorites()
                true
            }
            else -> false
        }
    }

    // --- App & System Intents ---

    fun getCachedIcon(appKey: String): ImageBitmap? {
        val prefs = _uiState.value.preferences
        return appRepo.getCachedIcon(appKey, prefs.iconStyle, prefs.autoMonochromeUnthemed)
    }

    suspend fun loadIcon(app: AppInfo): ImageBitmap? {
        val prefs = _uiState.value.preferences
        return appRepo.loadIcon(app, prefs.iconStyle, prefs.autoMonochromeUnthemed)
    }

    fun expandNotificationShade() {
        SystemActions.expandNotificationShade(getApplication())
    }

    fun launchApp(app: AppInfo) {
        appRepo.launchApp(app)
        showFavorites()
    }

    fun openAppInfo(app: AppInfo) {
        closeAppActions()
        appRepo.openAppInfo(app)
    }

    fun uninstallApp(app: AppInfo) {
        closeAppActions()
        appRepo.requestUninstall(app)
    }

    fun openClockApp() {
        val ctx = getApplication<Application>()
        val alarmIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { ctx.startActivity(alarmIntent) }
    }

    fun openCalendarApp() = calendarRepo.openCalendarApp()

    fun openCalendarEvent(event: CalendarEvent) = calendarRepo.openEvent(event)

    fun openDefaultHomeSettings() {
        val ctx = getApplication<Application>()
        val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { ctx.startActivity(intent) }
    }

    // --- Preference Mutations ---

    fun toggleFavorite(app: AppInfo) {
        viewModelScope.launch { prefsRepo.toggleFavorite(app.key) }
    }

    fun moveFavorite(app: AppInfo, delta: Int) {
        viewModelScope.launch { prefsRepo.moveFavorite(app.key, delta) }
    }

    fun setAppHidden(app: AppInfo, hidden: Boolean) {
        closeAppActions()
        viewModelScope.launch { prefsRepo.setAppHidden(app.key, hidden) }
    }

    fun toggleCalendarSelection(calendarId: Long) {
        viewModelScope.launch {
            val current = _uiState.value.preferences.selectedCalendarIds.toMutableSet()
            if (calendarId in current) current.remove(calendarId) else current.add(calendarId)
            prefsRepo.setSelectedCalendarIds(current)
        }
    }

    fun setWeatherModeAuto() {
        viewModelScope.launch {
            prefsRepo.setWeatherModeAuto()
            val updated = _uiState.value.preferences.copy(
                weatherMode = com.mnml.launcher.data.prefs.WeatherMode.AUTO_GPS
            )
            refreshWeather(updated, force = true)
        }
    }

    fun updateCitySearchQuery(query: String) {
        _uiState.update { it.copy(citySearchQuery = query) }
        citySearchJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(citySearchResults = emptyList(), isCitySearching = false) }
            return
        }
        citySearchJob = viewModelScope.launch {
            _uiState.update { it.copy(isCitySearching = true) }
            delay(300L)
            val results = weatherRepo.searchCities(query)
            _uiState.update { it.copy(citySearchResults = results, isCitySearching = false) }
        }
    }

    fun selectManualCity(city: CitySearchResult) {
        viewModelScope.launch {
            prefsRepo.setManualCity(city.displayName, city.latitude, city.longitude)
            _uiState.update {
                it.copy(
                    citySearchQuery = "",
                    citySearchResults = emptyList(),
                    isCitySearching = false
                )
            }
            val updated = _uiState.value.preferences.copy(
                weatherMode = com.mnml.launcher.data.prefs.WeatherMode.MANUAL_CITY,
                manualCityName = city.displayName,
                manualLat = city.latitude,
                manualLon = city.longitude
            )
            refreshWeather(updated, force = true)
        }
    }

    fun setTemperatureUnit(unit: TemperatureUnit) {
        viewModelScope.launch { prefsRepo.setTemperatureUnit(unit) }
    }

    fun setUse24HourClock(use24Hour: Boolean) {
        viewModelScope.launch { prefsRepo.setUse24HourClock(use24Hour) }
    }

    fun setWallpaperScrimAlpha(alpha: Float) {
        viewModelScope.launch { prefsRepo.setWallpaperScrimAlpha(alpha) }
    }

    fun dismissHomeBanner() {
        viewModelScope.launch { prefsRepo.setDismissedHomeBanner(true) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefsRepo.setLanguage(language) }
    }

    fun setIconStyle(style: IconStyle) {
        viewModelScope.launch { prefsRepo.setIconStyle(style) }
    }

    fun setAutoMonochromeUnthemed(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoMonochromeUnthemed(enabled) }
    }

    fun setCircularIcons(circular: Boolean) {
        viewModelScope.launch { prefsRepo.setCircularIcons(circular) }
    }

    override fun onCleared() {
        super.onCleared()
        appRepo.close()
        batteryRepo.close()
    }
}
