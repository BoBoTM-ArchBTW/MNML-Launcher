package com.mnml.launcher

import android.Manifest
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mnml.launcher.data.pages.LauncherPage
import com.mnml.launcher.data.pages.PagerLoopMath
import com.mnml.launcher.data.prefs.WeatherMode
import com.mnml.launcher.data.wallpaper.WallpaperCatalog
import com.mnml.launcher.ui.LauncherViewModel
import com.mnml.launcher.ui.home.NiagaraHomeScreen
import com.mnml.launcher.ui.notes.NotesPanelScreen
import com.mnml.launcher.ui.onboarding.OnboardingOverlay
import com.mnml.launcher.ui.pages.CalculatorPageScreen
import com.mnml.launcher.ui.pages.CompassPageScreen
import com.mnml.launcher.ui.pages.ConverterPageScreen
import com.mnml.launcher.ui.pages.GamesPageScreen
import com.mnml.launcher.ui.pages.HabitsPageScreen
import com.mnml.launcher.ui.pages.MiniGamesSessionState
import com.mnml.launcher.ui.pages.TimerPageScreen
import com.mnml.launcher.ui.search.SearchOverlay
import com.mnml.launcher.ui.settings.FavoritesPickerScreen
import com.mnml.launcher.ui.settings.PagesPickerScreen
import com.mnml.launcher.ui.settings.SearchTargetsPickerScreen
import com.mnml.launcher.ui.settings.SettingsScreen
import com.mnml.launcher.ui.sheets.AppActionsSheet
import com.mnml.launcher.ui.sheets.ClockEditorSheet
import com.mnml.launcher.ui.theme.MnmlTheme
import com.mnml.launcher.ui.widgets.WidgetPickerScreen
import com.mnml.launcher.ui.widgets.WidgetsPanelScreen
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private companion object {
        const val REQUEST_CONFIGURE_WIDGET = 4092
    }

    private data class PendingWidgetAdd(
        val appWidgetId: Int,
        val providerInfo: AppWidgetProviderInfo,
        val colSpan: Int,
        val rowSpan: Int
    )

    private val viewModel: LauncherViewModel by viewModels()
    private val homeResetEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var pendingWidget: PendingWidgetAdd? = null

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pending = pendingWidget ?: return@registerForActivityResult
        if (result.resultCode == RESULT_OK) {
            continueWidgetAddAfterBind(pending)
        } else {
            viewModel.widgetManager.deleteAppWidgetId(pending.appWidgetId)
            pendingWidget = null
        }
    }

    private val timeTickReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> viewModel.onBatteryChanged(intent)
                android.app.AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED -> viewModel.onNextAlarmChanged()
                else -> viewModel.onTimeTick()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Automatically unlock landscape & portrait rotation on tablets (sw600dp+),
        // while keeping phones cleanly portrait.
        val isTablet = resources.configuration.smallestScreenWidthDp >= 600
        requestedOrientation = if (isTablet) {
            ActivityInfo.SCREEN_ORIENTATION_FULL_USER
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            MnmlLauncherRoot(
                viewModel = viewModel,
                homeResetEvents = homeResetEvents,
                onRequestAddWidget = ::startAddWidgetFlow
            )
        }
    }

    private var isTimeTickReceiverRegistered = false

    override fun onStart() {
        super.onStart()
        viewModel.onStart()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResume()
        if (!isTimeTickReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(android.app.AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
            }
            registerReceiver(timeTickReceiver, filter)
            isTimeTickReceiverRegistered = true
        }
    }

    override fun onPause() {
        super.onPause()
        if (isTimeTickReceiverRegistered) {
            runCatching { unregisterReceiver(timeTickReceiver) }
            isTimeTickReceiverRegistered = false
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            if (viewModel.uiState.value.showOnboarding) {
                // Keep Onboarding open on its exact current slide when returning from Default Home / Permissions
                return
            }
            viewModel.showFavorites()
            viewModel.closeClockEditor()
            viewModel.closeWeatherPopup()
            viewModel.closeBatteryPopup()
            viewModel.closeSettings()
            viewModel.closeFavoritesPicker()
            viewModel.closeQuickSettingsPicker()
            viewModel.closePagesPicker()
            viewModel.closeMediaAppsPicker()
            viewModel.closeWidgetPicker()
            viewModel.closeAppActions()
            homeResetEvents.tryEmit(Unit)
        }
    }

    private fun startAddWidgetFlow(
        providerInfo: AppWidgetProviderInfo,
        colSpan: Int,
        rowSpan: Int
    ) {
        viewModel.closeWidgetPicker()
        val appWidgetId = viewModel.widgetManager.allocateAppWidgetId()
        val pending = PendingWidgetAdd(appWidgetId, providerInfo, colSpan, rowSpan)
        pendingWidget = pending

        if (viewModel.widgetManager.bindIfAllowed(appWidgetId, providerInfo)) {
            continueWidgetAddAfterBind(pending)
        } else {
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, providerInfo.provider)
            }
            runCatching { bindWidgetLauncher.launch(bindIntent) }.onFailure {
                viewModel.widgetManager.deleteAppWidgetId(appWidgetId)
                pendingWidget = null
            }
        }
    }

    private fun continueWidgetAddAfterBind(pending: PendingWidgetAdd) {
        if (pending.providerInfo.configure != null) {
            runCatching {
                viewModel.widgetManager.appWidgetHost.startAppWidgetConfigureActivityForResult(
                    this,
                    pending.appWidgetId,
                    0,
                    REQUEST_CONFIGURE_WIDGET,
                    null
                )
            }.onFailure {
                viewModel.addPlacedWidget(pending.appWidgetId, pending.colSpan, pending.rowSpan)
                pendingWidget = null
            }
        } else {
            viewModel.addPlacedWidget(pending.appWidgetId, pending.colSpan, pending.rowSpan)
            pendingWidget = null
        }
    }

    @Deprecated("Required for AppWidgetHost.startAppWidgetConfigureActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            val pending = pendingWidget ?: return
            pendingWidget = null
            if (resultCode == RESULT_OK) {
                viewModel.addPlacedWidget(pending.appWidgetId, pending.colSpan, pending.rowSpan)
            } else {
                viewModel.widgetManager.deleteAppWidgetId(pending.appWidgetId)
            }
        }
    }
}

