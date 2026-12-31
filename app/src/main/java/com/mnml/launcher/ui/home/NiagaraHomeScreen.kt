package com.mnml.launcher.ui.home

import android.graphics.Rect
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.apps.AlphabetSection
import com.mnml.launcher.data.apps.AppInfo
import com.mnml.launcher.data.calendar.CalendarEvent
import com.mnml.launcher.data.media.ActiveMediaState
import com.mnml.launcher.data.prefs.HomeAppDisplayMode
import com.mnml.launcher.data.quicksettings.QuickSettingTile
import com.mnml.launcher.ui.HomeMode
import com.mnml.launcher.ui.LauncherUiState
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import com.mnml.launcher.ui.theme.MnmlWindowLayout
import com.mnml.launcher.ui.theme.WallpaperTextShadow
import com.mnml.launcher.ui.theme.rememberMnmlWindowLayout
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure math for smart Home auto-fit: shrinks top spacing above the clock toward [minTopOffsetDp]
 * before allowing the Favorites list to overflow into scrolling.
 */
object HomeLayoutMath {
    fun computeAdaptiveTopOffsetDp(
        preferredTopOffsetDp: Float,
        viewportHeightDp: Float,
        contentHeightDp: Float,
        minTopOffsetDp: Float = 8f
    ): Float {
        if (viewportHeightDp <= 0f) return preferredTopOffsetDp.coerceAtLeast(minTopOffsetDp)
        val spare = (viewportHeightDp - contentHeightDp).coerceAtLeast(minTopOffsetDp)
        return minOf(preferredTopOffsetDp.coerceAtLeast(minTopOffsetDp), spare)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NiagaraHomeScreen(
    state: LauncherUiState,
    getCachedIcon: (String) -> ImageBitmap?,
    loadIcon: suspend (AppInfo) -> ImageBitmap?,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onOpenNotesPage: (noteId: String?) -> Unit,
    onSelectFavorites: () -> Unit,
    onSelectLetter: (Char) -> Unit,
    onOpenSearch: () -> Unit,
    onExpandNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    onDoubleTapLock: () -> Unit,
    onOpenFavoritesPicker: () -> Unit,
    onClockClick: () -> Unit,
    onClockLongClick: () -> Unit,
    onDateClick: () -> Unit,
    onWeatherClick: (Offset?) -> Unit,
    onBatteryClick: (Offset?) -> Unit,
    onAlarmClick: () -> Unit,
    onEventClick: (CalendarEvent) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenMediaApp: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaSeekTo: (Long) -> Unit,
    onDismissMedia: () -> Unit,
    onSwipingMediaChanged: (Boolean) -> Unit,
    onQuickSettingClick: (QuickSettingTile) -> Unit,
    onQuickSettingLongClick: (QuickSettingTile) -> Unit,
    onSetDefaultHome: () -> Unit,
    onDismissHomeBanner: () -> Unit,
    onScrubbingChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val layout = rememberMnmlWindowLayout()
    // 0 = none, 1 = left rail active, 2 = right rail active
    var activeScrubSide by remember { mutableIntStateOf(0) }
    val isScrubbingLocal = activeScrubSide != 0
    val contentAlpha by animateFloatAsState(
        targetValue = if (isScrubbingLocal) 0.58f else 1f,
        animationSpec = tween(durationMillis = 140),
        label = "scrub_content_dim"
    )
    val startPadding = if (layout.isExpandedLandscape) 52.dp else 30.dp
    val endPadding = when {
        layout.isExpandedLandscape && state.preferences.hideAlphabetOnHome -> 52.dp
        layout.isExpandedLandscape -> 62.dp
        state.preferences.hideAlphabetOnHome -> 28.dp
        else -> 48.dp
    }
    val railHeightFraction = if (layout.isLandscape) 0.78f else 0.64f
    // Read nav-bar inset without clipping the outer Box so scrollable app icons glide cleanly behind it
    val navBarBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            // Double-tap empty space = lock screen; Long-press = MNML Settings
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onDoubleClick = onDoubleTapLock,
                onLongClick = onOpenSettings
            )
    ) {
        AnimatedContent(
            targetState = state.homeMode,
            transitionSpec = {
                (fadeIn(tween(190)) + slideInVertically(tween(190)) { it / 28 }) togetherWith
                    (fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 28 })
            },
            label = "home_mode_animated",
            modifier = Modifier
                .fillMaxSize()
                .padding(start = startPadding, end = endPadding)
                .graphicsLayer { alpha = contentAlpha }
        ) { mode ->
            when (mode) {
                HomeMode.FAVORITES -> {
                    FavoritesHomeContent(
                        state = state,
                        layout = layout,
                        navBarBottomDp = navBarBottomDp,
                        getCachedIcon = getCachedIcon,
                        loadIcon = loadIcon,
                        onAppClick = onAppClick,
                        onAppLongClick = onAppLongClick,
                        onOpenNotesPage = onOpenNotesPage,
                        onOpenFavoritesPicker = onOpenFavoritesPicker,
                        onOpenSearch = onOpenSearch,
                        onExpandNotifications = onExpandNotifications,
                        onClockClick = onClockClick,
                        onClockLongClick = onClockLongClick,
                        onDateClick = onDateClick,
                        onWeatherClick = onWeatherClick,
                        onBatteryClick = onBatteryClick,
                        onAlarmClick = onAlarmClick,
                        onEventClick = onEventClick,
                        onRequestCalendarPermission = onRequestCalendarPermission,
                        onOpenMediaApp = onOpenMediaApp,
                        onMediaPrevious = onMediaPrevious,
                        onMediaPlayPause = onMediaPlayPause,
                        onMediaNext = onMediaNext,
                        onMediaSeekTo = onMediaSeekTo,
                        onDismissMedia = onDismissMedia,
                        onSwipingMediaChanged = onSwipingMediaChanged,
                        onQuickSettingClick = onQuickSettingClick,
                        onQuickSettingLongClick = onQuickSettingLongClick,
                        onSetDefaultHome = onSetDefaultHome,
                        onDismissHomeBanner = onDismissHomeBanner
                    )
                }

                HomeMode.ALPHABET -> {
                    AlphabetAppsContent(
                        sections = state.alphabetSections,
                        activeLetter = state.activeLetter,
                        columns = layout.alphabetGridColumns,
                        navBarBottomDp = navBarBottomDp,
                        iconCacheKey = state.preferences.iconCacheKey,
                        circularIcons = state.preferences.circularIcons,
                        iconSize = state.preferences.iconSizeDp.dp,
                        showAppIcons = state.preferences.showAppIcons,
                        getCachedIcon = getCachedIcon,
                        loadIcon = loadIcon,
                        onAppClick = onAppClick,
                        onAppLongClick = onAppLongClick
                    )
                }
            }
        }

