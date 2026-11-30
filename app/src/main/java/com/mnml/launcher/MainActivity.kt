package com.mnml.launcher

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mnml.launcher.data.prefs.WeatherMode
import com.mnml.launcher.ui.LauncherViewModel
import com.mnml.launcher.ui.battery.BatteryPanelScreen
import com.mnml.launcher.ui.home.NiagaraHomeScreen
import com.mnml.launcher.ui.search.SearchOverlay
import com.mnml.launcher.ui.settings.FavoritesPickerScreen
import com.mnml.launcher.ui.settings.SettingsScreen
import com.mnml.launcher.ui.sheets.AppActionsSheet
import com.mnml.launcher.ui.theme.MnmlTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private val homeResetEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val timeTickReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            viewModel.onTimeTick()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            MnmlLauncherRoot(
                viewModel = viewModel,
                homeResetEvents = homeResetEvents
            )
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        registerReceiver(timeTickReceiver, filter)
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResume()
    }

    override fun onStop() {
        super.onStop()
        runCatching { unregisterReceiver(timeTickReceiver) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.showFavorites()
            viewModel.closeSettings()
            viewModel.closeFavoritesPicker()
            viewModel.closeAppActions()
            homeResetEvents.tryEmit(Unit)
        }
    }
}

@Composable
private fun MnmlLauncherRoot(
    viewModel: LauncherViewModel,
    homeResetEvents: MutableSharedFlow<Unit>
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    // Page 0 = Future Firebase Battery Panel (swipe right from Home), Page 1 = Niagara Home Screen
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 2 })
    var isScrubbingRail by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.onPermissionsUpdated()
        } else {
            // If user denies GPS, open Settings so they can pick a manual city instead
            viewModel.openSettings()
        }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.onPermissionsUpdated()
    }

    LaunchedEffect(Unit) {
        homeResetEvents.collect {
            if (pagerState.currentPage != 1) {
                pagerState.animateScrollToPage(1)
            }
        }
    }

    BackHandler(enabled = true) {
        if (!viewModel.handleBackOrHome()) {
            if (pagerState.currentPage != 1) {
                scope.launch { pagerState.animateScrollToPage(1) }
            }
        }
    }

    MnmlTheme(language = state.preferences.language) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = state.preferences.wallpaperScrimAlpha))
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isScrubbingRail &&
                    !state.isSearchOpen &&
                    !state.isSettingsOpen &&
                    !state.isFavoritesPickerOpen,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    0 -> BatteryPanelScreen(
                        devices = state.batteryDevices,
                        isCloudSynced = state.isBatteryCloudSynced,
                        nowMillis = state.nowMillis,
                        onRefresh = viewModel::refreshBatteries,
                        onOpenSettings = viewModel::openSettings
                    )

                    else -> NiagaraHomeScreen(
                        state = state,
                        getCachedIcon = viewModel::getCachedIcon,
                        loadIcon = viewModel::loadIcon,
                        onAppClick = viewModel::launchApp,
                        onAppLongClick = viewModel::openAppActions,
                        onSelectFavorites = viewModel::showFavorites,
                        onSelectLetter = viewModel::selectAlphabetLetter,
                        onOpenSearch = viewModel::openSearch,
                        onExpandNotifications = viewModel::expandNotificationShade,
                        onOpenSettings = viewModel::openSettings,
                        onOpenFavoritesPicker = viewModel::openFavoritesPicker,
                        onClockClick = viewModel::openClockApp,
                        onDateClick = viewModel::openCalendarApp,
                        onWeatherClick = {
                            when {
                                state.weatherNeedsPermission &&
                                    state.preferences.weatherMode == WeatherMode.AUTO_GPS -> {
                                    locationPermissionLauncher.launch(
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                }
                                state.weatherNeedsManualCity -> viewModel.openSettings()
                                else -> viewModel.refreshWeather(force = true)
                            }
                        },
                        onEventClick = viewModel::openCalendarEvent,
                        onRequestCalendarPermission = {
                            calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                        },
                        onSetDefaultHome = viewModel::openDefaultHomeSettings,
                        onDismissHomeBanner = viewModel::dismissHomeBanner,
                        onScrubbingChanged = { scrubbing -> isScrubbingRail = scrubbing }
                    )
                }
            }

            // Quick Search Overlay
            AnimatedVisibility(
                visible = state.isSearchOpen,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                SearchOverlay(
                    query = state.searchQuery,
                    results = state.searchResults,
                    hiddenKeys = state.preferences.hiddenApps,
                    iconCacheKey = state.preferences.iconCacheKey,
                    circularIcons = state.preferences.circularIcons,
                    getCachedIcon = viewModel::getCachedIcon,
                    loadIcon = viewModel::loadIcon,
                    onQueryChange = viewModel::updateSearchQuery,
                    onAppClick = viewModel::launchApp,
                    onAppLongClick = viewModel::openAppActions,
                    onOpenSettings = viewModel::openSettings,
                    onClose = viewModel::closeSearch
                )
            }

            // Settings Screen
            AnimatedVisibility(
                visible = state.isSettingsOpen,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                SettingsScreen(
                    state = state,
                    onClose = viewModel::closeSettings,
                    onOpenDefaultHome = viewModel::openDefaultHomeSettings,
                    onOpenFavoritesPicker = viewModel::openFavoritesPicker,
                    onUnhideApp = { app -> viewModel.setAppHidden(app, false) },
                    onSelectAutoWeather = viewModel::setWeatherModeAuto,
                    onRequestLocationPermission = {
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    },
                    onCityQueryChange = viewModel::updateCitySearchQuery,
                    onSelectCity = viewModel::selectManualCity,
                    onRefreshWeather = { viewModel.refreshWeather(force = true) },
                    onTemperatureUnitChange = viewModel::setTemperatureUnit,
                    onRequestCalendarPermission = {
                        calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                    },
                    onToggleCalendar = viewModel::toggleCalendarSelection,
                    onIconStyleChange = viewModel::setIconStyle,
                    onAutoMonochromeUnthemedChange = viewModel::setAutoMonochromeUnthemed,
                    onCircularIconsChange = viewModel::setCircularIcons,
                    onClock24hChange = viewModel::setUse24HourClock,
                    onScrimChange = viewModel::setWallpaperScrimAlpha,
                    onLanguageChange = viewModel::setLanguage,
                    onCheckForUpdates = viewModel::checkForUpdates,
                    onDownloadUpdate = viewModel::downloadAndInstallUpdate,
                    onInstallUpdate = viewModel::installDownloadedUpdate
                )
            }

            // Favorites Picker & Reorder Screen
            AnimatedVisibility(
                visible = state.isFavoritesPickerOpen,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                FavoritesPickerScreen(
                    allApps = state.allApps,
                    favoriteApps = state.favoriteApps,
                    hiddenKeys = state.preferences.hiddenApps,
                    iconCacheKey = state.preferences.iconCacheKey,
                    circularIcons = state.preferences.circularIcons,
                    getCachedIcon = viewModel::getCachedIcon,
                    loadIcon = viewModel::loadIcon,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onMoveFavorite = viewModel::moveFavorite,
                    onClose = viewModel::closeFavoritesPicker
                )
            }

            // Long-press App Actions Bottom Sheet
            val selectedApp = state.selectedAppForActions
            if (selectedApp != null) {
                val favIndex = state.favoriteApps.indexOfFirst { it.key == selectedApp.key }
                val isFavorite = favIndex >= 0
                val isHidden = selectedApp.key in state.preferences.hiddenApps

                AppActionsSheet(
                    app = selectedApp,
                    isFavorite = isFavorite,
                    isHidden = isHidden,
                    canMoveUp = isFavorite && favIndex > 0,
                    canMoveDown = isFavorite && favIndex in 0 until state.favoriteApps.lastIndex,
                    onToggleFavorite = { viewModel.toggleFavorite(selectedApp) },
                    onMoveUp = { viewModel.moveFavorite(selectedApp, -1) },
                    onMoveDown = { viewModel.moveFavorite(selectedApp, 1) },
                    onToggleHidden = { viewModel.setAppHidden(selectedApp, !isHidden) },
                    onAppInfo = { viewModel.openAppInfo(selectedApp) },
                    onUninstall = { viewModel.uninstallApp(selectedApp) },
                    onDismiss = viewModel::closeAppActions
                )
            }
        }
    }
}
