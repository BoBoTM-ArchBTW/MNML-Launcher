package com.mnml.launcher.ui.settings

import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.mnml.launcher.data.apps.AppInfo
import com.mnml.launcher.data.feedback.FeedbackHelper
import com.mnml.launcher.data.feedback.FeedbackType
import com.mnml.launcher.data.icons.IconStyle
import com.mnml.launcher.data.prefs.AppFont
import com.mnml.launcher.data.prefs.AppLanguage
import com.mnml.launcher.data.prefs.HomeAppDisplayMode
import com.mnml.launcher.data.prefs.TemperatureUnit
import com.mnml.launcher.data.prefs.UpdateChannel
import com.mnml.launcher.data.prefs.WeatherMode
import com.mnml.launcher.data.quicksettings.QuickSettingTile
import com.mnml.launcher.data.search.InAppSearchCatalog
import com.mnml.launcher.data.search.SearchTarget
import com.mnml.launcher.data.update.ReleaseNotesFormatter
import com.mnml.launcher.data.update.UpdateStatus
import com.mnml.launcher.data.wallpaper.BundledWallpaper
import com.mnml.launcher.data.wallpaper.WallpaperCatalog
import com.mnml.launcher.data.wallpaper.WallpaperTarget
import com.mnml.launcher.data.weather.CitySearchResult
import com.mnml.launcher.ui.LauncherUiState
import com.mnml.launcher.ui.home.AppRowItem
import com.mnml.launcher.ui.home.quickSettingIconFor
import com.mnml.launcher.ui.theme.LocalAppFontFamily
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import com.mnml.launcher.ui.theme.fontFamilyFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class SettingsPage {
    MAIN,
    HOME_AND_GESTURES,
    WALLPAPERS,
    ICONS_AND_THEME,
    WEATHER_AND_CALENDAR,
    SYSTEM_AND_UPDATES,
    FEEDBACK
}

/**
 * Pure B&W Minimal Categorized Settings inspired by Nothing OS & MNML Design Spec:
 * - True OLED black canvas (#000000) with crisp monochrome grouped navigation cards
 * - Dedicated sub-pages for Home & Gestures, 20 Curated + Custom Photo Wallpapers,
 *   Icons & Fonts, Weather & Calendar, System & Updates, and GitHub Bug/Feature Report
 */
@Composable
fun SettingsScreen(
    state: LauncherUiState,
    onClose: () -> Unit,
    onOpenDefaultHome: () -> Unit,
    onOpenFavoritesPicker: () -> Unit,
    onOpenSearchTargetsPicker: () -> Unit,
    onOpenQuickSettingsPicker: () -> Unit,
    onSelectWallpaper: (String?) -> Unit,
    onImportCustomWallpaper: (Uri, (String?) -> Unit) -> Unit,
    onApplyWallpaper: (wallpaperId: String, target: WallpaperTarget, onComplete: (Boolean) -> Unit) -> Unit,
    onUnhideApp: (AppInfo) -> Unit,
    onSelectAutoWeather: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onCityQueryChange: (String) -> Unit,
    onSelectCity: (CitySearchResult) -> Unit,
    onRefreshWeather: () -> Unit,
    onTemperatureUnitChange: (TemperatureUnit) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onToggleCalendar: (Long) -> Unit,
    onHomeAppDisplayModeChange: (HomeAppDisplayMode) -> Unit,
    onIconStyleChange: (IconStyle) -> Unit,
    onAppFontChange: (AppFont) -> Unit,
    onAutoMonochromeUnthemedChange: (Boolean) -> Unit,
    onCircularIconsChange: (Boolean) -> Unit,
    onShowQuickSettingsChange: (Boolean) -> Unit,
    onHideAlphabetChange: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onUpdateChannelChange: (UpdateChannel) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onReplayOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val prefs = state.preferences
    var currentPage by remember { mutableStateOf(SettingsPage.MAIN) }

    BackHandler(enabled = currentPage != SettingsPage.MAIN) {
        currentPage = SettingsPage.MAIN
    }

    val pageTitle = when (currentPage) {
        SettingsPage.MAIN -> strings.settingsTitle
        SettingsPage.HOME_AND_GESTURES -> strings.homeAndGesturesTitle
        SettingsPage.WALLPAPERS -> strings.wallpapersTitle
        SettingsPage.ICONS_AND_THEME -> strings.iconsAndStyleTitle
        SettingsPage.WEATHER_AND_CALENDAR -> strings.weatherAndCalendarTitle
        SettingsPage.SYSTEM_AND_UPDATES -> strings.languageAndUpdatesTitle
        SettingsPage.FEEDBACK -> if (strings.isCzech) "Chyba nebo nápad" else "Bug & Feature Report"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MnmlColors.OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Unified B&W Minimal Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (currentPage == SettingsPage.MAIN) 22.dp else 10.dp,
                    end = 12.dp,
                    top = 14.dp,
                    bottom = 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (currentPage != SettingsPage.MAIN) {
                IconButton(onClick = { currentPage = SettingsPage.MAIN }) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = MnmlColors.PureWhite
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
            }
            Text(
                text = pageTitle,
                color = MnmlColors.PureWhite,
                fontSize = if (currentPage == SettingsPage.MAIN) 26.sp else 21.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = strings.done,
                    tint = MnmlColors.SoftWhite
                )
            }
        }

        AnimatedContent(
            targetState = currentPage,
            transitionSpec = {
                if (targetState != SettingsPage.MAIN) {
                    (fadeIn(tween(180)) + slideInHorizontally(tween(200)) { it / 10 }) togetherWith
                        (fadeOut(tween(130)) + slideOutHorizontally(tween(160)) { -it / 16 })
                } else {
                    (fadeIn(tween(180)) + slideInHorizontally(tween(200)) { -it / 10 }) togetherWith
                        (fadeOut(tween(130)) + slideOutHorizontally(tween(160)) { it / 16 })
                }
            },
            label = "settings_subpage",
            modifier = Modifier.fillMaxSize()
        ) { page ->
            when (page) {
                SettingsPage.MAIN -> MainSettingsPage(
                    state = state,
                    onOpenDefaultHome = onOpenDefaultHome,
                    onOpenFavoritesPicker = onOpenFavoritesPicker,
                    onOpenSearchTargetsPicker = onOpenSearchTargetsPicker,
                    onNavigate = { currentPage = it }
                )

                SettingsPage.HOME_AND_GESTURES -> HomeAndGesturesPage(
                    state = state,
                    onOpenFavoritesPicker = onOpenFavoritesPicker,
                    onOpenSearchTargetsPicker = onOpenSearchTargetsPicker,
                    onOpenQuickSettingsPicker = onOpenQuickSettingsPicker,
                    onShowQuickSettingsChange = onShowQuickSettingsChange,
                    onHideAlphabetChange = onHideAlphabetChange,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onOpenNotificationListenerSettings = onOpenNotificationListenerSettings,
                    onUnhideApp = onUnhideApp
                )

                SettingsPage.WALLPAPERS -> WallpapersPage(
                    selectedWallpaperId = prefs.selectedWallpaperId,
                    onSelectSystemWallpaper = { onSelectWallpaper(null) },
                    onImportCustomWallpaper = onImportCustomWallpaper,
                    onApplyWallpaper = onApplyWallpaper
                )

                SettingsPage.ICONS_AND_THEME -> IconsAndThemePage(
                    state = state,
                    onHomeAppDisplayModeChange = onHomeAppDisplayModeChange,
                    onIconStyleChange = onIconStyleChange,
                    onAppFontChange = onAppFontChange,
                    onAutoMonochromeUnthemedChange = onAutoMonochromeUnthemedChange,
                    onCircularIconsChange = onCircularIconsChange
                )

                SettingsPage.WEATHER_AND_CALENDAR -> WeatherAndCalendarPage(
                    state = state,
                    onSelectAutoWeather = onSelectAutoWeather,
                    onRequestLocationPermission = onRequestLocationPermission,
                    onCityQueryChange = onCityQueryChange,
                    onSelectCity = onSelectCity,
                    onRefreshWeather = onRefreshWeather,
                    onTemperatureUnitChange = onTemperatureUnitChange,
                    onRequestCalendarPermission = onRequestCalendarPermission,
                    onToggleCalendar = onToggleCalendar
                )

                SettingsPage.SYSTEM_AND_UPDATES -> SystemAndUpdatesPage(
                    state = state,
                    onLanguageChange = onLanguageChange,
                    onUpdateChannelChange = onUpdateChannelChange,
                    onCheckForUpdates = onCheckForUpdates,
                    onDownloadUpdate = onDownloadUpdate,
                    onInstallUpdate = onInstallUpdate,
                    onReplayOnboarding = onReplayOnboarding
                )

                SettingsPage.FEEDBACK -> FeedbackPage(
                    currentVersionName = state.currentVersionName
                )
            }
        }
    }
}