        if (state.activeLetters.isNotEmpty()) {
            // Right-edge Alphabet Rail — hides temporarily while user holds the left rail
            AlphabetRail(
                letters = state.activeLetters,
                activeLetter = state.activeLetter,
                isFavoritesMode = state.homeMode == HomeMode.FAVORITES,
                isLeftSide = false,
                hideWhenIdle = state.preferences.hideAlphabetOnHome,
                forceHidden = activeScrubSide == 1,
                onSelectFavorites = onSelectFavorites,
                onSelectLetter = onSelectLetter,
                onSelectSearch = onOpenSearch,
                onScrubbingChanged = { scrubbing ->
                    activeScrubSide = when {
                        scrubbing -> 2
                        activeScrubSide == 2 -> 0
                        else -> activeScrubSide
                    }
                    onScrubbingChanged(activeScrubSide != 0)
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .fillMaxHeight(railHeightFraction)
                    .padding(end = if (layout.isTablet) 10.dp else 4.dp, bottom = 14.dp + navBarBottomDp)
            )

            // Left-edge Alphabet Rail — hides temporarily while user holds the right rail
            AlphabetRail(
                letters = state.activeLetters,
                activeLetter = state.activeLetter,
                isFavoritesMode = state.homeMode == HomeMode.FAVORITES,
                isLeftSide = true,
                hideWhenIdle = true,
                forceHidden = activeScrubSide == 2,
                onSelectFavorites = onSelectFavorites,
                onSelectLetter = onSelectLetter,
                onSelectSearch = onOpenSearch,
                onScrubbingChanged = { scrubbing ->
                    activeScrubSide = when {
                        scrubbing -> 1
                        activeScrubSide == 1 -> 0
                        else -> activeScrubSide
                    }
                    onScrubbingChanged(activeScrubSide != 0)
                },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxHeight(railHeightFraction)
                    .padding(start = if (layout.isTablet) 10.dp else 4.dp, bottom = 14.dp + navBarBottomDp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoritesHomeContent(
    state: LauncherUiState,
    layout: MnmlWindowLayout,
    navBarBottomDp: Dp,
    getCachedIcon: (String) -> ImageBitmap?,
    loadIcon: suspend (AppInfo) -> ImageBitmap?,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onOpenNotesPage: (noteId: String?) -> Unit,
    onOpenFavoritesPicker: () -> Unit,
    onOpenSearch: () -> Unit,
    onExpandNotifications: () -> Unit,
    onClockClick: () -> Unit,
    onClockLongClick: () -> Unit,
    onDateClick: () -> Unit,
    onWeatherClick: (Offset?) -> Unit,
    onBatteryClick: (Offset?) -> Unit,
    onAlarmClick: () -> Unit,
    onEventClick: (CalendarEvent) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenMediaApp: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaSeekTo: (Long) -> Unit,
    onDismissMedia: () -> Unit,
    onSwipingMediaChanged: (Boolean) -> Unit,
    onQuickSettingClick: (QuickSettingTile) -> Unit,
    onQuickSettingLongClick: (QuickSettingTile) -> Unit,
    onSetDefaultHome: () -> Unit,
    onDismissHomeBanner: () -> Unit
) {
    val strings = LocalStrings.current
    val prefs = state.preferences
    val displayMode = prefs.homeAppDisplayMode
    val showQuickSettings = prefs.showQuickSettingsOnHome && prefs.quickSettingTiles.isNotEmpty()
    val effectiveRowSpacingDp = if (displayMode == HomeAppDisplayMode.TEXT_ONLY) {
        prefs.appRowSpacingDp + 6f
    } else {
        prefs.appRowSpacingDp
    }

    val density = LocalDensity.current
    val triggerThresholdPx = with(density) { 48.dp.toPx() }
    val latestIsSearchOpen by androidx.compose.runtime.rememberUpdatedState(state.isSearchOpen)

    val showMediaPlayer = prefs.mediaPlayerEnabled && state.activeMedia != null
    var lastMedia by remember { mutableStateOf<ActiveMediaState?>(null) }
    if (showMediaPlayer) {
        lastMedia = state.activeMedia
    }

    fun buildSwipeConnection(listState: androidx.compose.foundation.lazy.LazyListState): NestedScrollConnection {
        return object : NestedScrollConnection {
            private var overscrollY = 0f
            private var gestureTriggered = false
            private var gestureDirection = 0

            private fun accumulateBoundarySwipe(deltaY: Float) {
                if (deltaY == 0f || gestureTriggered || latestIsSearchOpen) return
                if ((overscrollY > 0f && deltaY < 0f) || (overscrollY < 0f && deltaY > 0f)) {
                    overscrollY = 0f
                }
                overscrollY += deltaY
                if (overscrollY > triggerThresholdPx) {
                    gestureTriggered = true
                    gestureDirection = 1
                    onExpandNotifications()
                } else if (overscrollY < -triggerThresholdPx) {
                    gestureTriggered = true
                    gestureDirection = -1
                    onOpenSearch()
                }
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || gestureTriggered || latestIsSearchOpen) {
                    return Offset.Zero
                }
                if (abs(available.y) <= abs(available.x) || available.y == 0f) return Offset.Zero

                if (available.y > 0f && !listState.canScrollBackward) {
                    accumulateBoundarySwipe(available.y)
                } else if (available.y < 0f && !listState.canScrollForward) {
                    accumulateBoundarySwipe(available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput || gestureTriggered || latestIsSearchOpen) {
                    return Offset.Zero
                }
                if (abs(available.y) <= abs(available.x) || available.y == 0f) return Offset.Zero
                if (consumed.y != 0f) {
                    accumulateBoundarySwipe(available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (!gestureTriggered && !latestIsSearchOpen && abs(available.y) > abs(available.x)) {
                    if (available.y > 680f && !listState.canScrollBackward && overscrollY >= 0f) {
                        onExpandNotifications()
                    } else if (available.y < -680f && !listState.canScrollForward && overscrollY <= 0f) {
                        onOpenSearch()
                    }
                }
                overscrollY = 0f
                gestureTriggered = false
                gestureDirection = 0
                return Velocity.Zero
            }
        }
    }

    if (layout.isExpandedLandscape) {
        val leftListState = rememberLazyListState()
        val rightListState = rememberLazyListState()
        val leftSwipeConnection = remember(leftListState, triggerThresholdPx, onOpenSearch, onExpandNotifications) {
            buildSwipeConnection(leftListState)
        }
        val rightSwipeConnection = remember(rightListState, triggerThresholdPx, onOpenSearch, onExpandNotifications) {
            buildSwipeConnection(rightListState)
        }

        CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(36.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Pane: Monumental Clock + Weather/Calendar + Media Player + Horizontal Quick Settings
                LazyColumn(
                    state = leftListState,
                    modifier = Modifier
                        .weight(1.08f)
                        .fillMaxHeight()
                        .nestedScroll(leftSwipeConnection),
                    contentPadding = PaddingValues(top = 28.dp, bottom = 28.dp + navBarBottomDp),
                    verticalArrangement = Arrangement.Center
                ) {
                    item(key = "tablet_at_a_glance") {
                        AtAGlanceHeader(
                            nowMillis = state.nowMillis,
                            use24HourClock = prefs.use24HourClock,
                            clockStyle = prefs.clockStyle,
                            clockScale = prefs.clockScale,
                            clockCentered = prefs.clockCentered,
                            showWeather = prefs.showWeather,
                            showCalendar = prefs.showCalendar,
                            showBattery = prefs.showBattery,
                            showNextAlarm = prefs.showNextAlarm,
                            temperatureUnit = prefs.temperatureUnit,
                            weather = state.weather,
                            weatherNeedsPermission = state.weatherNeedsPermission,
                            weatherNeedsManualCity = state.weatherNeedsManualCity,
                            batteryStatus = state.batteryStatus,
                            nextAlarmTriggerMillis = state.nextAlarmTriggerMillis,
                            nextEvent = state.nextEvent,
                            calendarNeedsPermission = state.calendarNeedsPermission,
                            showDefaultHomeBanner = !state.isDefaultHome && !prefs.dismissedHomeBanner,
                            onClockClick = onClockClick,
                            onClockLongClick = onClockLongClick,
                            onDateClick = onDateClick,
                            onWeatherClick = onWeatherClick,
                            onBatteryClick = onBatteryClick,
                            onAlarmClick = onAlarmClick,
                            onEventClick = onEventClick,
                            onRequestCalendarPermission = onRequestCalendarPermission,
                            onSetDefaultHomeClick = onSetDefaultHome,
                            onDismissHomeBanner = onDismissHomeBanner
                        )
                    }

                    item(key = "tablet_media_player") {
                        AnimatedVisibility(
                            visible = showMediaPlayer,
                            enter = fadeIn(tween(220)) + expandVertically(tween(240)),
                            exit = fadeOut(tween(180)) + shrinkVertically(tween(200))
                        ) {
                            val mediaToShow = state.activeMedia ?: lastMedia
                            if (mediaToShow != null) {
                                Column {
                                    Spacer(modifier = Modifier.height(20.dp))
                                    VinylMediaPlayerCard(
                                        media = mediaToShow,
                                        onOpenMediaApp = onOpenMediaApp,
                                        onPrevious = onMediaPrevious,
                                        onPlayPause = onMediaPlayPause,
                                        onNext = onMediaNext,
                                        onSeekTo = onMediaSeekTo,
                                        onDismiss = onDismissMedia,
                                        onSwipingChanged = onSwipingMediaChanged,
                                        showVinyl = prefs.mediaShowVinyl,
                                        spinVinyl = prefs.mediaSpinVinyl,
                                        showProgress = prefs.mediaShowProgress,
                                        showControls = prefs.mediaShowControls,
                                        showArtist = prefs.mediaShowArtist,
                                        modifier = Modifier.widthIn(max = 430.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (showQuickSettings) {
                        item(key = "tablet_quick_settings") {
                            Spacer(modifier = Modifier.height(22.dp))
                            HomeQuickSettingsRow(
                                tiles = prefs.quickSettingTiles,
                                quickSettings = state.quickSettings,
                                onTileClick = onQuickSettingClick,
                                onTileLongClick = onQuickSettingLongClick
                            )
                        }
                    }
                }

                // Right Pane: Clean Favorite Apps list right within thumb reach of the right edge
                LazyColumn(
                    state = rightListState,
                    modifier = Modifier
                        .weight(0.92f)
                        .fillMaxHeight()
                        .nestedScroll(rightSwipeConnection),
                    contentPadding = PaddingValues(top = 28.dp, bottom = 28.dp + navBarBottomDp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.End
                ) {
                    item(key = "tablet_favorites_block") {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 360.dp)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(effectiveRowSpacingDp.dp)
                        ) {
                            if (state.favoriteApps.isEmpty()) {
                                EmptyFavoritesCard(
                                    onOpenFavoritesPicker = onOpenFavoritesPicker
                                )
                            } else if (displayMode == HomeAppDisplayMode.ICONS_ONLY) {
                                HomeIconsOnlyGrid(
                                    apps = state.favoriteApps,
                                    iconCacheKey = prefs.iconCacheKey,
                                    circularIcons = prefs.circularIcons,
                                    getCachedIcon = getCachedIcon,
                                    loadIcon = loadIcon,
                                    onAppClick = onAppClick,
                                    onAppLongClick = onAppLongClick
                                )
                            } else {
                                state.favoriteApps.forEach { app ->
                                    AppRowItem(
                                        app = app,
                                        iconCacheKey = prefs.iconCacheKey,
                                        circularIcons = prefs.circularIcons,
                                        cachedIcon = getCachedIcon(app.key),
                                        loadIcon = loadIcon,
                                        iconSize = prefs.iconSizeDp.dp,
                                        showIcon = displayMode == HomeAppDisplayMode.ICON_AND_TEXT,
                                        compactHitbox = true,
                                        onClickWithBounds = { bounds -> onAppClick(app, bounds) },
                                        onLongClick = { onAppLongClick(app) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val listState = rememberLazyListState()
    val homeSwipeConnection = remember(listState, triggerThresholdPx, onOpenSearch, onExpandNotifications) {
        buildSwipeConnection(listState)
    }

    // Live measured heights (in dp) so Home smartly slides the clock up to fit all favorites before scrolling
    var measuredHeaderDp by remember { mutableFloatStateOf(154f) }
    var measuredMediaDp by remember { mutableFloatStateOf(112f) }
    var measuredBodyDp by remember { mutableFloatStateOf(260f) }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val viewportHeightDp = maxHeight.value
        val mediaContributionDp = if (showMediaPlayer) measuredMediaDp + 2f else 0f
        val contentHeightDp = measuredHeaderDp + mediaContributionDp + measuredBodyDp + navBarBottomDp.value + 20f

        val targetTopDp = HomeLayoutMath.computeAdaptiveTopOffsetDp(
            preferredTopOffsetDp = prefs.homeTopOffsetDp,
            viewportHeightDp = viewportHeightDp,
            contentHeightDp = contentHeightDp,
            minTopOffsetDp = 8f
        )
        val effectiveTopPaddingDp by animateDpAsState(
            targetValue = targetTopDp.dp,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "smart_home_top_padding"
        )

        // Disable Android 12+ stretch overscroll so top/bottom overscroll always reaches homeSwipeConnection
        CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .then(if (layout.isTablet) Modifier.widthIn(max = 560.dp) else Modifier)
                    .fillMaxSize()
                    .nestedScroll(homeSwipeConnection),
                contentPadding = PaddingValues(
                    top = effectiveTopPaddingDp,
                    bottom = 20.dp + navBarBottomDp
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                item(key = "at_a_glance_header") {
                    Column(
                        modifier = Modifier.onSizeChanged { size ->
                            if (size.height > 0) {
                                measuredHeaderDp = with(density) { size.height.toDp().value }
                            }
                        }
                    ) {
                        AtAGlanceHeader(
                            nowMillis = state.nowMillis,
                            use24HourClock = prefs.use24HourClock,
                            clockStyle = prefs.clockStyle,
                            clockScale = prefs.clockScale,
                            clockCentered = prefs.clockCentered,
                            showWeather = prefs.showWeather,
                            showCalendar = prefs.showCalendar,
                            showBattery = prefs.showBattery,
                            showNextAlarm = prefs.showNextAlarm,
                            temperatureUnit = prefs.temperatureUnit,
                            weather = state.weather,
                            weatherNeedsPermission = state.weatherNeedsPermission,
                            weatherNeedsManualCity = state.weatherNeedsManualCity,
                            batteryStatus = state.batteryStatus,
                            nextAlarmTriggerMillis = state.nextAlarmTriggerMillis,
                            nextEvent = state.nextEvent,
                            calendarNeedsPermission = state.calendarNeedsPermission,
                            showDefaultHomeBanner = !state.isDefaultHome && !prefs.dismissedHomeBanner,
                            onClockClick = onClockClick,
                            onClockLongClick = onClockLongClick,
                            onDateClick = onDateClick,
                            onWeatherClick = onWeatherClick,
                            onBatteryClick = onBatteryClick,
                            onAlarmClick = onAlarmClick,
                            onEventClick = onEventClick,
                            onRequestCalendarPermission = onRequestCalendarPermission,
                            onSetDefaultHomeClick = onSetDefaultHome,
                            onDismissHomeBanner = onDismissHomeBanner
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                    }
                }

                // Spinning Vinyl Media Player — swipe left/right to dismiss like a notification
                item(key = "vinyl_media_player") {
                    AnimatedVisibility(
                        visible = showMediaPlayer,
                        enter = fadeIn(tween(220)) + expandVertically(tween(240)),
                        exit = fadeOut(tween(180)) + shrinkVertically(tween(200))
                    ) {
                        val mediaToShow = state.activeMedia ?: lastMedia
                        if (mediaToShow != null) {
                            Column(
                                modifier = Modifier.onSizeChanged { size ->
                                    if (size.height > 0) {
                                        measuredMediaDp = with(density) { size.height.toDp().value }
                                    }
                                }
                            ) {
                                VinylMediaPlayerCard(
                                    media = mediaToShow,
                                    onOpenMediaApp = onOpenMediaApp,
                                    onPrevious = onMediaPrevious,
                                    onPlayPause = onMediaPlayPause,
                                    onNext = onMediaNext,
                                    onSeekTo = onMediaSeekTo,
                                    onDismiss = onDismissMedia,
                                    onSwipingChanged = onSwipingMediaChanged,
                                    showVinyl = prefs.mediaShowVinyl,
                                    spinVinyl = prefs.mediaSpinVinyl,
                                    showProgress = prefs.mediaShowProgress,
                                    showControls = prefs.mediaShowControls,
                                    showArtist = prefs.mediaShowArtist
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                            }
                        }
                    }
                }

                // Favorites (left) + Optional Right-Side Quick Settings Circles (bottom-aligned for 1-thumb reach)
                item(key = "favorites_and_quick_settings") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { size ->
                                if (size.height > 0) {
                                    measuredBodyDp = with(density) { size.height.toDp().value }
                                }
                            },
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(effectiveRowSpacingDp.dp)
                        ) {
                            if (state.favoriteApps.isEmpty()) {
                                EmptyFavoritesCard(
                                    onOpenFavoritesPicker = onOpenFavoritesPicker
                                )
                            } else if (displayMode == HomeAppDisplayMode.ICONS_ONLY) {
                                HomeIconsOnlyGrid(
                                    apps = state.favoriteApps,
                                    iconCacheKey = prefs.iconCacheKey,
                                    circularIcons = prefs.circularIcons,
                                    getCachedIcon = getCachedIcon,
                                    loadIcon = loadIcon,
                                    onAppClick = onAppClick,
                                    onAppLongClick = onAppLongClick
                                )
                            } else {
                                state.favoriteApps.forEach { app ->
                                    AppRowItem(
                                        app = app,
                                        iconCacheKey = prefs.iconCacheKey,
                                        circularIcons = prefs.circularIcons,
                                        cachedIcon = getCachedIcon(app.key),
                                        loadIcon = loadIcon,
                                        iconSize = prefs.iconSizeDp.dp,
                                        showIcon = displayMode == HomeAppDisplayMode.ICON_AND_TEXT,
                                        compactHitbox = true,
                                        onClickWithBounds = { bounds -> onAppClick(app, bounds) },
                                        onLongClick = { onAppLongClick(app) }
                                    )
                                }
                            }
                        }

                        if (showQuickSettings) {
                            Spacer(modifier = Modifier.width(12.dp))
                            HomeQuickSettingsColumn(
                                tiles = prefs.quickSettingTiles,
                                quickSettings = state.quickSettings,
                                onTileClick = onQuickSettingClick,
                                onTileLongClick = onQuickSettingLongClick,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyFavoritesCard(
    onOpenFavoritesPicker: () -> Unit
) {
    val strings = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MnmlColors.FrostedCard)
            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenFavoritesPicker)
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x2BFFFFFF)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MnmlColors.PureWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = strings.addFavorites,
                color = MnmlColors.PureWhite,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = strings.addFavoritesSubtitle,
            color = MnmlColors.MutedWhite,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeIconsOnlyGrid(
    apps: List<AppInfo>,
    iconCacheKey: String,
    circularIcons: Boolean,
    getCachedIcon: (String) -> ImageBitmap?,
    loadIcon: suspend (AppInfo) -> ImageBitmap?,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onAppLongClick: (AppInfo) -> Unit
) {
    // Dedicated spacious 2x4 grid (2 columns × up to 4 rows) of large crisp icons
    val rows = remember(apps) { apps.chunked(2) }
    val tileSize = 76.dp
    val iconSize = 58.dp
    val spacing = 18.dp
    val tileShape = if (circularIcons) CircleShape else RoundedCornerShape(22.dp)

    Column(
        verticalArrangement = Arrangement.spacedBy(spacing),
        modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
    ) {
        rows.forEach { rowApps ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                rowApps.forEach { app ->
                    val interactionSource = remember { MutableInteractionSource() }
                    val isPressed by interactionSource.collectIsPressedAsState()
                    val pressScale by animateFloatAsState(
                        targetValue = if (isPressed) 0.90f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "icon_only_press_${app.key}"
                    )
                    val iconBitmap by produceState(
                        initialValue = getCachedIcon(app.key),
                        key1 = app.key,
                        key2 = iconCacheKey
                    ) {
                        value = getCachedIcon(app.key) ?: loadIcon(app)
                    }
                    var tileBounds by remember(app.key) { mutableStateOf<Rect?>(null) }

                    Box(
                        modifier = Modifier
                            .size(tileSize)
                            .onGloballyPositioned { coords ->
                                val b = coords.boundsInRoot()
                                if (b.width > 0f && b.height > 0f) {
                                    tileBounds = Rect(
                                        b.left.toInt(),
                                        b.top.toInt(),
                                        b.right.toInt(),
                                        b.bottom.toInt()
                                    )
                                }
                            }
                            .graphicsLayer {
                                scaleX = pressScale
                                scaleY = pressScale
                            }
                            .clip(tileShape)
                            .background(Color(0x18FFFFFF))
                            .border(0.75.dp, Color(0x28FFFFFF), tileShape)
                            .combinedClickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onAppClick(app, tileBounds) },
                                onLongClick = { onAppLongClick(app) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = iconBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = app.label,
                                modifier = Modifier
                                    .size(iconSize)
                                    .clip(if (circularIcons) CircleShape else RoundedCornerShape(16.dp))
                            )
                        } else {
                            Text(
                                text = app.sectionLetter.toString(),
                                color = MnmlColors.PureWhite,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinnedHomeShortcutRow(
    icon: ImageVector,
    label: String,
    badge: String?,
    iconSize: Dp,
    circularIcons: Boolean,
    showIcon: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = if (circularIcons) CircleShape else RoundedCornerShape(12.dp)
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .widthIn(min = 156.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
                .padding(start = 4.dp, end = 16.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showIcon) {
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .clip(shape)
                        .background(Color(0xE61A1A1F))
                        .border(0.75.dp, MnmlColors.SubtleBorder, shape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = MnmlColors.PureWhite,
                        modifier = Modifier.size(iconSize * 0.52f)
                    )
                }
                Spacer(modifier = Modifier.width(18.dp))
            }

            Text(
                text = label,
                style = TextStyle(
                    fontFamily = com.mnml.launcher.ui.theme.LocalAppFontFamily.current,
                    color = MnmlColors.PureWhite,
                    fontSize = if (showIcon) 16.sp else 18.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.1.sp,
                    shadow = WallpaperTextShadow
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (badge != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = badge,
                    color = MnmlColors.SoftWhite,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x33FFFFFF))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

private sealed interface AlphabetListItem {
    val key: String

    data class Header(val letter: Char) : AlphabetListItem {
        override val key: String = "header_$letter"
    }

    data class AppRow(val letter: Char, val rowIndex: Int, val apps: List<AppInfo>) : AlphabetListItem {
        override val key: String = "row_${letter}_${rowIndex}_${apps.first().key}"
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlphabetAppsContent(
    sections: List<AlphabetSection>,
    activeLetter: Char?,
    columns: Int,
    navBarBottomDp: Dp,
    iconCacheKey: String,
    circularIcons: Boolean,
    iconSize: Dp,
    showAppIcons: Boolean,
    getCachedIcon: (String) -> ImageBitmap?,
    loadIcon: suspend (AppInfo) -> ImageBitmap?,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onAppLongClick: (AppInfo) -> Unit
) {
    val listState = rememberLazyListState()
    val safeCols = columns.coerceAtLeast(1)

    val flatItems = remember(sections, safeCols) {
        buildList {
            sections.forEach { section ->
                add(AlphabetListItem.Header(section.letter))
                section.apps.chunked(safeCols).forEachIndexed { rowIdx, rowApps ->
                    add(AlphabetListItem.AppRow(section.letter, rowIdx, rowApps))
                }
            }
        }
    }

    val headerIndexByLetter = remember(flatItems) {
        buildMap {
            flatItems.forEachIndexed { index, item ->
                if (item is AlphabetListItem.Header) {
                    put(item.letter, index)
                }
            }
        }
    }

    LaunchedEffect(activeLetter) {
        val letter = activeLetter ?: return@LaunchedEffect
        val targetIndex = headerIndexByLetter[letter] ?: return@LaunchedEffect
        listState.scrollToItem(targetIndex)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 56.dp, bottom = 72.dp + navBarBottomDp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(
            items = flatItems,
            key = { it.key }
        ) { item ->
            when (item) {
                is AlphabetListItem.Header -> {
                    Text(
                        text = item.letter.toString(),
                        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp, start = 6.dp),
                        style = TextStyle(
                            fontFamily = com.mnml.launcher.ui.theme.LocalAppFontFamily.current,
                            color = MnmlColors.PureWhite,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Medium,
                            shadow = WallpaperTextShadow
                        )
                    )
                }

                is AlphabetListItem.AppRow -> {
                    if (safeCols == 1) {
                        val app = item.apps.first()
                        AppRowItem(
                            app = app,
                            iconCacheKey = iconCacheKey,
                            circularIcons = circularIcons,
                            cachedIcon = getCachedIcon(app.key),
                            loadIcon = loadIcon,
                            iconSize = iconSize,
                            showIcon = showAppIcons,
                            onClickWithBounds = { bounds -> onAppClick(app, bounds) },
                            onLongClick = { onAppLongClick(app) },
                            modifier = Modifier.animateItem()
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            item.apps.forEach { app ->
                                AppRowItem(
                                    app = app,
                                    iconCacheKey = iconCacheKey,
                                    circularIcons = circularIcons,
                                    cachedIcon = getCachedIcon(app.key),
                                    loadIcon = loadIcon,
                                    iconSize = iconSize,
                                    showIcon = showAppIcons,
                                    onClickWithBounds = { bounds -> onAppClick(app, bounds) },
                                    onLongClick = { onAppLongClick(app) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(safeCols - item.apps.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}