@Composable
private fun MnmlLauncherRoot(
    viewModel: LauncherViewModel,
    homeResetEvents: MutableSharedFlow<Unit>,
    onRequestAddWidget: (AppWidgetProviderInfo, Int, Int) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    val enabledPages = state.preferences.enabledPages.ifEmpty { LauncherPage.DEFAULT_PAGES }
    val loopEnabled = state.preferences.pagesLoopEnabled
    val pagesKey = remember(enabledPages) { enabledPages.joinToString(",") { it.id } }

    val pagerState = key(pagesKey, loopEnabled) {
        rememberPagerState(
            initialPage = PagerLoopMath.initialVirtualIndex(enabledPages, loopEnabled),
            pageCount = { PagerLoopMath.pagerCount(enabledPages.size, loopEnabled) }
        )
    }

    val currentActualPage = PagerLoopMath.actualPage(pagerState.currentPage, enabledPages)

    val context = LocalContext.current
    val rootView = LocalView.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var isScrubbingRail by remember { mutableStateOf(false) }
    var isDraggingWidget by remember { mutableStateOf(false) }
    var isSwipingMediaCard by remember { mutableStateOf(false) }
    var isGamesFullscreen by remember { mutableStateOf(false) }
    var weatherAnchor by remember { mutableStateOf<Offset?>(null) }
    var batteryAnchor by remember { mutableStateOf<Offset?>(null) }
    var chargingCurveAnchor by remember { mutableStateOf<Offset?>(null) }
    val gamesSession = remember { MiniGamesSessionState() }

    val hasFullscreenOverlay = state.showOnboarding ||
        state.isSearchOpen ||
        state.isSettingsOpen ||
        state.isFavoritesPickerOpen ||
        state.isSearchTargetsPickerOpen ||
        state.isQuickSettingsPickerOpen ||
        state.isPagesPickerOpen ||
        state.isMediaAppsPickerOpen ||
        state.isWidgetPickerOpen ||
        isGamesFullscreen

    var wasOnInputPage by remember { mutableStateOf(false) }

    // Automatically hide keyboard & clear focus whenever user swipes away from text-input pages (Notes / Habits)
    LaunchedEffect(currentActualPage, pagerState.isScrollInProgress) {
        val onInputPage = (currentActualPage == LauncherPage.NOTES || currentActualPage == LauncherPage.HABITS) &&
            !pagerState.isScrollInProgress
        if (wasOnInputPage && !onInputPage) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
        wasOnInputPage = onInputPage
    }

    val pagerAlpha by animateFloatAsState(
        targetValue = if (hasFullscreenOverlay) 0f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "pager_overlay_alpha"
    )
    val pagerScale by animateFloatAsState(
        targetValue = if (hasFullscreenOverlay) 0.96f else 1f,
        animationSpec = tween(durationMillis = 200),
        label = "pager_overlay_scale"
    )

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.onPermissionsUpdated()
        } else {
            viewModel.openSettings()
        }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.onPermissionsUpdated()
    }

    LaunchedEffect(pagerState, enabledPages, loopEnabled) {
        homeResetEvents.collect {
            isGamesFullscreen = false
            val homeTarget = PagerLoopMath.nearestVirtualIndexFor(
                currentVirtualIndex = pagerState.currentPage,
                pages = enabledPages,
                targetPage = LauncherPage.HOME,
                loopRequested = loopEnabled
            )
            if (homeTarget != null && pagerState.currentPage != homeTarget) {
                pagerState.animateScrollToPage(homeTarget)
            }
        }
    }

    BackHandler(enabled = true) {
        if (isGamesFullscreen) {
            isGamesFullscreen = false
        } else if (!viewModel.handleBackOrHome()) {
            val homeTarget = PagerLoopMath.nearestVirtualIndexFor(
                currentVirtualIndex = pagerState.currentPage,
                pages = enabledPages,
                targetPage = LauncherPage.HOME,
                loopRequested = loopEnabled
            )
            if (homeTarget != null && pagerState.currentPage != homeTarget) {
                scope.launch { pagerState.animateScrollToPage(homeTarget) }
            }
        }
    }

    MnmlTheme(
        language = state.preferences.language,
        appFont = state.preferences.appFont
    ) {
        Box(modifier = Modifier.fillMaxSize()) {

            key(pagesKey, loopEnabled) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !isScrubbingRail &&
                        !isDraggingWidget &&
                        !isSwipingMediaCard &&
                        !hasFullscreenOverlay &&
                        !state.isClockEditorOpen &&
                        !state.isWeatherPopupOpen &&
                        !state.isBatteryPopupOpen &&
                        !state.isChargingCurvePopupOpen,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = pagerAlpha
                            scaleX = pagerScale
                            scaleY = pagerScale
                        }
                ) { virtualPage ->
                    val page = PagerLoopMath.actualPage(virtualPage, enabledPages)
                    val isThisPageActive = !hasFullscreenOverlay &&
                        !pagerState.isScrollInProgress &&
                        PagerLoopMath.actualIndex(pagerState.currentPage, enabledPages.size) ==
                        PagerLoopMath.actualIndex(virtualPage, enabledPages.size)

                    when (page) {
                        LauncherPage.WIDGETS -> WidgetsPanelScreen(
                            placedWidgets = state.preferences.placedWidgets,
                            widgetManager = viewModel.widgetManager,
                            onOpenWidgetPicker = viewModel::openWidgetPicker,
                            onResizeWidget = viewModel::resizePlacedWidget,
                            onMoveWidget = viewModel::movePlacedWidget,
                            onRemoveWidget = viewModel::removePlacedWidget,
                            onOpenSettings = viewModel::openSettings,
                            onDraggingWidgetChanged = { dragging -> isDraggingWidget = dragging }
                        )

                        LauncherPage.HOME -> NiagaraHomeScreen(
                            state = state,
                            getCachedIcon = viewModel::getCachedIcon,
                            loadIcon = viewModel::loadIcon,
                            onAppClick = { app, bounds -> viewModel.launchApp(app, rootView, bounds) },
                            onAppLongClick = viewModel::openAppActions,
                            onOpenNotesPage = { noteId ->
                                if (noteId != null) viewModel.requestOpenNote(noteId)
                                val notesTarget = PagerLoopMath.nearestVirtualIndexFor(
                                    currentVirtualIndex = pagerState.currentPage,
                                    pages = enabledPages,
                                    targetPage = LauncherPage.NOTES,
                                    loopRequested = loopEnabled
                                )
                                if (notesTarget != null) {
                                    scope.launch { pagerState.animateScrollToPage(notesTarget) }
                                }
                            },
                            onSelectFavorites = viewModel::showFavorites,
                            onSelectLetter = viewModel::selectAlphabetLetter,
                            onOpenSearch = viewModel::openSearch,
                            onExpandNotifications = viewModel::expandNotificationShade,
                            onOpenSettings = viewModel::openSettings,
                            onDoubleTapLock = viewModel::doubleTapLockScreen,
                            onOpenFavoritesPicker = viewModel::openFavoritesPicker,
                            onClockClick = viewModel::openClockApp,
                            onClockLongClick = viewModel::openClockEditor,
                            onDateClick = viewModel::openCalendarApp,
                            onWeatherClick = { anchor ->
                                weatherAnchor = anchor
                                when {
                                    state.weatherNeedsPermission &&
                                        state.preferences.weatherMode == WeatherMode.AUTO_GPS -> {
                                        locationPermissionLauncher.launch(
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    }
                                    state.weatherNeedsManualCity -> viewModel.openSettings()
                                    else -> viewModel.openWeatherPopup()
                                }
                            },
                            onBatteryClick = { anchor ->
                                batteryAnchor = anchor
                                viewModel.openBatteryPopup()
                            },
                            onAlarmClick = viewModel::openNextAlarm,
                            onEventClick = viewModel::openCalendarEvent,
                            onRequestCalendarPermission = {
                                calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                            },
                            onOpenMediaApp = viewModel::openActiveMediaApp,
                            onMediaPrevious = viewModel::mediaPrevious,
                            onMediaPlayPause = viewModel::mediaPlayPause,
                            onMediaNext = viewModel::mediaNext,
                            onMediaSeekTo = viewModel::mediaSeekTo,
                            onDismissMedia = viewModel::dismissMedia,
                            onSwipingMediaChanged = { swiping -> isSwipingMediaCard = swiping },
                            onQuickSettingClick = viewModel::onQuickSettingClick,
                            onQuickSettingLongClick = viewModel::onQuickSettingLongClick,
                            onSetDefaultHome = viewModel::openDefaultHomeSettings,
                            onDismissHomeBanner = viewModel::dismissHomeBanner,
                            onScrubbingChanged = { scrubbing -> isScrubbingRail = scrubbing }
                        )

                        LauncherPage.NOTES -> NotesPanelScreen(
                            notesSnapshot = state.notesSnapshot,
                            syncState = state.notesSyncState,
                            isActivePage = isThisPageActive,
                            editingNoteIdRequest = state.requestedEditNoteId,
                            onConsumeEditRequest = viewModel::consumeEditNoteRequest,
                            onNotesPageOpened = viewModel::onNotesPageOpened,
                            onClearSyncError = viewModel::clearNotesSyncError,
                            onRegisterSync = viewModel::registerNotesSync,
                            onLoginSync = viewModel::loginNotesSync,
                            onSyncNow = { viewModel.syncNotesNow(force = true) },
                            onOpenSyncWeb = viewModel::openNotesSyncWeb,
                            onLogoutSync = viewModel::logoutNotesSync,
                            onAddChecklistItem = viewModel::addChecklistItem,
                            onToggleChecklistItem = viewModel::toggleChecklistItem,
                            onUpdateChecklistItemText = viewModel::updateChecklistItemText,
                            onReorderChecklist = viewModel::reorderChecklist,
                            onDeleteChecklistItem = viewModel::deleteChecklistItem,
                            onClearCompletedChecklist = viewModel::clearCompletedChecklist,
                            onCreateEmptyNote = viewModel::createEmptyNote,
                            onSaveNote = viewModel::saveNote,
                            onTogglePinNote = viewModel::toggleNotePinned,
                            onDeleteNote = viewModel::deleteNote
                        )

                        LauncherPage.CALCULATOR -> CalculatorPageScreen()

                        LauncherPage.GAMES -> GamesPageScreen(
                            session = gamesSession,
                            bestScores = state.gameBestScores,
                            isActivePage = isThisPageActive,
                            isFullscreenFocus = false,
                            onToggleFullscreenFocus = { isGamesFullscreen = true },
                            onRecord2048Score = viewModel::record2048Score,
                            onRecordSnakeScore = viewModel::recordSnakeScore,
                            onRecordMinesWinTime = viewModel::recordMinesWinTime
                        )

                        LauncherPage.TIMER -> TimerPageScreen(
                            isActivePage = isThisPageActive
                        )

                        LauncherPage.HABITS -> HabitsPageScreen(
                            habits = state.habits,
                            onAddHabit = viewModel::addHabit,
                            onToggleHabitToday = viewModel::toggleHabitToday,
                            onDeleteHabit = viewModel::deleteHabit
                        )

                        LauncherPage.CONVERTER -> ConverterPageScreen()

                        LauncherPage.COMPASS -> CompassPageScreen(
                            isActivePage = isThisPageActive
                        )
                    }
                }
            }

            // Fullscreen Focus Overlay for Mini Games (locks out horizontal pager swipes)
            AnimatedVisibility(
                visible = isGamesFullscreen,
                enter = fadeIn(tween(170)),
                exit = fadeOut(tween(140))
            ) {
                GamesPageScreen(
                    session = gamesSession,
                    bestScores = state.gameBestScores,
                    isActivePage = true,
                    isFullscreenFocus = true,
                    onToggleFullscreenFocus = { isGamesFullscreen = false },
                    onRecord2048Score = viewModel::record2048Score,
                    onRecordSnakeScore = viewModel::recordSnakeScore,
                    onRecordMinesWinTime = viewModel::recordMinesWinTime
                )
            }

            // Live-preview Clock Editor bottom panel (long-press Clock on Home)
            AnimatedVisibility(
                visible = state.isClockEditorOpen,
                enter = fadeIn(tween(150)) + slideInVertically(tween(220)) { it / 2 },
                exit = fadeOut(tween(130)) + slideOutVertically(tween(160)) { it / 2 }
            ) {
                ClockEditorSheet(
                    prefs = state.preferences,
                    onClockStyleChange = viewModel::setClockStyle,
                    onClockScaleChange = viewModel::setClockScale,
                    onClockCenteredChange = viewModel::setClockCentered,
                    onClock24hChange = viewModel::setUse24HourClock,
                    onShowWeatherChange = viewModel::setShowWeather,
                    onShowCalendarChange = viewModel::setShowCalendar,
                    onShowBatteryChange = viewModel::setShowBattery,
                    onShowNextAlarmChange = viewModel::setShowNextAlarm,
                    onDismiss = viewModel::closeClockEditor
                )
            }

            // Dedicated Fullscreen Quick Search
            AnimatedVisibility(
                visible = state.isSearchOpen,
                enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 12 },
                exit = fadeOut(tween(150)) + slideOutVertically(tween(160)) { it / 14 }
            ) {
                SearchOverlay(
                    query = state.searchQuery,
                    allApps = state.allApps,
                    results = state.searchResults,
                    hiddenKeys = state.preferences.hiddenApps,
                    inAppSearchOrder = state.preferences.inAppSearchOrder,
                    hasCustomInAppSearch = state.preferences.hasCustomInAppSearch,
                    iconCacheKey = state.preferences.iconCacheKey,
                    circularIcons = state.preferences.circularIcons,
                    getCachedIcon = viewModel::getCachedIcon,
                    loadIcon = viewModel::loadIcon,
                    onQueryChange = viewModel::updateSearchQuery,
                    onAppClick = { app, bounds -> viewModel.launchApp(app, rootView, bounds) },
                    onAppLongClick = viewModel::openAppActions,
                    onInAppSearch = viewModel::launchInAppSearch,
                    onOpenSettings = viewModel::openSettings,
                    onClose = viewModel::closeSearch
                )
            }

            // Categorized B&W Minimal Settings Screen
            AnimatedVisibility(
                visible = state.isSettingsOpen,
                enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 16 },
                exit = fadeOut(tween(140))
            ) {
                SettingsScreen(
                    state = state,
                    onSettingsPageChange = viewModel::setSettingsPage,
                    onClose = viewModel::closeSettings,
                    onOpenDefaultHome = viewModel::openDefaultHomeSettings,
                    onOpenFavoritesPicker = viewModel::openFavoritesPicker,
                    onOpenSearchTargetsPicker = viewModel::openSearchTargetsPicker,
                    onOpenQuickSettingsPicker = viewModel::openQuickSettingsPicker,
                    onOpenPagesPicker = viewModel::openPagesPicker,
                    onOpenMediaAppsPicker = viewModel::openMediaAppsPicker,
                    onSelectWallpaper = viewModel::setSelectedWallpaperId,
                    onImportCustomWallpaper = viewModel::importCustomWallpaper,
                    onApplyWallpaper = viewModel::applyWallpaper,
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
                    onHomeAppDisplayModeChange = viewModel::setHomeAppDisplayMode,
                    onIconStyleChange = viewModel::setIconStyle,
                    onAppFontChange = viewModel::setAppFont,
                    onAutoMonochromeUnthemedChange = viewModel::setAutoMonochromeUnthemed,
                    onCircularIconsChange = viewModel::setCircularIcons,
                    onShowQuickSettingsChange = viewModel::setShowQuickSettingsOnHome,
                    onHideAlphabetChange = viewModel::setHideAlphabetOnHome,
                    onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                    onOpenNotificationListenerSettings = viewModel::openNotificationListenerSettings,
                    onMediaPlayerEnabledChange = viewModel::setMediaPlayerEnabled,
                    onMediaShowVinylChange = viewModel::setMediaShowVinyl,
                    onMediaSpinVinylChange = viewModel::setMediaSpinVinyl,
                    onMediaShowProgressChange = viewModel::setMediaShowProgress,
                    onMediaShowControlsChange = viewModel::setMediaShowControls,
                    onMediaShowArtistChange = viewModel::setMediaShowArtist,
                    onLanguageChange = viewModel::setLanguage,
                    onUpdateChannelChange = viewModel::setUpdateChannel,
                    onCheckForUpdates = { viewModel.checkForUpdates() },
                    onDownloadUpdate = viewModel::downloadAndInstallUpdate,
                    onInstallUpdate = viewModel::installDownloadedUpdate,
                    onReplayOnboarding = viewModel::openOnboardingPreview
                )
            }

            // First-run Interactive Onboarding (shown once on first launch or when replayed from Settings)
            AnimatedVisibility(
                visible = state.showOnboarding,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(180))
            ) {
                OnboardingOverlay(
                    state = state,
                    onPageChange = viewModel::setOnboardingPage,
                    onLanguageChange = viewModel::setLanguage,
                    onAppFontChange = viewModel::setAppFont,
                    onSelectWallpaper = viewModel::setSelectedWallpaperId,
                    onImportCustomWallpaper = viewModel::importCustomWallpaper,
                    onApplyWallpaperToLockScreen = { id, onDone ->
                        viewModel.applyWallpaper(
                            id,
                            com.mnml.launcher.data.wallpaper.WallpaperTarget.HOME_AND_LOCK,
                            onDone
                        )
                    },
                    onClockStyleChange = viewModel::setClockStyle,
                    onIconStyleChange = viewModel::setIconStyle,
                    onHomeAppDisplayModeChange = viewModel::setHomeAppDisplayMode,
                    onOpenDefaultHome = viewModel::openDefaultHomeSettings,
                    onOpenFavoritesPicker = viewModel::openFavoritesPicker,
                    onOpenNotificationListenerSettings = viewModel::openNotificationListenerSettings,
                    onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                    onComplete = viewModel::completeOnboarding
                )
            }

            // Favorites Picker & Drag-and-Drop Reorder Screen
            AnimatedVisibility(
                visible = state.isFavoritesPickerOpen,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140))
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
                    onCommitFavoritesOrder = viewModel::commitFavoritesOrder,
                    onClose = viewModel::closeFavoritesPicker
                )
            }

            // In-App Search Targets Picker & Drag-and-Drop Reorder Screen
            AnimatedVisibility(
                visible = state.isSearchTargetsPickerOpen,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140))
            ) {
                SearchTargetsPickerScreen(
                    allApps = state.allApps,
                    customOrder = state.preferences.inAppSearchOrder,
                    hasCustomConfig = state.preferences.hasCustomInAppSearch,
                    iconCacheKey = state.preferences.iconCacheKey,
                    circularIcons = state.preferences.circularIcons,
                    getCachedIcon = viewModel::getCachedIcon,
                    loadIcon = viewModel::loadIcon,
                    onToggleTarget = viewModel::toggleInAppSearchTarget,
                    onCommitOrder = viewModel::commitInAppSearchOrder,
                    onClose = viewModel::closeSearchTargetsPicker
                )
            }

            // Quick Settings Circles Picker & Drag-and-Drop Reorder Screen
            AnimatedVisibility(
                visible = state.isQuickSettingsPickerOpen,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140))
            ) {
                com.mnml.launcher.ui.settings.QuickSettingsPickerScreen(
                    selectedTiles = state.preferences.quickSettingTiles,
                    onToggleTile = viewModel::toggleQuickSettingTile,
                    onCommitOrder = viewModel::commitQuickSettingTilesOrder,
                    onClose = viewModel::closeQuickSettingsPicker
                )
            }

            // Launcher Pages Manager (Toggle, Drag-and-Drop Reorder & Infinite Loop)
            AnimatedVisibility(
                visible = state.isPagesPickerOpen,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140))
            ) {
                PagesPickerScreen(
                    enabledPages = state.preferences.enabledPages,
                    pagesLoopEnabled = state.preferences.pagesLoopEnabled,
                    onTogglePage = viewModel::toggleLauncherPage,
                    onCommitOrder = viewModel::commitLauncherPagesOrder,
                    onLoopChange = viewModel::setPagesLoopEnabled,
                    onClose = viewModel::closePagesPicker
                )
            }

            // Allowed Media Player Apps Picker
            AnimatedVisibility(
                visible = state.isMediaAppsPickerOpen,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140))
            ) {
                com.mnml.launcher.ui.settings.MediaAppsPickerScreen(
                    allApps = state.allApps,
                    hasCustomFilter = state.preferences.mediaHasCustomAllowedApps,
                    allowedPackages = state.preferences.mediaAllowedPackages,
                    iconCacheKey = state.preferences.iconCacheKey,
                    circularIcons = state.preferences.circularIcons,
                    getCachedIcon = viewModel::getCachedIcon,
                    loadIcon = viewModel::loadIcon,
                    onAllowAllApps = viewModel::setMediaAllowAllApps,
                    onTogglePackage = viewModel::toggleMediaAllowedApp,
                    onClose = viewModel::closeMediaAppsPicker
                )
            }

            // Android Widget Picker Screen
            AnimatedVisibility(
                visible = state.isWidgetPickerOpen,
                enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 14 },
                exit = fadeOut(tween(140))
            ) {
                WidgetPickerScreen(
                    groups = state.availableWidgetGroups,
                    widgetManager = viewModel.widgetManager,
                    onPickWidget = onRequestAddWidget,
                    onClose = viewModel::closeWidgetPicker
                )
            }

            // 12-Hour / 5-Day Weather Forecast Popup (expands smoothly from tapped weather readout)
            com.mnml.launcher.ui.home.WeatherForecastDialog(
                visible = state.isWeatherPopupOpen,
                anchorCenterInRoot = weatherAnchor,
                weather = state.weather,
                temperatureUnit = state.preferences.temperatureUnit,
                use24HourClock = state.preferences.use24HourClock,
                isRefreshing = state.isWeatherRefreshing,
                errorMessage = state.weatherErrorMessage,
                onRefresh = { viewModel.refreshWeather(force = true) },
                onOpenSettings = viewModel::openSettings,
                onDismiss = viewModel::closeWeatherPopup
            )

            // Battery Telemetry & Today's Interactive Graph Popup (expands smoothly from tapped battery readout)
            com.mnml.launcher.ui.home.BatteryDetailsPopup(
                visible = state.isBatteryPopupOpen,
                anchorCenterInRoot = batteryAnchor,
                battery = state.batteryStatus,
                history = state.batteryHistory,
                temperatureUnit = state.preferences.temperatureUnit,
                use24HourClock = state.preferences.use24HourClock,
                nowMillis = state.nowMillis,
                onRefreshLive = viewModel::refreshBatteryLive,
                onOpenChargingCurve = { anchor ->
                    chargingCurveAnchor = anchor
                    viewModel.openChargingCurvePopup()
                },
                onOpenBatterySettings = viewModel::openBatterySettings,
                onDismiss = viewModel::closeBatteryPopup
            )

            // Secondary Charging Watt Curve Popup (expands smoothly from tapped Power/Watts tile)
            com.mnml.launcher.ui.home.ChargingCurvePopup(
                visible = state.isChargingCurvePopupOpen,
                anchorCenterInRoot = chargingCurveAnchor,
                session = state.batteryHistory.lastChargingSession,
                nowMillis = state.nowMillis,
                currentWatts = state.batteryStatus?.powerWatts,
                onDismiss = viewModel::closeChargingCurvePopup
            )

            // Long-press App Actions Bottom Sheet
            val selectedApp = state.selectedAppForActions
            if (selectedApp != null) {
                val favIndex = state.favoriteApps.indexOfFirst { it.key == selectedApp.key }
                val isFavorite = favIndex >= 0
                val isHidden = selectedApp.key in state.preferences.hiddenApps

                AppActionsSheet(
                    app = selectedApp,
                    isFavorite = isFavorite,
                    favoritesFull = state.favoriteApps.size >= com.mnml.launcher.data.apps.AppListLogic.MAX_FAVORITES,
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
