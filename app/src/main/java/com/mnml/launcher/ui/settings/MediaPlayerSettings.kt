package com.mnml.launcher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.apps.AppInfo
import com.mnml.launcher.data.media.ActiveMediaState
import com.mnml.launcher.data.media.MediaPackageFilter
import com.mnml.launcher.ui.LauncherUiState
import com.mnml.launcher.ui.home.AppRowItem
import com.mnml.launcher.ui.home.VinylMediaPlayerCard
import com.mnml.launcher.ui.theme.LocalAppFontFamily
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors

internal fun formatMediaAllowedAppsSummary(
    allApps: List<AppInfo>,
    hasCustomFilter: Boolean,
    allowedPackages: Set<String>,
    isCzech: Boolean
): String {
    if (!hasCustomFilter) {
        return if (isCzech) "Všechny aplikace" else "All apps"
    }
    if (allowedPackages.isEmpty()) {
        return if (isCzech) "Žádná aplikace nevybrána" else "No apps selected"
    }
    val labels = allApps
        .asSequence()
        .filter { it.packageName in allowedPackages }
        .distinctBy { it.packageName }
        .map { it.label }
        .toList()
    return when {
        labels.isEmpty() -> if (isCzech) "${allowedPackages.size} vybráno" else "${allowedPackages.size} selected"
        labels.size <= 3 -> labels.joinToString(", ")
        else -> {
            val extra = labels.size - 2
            "${labels.take(2).joinToString(", ")} +$extra"
        }
    }
}

