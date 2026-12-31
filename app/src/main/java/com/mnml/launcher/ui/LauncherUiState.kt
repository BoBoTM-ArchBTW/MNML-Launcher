package com.mnml.launcher.ui

import androidx.compose.runtime.Immutable
import com.mnml.launcher.BuildConfig
import com.mnml.launcher.data.apps.AlphabetSection
import com.mnml.launcher.data.apps.AppInfo
import com.mnml.launcher.data.calendar.CalendarEvent
import com.mnml.launcher.data.calendar.CalendarSource
import com.mnml.launcher.data.icons.InstalledIconPack
import com.mnml.launcher.data.media.ActiveMediaState
import com.mnml.launcher.data.notes.NotesSnapshot
import com.mnml.launcher.data.prefs.LauncherPreferences
import com.mnml.launcher.data.update.UpdateStatus
import com.mnml.launcher.data.weather.CitySearchResult
import com.mnml.launcher.data.weather.WeatherSnapshot
import com.mnml.launcher.data.widgets.AvailableWidgetGroup

enum class HomeMode {
    FAVORITES,
    ALPHABET
}

enum class SettingsPage {
    MAIN,
    HOME_AND_GESTURES,
    MEDIA_PLAYER,
    WALLPAPERS,
    ICONS_AND_THEME,
    WEATHER_AND_CALENDAR,
    SYSTEM_AND_UPDATES
}

@Immutable
data class LauncherUiState(
    val allApps: List<AppInfo> = emptyList(),
    val favoriteApps: List<AppInfo> = emptyList(),
    val alphabetSections: List<AlphabetSection> = emptyList(),
    val hiddenApps: List<AppInfo> = emptyList(),
    val installedIconPacks: List<InstalledIconPack> = emptyList(),
    val homeMode: HomeMode = HomeMode.FAVORITES,
    val activeLetter: Char? = null,
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<AppInfo> = emptyList(),
    val isSettingsOpen: Boolean = false,
    val settingsPage: SettingsPage = SettingsPage.MAIN,
    val isClockEditorOpen: Boolean = false,
    val isWeatherPopupOpen: Boolean = false,
    val isBatteryPopupOpen: Boolean = false,
    val isChargingCurvePopupOpen: Boolean = false,
    val isFavoritesPickerOpen: Boolean = false,
    val isSearchTargetsPickerOpen: Boolean = false,
    val isQuickSettingsPickerOpen: Boolean = false,
    val isPagesPickerOpen: Boolean = false,
    val isMediaAppsPickerOpen: Boolean = false,
    val isWidgetPickerOpen: Boolean = false,
    val availableWidgetGroups: List<AvailableWidgetGroup> = emptyList(),
    val selectedAppForActions: AppInfo? = null,
    val weather: WeatherSnapshot? = null,
    val weatherNeedsPermission: Boolean = false,
    val weatherNeedsManualCity: Boolean = false,
    val isWeatherRefreshing: Boolean = false,
    val weatherErrorMessage: String? = null,
    val citySearchQuery: String = "",
    val citySearchResults: List<CitySearchResult> = emptyList(),
    val isCitySearching: Boolean = false,
    val nextEvent: CalendarEvent? = null,
    val calendarNeedsPermission: Boolean = false,
    val availableCalendars: List<CalendarSource> = emptyList(),
    val notesSnapshot: NotesSnapshot = NotesSnapshot(),
    val notesSyncState: com.mnml.launcher.data.notes.NotesSyncUiState =
        com.mnml.launcher.data.notes.NotesSyncUiState(),
    val requestedEditNoteId: String? = null,
    val habits: List<com.mnml.launcher.data.pages.HabitItem> = emptyList(),
    val gameBestScores: com.mnml.launcher.data.pages.GameBestScores =
        com.mnml.launcher.data.pages.GameBestScores(),
    val activeMedia: ActiveMediaState? = null,
    val isMediaListenerEnabled: Boolean = false,
    val quickSettings: com.mnml.launcher.data.quicksettings.QuickSettingsUiState =
        com.mnml.launcher.data.quicksettings.QuickSettingsUiState(),
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val updateStatus: UpdateStatus = UpdateStatus.Idle,
    val isDefaultHome: Boolean = true,
    val isAccessibilityLockEnabled: Boolean = false,
    val preferencesLoaded: Boolean = false,
    val isOnboardingPreviewOpen: Boolean = false,
    val nowMillis: Long = System.currentTimeMillis(),
    val batteryStatus: com.mnml.launcher.data.system.BatteryStatus? = null,
    val batteryHistory: com.mnml.launcher.data.system.BatteryHistorySnapshot =
        com.mnml.launcher.data.system.BatteryHistorySnapshot(),
    val nextAlarmTriggerMillis: Long? = null,
    val preferences: LauncherPreferences = LauncherPreferences()
) {
    val activeLetters: List<Char>
        get() = alphabetSections.map { it.letter }

    val showOnboarding: Boolean
        get() = isOnboardingPreviewOpen || (preferencesLoaded && !preferences.onboardingCompleted)
}
