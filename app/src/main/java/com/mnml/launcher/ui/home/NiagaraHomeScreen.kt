package com.mnml.launcher.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.mnml.launcher.ui.HomeMode
import com.mnml.launcher.ui.LauncherUiState
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import com.mnml.launcher.ui.theme.WallpaperTextShadow
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NiagaraHomeScreen(
    state: LauncherUiState,
    getCachedIcon: (String) -> ImageBitmap?,
    loadIcon: suspend (AppInfo) -> ImageBitmap?,
    onAppClick: (AppInfo) -> Unit,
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
    onWeatherClick: () -> Unit,
    onEventClick: (CalendarEvent) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenMediaApp: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onSetDefaultHome: () -> Unit,
    onDismissHomeBanner: () -> Unit,
    onScrubbingChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    // 0 = none, 1 = left rail active, 2 = right rail active
    var activeScrubSide by remember { mutableIntStateOf(0) }
    val isScrubbingLocal = activeScrubSide != 0
    val contentAlpha by animateFloatAsState(
        targetValue = if (isScrubbingLocal) 0.58f else 1f,
        animationSpec = tween(durationMillis = 140),
        label = "scrub_content_dim"
    )
    val endPadding = if (state.preferences.hideAlphabetOnHome) 32.dp else 50.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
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
                .padding(start = 30.dp, end = endPadding)
                .graphicsLayer { alpha = contentAlpha }
        ) { mode ->
            when (mode) {
                HomeMode.FAVORITES -> {
                    FavoritesHomeContent(
                        state = state,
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
                        onEventClick = onEventClick,
                        onRequestCalendarPermission = onRequestCalendarPermission,
                        onOpenMediaApp = onOpenMediaApp,
                        onMediaPrevious = onMediaPrevious,
                        onMediaPlayPause = onMediaPlayPause,
                        onMediaNext = onMediaNext,
                        onSetDefaultHome = onSetDefaultHome,
                        onDismissHomeBanner = onDismissHomeBanner
                    )
                }

                HomeMode.ALPHABET -> {
                    AlphabetAppsContent(
                        sections = state.alphabetSections,
                        activeLetter = state.activeLetter,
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
                    .fillMaxHeight(0.64f)
                    .padding(end = 4.dp, bottom = 14.dp)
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
                    .fillMaxHeight(0.64f)
                    .padding(start = 4.dp, bottom = 14.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoritesHomeContent(
    state: LauncherUiState,
    getCachedIcon: (String) -> ImageBitmap?,
    loadIcon: suspend (AppInfo) -> ImageBitmap?,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onOpenNotesPage: (noteId: String?) -> Unit,
    onOpenFavoritesPicker: () -> Unit,
    onOpenSearch: () -> Unit,
    onExpandNotifications: () -> Unit,
    onClockClick: () -> Unit,
    onClockLongClick: () -> Unit,
    onDateClick: () -> Unit,
    onWeatherClick: () -> Unit,
    onEventClick: (CalendarEvent) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenMediaApp: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onSetDefaultHome: () -> Unit,
    onDismissHomeBanner: () -> Unit
) {
    val strings = LocalStrings.current
    val prefs = state.preferences
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val triggerThresholdPx = with(density) { 52.dp.toPx() }
    var lastMedia by remember { mutableStateOf<ActiveMediaState?>(null) }
    if (state.activeMedia != null) {
        lastMedia = state.activeMedia
    }

    val homeSwipeConnection = remember(triggerThresholdPx, onOpenSearch, onExpandNotifications) {
        object : NestedScrollConnection {
            private var overscrollY = 0f
            private var gestureTriggered = false

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (abs(available.y) <= abs(available.x) || available.y == 0f) return Offset.Zero

                if ((overscrollY > 0f && available.y < 0f) || (overscrollY < 0f && available.y > 0f)) {
                    overscrollY = 0f
                    gestureTriggered = false
                }

                overscrollY += available.y

                if (!gestureTriggered) {
                    if (overscrollY > triggerThresholdPx) {
                        gestureTriggered = true
                        onExpandNotifications()
                    } else if (overscrollY < -triggerThresholdPx) {
                        gestureTriggered = true
                        onOpenSearch()
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (!gestureTriggered && abs(available.y) > abs(available.x)) {
                    if (available.y > 900f) {
                        onExpandNotifications()
                    } else if (available.y < -900f) {
                        onOpenSearch()
                    }
                }
                overscrollY = 0f
                gestureTriggered = false
                return Velocity.Zero
            }
        }
    }

    val pinnedNotes = remember(state.notesSnapshot.notes) {
        state.notesSnapshot.notes.filter { it.pinnedToHome }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(homeSwipeConnection),
        contentPadding = PaddingValues(top = prefs.homeTopOffsetDp.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(prefs.appRowSpacingDp.dp)
    ) {
        item(key = "at_a_glance_header") {
            AtAGlanceHeader(
                nowMillis = state.nowMillis,
                use24HourClock = prefs.use24HourClock,
                clockStyle = prefs.clockStyle,
                clockScale = prefs.clockScale,
                clockCentered = prefs.clockCentered,
                showWeather = prefs.showWeather,
                showCalendar = prefs.showCalendar,
                temperatureUnit = prefs.temperatureUnit,
                weather = state.weather,
                weatherNeedsPermission = state.weatherNeedsPermission,
                weatherNeedsManualCity = state.weatherNeedsManualCity,
                nextEvent = state.nextEvent,
                calendarNeedsPermission = state.calendarNeedsPermission,
                showDefaultHomeBanner = !state.isDefaultHome && !prefs.dismissedHomeBanner,
                onClockClick = onClockClick,
                onClockLongClick = onClockLongClick,
                onDateClick = onDateClick,
                onWeatherClick = onWeatherClick,
                onEventClick = onEventClick,
                onRequestCalendarPermission = onRequestCalendarPermission,
                onSetDefaultHomeClick = onSetDefaultHome,
                onDismissHomeBanner = onDismissHomeBanner
            )
            Spacer(modifier = Modifier.height(18.dp))
        }

        // Spinning Vinyl Media Player — appears above Favorites whenever media is active
        item(key = "vinyl_media_player") {
            AnimatedVisibility(
                visible = state.activeMedia != null,
                enter = fadeIn(tween(220)) + expandVertically(tween(240)),
                exit = fadeOut(tween(180)) + shrinkVertically(tween(200))
            ) {
                val mediaToShow = state.activeMedia ?: lastMedia
                if (mediaToShow != null) {
                    Column {
                        VinylMediaPlayerCard(
                            media = mediaToShow,
                            onOpenMediaApp = onOpenMediaApp,
                            onPrevious = onMediaPrevious,
                            onPlayPause = onMediaPlayPause,
                            onNext = onMediaNext
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }
            }
        }

        // Individually pinned notes on Home screen
        items(items = pinnedNotes, key = { "pinned_note_${it.id}" }) { note ->
            val label = note.title.ifBlank { note.content.lineSequence().firstOrNull().orEmpty() }
            PinnedHomeShortcutRow(
                icon = Icons.Rounded.Description,
                label = label,
                badge = null,
                iconSize = prefs.iconSizeDp.dp,
                circularIcons = prefs.circularIcons,
                showIcon = prefs.showAppIcons,
                onClick = { onOpenNotesPage(note.id) },
                modifier = Modifier.animateItem(
                    placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                )
            )
        }

        if (state.favoriteApps.isEmpty() && pinnedNotes.isEmpty()) {
            item(key = "empty_favorites_cta") {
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
        } else {
            items(
                items = state.favoriteApps,
                key = { it.key }
            ) { app ->
                AppRowItem(
                    app = app,
                    iconCacheKey = prefs.iconCacheKey,
                    circularIcons = prefs.circularIcons,
                    cachedIcon = getCachedIcon(app.key),
                    loadIcon = loadIcon,
                    iconSize = prefs.iconSizeDp.dp,
                    showIcon = prefs.showAppIcons,
                    onClick = { onAppClick(app) },
                    onLongClick = { onAppLongClick(app) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(220),
                        placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        fadeOutSpec = tween(180)
                    )
                )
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 9.dp),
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
            modifier = Modifier.weight(1f),
            style = TextStyle(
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

private sealed interface AlphabetListItem {
    val key: String

    data class Header(val letter: Char) : AlphabetListItem {
        override val key: String = "header_$letter"
    }

    data class App(val app: AppInfo) : AlphabetListItem {
        override val key: String = "app_${app.key}"
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlphabetAppsContent(
    sections: List<AlphabetSection>,
    activeLetter: Char?,
    iconCacheKey: String,
    circularIcons: Boolean,
    iconSize: Dp,
    showAppIcons: Boolean,
    getCachedIcon: (String) -> ImageBitmap?,
    loadIcon: suspend (AppInfo) -> ImageBitmap?,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit
) {
    val listState = rememberLazyListState()

    val flatItems = remember(sections) {
        buildList {
            sections.forEach { section ->
                add(AlphabetListItem.Header(section.letter))
                section.apps.forEach { app -> add(AlphabetListItem.App(app)) }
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
        contentPadding = PaddingValues(top = 56.dp, bottom = 72.dp),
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
                            color = MnmlColors.PureWhite,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Medium,
                            shadow = WallpaperTextShadow
                        )
                    )
                }

                is AlphabetListItem.App -> {
                    AppRowItem(
                        app = item.app,
                        iconCacheKey = iconCacheKey,
                        circularIcons = circularIcons,
                        cachedIcon = getCachedIcon(item.app.key),
                        loadIcon = loadIcon,
                        iconSize = iconSize,
                        showIcon = showAppIcons,
                        onClick = { onAppClick(item.app) },
                        onLongClick = { onAppLongClick(item.app) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}
