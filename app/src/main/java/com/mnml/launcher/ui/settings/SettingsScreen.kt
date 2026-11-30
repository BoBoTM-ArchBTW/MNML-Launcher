package com.mnml.launcher.ui.settings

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.mnml.launcher.data.apps.AppInfo
import com.mnml.launcher.data.icons.IconStyle
import com.mnml.launcher.data.prefs.AppLanguage
import com.mnml.launcher.data.prefs.TemperatureUnit
import com.mnml.launcher.data.prefs.UpdateChannel
import com.mnml.launcher.data.prefs.WeatherMode
import com.mnml.launcher.data.search.InAppSearchCatalog
import com.mnml.launcher.data.search.SearchTarget
import com.mnml.launcher.data.update.ReleaseNotesFormatter
import com.mnml.launcher.data.update.UpdateStatus
import com.mnml.launcher.data.weather.CitySearchResult
import com.mnml.launcher.data.weather.WeatherProvider
import com.mnml.launcher.ui.LauncherUiState
import com.mnml.launcher.ui.home.AppRowItem
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Clean, distraction-free MNML Settings:
 * - Default Home section is hidden automatically once MNML is active
 * - Includes Favorites & In-App Search Apps drag-and-drop pickers
 * - Supports Stable / Beta update channel toggle
 */