@Composable
internal fun MediaPlayerSettingsPage(
    state: LauncherUiState,
    onOpenNotificationListenerSettings: () -> Unit,
    onOpenMediaAppsPicker: () -> Unit,
    onMediaPlayerEnabledChange: (Boolean) -> Unit,
    onMediaShowVinylChange: (Boolean) -> Unit,
    onMediaSpinVinylChange: (Boolean) -> Unit,
    onMediaShowProgressChange: (Boolean) -> Unit,
    onMediaShowControlsChange: (Boolean) -> Unit,
    onMediaShowArtistChange: (Boolean) -> Unit
) {
    val strings = LocalStrings.current
    val isCz = strings.isCzech
    val prefs = state.preferences

    val previewMedia = remember(state.activeMedia) {
        state.activeMedia ?: ActiveMediaState(
            title = "Loser",
            artist = "Tame Impala",
            albumArt = null,
            isPlaying = true,
            packageName = "preview",
            durationMs = 248_000L,
            positionMs = 94_000L,
            positionUpdateElapsedMs = 0L,
            playbackSpeed = 1f,
            canSeek = true
        )
    }

    val allowedSummary = remember(
        state.allApps,
        prefs.mediaHasCustomAllowedApps,
        prefs.mediaAllowedPackages,
        isCz
    ) {
        formatMediaAllowedAppsSummary(
            allApps = state.allApps,
            hasCustomFilter = prefs.mediaHasCustomAllowedApps,
            allowedPackages = prefs.mediaAllowedPackages,
            isCzech = isCz
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Live Preview Card
        item {
            SettingsSectionLabel(if (isCz) "Živý náhled" else "Live preview")
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF0A0A0D))
                    .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(24.dp))
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.widthIn(max = 420.dp)) {
                    VinylMediaPlayerCard(
                        media = previewMedia,
                        onOpenMediaApp = {},
                        onPrevious = {},
                        onPlayPause = {},
                        onNext = {},
                        onSeekTo = {},
                        onDismiss = {},
                        showVinyl = prefs.mediaShowVinyl,
                        spinVinyl = prefs.mediaSpinVinyl,
                        showProgress = prefs.mediaShowProgress,
                        showControls = prefs.mediaShowControls,
                        showArtist = prefs.mediaShowArtist,
                        interactive = false
                    )
                }
            }
        }

        // General & Permission Section
        item {
            SettingsSectionLabel(if (isCz) "Obecné" else "General")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    ToggleRow(
                        label = if (isCz) "Zobrazovat přehrávač na ploše" else "Show media player on Home",
                        checked = prefs.mediaPlayerEnabled,
                        onCheckedChange = onMediaPlayerEnabledChange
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
                        text = if (isCz) "Přístup k oznámením" else "Notification access",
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

        // Allowed Apps Filter Section
        item {
            SettingsSectionLabel(if (isCz) "Povolené aplikace" else "Allowed apps")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard {
                SettingsNavRow(
                    icon = Icons.Rounded.Apps,
                    title = if (isCz) "Aplikace pro přehrávač" else "Apps that can trigger player",
                    subtitle = allowedSummary,
                    onClick = onOpenMediaAppsPicker
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isCz) {
                    "Vyber jen aplikace, které smí zobrazit přehrávač (např. YT Music a YouTube, bez prohlížečů)."
                } else {
                    "Pick only apps allowed to summon the media card (e.g. YT Music & YouTube, excluding browsers)."
                },
                color = MnmlColors.MutedWhite,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }

        // Appearance & Controls Customization
        item {
            SettingsSectionLabel(if (isCz) "Vzhled a prvky" else "Appearance & elements")
            Spacer(modifier = Modifier.height(8.dp))
            SettingsGroupCard {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    ToggleRow(
                        label = if (isCz) "Zobrazit vinylovou desku" else "Show vinyl disc",
                        checked = prefs.mediaShowVinyl,
                        onCheckedChange = onMediaShowVinylChange
                    )
                }
                if (prefs.mediaShowVinyl) {
                    GroupDivider()
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        ToggleRow(
                            label = if (isCz) "Otáčet vinyl při přehrávání" else "Spin vinyl while playing",
                            checked = prefs.mediaSpinVinyl,
                            onCheckedChange = onMediaSpinVinylChange
                        )
                    }
                }
                GroupDivider()
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    ToggleRow(
                        label = if (isCz) "Zobrazit interpreta" else "Show artist name",
                        checked = prefs.mediaShowArtist,
                        onCheckedChange = onMediaShowArtistChange
                    )
                }
                GroupDivider()
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    ToggleRow(
                        label = if (isCz) "Zobrazit ukazatel průběhu" else "Show progress bar",
                        checked = prefs.mediaShowProgress,
                        onCheckedChange = onMediaShowProgressChange
                    )
                }
                GroupDivider()
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    ToggleRow(
                        label = if (isCz) "Zobrazit ovládací tlačítka" else "Show playback controls",
                        checked = prefs.mediaShowControls,
                        onCheckedChange = onMediaShowControlsChange
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

/**
 * Clean monochrome picker letting users choose exactly which apps can summon the Home Media Player
 * (e.g. allow YT Music & YouTube while blocking browsers like Opera).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaAppsPickerScreen(
    allApps: List<AppInfo>,
    hasCustomFilter: Boolean,
    allowedPackages: Set<String>,
    iconCacheKey: String,
    circularIcons: Boolean,
    getCachedIcon: (String) -> ImageBitmap?,
    loadIcon: suspend (AppInfo) -> ImageBitmap?,
    onAllowAllApps: () -> Unit,
    onTogglePackage: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val isCz = strings.isCzech
    var searchQuery by remember { mutableStateOf("") }

    BackHandler(onBack = onClose)

    // Deduplicate by packageName because Android MediaSessions are scoped per package
    val uniquePackageApps = remember(allApps) {
        allApps
            .distinctBy { it.packageName }
            .sortedWith(
                compareBy<AppInfo>(
                    { it.packageName !in MediaPackageFilter.KNOWN_MEDIA_PACKAGES },
                    { it.label.lowercase() }
                )
            )
    }

    val trimmedQuery = searchQuery.trim()
    val filteredApps = remember(uniquePackageApps, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            uniquePackageApps
        } else {
            uniquePackageApps.filter { app ->
                app.label.contains(trimmedQuery, ignoreCase = true) ||
                    app.packageName.contains(trimmedQuery, ignoreCase = true)
            }
        }
    }

    val selectedApps = remember(filteredApps, hasCustomFilter, allowedPackages) {
        if (!hasCustomFilter) emptyList()
        else filteredApps.filter { it.packageName in allowedPackages }
    }
    val unselectedApps = remember(filteredApps, hasCustomFilter, allowedPackages) {
        if (!hasCustomFilter) filteredApps
        else filteredApps.filterNot { it.packageName in allowedPackages }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MnmlColors.OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isCz) "Aplikace pro přehrávač" else "Allowed media apps",
                        color = MnmlColors.PureWhite,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (!hasCustomFilter) {
                            if (isCz) "Všechny aplikace povoleny" else "All apps allowed"
                        } else {
                            if (isCz) "Vybráno: ${allowedPackages.size}" else "Selected: ${allowedPackages.size}"
                        },
                        color = MnmlColors.MutedWhite,
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = strings.done,
                        tint = MnmlColors.PureWhite
                    )
                }
            }

            // Search bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MnmlColors.CardSurface)
                    .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MnmlColors.MutedWhite,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = if (isCz) "Hledat aplikace..." else "Search apps...",
                            color = MnmlColors.MutedWhite,
                            fontSize = 14.5.sp
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        cursorBrush = SolidColor(MnmlColors.PureWhite),
                        textStyle = TextStyle(
                            color = MnmlColors.PureWhite,
                            fontSize = 14.5.sp,
                            fontFamily = LocalAppFontFamily.current
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = MnmlColors.MutedWhite,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .clickable { searchQuery = "" }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // "Allow all apps" mode card
                item(key = "allow_all_apps") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (!hasCustomFilter) Color(0x1EFFFFFF) else MnmlColors.CardSurface)
                            .border(
                                width = if (!hasCustomFilter) 1.dp else 0.75.dp,
                                color = if (!hasCustomFilter) MnmlColors.PureWhite else MnmlColors.SubtleBorder,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable(onClick = onAllowAllApps)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isCz) "Povolit všechny aplikace" else "Allow all apps",
                                color = MnmlColors.PureWhite,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isCz) {
                                    "Nebo níže vyber jen konkrétní aplikace (např. YT Music, YouTube)"
                                } else {
                                    "Or pick specific apps below (e.g. YT Music, YouTube)"
                                },
                                color = MnmlColors.MutedWhite,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        SelectionCircleIndicator(selected = !hasCustomFilter)
                    }
                }

                if (selectedApps.isNotEmpty()) {
                    item(key = "selected_header") {
                        Text(
                            text = if (isCz) "POVOLENÉ APLIKACE" else "ALLOWED APPS",
                            color = MnmlColors.MutedWhite,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 4.dp)
                        )
                    }
                    items(items = selectedApps, key = { "sel_${it.packageName}" }) { app ->
                        AppRowItem(
                            app = app,
                            iconCacheKey = iconCacheKey,
                            circularIcons = circularIcons,
                            cachedIcon = getCachedIcon(app.key),
                            loadIcon = loadIcon,
                            onClick = { onTogglePackage(app.packageName) },
                            onLongClick = {},
                            iconSize = 36.dp,
                            modifier = Modifier.animateItem(),
                            trailingContent = {
                                SelectionCircleIndicator(selected = true)
                            }
                        )
                    }
                }

                if (selectedApps.isNotEmpty() && unselectedApps.isNotEmpty()) {
                    item(key = "media_apps_divider") {
                        HorizontalDivider(
                            color = MnmlColors.Divider,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }

                if (unselectedApps.isNotEmpty()) {
                    item(key = "all_apps_header") {
                        Text(
                            text = if (isCz) "VŠECHNY APLIKACE" else "ALL APPS",
                            color = MnmlColors.MutedWhite,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 4.dp)
                        )
                    }
                    items(items = unselectedApps, key = { "pkg_${it.packageName}" }) { app ->
                        AppRowItem(
                            app = app,
                            iconCacheKey = iconCacheKey,
                            circularIcons = circularIcons,
                            cachedIcon = getCachedIcon(app.key),
                            loadIcon = loadIcon,
                            onClick = { onTogglePackage(app.packageName) },
                            onLongClick = {},
                            iconSize = 36.dp,
                            modifier = Modifier.animateItem(),
                            trailingContent = {
                                SelectionCircleIndicator(selected = false)
                            }
                        )
                    }
                }

                item(key = "media_picker_bottom_spacer") {
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun SelectionCircleIndicator(selected: Boolean) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (selected) MnmlColors.PureWhite else Color.Transparent)
            .border(
                width = 1.5.dp,
                color = if (selected) MnmlColors.PureWhite else MnmlColors.MutedWhite,
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MnmlColors.OnLight,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
