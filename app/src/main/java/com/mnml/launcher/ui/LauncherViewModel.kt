package com.mnml.launcher.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mnml.launcher.BuildConfig
import com.mnml.launcher.data.apps.AppInfo
import com.mnml.launcher.data.apps.AppListLogic
import com.mnml.launcher.data.apps.AppRepository
import com.mnml.launcher.data.calendar.CalendarEvent
import com.mnml.launcher.data.calendar.CalendarRepository
import com.mnml.launcher.data.icons.IconStyle
import com.mnml.launcher.data.media.MnmlMediaController
import com.mnml.launcher.data.notes.NotesRepository
import com.mnml.launcher.data.notes.NotesSyncApiResult
import com.mnml.launcher.data.notes.NotesSyncClient
import com.mnml.launcher.data.notes.NotesSyncUiState
import com.mnml.launcher.data.pages.HabitsAndGamesRepository
import com.mnml.launcher.data.pages.LauncherPage
import com.mnml.launcher.data.prefs.AppLanguage
import com.mnml.launcher.data.prefs.ClockStyle
import com.mnml.launcher.data.prefs.LauncherPreferences
import com.mnml.launcher.data.prefs.PreferencesRepository
import com.mnml.launcher.data.prefs.TemperatureUnit
import com.mnml.launcher.data.prefs.UpdateChannel
import com.mnml.launcher.data.prefs.WeatherMode
import com.mnml.launcher.data.quicksettings.QuickSettingTile
import com.mnml.launcher.data.quicksettings.QuickSettingsController
import com.mnml.launcher.data.search.InAppSearchCatalog
import com.mnml.launcher.data.search.SearchTarget
import com.mnml.launcher.data.system.MnmlAccessibilityService
import com.mnml.launcher.data.system.SystemActions
import com.mnml.launcher.data.update.GitHubUpdateRepository
import com.mnml.launcher.data.update.ReleaseInfo
import com.mnml.launcher.data.update.UpdateStatus
import com.mnml.launcher.data.update.VersionComparator
import com.mnml.launcher.data.weather.CitySearchResult
import com.mnml.launcher.data.weather.WeatherFetchResult
import com.mnml.launcher.data.weather.WeatherRepository
import com.mnml.launcher.data.widgets.LauncherWidgetManager
import com.mnml.launcher.data.widgets.PlacedWidget
import kotlinx.coroutines.Dispatchers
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
    private val notesRepo = NotesRepository(application)
    private val habitsAndGamesRepo = HabitsAndGamesRepository(application)
    private val updateRepo = GitHubUpdateRepository(application)
    private val quickSettingsController = QuickSettingsController(application, viewModelScope)
    private val batteryHistoryRepo = com.mnml.launcher.data.system.BatteryHistoryRepository(application, viewModelScope)
    val widgetManager = LauncherWidgetManager(application)

    private val _uiState = MutableStateFlow(LauncherUiState(isDefaultHome = true))
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    @Volatile
    private var isStarted: Boolean = false
    private var lastCalendarKey: Pair<Boolean, Set<Long>>? = null
    private var lastWeatherKey: String? = null

    private var dynamicStatusJob: Job? = null
    private var citySearchJob: Job? = null
    private var weatherJob: Job? = null
    private var updateJob: Job? = null
    private var notesSyncDebounceJob: Job? = null
    private var notesSyncJob: Job? = null
    private var lastNotesSyncAttemptMs: Long = 0L

    init {
        observeAppsAndPreferences()
        observeIconPacks()
        observeWeatherCache()
        observeNotes()
        observeHabitsAndGames()
        observeMedia()
        observeQuickSettings()
        observeBatteryHistory()
        observeCalendarProvider()
        refreshDynamicStatus()
    }

    private fun observeBatteryHistory() {
        viewModelScope.launch {
            batteryHistoryRepo.history.collect { hist ->
                _uiState.update { it.copy(batteryHistory = hist) }
            }
        }
    }

    private fun observeHabitsAndGames() {
        viewModelScope.launch {
            habitsAndGamesRepo.habitsFlow.collect { items ->
                _uiState.update { it.copy(habits = items) }
            }
        }
        viewModelScope.launch {
            habitsAndGamesRepo.gameBestScoresFlow.collect { scores ->
                _uiState.update { it.copy(gameBestScores = scores) }
            }
        }
    }

    private fun observeMedia() {
        viewModelScope.launch {
            MnmlMediaController.activeMedia.collect { media ->
                _uiState.update { it.copy(activeMedia = media) }
            }
        }
    }

    private fun observeQuickSettings() {
        viewModelScope.launch {
            quickSettingsController.state.collect { qs ->
                _uiState.update { it.copy(quickSettings = qs) }
            }
        }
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
                    val updatedResults = AppListLogic.searchApps(
                        apps,
                        prefs.hiddenApps,
                        state.searchQuery,
                        prefs.appLaunchCounts
                    )
                    state.copy(
                        allApps = apps,
                        favoriteApps = favorites,
                        alphabetSections = sections,
                        hiddenApps = hidden,
                        searchResults = updatedResults,
                        preferencesLoaded = true,
                        preferences = prefs
                    )
                }

                MnmlMediaController.setAllowedPackagesFilter(
                    enabled = prefs.mediaHasCustomAllowedApps,
                    packages = prefs.mediaAllowedPackages
                )

                if (isStarted) {
                    syncQuickSettingsListeners(prefs)
                    syncMediaObserver(prefs)
                }

                val calKey = prefs.showCalendar to prefs.selectedCalendarIds
                if (calKey != lastCalendarKey) {
                    lastCalendarKey = calKey
                    if (prefs.showCalendar) {
                        refreshCalendar(prefs.selectedCalendarIds)
                    }
                }

                val weatherKey = "${prefs.showWeather}|${prefs.weatherMode}|${prefs.manualLat}|${prefs.manualLon}"
                if (weatherKey != lastWeatherKey) {
                    lastWeatherKey = weatherKey
                    if (prefs.showWeather) {
                        refreshWeather(prefs = prefs, force = false)
                    }
                }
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

    private fun observeNotes() {
        viewModelScope.launch {
            notesRepo.snapshotFlow.collect { snapshot ->
                _uiState.update { it.copy(notesSnapshot = snapshot) }
            }
        }
        viewModelScope.launch {
            notesRepo.syncConfigFlow.collect { cfg ->
                _uiState.update { state ->
                    state.copy(
                        notesSyncState = state.notesSyncState.copy(
                            serverUrl = cfg.serverUrl,
                            username = cfg.username,
                            isLoggedIn = cfg.isLoggedIn,
                            lastSyncedAt = cfg.lastSyncedAt
                        )
                    )
                }
            }
        }
    }

    private fun observeCalendarProvider() {
        viewModelScope.launch {
            calendarRepo.observeCalendarChanges().collectLatest {
                val prefs = _uiState.value.preferences
                if (prefs.showCalendar) {
                    refreshCalendar(prefs.selectedCalendarIds)
                }
            }
        }
    }

    private fun syncQuickSettingsListeners(prefs: LauncherPreferences) {
        if (isStarted && prefs.showQuickSettingsOnHome) {
            val observeTorch = QuickSettingTile.FLASHLIGHT in prefs.quickSettingTiles
            quickSettingsController.startListening(observeTorch = observeTorch)
        } else {
            quickSettingsController.stopListening()
        }
    }

    private fun syncMediaObserver(prefs: LauncherPreferences) {
        MnmlMediaController.setAllowedPackagesFilter(
            enabled = prefs.mediaHasCustomAllowedApps,
            packages = prefs.mediaAllowedPackages
        )
        if (isStarted && prefs.mediaPlayerEnabled) {
            MnmlMediaController.startObserving(getApplication())
        } else {
            MnmlMediaController.stopObserving()
            if (!prefs.mediaPlayerEnabled) {
                MnmlMediaController.clearActiveMedia()
            }
        }
    }

    fun onStart() {
        isStarted = true
        widgetManager.startListening()
        val prefs = _uiState.value.preferences
        syncQuickSettingsListeners(prefs)
        viewModelScope.launch(Dispatchers.Default) {
            if (isStarted) {
                syncMediaObserver(prefs)
            }
        }
    }

    fun onStop() {
        isStarted = false
        dynamicStatusJob?.cancel()
        widgetManager.stopListening()
        quickSettingsController.stopListening()
        MnmlMediaController.stopObserving()
    }

    fun onResume() {
        refreshDynamicStatus()
        syncNotesNow(force = false)
    }

    fun onTimeTick() {
        val app = getApplication<Application>()
        val now = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                nowMillis = now,
                nextAlarmTriggerMillis = com.mnml.launcher.data.system.ClockStatusLogic.readNextAlarmTriggerMillis(app)
            )
        }
        val prefs = _uiState.value.preferences
        if (prefs.showCalendar) {
            refreshCalendar(prefs.selectedCalendarIds)
        }
    }

    fun onBatteryChanged(batteryIntent: Intent?) {
        val state = _uiState.value
        val popupOpen = state.isBatteryPopupOpen || state.isChargingCurvePopupOpen
        val prev = state.batteryStatus

        // Fast-path filter: Android fires ACTION_BATTERY_CHANGED on every tiny 0.1°C / 1mV fluctuation.
        // Unless the popup is open, ignore broadcasts where neither % nor charging state changed!
        if (!popupOpen && prev != null) {
            val basic = com.mnml.launcher.data.system.ClockStatusLogic.extractBasicBatteryState(batteryIntent)
            if (basic != null && basic.first == prev.percent && basic.second == prev.isCharging) {
                return
            }
        }

        val now = System.currentTimeMillis()
        val battery = com.mnml.launcher.data.system.ClockStatusLogic.readBatteryStatus(
            context = getApplication(),
            batteryIntent = batteryIntent,
            includePowerWatts = popupOpen
        ) ?: return
        batteryHistoryRepo.record(battery.percent, battery.isCharging, now, battery.powerWatts)
        _uiState.update { it.copy(batteryStatus = battery) }
    }

    fun refreshBatteryLive() {
        viewModelScope.launch(Dispatchers.Default) {
            val now = System.currentTimeMillis()
            val battery = com.mnml.launcher.data.system.ClockStatusLogic.readBatteryStatus(
                context = getApplication(),
                includePowerWatts = true
            )
            if (battery != null) {
                batteryHistoryRepo.record(battery.percent, battery.isCharging, now, battery.powerWatts)
                _uiState.update { it.copy(batteryStatus = battery, nowMillis = now) }
            }
        }
    }

    fun onNextAlarmChanged() {
        val nextAlarm = com.mnml.launcher.data.system.ClockStatusLogic.readNextAlarmTriggerMillis(
            getApplication()
        )
        _uiState.update { it.copy(nextAlarmTriggerMillis = nextAlarm) }
    }

    fun refreshDynamicStatus() {
        dynamicStatusJob?.cancel()
        dynamicStatusJob = viewModelScope.launch(Dispatchers.Default) {
            val app = getApplication<Application>()
            val now = System.currentTimeMillis()
            val state = _uiState.value
            val prefs = state.preferences
            val popupOpen = state.isBatteryPopupOpen || state.isChargingCurvePopupOpen
            val isDefaultHome = appRepo.isDefaultHomeApp()
            val isA11yEnabled = MnmlAccessibilityService.isEnabled()
            val isMediaEnabled = MnmlMediaController.isListenerEnabled(app)
            val hasCalendarPerm = calendarRepo.hasCalendarPermission()
            val batteryStatus = com.mnml.launcher.data.system.ClockStatusLogic.readBatteryStatus(
                context = app,
                includePowerWatts = popupOpen
            )
            if (batteryStatus != null) {
                batteryHistoryRepo.record(batteryStatus.percent, batteryStatus.isCharging, now, batteryStatus.powerWatts)
            }
            val nextAlarmTrigger = com.mnml.launcher.data.system.ClockStatusLogic.readNextAlarmTriggerMillis(app)

            if (isStarted) {
                if (prefs.mediaPlayerEnabled) {
                    MnmlMediaController.refreshSessions(app)
                } else {
                    MnmlMediaController.clearActiveMedia()
                }
                if (prefs.showQuickSettingsOnHome) {
                    quickSettingsController.refreshState()
                }
            }

            _uiState.update {
                it.copy(
                    nowMillis = now,
                    batteryStatus = batteryStatus ?: it.batteryStatus,
                    nextAlarmTriggerMillis = nextAlarmTrigger,
                    isDefaultHome = isDefaultHome,
                    isAccessibilityLockEnabled = isA11yEnabled,
                    isMediaListenerEnabled = isMediaEnabled,
                    calendarNeedsPermission = !hasCalendarPerm
                )
            }
            if (prefs.showCalendar) {
                refreshCalendar(prefs.selectedCalendarIds)
            }
            if (prefs.showWeather) {
                refreshWeather(prefs = prefs, force = false)
            }
        }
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
            if (force) _uiState.update { it.copy(isWeatherRefreshing = true, weatherErrorMessage = null) }
            when (val result = weatherRepo.refreshWeather(prefs, force = force)) {
                is WeatherFetchResult.Success -> {
                    _uiState.update {
                        it.copy(
                            weather = result.snapshot,
                            weatherNeedsPermission = false,
                            weatherNeedsManualCity = false,
                            isWeatherRefreshing = false,
                            weatherErrorMessage = null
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
                    _uiState.update {
                        it.copy(
                            isWeatherRefreshing = false,
                            weatherErrorMessage = result.message
                        )
                    }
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

    // --- Navigation & Overlays ---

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

    @Volatile
    private var lastSearchOpenedAtMs: Long = 0L

    fun openSearch() {
        lastSearchOpenedAtMs = System.currentTimeMillis()
        _uiState.update { state ->
            state.copy(
                isSearchOpen = true,
                searchQuery = "",
                searchResults = AppListLogic.searchApps(
                    state.allApps,
                    state.preferences.hiddenApps,
                    "",
                    state.preferences.appLaunchCounts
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
                    query,
                    state.preferences.appLaunchCounts
                )
            )
        }
    }

    fun openSettings() {
        refreshCalendar(_uiState.value.preferences.selectedCalendarIds)
        appRepo.refreshIconPacks()
        _uiState.update {
            it.copy(
                isSettingsOpen = true,
                isSearchOpen = false,
                isClockEditorOpen = false,
                isWeatherPopupOpen = false,
                isBatteryPopupOpen = false
            )
        }
        val status = _uiState.value.updateStatus
        if (status is UpdateStatus.Idle || status is UpdateStatus.Error) {
            checkForUpdates()
        }
    }

    fun openClockEditor() {
        _uiState.update {
            it.copy(
                isClockEditorOpen = true,
                isWeatherPopupOpen = false,
                isBatteryPopupOpen = false,
                isSearchOpen = false
            )
        }
    }

    fun closeClockEditor() {
        _uiState.update { it.copy(isClockEditorOpen = false) }
    }

    fun openWeatherPopup() {
        _uiState.update {
            it.copy(
                isWeatherPopupOpen = true,
                isBatteryPopupOpen = false,
                isClockEditorOpen = false,
                isSearchOpen = false
            )
        }
        val w = _uiState.value.weather
        val needsFresh = w == null ||
            w.hourlyForecast.isEmpty() ||
            w.dailyForecast.isEmpty() ||
            (System.currentTimeMillis() - w.updatedAtMillis) > 15L * 60L * 1000L
        if (needsFresh) {
            refreshWeather(force = true)
        }
    }

    fun closeWeatherPopup() {
        _uiState.update { it.copy(isWeatherPopupOpen = false) }
    }

    fun openBatteryPopup() {
        _uiState.update {
            it.copy(
                isBatteryPopupOpen = true,
                isWeatherPopupOpen = false,
                isClockEditorOpen = false,
                isSearchOpen = false
            )
        }
        refreshBatteryLive()
    }

    fun closeBatteryPopup() {
        _uiState.update {
            it.copy(
                isBatteryPopupOpen = false,
                isChargingCurvePopupOpen = false
            )
        }
    }

    fun openChargingCurvePopup() {
        _uiState.update { it.copy(isChargingCurvePopupOpen = true) }
        refreshBatteryLive()
    }

    fun closeChargingCurvePopup() {
        _uiState.update { it.copy(isChargingCurvePopupOpen = false) }
    }

    fun setSettingsPage(page: SettingsPage) {
        _uiState.update { it.copy(settingsPage = page) }
    }

    fun closeSettings() {
        _uiState.update {
            it.copy(
                isSettingsOpen = false,
                settingsPage = SettingsPage.MAIN,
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

    fun openSearchTargetsPicker() {
        _uiState.update { it.copy(isSearchTargetsPickerOpen = true) }
    }

    fun closeSearchTargetsPicker() {
        _uiState.update { it.copy(isSearchTargetsPickerOpen = false) }
    }

    fun openQuickSettingsPicker() {
        _uiState.update { it.copy(isQuickSettingsPickerOpen = true) }
    }

    fun closeQuickSettingsPicker() {
        _uiState.update { it.copy(isQuickSettingsPickerOpen = false) }
    }

    fun openPagesPicker() {
        _uiState.update { it.copy(isPagesPickerOpen = true) }
    }

    fun closePagesPicker() {
        _uiState.update { it.copy(isPagesPickerOpen = false) }
    }

    fun openWidgetPicker() {
        _uiState.update { it.copy(isWidgetPickerOpen = true) }
        viewModelScope.launch(Dispatchers.Default) {
            val groups = widgetManager.loadInstalledWidgetGroups()
            _uiState.update { it.copy(availableWidgetGroups = groups) }
        }
    }

    fun closeWidgetPicker() {
        _uiState.update { it.copy(isWidgetPickerOpen = false) }
    }

    fun openAppActions(app: AppInfo) {
        _uiState.update { it.copy(selectedAppForActions = app) }
    }

    fun closeAppActions() {
        _uiState.update { it.copy(selectedAppForActions = null) }
    }

    fun requestOpenNote(noteId: String?) {
        _uiState.update { it.copy(requestedEditNoteId = noteId) }
    }

    fun consumeEditNoteRequest() {
        _uiState.update { it.copy(requestedEditNoteId = null) }
    }

    fun openOnboardingPreview() {
        _uiState.update { it.copy(isOnboardingPreviewOpen = true, isSettingsOpen = false, settingsPage = SettingsPage.MAIN) }
        viewModelScope.launch { prefsRepo.setOnboardingPage(0) }
    }

    fun setOnboardingPage(page: Int) {
        viewModelScope.launch { prefsRepo.setOnboardingPage(page) }
    }

    fun completeOnboarding() {
        _uiState.update { it.copy(isOnboardingPreviewOpen = false) }
        viewModelScope.launch { prefsRepo.setOnboardingCompleted(true) }
    }

    fun handleBackOrHome(): Boolean {
        val s = _uiState.value
        return when {
            s.selectedAppForActions != null -> {
                closeAppActions()
                true
            }
            s.isChargingCurvePopupOpen -> {
                closeChargingCurvePopup()
                true
            }
            s.isWeatherPopupOpen -> {
                closeWeatherPopup()
                true
            }
            s.isBatteryPopupOpen -> {
                closeBatteryPopup()
                true
            }
            s.isClockEditorOpen -> {
                closeClockEditor()
                true
            }
            s.isWidgetPickerOpen -> {
                closeWidgetPicker()
                true
            }
            s.isPagesPickerOpen -> {
                closePagesPicker()
                true
            }
            s.isMediaAppsPickerOpen -> {
                closeMediaAppsPicker()
                true
            }
            s.isQuickSettingsPickerOpen -> {
                closeQuickSettingsPicker()
                true
            }
            s.isSearchTargetsPickerOpen -> {
                closeSearchTargetsPicker()
                true
            }
            s.isFavoritesPickerOpen -> {
                closeFavoritesPicker()
                true
            }
            s.isOnboardingPreviewOpen -> {
                completeOnboarding()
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

    // --- OTA Updates ---

    fun setUpdateChannel(channel: UpdateChannel) {
        viewModelScope.launch {
            prefsRepo.setUpdateChannel(channel)
            checkForUpdates(channelOverride = channel)
        }
    }

    fun checkForUpdates(channelOverride: UpdateChannel? = null) {
        val current = _uiState.value.updateStatus
        if (current is UpdateStatus.Downloading) return
        val channel = channelOverride ?: _uiState.value.preferences.updateChannel
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            _uiState.update { it.copy(updateStatus = UpdateStatus.Checking) }
            runCatching {
                updateRepo.fetchLatestRelease(channel)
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

    // --- Widgets Management ---

    fun addPlacedWidget(appWidgetId: Int, colSpan: Int, rowSpan: Int) {
        viewModelScope.launch {
            val current = _uiState.value.preferences.placedWidgets.toMutableList()
            if (current.none { it.appWidgetId == appWidgetId }) {
                current.add(PlacedWidget(appWidgetId = appWidgetId, colSpan = colSpan, rowSpan = rowSpan))
                prefsRepo.savePlacedWidgets(current)
            }
        }
    }

    fun resizePlacedWidget(appWidgetId: Int, newColSpan: Int, newRowSpan: Int) {
        viewModelScope.launch {
            val updated = _uiState.value.preferences.placedWidgets.map { widget ->
                if (widget.appWidgetId == appWidgetId) {
                    widget.copy(colSpan = newColSpan, rowSpan = newRowSpan)
                } else {
                    widget
                }
            }
            prefsRepo.savePlacedWidgets(updated)
        }
    }

    fun movePlacedWidget(appWidgetId: Int, delta: Int) {
        viewModelScope.launch {
            val list = _uiState.value.preferences.placedWidgets.toMutableList()
            val idx = list.indexOfFirst { it.appWidgetId == appWidgetId }
            if (idx == -1) return@launch
            val target = (idx + delta).coerceIn(0, list.lastIndex)
            if (target != idx) {
                val item = list.removeAt(idx)
                list.add(target, item)
                prefsRepo.savePlacedWidgets(list)
            }
        }
    }

    fun removePlacedWidget(appWidgetId: Int) {
        widgetManager.deleteAppWidgetId(appWidgetId)
        viewModelScope.launch {
            val updated = _uiState.value.preferences.placedWidgets.filterNot { it.appWidgetId == appWidgetId }
            prefsRepo.savePlacedWidgets(updated)
        }
    }

    // --- Local Notes & Checklist + Cloud Sync ---

    fun addChecklistItem(text: String) {
        viewModelScope.launch {
            notesRepo.addChecklistItem(text)
            scheduleNotesCloudSync()
        }
    }

    fun toggleChecklistItem(id: String) {
        viewModelScope.launch {
            notesRepo.toggleChecklistItem(id)
            scheduleNotesCloudSync()
        }
    }

    fun updateChecklistItemText(id: String, newText: String) {
        viewModelScope.launch {
            notesRepo.updateChecklistItemText(id, newText)
            scheduleNotesCloudSync()
        }
    }

    fun reorderChecklist(fromId: String, toId: String) {
        viewModelScope.launch {
            notesRepo.reorderChecklist(fromId, toId)
            scheduleNotesCloudSync()
        }
    }

    fun deleteChecklistItem(id: String) {
        viewModelScope.launch {
            notesRepo.deleteChecklistItem(id)
            scheduleNotesCloudSync()
        }
    }

    fun clearCompletedChecklist() {
        viewModelScope.launch {
            notesRepo.clearCompletedChecklist()
            scheduleNotesCloudSync()
        }
    }

    fun createEmptyNote(): String {
        val newId = java.util.UUID.randomUUID().toString()
        viewModelScope.launch { notesRepo.createEmptyNote(newId) }
        return newId
    }

    fun saveNote(id: String?, title: String, content: String, pinnedToHome: Boolean = false) {
        viewModelScope.launch {
            notesRepo.saveNote(
                id = id,
                title = title,
                content = content,
                pinnedToHome = pinnedToHome
            )
            scheduleNotesCloudSync()
        }
    }

    fun toggleNotePinned(id: String) {
        viewModelScope.launch {
            notesRepo.toggleNotePinned(id)
            scheduleNotesCloudSync()
        }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch {
            notesRepo.deleteNote(id)
            scheduleNotesCloudSync()
        }
    }

    fun onNotesPageOpened() {
        syncNotesNow(force = false)
    }

    fun clearNotesSyncError() {
        _uiState.update {
            it.copy(notesSyncState = it.notesSyncState.copy(authError = null, syncError = null))
        }
    }

    fun registerNotesSync(username: String, password: String) {
        authenticateNotesSync(isRegister = true, username = username, password = password)
    }

    fun loginNotesSync(username: String, password: String) {
        authenticateNotesSync(isRegister = false, username = username, password = password)
    }

    private fun authenticateNotesSync(
        isRegister: Boolean,
        username: String,
        password: String
    ) {
        val normalizedUrl = NotesSyncClient.DEFAULT_SERVER_URL
        val isCz = _uiState.value.preferences.language == AppLanguage.CZECH

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    notesSyncState = it.notesSyncState.copy(
                        isAuthenticating = true,
                        authError = null,
                        syncError = null
                    )
                )
            }
            val res = if (isRegister) {
                NotesSyncClient.register(normalizedUrl, username, password)
            } else {
                NotesSyncClient.login(normalizedUrl, username, password)
            }
            when (res) {
                is NotesSyncApiResult.Success -> {
                    notesRepo.saveSyncSession(
                        serverUrl = normalizedUrl,
                        username = res.data.username,
                        token = res.data.token
                    )
                    _uiState.update {
                        it.copy(
                            notesSyncState = it.notesSyncState.copy(
                                serverUrl = normalizedUrl,
                                username = res.data.username,
                                isLoggedIn = true,
                                isAuthenticating = false,
                                authError = null,
                                syncError = null
                            )
                        )
                    }
                    syncNotesNow(force = true)
                }

                is NotesSyncApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            notesSyncState = it.notesSyncState.copy(
                                isAuthenticating = false,
                                authError = localizeNotesSyncError(res, isCz)
                            )
                        )
                    }
                }
            }
        }
    }

    fun logoutNotesSync() {
        notesSyncDebounceJob?.cancel()
        notesSyncJob?.cancel()
        viewModelScope.launch {
            val cfg = notesRepo.getCurrentSyncConfig()
            notesRepo.clearSyncSession(keepServerUrl = true)
            _uiState.update {
                it.copy(
                    notesSyncState = NotesSyncUiState()
                )
            }
            if (cfg.isLoggedIn) {
                NotesSyncClient.logout(NotesSyncClient.DEFAULT_SERVER_URL, cfg.token)
            }
        }
    }

    fun openNotesSyncWeb() {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(NotesSyncClient.DEFAULT_SERVER_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            getApplication<Application>().startActivity(intent)
        }
    }

    private fun scheduleNotesCloudSync() {
        if (!_uiState.value.notesSyncState.isLoggedIn) return
        notesSyncDebounceJob?.cancel()
        notesSyncDebounceJob = viewModelScope.launch {
            delay(1_200L)
            syncNotesNow(force = true)
        }
    }

    fun syncNotesNow(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastNotesSyncAttemptMs < 15_000L) return
        if (notesSyncJob?.isActive == true) return

        notesSyncJob = viewModelScope.launch {
            val cfg = notesRepo.getCurrentSyncConfig()
            if (!cfg.isLoggedIn) return@launch
            lastNotesSyncAttemptMs = System.currentTimeMillis()

            _uiState.update {
                it.copy(notesSyncState = it.notesSyncState.copy(isSyncing = true, syncError = null))
            }

            val snapshot = notesRepo.getCurrentSnapshot()
            val isCz = _uiState.value.preferences.language == AppLanguage.CZECH
            when (val res = NotesSyncClient.sync(cfg.serverUrl, cfg.token, snapshot)) {
                is NotesSyncApiResult.Success -> {
                    notesRepo.mergeRemoteSnapshot(res.data.snapshot, res.data.syncedAt)
                    _uiState.update {
                        it.copy(
                            notesSyncState = it.notesSyncState.copy(
                                isSyncing = false,
                                lastSyncedAt = res.data.syncedAt,
                                syncError = null
                            )
                        )
                    }
                }

                is NotesSyncApiResult.Error -> {
                    if (res.code == "UNAUTHORIZED" || res.httpStatus == 401) {
                        notesRepo.clearSyncSession(keepServerUrl = true)
                        _uiState.update {
                            it.copy(
                                notesSyncState = NotesSyncUiState(
                                    serverUrl = cfg.serverUrl,
                                    authError = if (isCz) {
                                        "Relace vypršela. Přihlas se prosím znovu."
                                    } else {
                                        "Session expired. Please sign in again."
                                    }
                                )
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                notesSyncState = it.notesSyncState.copy(
                                    isSyncing = false,
                                    syncError = localizeNotesSyncError(res, isCz)
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    private fun localizeNotesSyncError(err: NotesSyncApiResult.Error, isCz: Boolean): String {
        return when (err.code) {
            "USERNAME_TAKEN" -> if (isCz) "Toto uživatelské jméno už existuje." else "This username is already taken."
            "WRONG_CREDENTIALS" -> if (isCz) "Nesprávné uživatelské jméno nebo heslo." else "Invalid username or password."
            "INVALID_CREDENTIALS" -> if (isCz) {
                "Jméno musí mít 3–32 znaků (písmena, čísla, . _ -) a heslo min. 6 znaků."
            } else {
                "Username must be 3–32 chars (a-z, 0-9, . _ -) and password at least 6 chars."
            }
            "STORAGE_NOT_CONFIGURED" -> if (isCz) {
                "Na Vercelu zatím není připojená databáze (Storage -> Upstash Redis nebo Neon Postgres)."
            } else {
                "No database attached on Vercel yet (Storage -> Upstash Redis or Neon Postgres)."
            }
            "NETWORK_ERROR" -> if (isCz) {
                "Nepodařilo se spojit se serverem. Zkontroluj URL a internet."
            } else {
                "Could not reach server. Check the URL and your internet connection."
            }
            else -> err.message
        }
    }

    fun toggleInAppSearchTarget(targetId: String) {
        viewModelScope.launch {
            val state = _uiState.value
            val current = InAppSearchCatalog.resolveConfiguredTargets(
                allApps = state.allApps,
                customOrder = state.preferences.inAppSearchOrder,
                hasCustomConfig = state.preferences.hasCustomInAppSearch
            ).map { it.id }.toMutableList()
            if (targetId in current) {
                current.remove(targetId)
            } else {
                current.add(targetId)
            }
            prefsRepo.saveInAppSearchOrder(current)
        }
    }

    fun commitInAppSearchOrder(orderedIds: List<String>) {
        viewModelScope.launch { prefsRepo.saveInAppSearchOrder(orderedIds) }
    }

    // --- Media Player Controls ---

    fun openActiveMediaApp() {
        MnmlMediaController.openActiveMediaApp(getApplication())
    }

    fun mediaPrevious() {
        MnmlMediaController.skipToPrevious()
    }

    fun mediaPlayPause() {
        MnmlMediaController.togglePlayPause()
    }

    fun mediaNext() {
        MnmlMediaController.skipToNext()
    }

    fun mediaSeekTo(positionMs: Long) {
        MnmlMediaController.seekTo(positionMs)
    }

    fun dismissMedia() {
        MnmlMediaController.dismissCurrentMedia()
    }

    fun openNotificationListenerSettings() {
        MnmlMediaController.openNotificationListenerSettings(getApplication())
    }

    fun openMediaAppsPicker() {
        _uiState.update { it.copy(isMediaAppsPickerOpen = true) }
    }

    fun closeMediaAppsPicker() {
        _uiState.update { it.copy(isMediaAppsPickerOpen = false) }
    }

    fun setMediaPlayerEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setMediaPlayerEnabled(enabled) }
    }

    fun setMediaShowVinyl(show: Boolean) {
        viewModelScope.launch { prefsRepo.setMediaShowVinyl(show) }
    }

    fun setMediaSpinVinyl(spin: Boolean) {
        viewModelScope.launch { prefsRepo.setMediaSpinVinyl(spin) }
    }

    fun setMediaShowProgress(show: Boolean) {
        viewModelScope.launch { prefsRepo.setMediaShowProgress(show) }
    }

    fun setMediaShowControls(show: Boolean) {
        viewModelScope.launch { prefsRepo.setMediaShowControls(show) }
    }

    fun setMediaShowArtist(show: Boolean) {
        viewModelScope.launch { prefsRepo.setMediaShowArtist(show) }
    }

    fun setMediaAllowAllApps() {
        viewModelScope.launch { prefsRepo.setMediaAllowAllApps() }
    }

    fun toggleMediaAllowedApp(packageName: String) {
        viewModelScope.launch { prefsRepo.toggleMediaAllowedPackage(packageName) }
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
        val state = _uiState.value
        if (state.isSearchOpen) return
        if (System.currentTimeMillis() - lastSearchOpenedAtMs < 600L) return
        SystemActions.expandNotificationShade(getApplication())
    }

    fun doubleTapLockScreen() {
        val locked = MnmlAccessibilityService.lockScreen()
        if (!locked) {
            MnmlAccessibilityService.openAccessibilitySettings(getApplication())
        }
    }

    fun openAccessibilitySettings() {
        MnmlAccessibilityService.openAccessibilitySettings(getApplication())
    }

    // --- Launcher Pages Management ---

    fun toggleLauncherPage(page: LauncherPage) {
        if (page.isAlwaysEnabled) return
        viewModelScope.launch {
            val current = _uiState.value.preferences.enabledPages.toMutableList()
            if (page in current) {
                current.remove(page)
            } else {
                current.add(page)
            }
            prefsRepo.saveEnabledPages(current)
        }
    }

    fun commitLauncherPagesOrder(orderedPages: List<LauncherPage>) {
        viewModelScope.launch {
            prefsRepo.saveEnabledPages(orderedPages)
        }
    }

    fun setPagesLoopEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setPagesLoopEnabled(enabled)
        }
    }

    // --- Daily Habits & Mini Games ---

    fun addHabit(title: String) {
        viewModelScope.launch { habitsAndGamesRepo.addHabit(title) }
    }

    fun toggleHabitToday(habitId: String) {
        viewModelScope.launch { habitsAndGamesRepo.toggleHabitToday(habitId) }
    }

    fun deleteHabit(habitId: String) {
        viewModelScope.launch { habitsAndGamesRepo.deleteHabit(habitId) }
    }

    fun record2048Score(score: Int) {
        viewModelScope.launch { habitsAndGamesRepo.record2048Score(score) }
    }

    fun recordSnakeScore(score: Int) {
        viewModelScope.launch { habitsAndGamesRepo.recordSnakeScore(score) }
    }

    fun recordMinesWinTime(seconds: Int) {
        viewModelScope.launch { habitsAndGamesRepo.recordMinesWinTime(seconds) }
    }

    fun launchApp(
        app: AppInfo,
        sourceView: android.view.View? = null,
        rootBounds: android.graphics.Rect? = null
    ) {
        appRepo.launchApp(app, sourceView, rootBounds)
        viewModelScope.launch { prefsRepo.incrementAppLaunchCount(app.key) }
        showFavorites()
    }

    fun launchInAppSearch(target: SearchTarget, query: String) {
        InAppSearchCatalog.launchSearch(getApplication(), target, query)
        closeSearch()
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

    fun commitFavoritesOrder(orderedKeys: List<String>) {
        viewModelScope.launch { prefsRepo.saveFavoritesOrder(orderedKeys) }
    }

    fun setHideAlphabetOnHome(hide: Boolean) {
        viewModelScope.launch { prefsRepo.setHideAlphabetOnHome(hide) }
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
            val updated = _uiState.value.preferences.copy(weatherMode = WeatherMode.AUTO_GPS)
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
                weatherMode = WeatherMode.MANUAL_CITY,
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

    fun setClockStyle(style: ClockStyle) {
        viewModelScope.launch { prefsRepo.setClockStyle(style) }
    }

    fun setClockScale(scale: Float) {
        viewModelScope.launch { prefsRepo.setClockScale(scale) }
    }

    fun setClockCentered(centered: Boolean) {
        viewModelScope.launch { prefsRepo.setClockCentered(centered) }
    }

    fun setHomeAppDisplayMode(mode: com.mnml.launcher.data.prefs.HomeAppDisplayMode) {
        viewModelScope.launch { prefsRepo.setHomeAppDisplayMode(mode) }
    }

    fun setShowQuickSettingsOnHome(show: Boolean) {
        viewModelScope.launch { prefsRepo.setShowQuickSettingsOnHome(show) }
    }

    fun toggleQuickSettingTile(tile: QuickSettingTile) {
        viewModelScope.launch {
            val current = _uiState.value.preferences.quickSettingTiles.toMutableList()
            if (tile in current) {
                if (current.size > 1) current.remove(tile)
            } else if (current.size < QuickSettingTile.MAX_TILES) {
                current.add(tile)
            }
            prefsRepo.saveQuickSettingTiles(current)
        }
    }

    fun commitQuickSettingTilesOrder(tiles: List<QuickSettingTile>) {
        viewModelScope.launch { prefsRepo.saveQuickSettingTiles(tiles) }
    }

    fun onQuickSettingClick(tile: QuickSettingTile) {
        quickSettingsController.onTileClick(tile)
    }

    fun onQuickSettingLongClick(tile: QuickSettingTile) {
        quickSettingsController.onTileLongClick(tile)
    }

    fun setShowWeather(show: Boolean) {
        viewModelScope.launch { prefsRepo.setShowWeather(show) }
    }

    fun setShowCalendar(show: Boolean) {
        viewModelScope.launch { prefsRepo.setShowCalendar(show) }
    }

    fun setShowBattery(show: Boolean) {
        viewModelScope.launch { prefsRepo.setShowBattery(show) }
    }

    fun setShowNextAlarm(show: Boolean) {
        viewModelScope.launch { prefsRepo.setShowNextAlarm(show) }
    }

    fun openBatterySettings() {
        com.mnml.launcher.data.system.ClockStatusLogic.openBatterySettings(getApplication())
    }

    fun openNextAlarm() {
        com.mnml.launcher.data.system.ClockStatusLogic.openNextAlarm(getApplication())
    }

    fun dismissHomeBanner() {
        viewModelScope.launch { prefsRepo.setDismissedHomeBanner(true) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefsRepo.setLanguage(language) }
    }

    fun setAppFont(font: com.mnml.launcher.data.prefs.AppFont) {
        viewModelScope.launch { prefsRepo.setAppFont(font) }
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

    fun setSelectedWallpaperId(wallpaperId: String?) {
        viewModelScope.launch {
            prefsRepo.setSelectedWallpaperId(wallpaperId)
            if (!wallpaperId.isNullOrBlank()) {
                com.mnml.launcher.data.wallpaper.WallpaperCatalog.applySystemWallpaper(
                    context = getApplication(),
                    wallpaperId = wallpaperId,
                    target = com.mnml.launcher.data.wallpaper.WallpaperTarget.HOME_ONLY
                )
            }
        }
    }

    fun importCustomWallpaper(uri: android.net.Uri, onImported: (String?) -> Unit) {
        viewModelScope.launch {
            val id = com.mnml.launcher.data.wallpaper.WallpaperCatalog.importCustomWallpaper(
                context = getApplication(),
                uri = uri
            )
            onImported(id)
        }
    }

    fun applyWallpaper(
        wallpaperId: String,
        target: com.mnml.launcher.data.wallpaper.WallpaperTarget,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val ok = when (target) {
                com.mnml.launcher.data.wallpaper.WallpaperTarget.HOME_ONLY -> {
                    prefsRepo.setSelectedWallpaperId(wallpaperId)
                    com.mnml.launcher.data.wallpaper.WallpaperCatalog.applySystemWallpaper(
                        context = getApplication(),
                        wallpaperId = wallpaperId,
                        target = target
                    )
                }

                com.mnml.launcher.data.wallpaper.WallpaperTarget.LOCK_SCREEN -> {
                    com.mnml.launcher.data.wallpaper.WallpaperCatalog.applySystemWallpaper(
                        context = getApplication(),
                        wallpaperId = wallpaperId,
                        target = target
                    )
                }

                com.mnml.launcher.data.wallpaper.WallpaperTarget.HOME_AND_LOCK -> {
                    prefsRepo.setSelectedWallpaperId(wallpaperId)
                    com.mnml.launcher.data.wallpaper.WallpaperCatalog.applySystemWallpaper(
                        context = getApplication(),
                        wallpaperId = wallpaperId,
                        target = target
                    )
                }
            }
            onComplete(ok)
        }
    }

    override fun onCleared() {
        super.onCleared()
        appRepo.close()
        quickSettingsController.close()
    }
}