@Composable
fun SettingsScreen(
    state: LauncherUiState,
    onClose: () -> Unit,
    onOpenDefaultHome: () -> Unit,
    onOpenFavoritesPicker: () -> Unit,
    onOpenSearchTargetsPicker: () -> Unit,
    onUnhideApp: (AppInfo) -> Unit,
    onSelectAutoWeather: () -> Unit,
    onWeatherProviderChange: (WeatherProvider) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onCityQueryChange: (String) -> Unit,
    onSelectCity: (CitySearchResult) -> Unit,
    onRefreshWeather: () -> Unit,
    onTemperatureUnitChange: (TemperatureUnit) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onToggleCalendar: (Long) -> Unit,
    onIconStyleChange: (IconStyle) -> Unit,
    onAutoMonochromeUnthemedChange: (Boolean) -> Unit,
    onCircularIconsChange: (Boolean) -> Unit,
    onHideAlphabetChange: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onUpdateChannelChange: (UpdateChannel) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    modifier: Modifier = Modifier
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E13))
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
            Text(
                text = strings.settingsTitle,
                color = MnmlColors.PureWhite,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold
            )
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = strings.done,
                    tint = MnmlColors.PureWhite
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Default Home App — shown ONLY if MNML is not yet the default launcher
            if (!state.isDefaultHome) {
                item {
                    SettingsCard(title = strings.defaultHomeSection) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenDefaultHome)
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.defaultHomeInactive,
                                color = MnmlColors.PureWhite,
                                fontSize = 14.5.sp
                            )
                        }
                    }
                }
            }

            // 2. Favorites & Search Apps
            item {
                SettingsCard(title = strings.favoritesSection) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenFavoritesPicker)
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.manageFavorites,
                            color = MnmlColors.PureWhite,
                            fontSize = 14.5.sp
                        )
                        Text(
                            text = "${state.favoriteApps.size}",
                            color = MnmlColors.MutedWhite,
                            fontSize = 14.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = Color(0x1FFFFFFF))
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenSearchTargetsPicker)
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.manageSearchApps,
                            color = MnmlColors.PureWhite,
                            fontSize = 14.5.sp
                        )
                        Text(
                            text = "$activeSearchCount",
                            color = MnmlColors.MutedWhite,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            // 3. Icons & Icon Packs
            item {
                SettingsCard(title = strings.iconsSection) {
                    IconOptionRow(
                        title = strings.iconStyleMonochrome,
                        subtitle = strings.iconStyleMonochromeDesc,
                        selected = prefs.iconStyle is IconStyle.Monochrome,
                        onClick = { onIconStyleChange(IconStyle.Monochrome) }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    IconOptionRow(
                        title = strings.iconStyleSystem,
                        subtitle = null,
                        selected = prefs.iconStyle is IconStyle.System,
                        onClick = { onIconStyleChange(IconStyle.System) }
                    )

                    if (state.installedIconPacks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = Color(0x1FFFFFFF))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = strings.installedIconPacksLabel,
                            color = MnmlColors.MutedWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        state.installedIconPacks.forEach { pack ->
                            val selected = prefs.iconStyle == IconStyle.IconPack(pack.packageName)
                            IconOptionRow(
                                title = pack.label,
                                subtitle = null,
                                selected = selected,
                                onClick = { onIconStyleChange(IconStyle.IconPack(pack.packageName)) }
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }

                        if (prefs.iconStyle is IconStyle.IconPack) {
                            Spacer(modifier = Modifier.height(4.dp))
                            ToggleRow(
                                label = strings.autoMonochromeUnthemed,
                                checked = prefs.autoMonochromeUnthemed,
                                onCheckedChange = onAutoMonochromeUnthemedChange
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = Color(0x1FFFFFFF))
                    Spacer(modifier = Modifier.height(4.dp))

                    ToggleRow(strings.circularIconsLabel, prefs.circularIcons, onCircularIconsChange)
                }
            }

            // 4. Weather
            item {
                SettingsCard(title = strings.weatherSection) {
                    state.weather?.let { w ->
                        val updatedTime = Instant.ofEpochMilli(w.updatedAtMillis)
                            .atZone(ZoneId.systemDefault())
                            .format(DateTimeFormatter.ofPattern("HH:mm"))
                        val loc = w.locationLabel.ifBlank { "GPS" }
                        val providerLabel = if (w.provider == WeatherProvider.YR_NO) "Yr.no" else "Open-Meteo"
                        Text(
                            text = "$loc · ${w.formattedTemperature(prefs.temperatureUnit)} · $providerLabel ($updatedTime)",
                            color = MnmlColors.BatteryGood,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    state.weatherErrorMessage?.let { err ->
                        Text(
                            text = err,
                            color = MnmlColors.BatteryLow,
                            fontSize = 12.5.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SegmentedChip(
                            label = "Yr.no",
                            selected = prefs.weatherProvider == WeatherProvider.YR_NO,
                            onClick = { onWeatherProviderChange(WeatherProvider.YR_NO) },
                            modifier = Modifier.weight(1f)
                        )
                        SegmentedChip(
                            label = "Open-Meteo",
                            selected = prefs.weatherProvider == WeatherProvider.OPEN_METEO,
                            onClick = { onWeatherProviderChange(WeatherProvider.OPEN_METEO) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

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
                            .background(Color(0xFF23212A))
                            .padding(horizontal = 14.dp, vertical = 11.dp),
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
                                .background(Color(0xFF201E27))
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.temperatureUnit,
                            color = MnmlColors.SoftWhite,
                            fontSize = 14.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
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
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF26242E))
                                    .clickable(onClick = onRefreshWeather),
                                contentAlignment = Alignment.Center
                            ) {
                                if (state.isWeatherRefreshing) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = MnmlColors.PureWhite,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = strings.refreshNow,
                                        tint = MnmlColors.SoftWhite,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Google Calendar
            item {
                SettingsCard(title = strings.calendarSection) {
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
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (cal.color != 0) Color(cal.color) else MnmlColors.PureWhite)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cal.displayName,
                                        color = MnmlColors.PureWhite,
                                        fontSize = 14.sp
                                    )
                                    if (cal.accountName.isNotBlank()) {
                                        Text(
                                            text = cal.accountName,
                                            color = MnmlColors.MutedWhite,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { onToggleCalendar(cal.id) },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = MnmlColors.PureWhite,
                                        checkmarkColor = Color(0xFF141418)
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 6. Hidden Apps (shown only when needed)
            if (state.hiddenApps.isNotEmpty()) {
                item {
                    SettingsCard(title = strings.hiddenAppsSection) {
                        state.hiddenApps.forEach { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = app.label,
                                    color = MnmlColors.PureWhite,
                                    fontSize = 14.5.sp
                                )
                                Text(
                                    text = strings.unhide,
                                    color = MnmlColors.SoftWhite,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0x22FFFFFF))
                                        .clickable { onUnhideApp(app) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 7. Minimal Appearance & Gestures (no wallpaper dim!)
            item {
                SettingsCard(title = strings.appearanceSection) {
                    ToggleRow(
                        label = strings.hideAlphabetLabel,
                        checked = prefs.hideAlphabetOnHome,
                        onCheckedChange = onHideAlphabetChange
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = Color(0x1FFFFFFF))
                    Spacer(modifier = Modifier.height(8.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenAccessibilitySettings)
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = strings.doubleTapLockLabel,
                            color = MnmlColors.PureWhite,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (state.isAccessibilityLockEnabled) {
                                strings.doubleTapLockEnabled
                            } else {
                                strings.doubleTapLockEnableHint
                            },
                            color = if (state.isAccessibilityLockEnabled) MnmlColors.BatteryGood else MnmlColors.MutedWhite,
                            fontSize = 12.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = Color(0x1FFFFFFF))
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.languageLabel,
                            color = MnmlColors.SoftWhite,
                            fontSize = 14.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SegmentedChip(
                                label = "English",
                                selected = prefs.language == AppLanguage.ENGLISH,
                                onClick = { onLanguageChange(AppLanguage.ENGLISH) }
                            )
                            SegmentedChip(
                                label = "Čeština",
                                selected = prefs.language == AppLanguage.CZECH,
                                onClick = { onLanguageChange(AppLanguage.CZECH) }
                            )
                        }
                    }
                }
            }

            // 8. Updates (GitHub Releases OTA with Stable/Beta channel & localized patch notes)
            item {
                SettingsCard(title = strings.updatesSection) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.currentVersionLabel,
                            color = MnmlColors.SoftWhite,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "v${state.currentVersionName}",
                            color = MnmlColors.PureWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.updateChannelLabel,
                            color = MnmlColors.SoftWhite,
                            fontSize = 14.sp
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

                    Spacer(modifier = Modifier.height(12.dp))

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
                                        color = Color(0xFF141418),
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
                                        .background(Color(0xFF23212A))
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
                                    text = "${strings.downloadingUpdate} (${status.percent}%)",
                                    color = MnmlColors.PureWhite,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = sizeLabel,
                                    color = MnmlColors.MutedWhite,
                                    fontSize = 12.5.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { status.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = MnmlColors.PureWhite,
                                trackColor = Color(0x33FFFFFF)
                            )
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
                                    color = MnmlColors.MutedWhite,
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
                                fontSize = 13.sp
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
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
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
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = MnmlColors.PureWhite,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF141418),
                checkedTrackColor = MnmlColors.PureWhite
            )
        )
    }
}

/**
 * Favorites Picker with smooth drag-and-drop reordering instead of up/down arrows.
 */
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
    onReorderFavorite: (fromKey: String, toKey: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val haptic = LocalHapticFeedback.current
    val favoriteKeySet = favoriteApps.map { it.key }.toSet()
    val nonFavorites = allApps.filter { it.key !in favoriteKeySet && it.key !in hiddenKeys }

    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var favRowHeightPx by remember { mutableFloatStateOf(150f) }
    val latestFavorites by rememberUpdatedState(favoriteApps)
    val latestOnReorder by rememberUpdatedState(onReorderFavorite)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E13))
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
                    text = strings.favoritesSection,
                    color = MnmlColors.PureWhite,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (favoriteApps.size > 1) {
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
            if (favoriteApps.isNotEmpty()) {
                items(items = favoriteApps, key = { "fav_${it.key}" }) { app ->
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
                                color = if (isDragging) Color(0xFF262430) else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .animateItem(),
                        trailingContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // Hold & drag handle to reorder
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
                                                    draggingKey = null
                                                    dragOffsetY = 0f
                                                },
                                                onDragCancel = {
                                                    draggingKey = null
                                                    dragOffsetY = 0f
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragOffsetY += dragAmount.y
                                                    val step = favRowHeightPx.coerceAtLeast(60f)
                                                    val shift = (dragOffsetY / step).roundToInt()
                                                    if (shift != 0) {
                                                        val list = latestFavorites
                                                        val curIdx = list.indexOfFirst { it.key == app.key }
                                                        if (curIdx != -1) {
                                                            val targetIdx = (curIdx + shift).coerceIn(0, list.lastIndex)
                                                            if (targetIdx != curIdx) {
                                                                latestOnReorder(app.key, list[targetIdx].key)
                                                                dragOffsetY -= (targetIdx - curIdx) * step
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            }
                                                        }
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

                item {
                    HorizontalDivider(
                        color = Color(0x22FFFFFF),
                        modifier = Modifier.padding(vertical = 10.dp)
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
                    onClick = { onToggleFavorite(app) },
                    onLongClick = {},
                    iconSize = 36.dp,
                    modifier = Modifier.animateItem(),
                    trailingContent = {
                        Icon(
                            imageVector = Icons.Rounded.StarOutline,
                            contentDescription = strings.addToFavorites,
                            tint = MnmlColors.MutedWhite,
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(20.dp)
                        )
                    }
                )
            }
        }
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
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color(0x26FFFFFF) else Color(0xFF23212A))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = MnmlColors.PureWhite,
                fontSize = 14.sp,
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
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF1A191F))
            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = title.uppercase(),
            color = MnmlColors.MutedWhite,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp
        )
        Spacer(modifier = Modifier.height(10.dp))
        content()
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
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MnmlColors.PureWhite else Color(0xFF26242E))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF141418) else MnmlColors.SoftWhite,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * In-App Search Targets picker & drag-and-drop reorder screen (same smooth UX as Favorites).
 */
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
    onReorderTarget: (fromId: String, toId: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val haptic = LocalHapticFeedback.current

    val allInstalled = remember(allApps) {
        InAppSearchCatalog.resolveInstalledTargets(allApps)
    }
    val enabledTargets = remember(allApps, customOrder, hasCustomConfig) {
        InAppSearchCatalog.resolveConfiguredTargets(allApps, customOrder, hasCustomConfig)
    }
    val enabledIds = remember(enabledTargets) { enabledTargets.map { it.id }.toSet() }
    val disabledTargets = remember(allInstalled, enabledIds) {
        allInstalled.filter { it.id !in enabledIds }
    }

    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(140f) }
    val latestEnabled by rememberUpdatedState(enabledTargets)
    val latestOnReorder by rememberUpdatedState(onReorderTarget)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E13))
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
                if (enabledTargets.size > 1) {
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
            if (enabledTargets.isNotEmpty()) {
                items(items = enabledTargets, key = { "search_on_${it.id}" }) { target ->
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
                                    draggingId = null
                                    dragOffsetY = 0f
                                },
                                onDragCancel = {
                                    draggingId = null
                                    dragOffsetY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetY += dragAmount.y
                                    val step = rowHeightPx.coerceAtLeast(60f)
                                    val shift = (dragOffsetY / step).roundToInt()
                                    if (shift != 0) {
                                        val list = latestEnabled
                                        val curIdx = list.indexOfFirst { it.id == target.id }
                                        if (curIdx != -1) {
                                            val targetIdx = (curIdx + shift).coerceIn(0, list.lastIndex)
                                            if (targetIdx != curIdx) {
                                                latestOnReorder(target.id, list[targetIdx].id)
                                                dragOffsetY -= (targetIdx - curIdx) * step
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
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
                                color = if (isDragging) Color(0xFF262430) else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .animateItem()
                    )
                }

                if (disabledTargets.isNotEmpty()) {
                    item(key = "search_targets_divider") {
                        HorizontalDivider(
                            color = Color(0x22FFFFFF),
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