@Composable
private fun MainSettingsPage(
    state: LauncherUiState,
    onOpenDefaultHome: () -> Unit,
    onOpenFavoritesPicker: () -> Unit,
    onOpenSearchTargetsPicker: () -> Unit,
    onNavigate: (SettingsPage) -> Unit
) {
    val strings = LocalStrings.current
    val prefs = state.preferences

    val activeSearchCount = remember(state.allApps, prefs.inAppSearchOrder, prefs.hasCustomInAppSearch) {
        InAppSearchCatalog.resolveConfiguredTargets(
            allApps = state.allApps,
            customOrder = prefs.inAppSearchOrder,
            hasCustomConfig = prefs.hasCustomInAppSearch
        ).size
    }

    val iconBaseSubtitle = when (val style = prefs.iconStyle) {
        IconStyle.Monochrome -> strings.iconStyleMonochrome
        IconStyle.System -> strings.iconStyleSystem
        is IconStyle.IconPack -> state.installedIconPacks
            .firstOrNull { it.packageName == style.packageName }?.label ?: style.packageName
    }
    val iconSubtitle = if (prefs.appFont != AppFont.SYSTEM) {
        "$iconBaseSubtitle · ${prefs.appFont.displayName}"
    } else {
        iconBaseSubtitle
    }

    val wallpaperSubtitle = when {
        WallpaperCatalog.isCustomWallpaper(prefs.selectedWallpaperId) ->
            if (strings.isCzech) "Vlastní fotka" else "Custom photo"
        else -> WallpaperCatalog.findById(prefs.selectedWallpaperId)?.let {
            "MNML #${it.displayNumber}"
        } ?: strings.systemWallpaperLabel
    }

    val weatherSubtitle = buildString {
        append("Open-Meteo")
        state.weather?.let { w ->
            val loc = w.locationLabel.ifBlank { "GPS" }
            append(" · $loc · ${w.formattedTemperature(prefs.temperatureUnit)}")
        }
    }

    val channelName = if (prefs.updateChannel == UpdateChannel.BETA) strings.channelBeta else strings.channelStable
    val systemSubtitle = "v${state.currentVersionName} · $channelName"
    val hasUpdateBadge = state.updateStatus is UpdateStatus.Available || state.updateStatus is UpdateStatus.ReadyToInstall

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        if (!state.isDefaultHome) {
            item {
                SettingsGroupCard {
                    SettingsNavRow(
                        icon = Icons.Rounded.Home,
                        title = strings.defaultHomeSection,
                        subtitle = strings.defaultHomeInactive,
                        onClick = onOpenDefaultHome
                    )
                }
            }
        }

        // Section 1: Home & Apps
        item {
            SettingsSectionLabel(strings.settingsSectionHome)
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard {
                SettingsNavRow(
                    icon = Icons.Rounded.Star,
                    title = strings.favoritesSection,
                    subtitle = "${state.favoriteApps.size}/${com.mnml.launcher.data.apps.AppListLogic.MAX_FAVORITES}",
                    onClick = onOpenFavoritesPicker
                )
                GroupDivider()
                SettingsNavRow(
                    icon = Icons.Rounded.Search,
                    title = strings.searchAppsSection,
                    subtitle = "$activeSearchCount",
                    onClick = onOpenSearchTargetsPicker
                )
                GroupDivider()
                SettingsNavRow(
                    icon = Icons.Rounded.Home,
                    title = strings.homeAndGesturesTitle,
                    subtitle = if (state.isAccessibilityLockEnabled) {
                        strings.doubleTapLockEnabled
                    } else {
                        strings.hideAlphabetLabel
                    },
                    onClick = { onNavigate(SettingsPage.HOME_AND_GESTURES) }
                )
            }
        }

        // Section 2: Customisation (Wallpapers + Icons & Fonts)
        item {
            SettingsSectionLabel(strings.settingsSectionCustomisation)
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard {
                SettingsNavRow(
                    icon = Icons.Rounded.Wallpaper,
                    title = strings.wallpapersTitle,
                    subtitle = wallpaperSubtitle,
                    onClick = { onNavigate(SettingsPage.WALLPAPERS) }
                )
                GroupDivider()
                SettingsNavRow(
                    icon = Icons.Rounded.Palette,
                    title = strings.iconsAndStyleTitle,
                    subtitle = iconSubtitle,
                    onClick = { onNavigate(SettingsPage.ICONS_AND_THEME) }
                )
            }
        }

        // Section 3: Weather & Calendar
        item {
            SettingsSectionLabel(strings.settingsSectionData)
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard {
                SettingsNavRow(
                    icon = Icons.Rounded.WbSunny,
                    title = strings.weatherAndCalendarTitle,
                    subtitle = weatherSubtitle,
                    onClick = { onNavigate(SettingsPage.WEATHER_AND_CALENDAR) }
                )
            }
        }

        // Section 4: System, Updates & GitHub Feedback
        item {
            SettingsSectionLabel(strings.settingsSectionSystem)
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard {
                SettingsNavRow(
                    icon = Icons.Rounded.SystemUpdate,
                    title = strings.languageAndUpdatesTitle,
                    subtitle = systemSubtitle,
                    showDotBadge = hasUpdateBadge,
                    onClick = { onNavigate(SettingsPage.SYSTEM_AND_UPDATES) }
                )
                GroupDivider()
                SettingsNavRow(
                    icon = Icons.Rounded.BugReport,
                    title = if (strings.isCzech) "Nahlásit chybu / Nápad" else "Bug & Feature Report",
                    subtitle = "GitHub Issues",
                    onClick = { onNavigate(SettingsPage.FEEDBACK) }
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun HomeAndGesturesPage(
    state: LauncherUiState,
    onOpenFavoritesPicker: () -> Unit,
    onOpenSearchTargetsPicker: () -> Unit,
    onOpenQuickSettingsPicker: () -> Unit,
    onShowQuickSettingsChange: (Boolean) -> Unit,
    onHideAlphabetChange: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onUnhideApp: (AppInfo) -> Unit
) {
    val strings = LocalStrings.current
    val prefs = state.preferences

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            SettingsSectionLabel(if (strings.isCzech) "Rychlé nastavení na ploše" else "Home Quick Settings")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    ToggleRow(
                        label = if (strings.isCzech) "Zobrazit kruhy rychlého nastavení" else "Show right-side Quick Settings",
                        checked = prefs.showQuickSettingsOnHome,
                        onCheckedChange = onShowQuickSettingsChange
                    )
                }
                if (prefs.showQuickSettingsOnHome) {
                    GroupDivider()
                    SettingsNavRow(
                        icon = Icons.Rounded.Tune,
                        title = if (strings.isCzech) "Upravit tlačítka rychlého nastavení" else "Customize Quick Settings",
                        subtitle = "${prefs.quickSettingTiles.size}/${QuickSettingTile.MAX_TILES}",
                        onClick = onOpenQuickSettingsPicker
                    )
                }
            }
        }

        item {
            SettingsSectionLabel(strings.homeAndGesturesTitle)
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    ToggleRow(
                        label = strings.hideAlphabetLabel,
                        checked = prefs.hideAlphabetOnHome,
                        onCheckedChange = onHideAlphabetChange
                    )
                }
                GroupDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAccessibilitySettings)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = strings.doubleTapLockLabel,
                        color = MnmlColors.PureWhite,
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (state.isAccessibilityLockEnabled) {
                            strings.doubleTapLockEnabled
                        } else {
                            strings.doubleTapLockEnableHint
                        },
                        color = if (state.isAccessibilityLockEnabled) MnmlColors.BatteryGood else MnmlColors.MutedWhite,
                        fontSize = 12.5.sp
                    )
                }
                GroupDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenNotificationListenerSettings)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = strings.mediaPlayerLabel,
                        color = MnmlColors.PureWhite,
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (state.isMediaListenerEnabled) {
                            strings.mediaPlayerEnabled
                        } else {
                            strings.mediaPlayerEnableHint
                        },
                        color = if (state.isMediaListenerEnabled) MnmlColors.BatteryGood else MnmlColors.MutedWhite,
                        fontSize = 12.5.sp
                    )
                }
            }
        }

        item {
            SettingsSectionLabel(strings.favoritesSection)
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard {
                SettingsNavRow(
                    icon = Icons.Rounded.Star,
                    title = strings.manageFavorites,
                    subtitle = "${state.favoriteApps.size}/${com.mnml.launcher.data.apps.AppListLogic.MAX_FAVORITES}",
                    onClick = onOpenFavoritesPicker
                )
                GroupDivider()
                SettingsNavRow(
                    icon = Icons.Rounded.Search,
                    title = strings.manageSearchApps,
                    subtitle = null,
                    onClick = onOpenSearchTargetsPicker
                )
            }
        }

        if (state.hiddenApps.isNotEmpty()) {
            item {
                SettingsSectionLabel(strings.hiddenAppsSection)
                Spacer(modifier = Modifier.height(8.dp))
                SettingsGroupCard {
                    state.hiddenApps.forEachIndexed { idx, app ->
                        if (idx > 0) GroupDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = app.label,
                                color = MnmlColors.PureWhite,
                                fontSize = 15.sp
                            )
                            Text(
                                text = strings.unhide,
                                color = MnmlColors.OnLight,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MnmlColors.PureWhite)
                                    .clickable { onUnhideApp(app) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpapersPage(
    selectedWallpaperId: String?,
    onSelectSystemWallpaper: () -> Unit,
    onImportCustomWallpaper: (Uri, (String?) -> Unit) -> Unit,
    onApplyWallpaper: (wallpaperId: String, target: WallpaperTarget, onComplete: (Boolean) -> Unit) -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val rows = remember { WallpaperCatalog.ALL.chunked(3) }

    var pendingWallpaperId by remember { mutableStateOf<String?>(null) }
    var pendingWallpaperLabel by remember { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }
    var isApplying by remember { mutableStateOf(false) }

    val customThumb by produceState(
        initialValue = null as ImageBitmap?,
        key1 = selectedWallpaperId
    ) {
        value = if (WallpaperCatalog.isCustomWallpaper(selectedWallpaperId)) {
            WallpaperCatalog.loadCustomThumbnail(context, selectedWallpaperId)
        } else {
            null
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isImporting = true
            onImportCustomWallpaper(uri) { importedId ->
                isImporting = false
                if (importedId != null) {
                    pendingWallpaperId = importedId
                    pendingWallpaperLabel = if (strings.isCzech) "Vlastní fotka" else "Custom photo"
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // System Wallpaper + Custom Photo Picker card
        item {
            val isSystemSelected = selectedWallpaperId == null
            val isCustomSelected = WallpaperCatalog.isCustomWallpaper(selectedWallpaperId)
            SettingsGroupCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectSystemWallpaper() }
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        tint = MnmlColors.PureWhite,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = strings.systemWallpaperLabel,
                        color = MnmlColors.PureWhite,
                        fontSize = 15.sp,
                        fontWeight = if (isSystemSelected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSystemSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MnmlColors.PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                GroupDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isImporting) {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val cThumb = customThumb
                    if (cThumb != null) {
                        Image(
                            bitmap = cThumb,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(7.dp))
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = MnmlColors.PureWhite,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (strings.isCzech) "Vybrat vlastní tapetu z fotek" else "Choose photo from gallery",
                            color = MnmlColors.PureWhite,
                            fontSize = 15.sp,
                            fontWeight = if (isCustomSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                        Text(
                            text = if (strings.isCzech) "Domovská i zamykací obrazovka" else "Apply to Home or Lock screen",
                            color = MnmlColors.MutedWhite,
                            fontSize = 12.sp
                        )
                    }
                    if (isImporting) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MnmlColors.PureWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    } else if (isCustomSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MnmlColors.PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MnmlColors.MutedWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        item {
            SettingsSectionLabel("${strings.mnmlWallpapersLabel} (${WallpaperCatalog.ALL.size})")
        }

        items(items = rows, key = { it.first().id }) { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { wp ->
                    WallpaperThumbTile(
                        wallpaper = wp,
                        selected = selectedWallpaperId == wp.id,
                        onClick = {
                            pendingWallpaperId = wp.id
                            pendingWallpaperLabel = "#${wp.displayNumber}"
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }

    val targetWpId = pendingWallpaperId
    if (targetWpId != null) {
        val previewBmp by produceState(
            initialValue = WallpaperCatalog.getCachedThumbnail(targetWpId),
            key1 = targetWpId
        ) {
            value = if (WallpaperCatalog.isCustomWallpaper(targetWpId)) {
                WallpaperCatalog.loadCustomThumbnail(context, targetWpId)
            } else {
                WallpaperCatalog.findById(targetWpId)?.let { WallpaperCatalog.loadThumbnail(context, it) }
            }
        }

        androidx.compose.ui.window.Dialog(
            onDismissRequest = { if (!isApplying) pendingWallpaperId = null }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MnmlColors.CardSurface)
                    .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(24.dp))
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${strings.applyWallpaperTitle} · $pendingWallpaperLabel",
                    color = MnmlColors.PureWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .width(116.dp)
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MnmlColors.ElevatedSurface)
                        .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(16.dp))
                ) {
                    val bmp = previewBmp
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (isApplying) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MnmlColors.PureWhite,
                        modifier = Modifier
                            .padding(vertical = 18.dp)
                            .size(24.dp)
                    )
                } else {
                    fun triggerApply(target: WallpaperTarget) {
                        isApplying = true
                        onApplyWallpaper(targetWpId, target) { success ->
                            isApplying = false
                            pendingWallpaperId = null
                            if (success) {
                                android.widget.Toast.makeText(
                                    context,
                                    strings.wallpaperApplied,
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }

                    SegmentedChip(
                        label = strings.applyHomeAndLock,
                        selected = true,
                        onClick = { triggerApply(WallpaperTarget.HOME_AND_LOCK) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SegmentedChip(
                        label = strings.applyHomeOnly,
                        selected = false,
                        onClick = { triggerApply(WallpaperTarget.HOME_ONLY) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SegmentedChip(
                        label = strings.applyLockScreen,
                        selected = false,
                        onClick = { triggerApply(WallpaperTarget.LOCK_SCREEN) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.dismiss,
                        color = MnmlColors.MutedWhite,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { pendingWallpaperId = null }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WallpaperThumbTile(
    wallpaper: BundledWallpaper,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val thumb by produceState(
        initialValue = WallpaperCatalog.getCachedThumbnail(wallpaper.id),
        key1 = wallpaper.id
    ) {
        if (value == null) {
            value = WallpaperCatalog.loadThumbnail(context, wallpaper)
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(9f / 16f)
            .clip(RoundedCornerShape(16.dp))
            .background(MnmlColors.CardSurface)
            .border(
                width = if (selected) 2.2.dp else 0.75.dp,
                color = if (selected) MnmlColors.PureWhite else MnmlColors.SubtleBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
    ) {
        val bmp = thumb
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "Wallpaper ${wallpaper.displayNumber}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Subtle number pill bottom-left
        Text(
            text = wallpaper.displayNumber,
            color = MnmlColors.PureWhite,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(7.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0x99000000))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )

        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MnmlColors.PureWhite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MnmlColors.OnLight,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun IconsAndThemePage(
    state: LauncherUiState,
    onHomeAppDisplayModeChange: (HomeAppDisplayMode) -> Unit,
    onIconStyleChange: (IconStyle) -> Unit,
    onAppFontChange: (AppFont) -> Unit,
    onAutoMonochromeUnthemedChange: (Boolean) -> Unit,
    onCircularIconsChange: (Boolean) -> Unit
) {
    val strings = LocalStrings.current
    val prefs = state.preferences

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Home Screen App Display Mode (Icons + Text / Text Only / Icons Only)
        item {
            SettingsSectionLabel(if (strings.isCzech) "Zobrazení aplikací na ploše" else "Home app display")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard(padding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SegmentedChip(
                        label = if (strings.isCzech) "Ikony + text" else "Icons + Text",
                        selected = prefs.homeAppDisplayMode == HomeAppDisplayMode.ICON_AND_TEXT,
                        onClick = { onHomeAppDisplayModeChange(HomeAppDisplayMode.ICON_AND_TEXT) },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentedChip(
                        label = if (strings.isCzech) "Jen text" else "Text only",
                        selected = prefs.homeAppDisplayMode == HomeAppDisplayMode.TEXT_ONLY,
                        onClick = { onHomeAppDisplayModeChange(HomeAppDisplayMode.TEXT_ONLY) },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentedChip(
                        label = if (strings.isCzech) "Jen ikony" else "Icons only",
                        selected = prefs.homeAppDisplayMode == HomeAppDisplayMode.ICONS_ONLY,
                        onClick = { onHomeAppDisplayModeChange(HomeAppDisplayMode.ICONS_ONLY) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = when (prefs.homeAppDisplayMode) {
                        HomeAppDisplayMode.ICON_AND_TEXT -> if (strings.isCzech) {
                            "Klasický čistý seznam ikon s názvy aplikací."
                        } else {
                            "Classic minimalist list with icons and app names."
                        }
                        HomeAppDisplayMode.TEXT_ONLY -> if (strings.isCzech) {
                            "Pouze čistá typografie s většími rozestupy mezi aplikacemi."
                        } else {
                            "Pure typography with generous vertical spacing."
                        }
                        HomeAppDisplayMode.ICONS_ONLY -> if (strings.isCzech) {
                            "Přehledná mřížka větších ikon bez popisků."
                        } else {
                            "Clean arranged grid of larger icons with no labels."
                        }
                    },
                    color = MnmlColors.MutedWhite,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }

        // Typography / Font Picker with live preview in each font family
        item {
            SettingsSectionLabel(if (strings.isCzech) "Písmo" else "Typography")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard(padding = 12.dp) {
                AppFont.entries.forEachIndexed { idx, font ->
                    if (idx > 0) Spacer(modifier = Modifier.height(6.dp))
                    val selected = prefs.appFont == font
                    val previewFamily = remember(font) { fontFamilyFor(font) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Color(0x1EFFFFFF) else MnmlColors.ElevatedSurface)
                            .border(
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) Color(0x44FFFFFF) else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onAppFontChange(font) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (font == AppFont.SYSTEM && strings.isCzech) "Systémové" else font.displayName,
                                fontFamily = previewFamily,
                                color = MnmlColors.PureWhite,
                                fontSize = 15.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Text(
                                text = "12:34 · Abc Příliš žluťoučký",
                                fontFamily = previewFamily,
                                color = MnmlColors.MutedWhite,
                                fontSize = 12.sp
                            )
                        }
                        if (selected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MnmlColors.PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionLabel(strings.iconsSection)
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard(padding = 12.dp) {
                IconOptionRow(
                    title = strings.iconStyleMonochrome,
                    subtitle = strings.iconStyleMonochromeDesc,
                    selected = prefs.iconStyle is IconStyle.Monochrome,
                    onClick = { onIconStyleChange(IconStyle.Monochrome) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                IconOptionRow(
                    title = strings.iconStyleSystem,
                    subtitle = null,
                    selected = prefs.iconStyle is IconStyle.System,
                    onClick = { onIconStyleChange(IconStyle.System) }
                )

                if (state.installedIconPacks.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MnmlColors.Divider)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = strings.installedIconPacksLabel.uppercase(),
                        color = MnmlColors.MutedWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.7.sp,
                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                    )
                    state.installedIconPacks.forEach { pack ->
                        val selected = prefs.iconStyle == IconStyle.IconPack(pack.packageName)
                        IconOptionRow(
                            title = pack.label,
                            subtitle = null,
                            selected = selected,
                            onClick = { onIconStyleChange(IconStyle.IconPack(pack.packageName)) }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }

        item {
            SettingsSectionLabel(strings.appearanceSection)
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    ToggleRow(
                        label = strings.circularIconsLabel,
                        checked = prefs.circularIcons,
                        onCheckedChange = onCircularIconsChange
                    )
                }
                if (prefs.iconStyle is IconStyle.IconPack) {
                    GroupDivider()
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        ToggleRow(
                            label = strings.autoMonochromeUnthemed,
                            checked = prefs.autoMonochromeUnthemed,
                            onCheckedChange = onAutoMonochromeUnthemedChange
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun WeatherAndCalendarPage(
    state: LauncherUiState,
    onSelectAutoWeather: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onCityQueryChange: (String) -> Unit,
    onSelectCity: (CitySearchResult) -> Unit,
    onRefreshWeather: () -> Unit,
    onTemperatureUnitChange: (TemperatureUnit) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onToggleCalendar: (Long) -> Unit
) {
    val strings = LocalStrings.current
    val prefs = state.preferences

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Weather (Open-Meteo) — Location, City search, Refresh & Units
        item {
            SettingsSectionLabel("${strings.weatherSection} · Open-Meteo")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard(padding = 14.dp) {
                state.weather?.let { w ->
                    val updatedTime = Instant.ofEpochMilli(w.updatedAtMillis)
                        .atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("HH:mm"))
                    val loc = w.locationLabel.ifBlank { "GPS" }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$loc · ${w.formattedTemperature(prefs.temperatureUnit)} ($updatedTime)",
                            color = MnmlColors.SoftWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MnmlColors.ElevatedSurface)
                                .clickable(onClick = onRefreshWeather),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = strings.refreshNow,
                                tint = MnmlColors.SoftWhite,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                state.weatherErrorMessage?.let { err ->
                    Text(
                        text = err,
                        color = MnmlColors.BatteryLow,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SegmentedChip(
                        label = strings.weatherAutoGps,
                        selected = prefs.weatherMode == WeatherMode.AUTO_GPS,
                        onClick = {
                            onSelectAutoWeather()
                            onRequestLocationPermission()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentedChip(
                        label = strings.weatherManualCity,
                        selected = prefs.weatherMode == WeatherMode.MANUAL_CITY,
                        onClick = {
                            if (prefs.manualCityName.isNotBlank() && prefs.manualLat != null && prefs.manualLon != null) {
                                onSelectCity(
                                    CitySearchResult(
                                        name = prefs.manualCityName,
                                        admin1 = null,
                                        country = null,
                                        latitude = prefs.manualLat,
                                        longitude = prefs.manualLon
                                    )
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MnmlColors.ElevatedSurface)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (state.citySearchQuery.isEmpty()) {
                            Text(
                                text = prefs.manualCityName.ifBlank { strings.searchCityHint },
                                color = if (prefs.manualCityName.isNotBlank()) MnmlColors.SoftWhite else MnmlColors.MutedWhite,
                                fontSize = 14.sp
                            )
                        }
                        BasicTextField(
                            value = state.citySearchQuery,
                            onValueChange = onCityQueryChange,
                            singleLine = true,
                            cursorBrush = SolidColor(MnmlColors.PureWhite),
                            textStyle = TextStyle(color = MnmlColors.PureWhite, fontSize = 14.sp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (state.isCitySearching) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MnmlColors.PureWhite,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (state.citySearchResults.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MnmlColors.ElevatedSurface)
                    ) {
                        state.citySearchResults.forEach { city ->
                            Text(
                                text = city.displayName,
                                color = MnmlColors.PureWhite,
                                fontSize = 14.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectCity(city) }
                                    .padding(horizontal = 14.dp, vertical = 11.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MnmlColors.Divider)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.temperatureUnit,
                        color = MnmlColors.SoftWhite,
                        fontSize = 14.5.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SegmentedChip(
                            label = "°C",
                            selected = prefs.temperatureUnit == TemperatureUnit.CELSIUS,
                            onClick = { onTemperatureUnitChange(TemperatureUnit.CELSIUS) }
                        )
                        SegmentedChip(
                            label = "°F",
                            selected = prefs.temperatureUnit == TemperatureUnit.FAHRENHEIT,
                            onClick = { onTemperatureUnitChange(TemperatureUnit.FAHRENHEIT) }
                        )
                    }
                }
            }
        }

        // Calendars
        item {
            SettingsSectionLabel(strings.calendarSection)
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard(padding = 14.dp) {
                if (state.calendarNeedsPermission) {
                    SegmentedChip(
                        label = strings.grantCalendarPermission,
                        selected = true,
                        onClick = onRequestCalendarPermission,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = strings.allCalendarsHint,
                        color = MnmlColors.MutedWhite,
                        fontSize = 12.5.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    state.availableCalendars.forEach { cal ->
                        val checked = cal.id in prefs.selectedCalendarIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onToggleCalendar(cal.id) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onToggleCalendar(cal.id) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = MnmlColors.PureWhite,
                                    checkmarkColor = MnmlColors.OnLight,
                                    uncheckedColor = MnmlColors.MutedWhite
                                )
                            )
                            Column {
                                Text(
                                    text = cal.displayName,
                                    color = MnmlColors.PureWhite,
                                    fontSize = 14.sp
                                )
                                if (cal.accountName.isNotBlank() && cal.accountName != cal.displayName) {
                                    Text(
                                        text = cal.accountName,
                                        color = MnmlColors.MutedWhite,
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SystemAndUpdatesPage(
    state: LauncherUiState,
    onLanguageChange: (AppLanguage) -> Unit,
    onUpdateChannelChange: (UpdateChannel) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onReplayOnboarding: () -> Unit
) {
    val strings = LocalStrings.current
    val prefs = state.preferences

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Language
        item {
            SettingsSectionLabel(strings.languageLabel)
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard(padding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SegmentedChip(
                        label = "English",
                        selected = prefs.language == AppLanguage.ENGLISH,
                        onClick = { onLanguageChange(AppLanguage.ENGLISH) },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentedChip(
                        label = "Čeština",
                        selected = prefs.language == AppLanguage.CZECH,
                        onClick = { onLanguageChange(AppLanguage.CZECH) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Updates & Release Channel
        item {
            SettingsSectionLabel(strings.updatesSection)
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard(padding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.currentVersionLabel,
                        color = MnmlColors.SoftWhite,
                        fontSize = 14.5.sp
                    )
                    Text(
                        text = "v${state.currentVersionName}",
                        color = MnmlColors.PureWhite,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MnmlColors.Divider)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.updateChannelLabel,
                        color = MnmlColors.SoftWhite,
                        fontSize = 14.5.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SegmentedChip(
                            label = strings.channelStable,
                            selected = prefs.updateChannel == UpdateChannel.STABLE,
                            onClick = { onUpdateChannelChange(UpdateChannel.STABLE) }
                        )
                        SegmentedChip(
                            label = strings.channelBeta,
                            selected = prefs.updateChannel == UpdateChannel.BETA,
                            onClick = { onUpdateChannelChange(UpdateChannel.BETA) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                when (val status = state.updateStatus) {
                    UpdateStatus.Idle -> {
                        SegmentedChip(
                            label = strings.checkForUpdates,
                            selected = false,
                            onClick = onCheckForUpdates,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    UpdateStatus.Checking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MnmlColors.PureWhite,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = strings.checkingUpdates,
                                color = MnmlColors.MutedWhite,
                                fontSize = 13.5.sp
                            )
                        }
                    }

                    UpdateStatus.UpToDate -> {
                        Text(
                            text = strings.upToDate,
                            color = MnmlColors.BatteryGood,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SegmentedChip(
                            label = strings.checkForUpdates,
                            selected = false,
                            onClick = onCheckForUpdates,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    is UpdateStatus.Available -> {
                        val localizedNotes = remember(status.release.releaseNotes, strings.isCzech) {
                            ReleaseNotesFormatter.formatForLanguage(
                                rawBody = status.release.releaseNotes,
                                isCzech = strings.isCzech
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${strings.updateAvailable}: ${status.release.tagName}",
                                color = MnmlColors.PureWhite,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (status.release.isPrerelease) {
                                Text(
                                    text = "BETA",
                                    color = MnmlColors.OnLight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MnmlColors.PureWhite)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (localizedNotes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = localizedNotes,
                                color = MnmlColors.SoftWhite,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MnmlColors.ElevatedSurface)
                                    .padding(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        SegmentedChip(
                            label = strings.downloadAndUpdate,
                            selected = true,
                            onClick = onDownloadUpdate,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    is UpdateStatus.Downloading -> {
                        val mbDown = status.downloadedBytes / (1024f * 1024f)
                        val mbTotal = status.totalBytes / (1024f * 1024f)
                        val sizeLabel = if (status.totalBytes > 0L) {
                            String.format(Locale.US, "%.1f / %.1f MB", mbDown, mbTotal)
                        } else {
                            String.format(Locale.US, "%.1f MB", mbDown)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${strings.downloadingUpdate} ${status.release.tagName}",
                                color = MnmlColors.PureWhite,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${status.percent}% · $sizeLabel",
                                color = MnmlColors.MutedWhite,
                                fontSize = 12.5.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (status.totalBytes > 0L) {
                            LinearProgressIndicator(
                                progress = { status.progress },
                                color = MnmlColors.PureWhite,
                                trackColor = MnmlColors.ElevatedSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        } else {
                            LinearProgressIndicator(
                                color = MnmlColors.PureWhite,
                                trackColor = MnmlColors.ElevatedSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }

                    is UpdateStatus.ReadyToInstall -> {
                        Text(
                            text = "${status.release.tagName} · ${status.release.apkFileName}",
                            color = MnmlColors.BatteryGood,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (status.needsInstallPermission) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.grantInstallPermission,
                                color = MnmlColors.BatteryMedium,
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        SegmentedChip(
                            label = strings.installUpdate,
                            selected = true,
                            onClick = onInstallUpdate,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    is UpdateStatus.Error -> {
                        Text(
                            text = status.message,
                            color = MnmlColors.BatteryLow,
                            fontSize = 12.5.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SegmentedChip(
                            label = strings.checkForUpdates,
                            selected = false,
                            onClick = onCheckForUpdates,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Discreet option to replay the first-run Onboarding guide anytime
        item {
            SettingsGroupCard {
                SettingsNavRow(
                    icon = Icons.Rounded.Home,
                    title = if (strings.isCzech) "Přehrát úvodního průvodce" else "Replay intro guide",
                    subtitle = if (strings.isCzech) "Gesta, abeceda a rychlé nastavení" else "Gestures, alphabet wave & quick setup",
                    onClick = onReplayOnboarding
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun FeedbackPage(
    currentVersionName: String
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val appFontFamily = LocalAppFontFamily.current
    val scope = rememberCoroutineScope()

    var feedbackType by remember { mutableStateOf(FeedbackType.BUG) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var screenshotUri by remember { mutableStateOf<Uri?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val screenshotPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            screenshotUri = uri
        }
    }

    val screenshotPreview by produceState<ImageBitmap?>(initialValue = null, screenshotUri) {
        val uri = screenshotUri
        if (uri == null) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val maxDim = 900
                    val w = info.size.width
                    val h = info.size.height
                    if (w > maxDim || h > maxDim) {
                        val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }.asImageBitmap()
            }.getOrNull()
        }
    }

    val deviceInfoLine = remember(currentVersionName) {
        val model = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        "MNML v$currentVersionName · Android ${Build.VERSION.RELEASE} · $model"
    }
    val canSubmit = (title.isNotBlank() || description.isNotBlank()) && !isSubmitting

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = if (strings.isCzech) {
                    "Napiš co nefunguje nebo co bys chtěl přidat. Formulář předvyplní nové GitHub Issue přímo v repozitáři MNML Launcher."
                } else {
                    "Share a bug or suggest an improvement. This opens a pre-filled GitHub Issue directly in the MNML Launcher repository."
                },
                color = MnmlColors.MutedWhite,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Report type selector
        item {
            SettingsSectionLabel(if (strings.isCzech) "Typ hlášení" else "Report type")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard(padding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SegmentedChip(
                        label = if (strings.isCzech) "Chyba (Bug)" else "Bug Report",
                        selected = feedbackType == FeedbackType.BUG,
                        onClick = { feedbackType = FeedbackType.BUG },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentedChip(
                        label = if (strings.isCzech) "Nápad (Feature)" else "Feature Request",
                        selected = feedbackType == FeedbackType.FEATURE,
                        onClick = { feedbackType = FeedbackType.FEATURE },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Title & description fields
        item {
            SettingsSectionLabel(if (strings.isCzech) "Podrobnosti" else "Details")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard(padding = 16.dp) {
                Text(
                    text = if (strings.isCzech) "Název" else "Title",
                    color = MnmlColors.SoftWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MnmlColors.ElevatedSurface)
                        .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    if (title.isEmpty()) {
                        Text(
                            text = if (feedbackType == FeedbackType.BUG) {
                                if (strings.isCzech) "Krátké shrnutí chyby..." else "Short summary of the bug..."
                            } else {
                                if (strings.isCzech) "Krátký název nápadu..." else "Short title for your idea..."
                            },
                            color = MnmlColors.MutedWhite,
                            fontSize = 14.5.sp
                        )
                    }
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        cursorBrush = SolidColor(MnmlColors.PureWhite),
                        textStyle = TextStyle(
                            color = MnmlColors.PureWhite,
                            fontSize = 14.5.sp,
                            fontFamily = appFontFamily
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = if (strings.isCzech) "Popis" else "Description",
                    color = MnmlColors.SoftWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MnmlColors.ElevatedSurface)
                        .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    if (description.isEmpty()) {
                        Text(
                            text = if (feedbackType == FeedbackType.BUG) {
                                if (strings.isCzech) {
                                    "Co se stalo a jak chybu zopakovat?"
                                } else {
                                    "What happened and how can we reproduce it?"
                                }
                            } else {
                                if (strings.isCzech) {
                                    "Popiš funkci nebo vylepšení, které by se ti líbilo..."
                                } else {
                                    "Describe the feature or improvement you'd like to see..."
                                }
                            },
                            color = MnmlColors.MutedWhite,
                            fontSize = 14.5.sp,
                            lineHeight = 20.sp
                        )
                    }
                    BasicTextField(
                        value = description,
                        onValueChange = { description = it },
                        cursorBrush = SolidColor(MnmlColors.PureWhite),
                        textStyle = TextStyle(
                            color = MnmlColors.PureWhite,
                            fontSize = 14.5.sp,
                            lineHeight = 20.sp,
                            fontFamily = appFontFamily
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Optional screenshot attachment
        item {
            SettingsSectionLabel(if (strings.isCzech) "Screenshot (volitelné)" else "Screenshot (optional)")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard(padding = 16.dp) {
                if (screenshotUri == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MnmlColors.ElevatedSurface)
                            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                            .clickable {
                                screenshotPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = MnmlColors.SoftWhite,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (strings.isCzech) "Přiložit screenshot z galerie" else "Attach screenshot from gallery",
                                color = MnmlColors.PureWhite,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (strings.isCzech) {
                                    "Při odeslání se zkopíruje do schránky pro snadné vložení do GitHub Issue"
                                } else {
                                    "Auto-copied to your clipboard on submit for 1-tap paste into GitHub"
                                },
                                color = MnmlColors.MutedWhite,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MnmlColors.ElevatedSurface)
                            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                    ) {
                        val bmp = screenshotPreview
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            CircularProgressIndicator(
                                color = MnmlColors.PureWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier
                                    .size(24.dp)
                                    .align(Alignment.Center)
                            )
                        }
                        IconButton(
                            onClick = { screenshotUri = null },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.72f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = if (strings.isCzech) "Odebrat screenshot" else "Remove screenshot",
                                tint = MnmlColors.PureWhite,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (strings.isCzech) {
                                "Po otevření GitHubu stačí obrázek vložit (Vložit ze schránky)."
                            } else {
                                "Once GitHub opens, tap Paste to attach the copied screenshot."
                            },
                            color = MnmlColors.MutedWhite,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (strings.isCzech) "Změnit" else "Change",
                            color = MnmlColors.PureWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    screenshotPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Auto-included diagnostics & Submit CTA
        item {
            Text(
                text = if (strings.isCzech) {
                    "Automaticky přiloženo: $deviceInfoLine"
                } else {
                    "Auto-included: $deviceInfoLine"
                },
                color = MnmlColors.MutedWhite,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (canSubmit) MnmlColors.PureWhite else MnmlColors.ElevatedSurface)
                    .border(
                        width = if (canSubmit) 0.dp else 0.75.dp,
                        color = MnmlColors.SubtleBorder,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .clickable(enabled = canSubmit) {
                        isSubmitting = true
                        scope.launch {
                            val attachedUri = screenshotUri
                            var screenshotCopied = false
                            if (attachedUri != null) {
                                screenshotCopied = FeedbackHelper.copyScreenshotToClipboard(context, attachedUri)
                                if (screenshotCopied) {
                                    Toast.makeText(
                                        context,
                                        if (strings.isCzech) {
                                            "Screenshot zkopírován — vlož ho do GitHub Issue"
                                        } else {
                                            "Screenshot copied — paste it into the GitHub Issue"
                                        },
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                            val url = FeedbackHelper.buildGitHubIssueUrl(
                                type = feedbackType,
                                title = title,
                                description = description,
                                appVersion = currentVersionName,
                                hasScreenshot = screenshotCopied || attachedUri != null
                            )
                            val opened = FeedbackHelper.openGitHubIssueBrowser(context, url)
                            if (!opened) {
                                Toast.makeText(
                                    context,
                                    if (strings.isCzech) "Nepodařilo se otevřít prohlížeč" else "Could not open browser",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            isSubmitting = false
                        }
                    }
                    .padding(vertical = 15.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        color = MnmlColors.OnLight,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = if (strings.isCzech) "Odeslat na GitHub Issues" else "Submit to GitHub Issues",
                        color = if (canSubmit) MnmlColors.OnLight else MnmlColors.MutedWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

// --- Shared Unified B&W Minimal Settings Components ---

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        color = MnmlColors.MutedWhite,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.85.sp,
        modifier = Modifier.padding(start = 6.dp)
    )
}

@Composable
private fun SettingsGroupCard(
    padding: androidx.compose.ui.unit.Dp = 0.dp,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MnmlColors.CardSurface)
            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(22.dp))
            .padding(padding)
    ) {
        content()
    }
}

@Composable
private fun GroupDivider() {
    HorizontalDivider(
        color = MnmlColors.Divider,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    showDotBadge: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MnmlColors.SoftWhite,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(15.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = MnmlColors.PureWhite,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = MnmlColors.MutedWhite,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showDotBadge) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(MnmlColors.BatteryGood)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MnmlColors.MutedWhite,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = MnmlColors.PureWhite,
            fontSize = 15.sp,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MnmlColors.OnLight,
                checkedTrackColor = MnmlColors.PureWhite,
                uncheckedThumbColor = MnmlColors.SoftWhite,
                uncheckedTrackColor = Color(0xFF2B2B30),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun IconOptionRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color(0x1EFFFFFF) else MnmlColors.ElevatedSurface)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) Color(0x44FFFFFF) else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = MnmlColors.PureWhite,
                fontSize = 14.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = MnmlColors.MutedWhite,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }
        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MnmlColors.PureWhite,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SegmentedChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) MnmlColors.PureWhite else MnmlColors.ElevatedSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) MnmlColors.OnLight else MnmlColors.SoftWhite,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

// --- Fullscreen Drag-and-Drop Pickers (Unified OLED Black Palette) ---

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FavoritesPickerScreen(
    allApps: List<AppInfo>,
    favoriteApps: List<AppInfo>,
    hiddenKeys: Set<String>,
    iconCacheKey: String,
    circularIcons: Boolean,
    getCachedIcon: (String) -> ImageBitmap?,
    loadIcon: suspend (AppInfo) -> ImageBitmap?,
    onToggleFavorite: (AppInfo) -> Unit,
    onCommitFavoritesOrder: (List<String>) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val haptic = LocalHapticFeedback.current
    val itemSpacingPx = with(androidx.compose.ui.platform.LocalDensity.current) { 2.dp.toPx() }

    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var favRowHeightPx by remember { mutableFloatStateOf(150f) }
    var localFavorites by remember { mutableStateOf(favoriteApps) }
    LaunchedEffect(favoriteApps) {
        if (draggingKey == null) {
            localFavorites = favoriteApps
        }
    }

    val favoriteKeySet = remember(localFavorites) { localFavorites.map { it.key }.toSet() }
    val nonFavorites = remember(allApps, favoriteKeySet, hiddenKeys) {
        allApps.filter { it.key !in favoriteKeySet && it.key !in hiddenKeys }
    }
    val latestOnCommit by rememberUpdatedState(onCommitFavoritesOrder)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MnmlColors.OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                val maxFavs = com.mnml.launcher.data.apps.AppListLogic.MAX_FAVORITES
                val isAtLimit = localFavorites.size >= maxFavs
                Text(
                    text = "${strings.favoritesSection} (${localFavorites.size}/$maxFavs)",
                    color = MnmlColors.PureWhite,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (isAtLimit) {
                    Text(
                        text = if (strings.isCzech) "Maximum $maxFavs oblíbených aplikací" else "Maximum $maxFavs favorite apps reached",
                        color = MnmlColors.MutedWhite,
                        fontSize = 12.sp
                    )
                } else if (localFavorites.size > 1) {
                    Text(
                        text = strings.dragToReorderHint,
                        color = MnmlColors.MutedWhite,
                        fontSize = 12.sp
                    )
                }
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = strings.done,
                    tint = MnmlColors.PureWhite
                )
            }
        }

        val isAtFavoriteLimit = localFavorites.size >= com.mnml.launcher.data.apps.AppListLogic.MAX_FAVORITES

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (localFavorites.isNotEmpty()) {
                items(items = localFavorites, key = { "fav_${it.key}" }) { app ->
                    val isDragging = draggingKey == app.key
                    AppRowItem(
                        app = app,
                        iconCacheKey = iconCacheKey,
                        circularIcons = circularIcons,
                        cachedIcon = getCachedIcon(app.key),
                        loadIcon = loadIcon,
                        onClick = { onToggleFavorite(app) },
                        onLongClick = {},
                        iconSize = 36.dp,
                        modifier = Modifier
                            .zIndex(if (isDragging) 10f else 0f)
                            .onSizeChanged { if (it.height > 0) favRowHeightPx = it.height.toFloat() }
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                                scaleX = if (isDragging) 1.02f else 1f
                                scaleY = if (isDragging) 1.02f else 1f
                            }
                            .background(
                                color = if (isDragging) MnmlColors.ElevatedSurface else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .then(if (isDragging) Modifier else Modifier.animateItem()),
                        trailingContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .pointerInput(app.key) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    draggingKey = app.key
                                                    dragOffsetY = 0f
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                                onDragEnd = {
                                                    val finalOrder = localFavorites.map { it.key }
                                                    draggingKey = null
                                                    dragOffsetY = 0f
                                                    latestOnCommit(finalOrder)
                                                },
                                                onDragCancel = {
                                                    val finalOrder = localFavorites.map { it.key }
                                                    draggingKey = null
                                                    dragOffsetY = 0f
                                                    latestOnCommit(finalOrder)
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragOffsetY += dragAmount.y
                                                    val step = (favRowHeightPx + itemSpacingPx).coerceAtLeast(60f)
                                                    val threshold = step * 0.52f
                                                    var list = localFavorites
                                                    var curIdx = list.indexOfFirst { it.key == app.key }
                                                    if (curIdx == -1) return@detectDragGestures

                                                    var moved = false
                                                    val mutable = list.toMutableList()
                                                    while (dragOffsetY > threshold && curIdx < mutable.lastIndex) {
                                                        val item = mutable.removeAt(curIdx)
                                                        curIdx += 1
                                                        mutable.add(curIdx, item)
                                                        dragOffsetY -= step
                                                        moved = true
                                                    }
                                                    while (dragOffsetY < -threshold && curIdx > 0) {
                                                        val item = mutable.removeAt(curIdx)
                                                        curIdx -= 1
                                                        mutable.add(curIdx, item)
                                                        dragOffsetY += step
                                                        moved = true
                                                    }
                                                    if (moved) {
                                                        localFavorites = mutable
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                }
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DragHandle,
                                        contentDescription = strings.dragToReorderHint,
                                        tint = if (isDragging) MnmlColors.PureWhite else MnmlColors.MutedWhite,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onToggleFavorite(app) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = strings.removeFromFavorites,
                                        tint = MnmlColors.PureWhite,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    )
                }

                item(key = "fav_divider") {
                    HorizontalDivider(
                        color = MnmlColors.Divider,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            }

            items(items = nonFavorites, key = { "all_${it.key}" }) { app ->
                AppRowItem(
                    app = app,
                    iconCacheKey = iconCacheKey,
                    circularIcons = circularIcons,
                    cachedIcon = getCachedIcon(app.key),
                    loadIcon = loadIcon,
                    onClick = {
                        if (!isAtFavoriteLimit) {
                            onToggleFavorite(app)
                        }
                    },
                    onLongClick = {},
                    iconSize = 36.dp,
                    modifier = Modifier
                        .graphicsLayer { alpha = if (isAtFavoriteLimit) 0.38f else 1f }
                        .animateItem(),
                    trailingContent = {
                        Icon(
                            imageVector = Icons.Rounded.StarOutline,
                            contentDescription = strings.addToFavorites,
                            tint = MnmlColors.MutedWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchTargetsPickerScreen(
    allApps: List<AppInfo>,
    customOrder: List<String>,
    hasCustomConfig: Boolean,
    iconCacheKey: String,
    circularIcons: Boolean,
    getCachedIcon: (String) -> ImageBitmap?,
    loadIcon: suspend (AppInfo) -> ImageBitmap?,
    onToggleTarget: (String) -> Unit,
    onCommitOrder: (List<String>) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val haptic = LocalHapticFeedback.current
    val itemSpacingPx = with(androidx.compose.ui.platform.LocalDensity.current) { 2.dp.toPx() }

    val allInstalled = remember(allApps) {
        InAppSearchCatalog.resolveInstalledTargets(allApps)
    }
    val enabledTargets = remember(allApps, customOrder, hasCustomConfig) {
        InAppSearchCatalog.resolveConfiguredTargets(allApps, customOrder, hasCustomConfig)
    }

    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(140f) }
    var localEnabled by remember { mutableStateOf(enabledTargets) }
    LaunchedEffect(enabledTargets) {
        if (draggingId == null) {
            localEnabled = enabledTargets
        }
    }

    val enabledIds = remember(localEnabled) { localEnabled.map { it.id }.toSet() }
    val disabledTargets = remember(allInstalled, enabledIds) {
        allInstalled.filter { it.id !in enabledIds }
    }
    val latestOnCommit by rememberUpdatedState(onCommitOrder)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MnmlColors.OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = strings.searchAppsSection,
                    color = MnmlColors.PureWhite,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (localEnabled.size > 1) {
                    Text(
                        text = strings.dragToReorderHint,
                        color = MnmlColors.MutedWhite,
                        fontSize = 12.sp
                    )
                }
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = strings.done,
                    tint = MnmlColors.PureWhite
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (localEnabled.isNotEmpty()) {
                items(items = localEnabled, key = { "search_on_${it.id}" }) { target ->
                    val isDragging = draggingId == target.id
                    SearchTargetPickerRow(
                        target = target,
                        enabled = true,
                        isDragging = isDragging,
                        iconCacheKey = iconCacheKey,
                        circularIcons = circularIcons,
                        cachedIcon = target.appInfo?.let { getCachedIcon(it.key) },
                        loadIcon = loadIcon,
                        onToggle = { onToggleTarget(target.id) },
                        dragHandleModifier = Modifier.pointerInput(target.id) {
                            detectDragGestures(
                                onDragStart = {
                                    draggingId = target.id
                                    dragOffsetY = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragEnd = {
                                    val finalOrder = localEnabled.map { it.id }
                                    draggingId = null
                                    dragOffsetY = 0f
                                    latestOnCommit(finalOrder)
                                },
                                onDragCancel = {
                                    val finalOrder = localEnabled.map { it.id }
                                    draggingId = null
                                    dragOffsetY = 0f
                                    latestOnCommit(finalOrder)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetY += dragAmount.y
                                    val step = (rowHeightPx + itemSpacingPx).coerceAtLeast(60f)
                                    val threshold = step * 0.52f
                                    val list = localEnabled
                                    var curIdx = list.indexOfFirst { it.id == target.id }
                                    if (curIdx == -1) return@detectDragGestures

                                    var moved = false
                                    val mutable = list.toMutableList()
                                    while (dragOffsetY > threshold && curIdx < mutable.lastIndex) {
                                        val item = mutable.removeAt(curIdx)
                                        curIdx += 1
                                        mutable.add(curIdx, item)
                                        dragOffsetY -= step
                                        moved = true
                                    }
                                    while (dragOffsetY < -threshold && curIdx > 0) {
                                        val item = mutable.removeAt(curIdx)
                                        curIdx -= 1
                                        mutable.add(curIdx, item)
                                        dragOffsetY += step
                                        moved = true
                                    }
                                    if (moved) {
                                        localEnabled = mutable
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            )
                        },
                        modifier = Modifier
                            .zIndex(if (isDragging) 10f else 0f)
                            .onSizeChanged { if (it.height > 0) rowHeightPx = it.height.toFloat() }
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                                scaleX = if (isDragging) 1.02f else 1f
                                scaleY = if (isDragging) 1.02f else 1f
                            }
                            .background(
                                color = if (isDragging) MnmlColors.ElevatedSurface else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .then(if (isDragging) Modifier else Modifier.animateItem())
                    )
                }

                if (disabledTargets.isNotEmpty()) {
                    item(key = "search_targets_divider") {
                        HorizontalDivider(
                            color = MnmlColors.Divider,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
            }

            items(items = disabledTargets, key = { "search_off_${it.id}" }) { target ->
                SearchTargetPickerRow(
                    target = target,
                    enabled = false,
                    isDragging = false,
                    iconCacheKey = iconCacheKey,
                    circularIcons = circularIcons,
                    cachedIcon = target.appInfo?.let { getCachedIcon(it.key) },
                    loadIcon = loadIcon,
                    onToggle = { onToggleTarget(target.id) },
                    dragHandleModifier = Modifier,
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}

@Composable
private fun SearchTargetPickerRow(
    target: SearchTarget,
    enabled: Boolean,
    isDragging: Boolean,
    iconCacheKey: String,
    circularIcons: Boolean,
    cachedIcon: ImageBitmap?,
    loadIcon: suspend (AppInfo) -> ImageBitmap?,
    onToggle: () -> Unit,
    dragHandleModifier: Modifier,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val shape = if (circularIcons) CircleShape else RoundedCornerShape(10.dp)
    val appInfo = target.appInfo
    val iconBitmap by produceState(
        initialValue = cachedIcon,
        key1 = appInfo?.key ?: target.id,
        key2 = iconCacheKey
    ) {
        if (appInfo != null) {
            value = cachedIcon ?: loadIcon(appInfo)
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(shape)
                .background(Color(0x22FFFFFF)),
            contentAlignment = Alignment.Center
        ) {
            val bmp = iconBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = target.label,
                    modifier = Modifier.size(36.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = target.label,
                    tint = MnmlColors.PureWhite,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Text(
            text = target.label,
            color = if (enabled) MnmlColors.PureWhite else MnmlColors.MutedWhite,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )

        if (enabled) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .then(dragHandleModifier),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = strings.dragToReorderHint,
                        tint = if (isDragging) MnmlColors.PureWhite else MnmlColors.MutedWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = strings.delete,
                        tint = MnmlColors.MutedWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MnmlColors.MutedWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuickSettingsPickerScreen(
    selectedTiles: List<QuickSettingTile>,
    onToggleTile: (QuickSettingTile) -> Unit,
    onCommitOrder: (List<QuickSettingTile>) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val isCz = strings.isCzech
    val haptic = LocalHapticFeedback.current

    var localEnabled by remember(selectedTiles) { mutableStateOf(selectedTiles) }
    var draggingTile by remember { mutableStateOf<QuickSettingTile?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(160f) }

    val latestCommit by rememberUpdatedState(onCommitOrder)
    val latestEnabled by rememberUpdatedState(localEnabled)

    val disabledTiles = remember(localEnabled) {
        QuickSettingTile.entries.filter { it !in localEnabled }
    }
    val isFull = localEnabled.size >= QuickSettingTile.MAX_TILES

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MnmlColors.OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isCz) "Rychlé nastavení" else "Quick Settings",
                    color = MnmlColors.PureWhite,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (isCz) {
                        "Vyber až ${QuickSettingTile.MAX_TILES} kruhů (${localEnabled.size}/${QuickSettingTile.MAX_TILES}) · přetažením změň pořadí"
                    } else {
                        "Pick up to ${QuickSettingTile.MAX_TILES} circles (${localEnabled.size}/${QuickSettingTile.MAX_TILES}) · drag to reorder"
                    },
                    color = MnmlColors.MutedWhite,
                    fontSize = 12.5.sp
                )
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = strings.done,
                    tint = MnmlColors.SoftWhite
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (localEnabled.isNotEmpty()) {
                item(key = "qs_active_label") {
                    SettingsSectionLabel(if (isCz) "Aktivní na ploše" else "Active on Home")
                    Spacer(modifier = Modifier.height(6.dp))
                }

                items(items = localEnabled, key = { "qs_on_${it.id}" }) { tile ->
                    val isDragging = draggingTile == tile
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 10f else 0f)
                            .onSizeChanged { if (it.height > 0) rowHeightPx = it.height.toFloat() }
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                                scaleX = if (isDragging) 1.02f else 1f
                                scaleY = if (isDragging) 1.02f else 1f
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isDragging) MnmlColors.ElevatedSurface else MnmlColors.CardSurface)
                            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                            .then(if (isDragging) Modifier else Modifier.animateItem())
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MnmlColors.PureWhite),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = quickSettingIconFor(tile, isActive = true),
                                contentDescription = null,
                                tint = MnmlColors.OnLight,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(13.dp))
                        Text(
                            text = tile.label(isCz),
                            color = MnmlColors.PureWhite,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .pointerInput(tile.id) {
                                    detectDragGestures(
                                        onDragStart = {
                                            draggingTile = tile
                                            dragOffsetY = 0f
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDragEnd = {
                                            draggingTile = null
                                            dragOffsetY = 0f
                                            latestCommit(latestEnabled)
                                        },
                                        onDragCancel = {
                                            draggingTile = null
                                            dragOffsetY = 0f
                                            latestCommit(latestEnabled)
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            val step = rowHeightPx.coerceAtLeast(100f)
                                            val threshold = step * 0.55f
                                            val mutable = latestEnabled.toMutableList()
                                            var curIdx = mutable.indexOf(tile)
                                            if (curIdx == -1) return@detectDragGestures
                                            var moved = false
                                            while (dragOffsetY > threshold && curIdx < mutable.lastIndex) {
                                                val item = mutable.removeAt(curIdx)
                                                curIdx += 1
                                                mutable.add(curIdx, item)
                                                dragOffsetY -= step
                                                moved = true
                                            }
                                            while (dragOffsetY < -threshold && curIdx > 0) {
                                                val item = mutable.removeAt(curIdx)
                                                curIdx -= 1
                                                mutable.add(curIdx, item)
                                                dragOffsetY += step
                                                moved = true
                                            }
                                            if (moved) {
                                                localEnabled = mutable
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = strings.dragToReorderHint,
                                tint = if (isDragging) MnmlColors.PureWhite else MnmlColors.MutedWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (localEnabled.size > 1) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onToggleTile(tile) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = strings.delete,
                                    tint = MnmlColors.MutedWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (disabledTiles.isNotEmpty()) {
                item(key = "qs_available_label") {
                    Spacer(modifier = Modifier.height(14.dp))
                    SettingsSectionLabel(if (isCz) "Další dostupné" else "Available tiles")
                    Spacer(modifier = Modifier.height(6.dp))
                }

                items(items = disabledTiles, key = { "qs_off_${it.id}" }) { tile ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MnmlColors.CardSurface.copy(alpha = if (isFull) 0.45f else 1f))
                            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                            .clickable(enabled = !isFull) { onToggleTile(tile) }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MnmlColors.ElevatedSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = quickSettingIconFor(tile, isActive = false),
                                contentDescription = null,
                                tint = if (isFull) MnmlColors.MutedWhite.copy(alpha = 0.45f) else MnmlColors.SoftWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(13.dp))
                        Text(
                            text = tile.label(isCz),
                            color = if (isFull) MnmlColors.MutedWhite.copy(alpha = 0.45f) else MnmlColors.SoftWhite,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = if (isFull) MnmlColors.MutedWhite.copy(alpha = 0.35f) else MnmlColors.MutedWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
