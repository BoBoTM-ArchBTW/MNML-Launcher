package com.mnml.launcher.ui.settings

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.apps.AppInfo
import com.mnml.launcher.data.icons.IconStyle
import com.mnml.launcher.data.prefs.AppLanguage
import com.mnml.launcher.data.prefs.ClockStyle
import com.mnml.launcher.data.prefs.TemperatureUnit
import com.mnml.launcher.data.prefs.WeatherMode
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

@Composable
fun SettingsScreen(
    state: LauncherUiState,
    onClose: () -> Unit,
    onOpenDefaultHome: () -> Unit,
    onOpenFavoritesPicker: () -> Unit,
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
    onClockStyleChange: (ClockStyle) -> Unit,
    onClockScaleChange: (Float) -> Unit,
    onClockCenteredChange: (Boolean) -> Unit,
    onHomeTopOffsetChange: (Float) -> Unit,
    onIconSizeChange: (Float) -> Unit,
    onAppSpacingChange: (Float) -> Unit,
    onShowAppIconsChange: (Boolean) -> Unit,
    onShowWeatherChange: (Boolean) -> Unit,
    onShowCalendarChange: (Boolean) -> Unit,
    onPinNotesOnHomeChange: (Boolean) -> Unit,
    onClock24hChange: (Boolean) -> Unit,
    onScrimChange: (Float) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val prefs = state.preferences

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
                fontSize = 21.sp,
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
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Default Home App
            item {
                SettingsCard(title = strings.defaultHomeSection) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenDefaultHome)
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.isDefaultHome) strings.defaultHomeActive else strings.defaultHomeInactive,
                            color = if (state.isDefaultHome) MnmlColors.BatteryGood else MnmlColors.PureWhite,
                            fontSize = 14.5.sp
                        )
                    }
                }
            }

            // 2. Clock & Home Layout Customization
            item {
                SettingsCard(title = strings.clockAndHomeSection) {
                    Text(
                        text = strings.clockStyleLabel,
                        color = MnmlColors.SoftWhite,
                        fontSize = 13.5.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ClockStyle.entries.forEach { style ->
                            val label = when (style) {
                                ClockStyle.MINIMAL -> "Minimal"
                                ClockStyle.BOLD -> "Bold"
                                ClockStyle.STACKED -> "Stacked"
                                ClockStyle.MONO -> "Mono"
                            }
                            SegmentedChip(
                                label = label,
                                selected = prefs.clockStyle == style,
                                onClick = { onClockStyleChange(style) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    LabeledSlider(
                        label = "${strings.clockSizeLabel} (${(prefs.clockScale * 100).roundToInt()}%)",
                        value = prefs.clockScale,
                        range = 0.85f..1.55f,
                        onValueChange = onClockScaleChange
                    )

                    LabeledSlider(
                        label = "${strings.homeTopOffsetLabel} (${prefs.homeTopOffsetDp.roundToInt()} dp)",
                        value = prefs.homeTopOffsetDp,
                        range = 36f..220f,
                        onValueChange = onHomeTopOffsetChange
                    )

                    LabeledSlider(
                        label = "${strings.iconSizeLabel} (${prefs.iconSizeDp.roundToInt()} dp)",
                        value = prefs.iconSizeDp,
                        range = 30f..54f,
                        onValueChange = onIconSizeChange
                    )

                    LabeledSlider(
                        label = "${strings.appSpacingLabel} (${prefs.appRowSpacingDp.roundToInt()} dp)",
                        value = prefs.appRowSpacingDp,
                        range = 0f..16f,
                        onValueChange = onAppSpacingChange
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                    HorizontalDivider(color = Color(0x1FFFFFFF))
                    Spacer(modifier = Modifier.height(6.dp))

                    ToggleRow(strings.clockCenteredLabel, prefs.clockCentered, onClockCenteredChange)
                    ToggleRow(strings.clock24Hour, prefs.use24HourClock, onClock24hChange)
                    ToggleRow(strings.showAppIconsLabel, prefs.showAppIcons, onShowAppIconsChange)
                    ToggleRow(strings.showWeatherLabel, prefs.showWeather, onShowWeatherChange)
                    ToggleRow(strings.showCalendarLabel, prefs.showCalendar, onShowCalendarChange)
                    ToggleRow(strings.pinNotesOnHomeLabel, prefs.pinNotesOnHome, onPinNotesOnHomeChange)
                }
            }

            // 3. Favorites
            item {
                SettingsCard(title = strings.favoritesSection) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenFavoritesPicker)
                            .padding(vertical = 8.dp),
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
                }
            }

            // 4. Icons & Icon Packs
            item {
                SettingsCard(title = strings.iconsSection) {
                    IconOptionRow(
                        title = strings.iconStyleSystem,
                        subtitle = null,
                        selected = prefs.iconStyle is IconStyle.System,
                        onClick = { onIconStyleChange(IconStyle.System) }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    IconOptionRow(
                        title = strings.iconStyleMonochrome,
                        subtitle = strings.iconStyleMonochromeDesc,
                        selected = prefs.iconStyle is IconStyle.Monochrome,
                        onClick = { onIconStyleChange(IconStyle.Monochrome) }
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
                            Spacer(modifier = Modifier.height(6.dp))
                            ToggleRow(
                                label = strings.autoMonochromeUnthemed,
                                checked = prefs.autoMonochromeUnthemed,
                                onCheckedChange = onAutoMonochromeUnthemedChange
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = strings.noCustomIconPacksHint,
                            color = MnmlColors.MutedWhite,
                            fontSize = 12.sp,
                            lineHeight = 16.5.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = Color(0x1FFFFFFF))
                    Spacer(modifier = Modifier.height(6.dp))

                    ToggleRow(strings.circularIconsLabel, prefs.circularIcons, onCircularIconsChange)
                }
            }

            // 5. Weather (Yr.no / Open-Meteo)
            item {
                SettingsCard(title = strings.weatherSection) {
                    // Current status preview so user can verify detected city & accuracy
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

                    Text(
                        text = strings.weatherProviderLabel,
                        color = MnmlColors.MutedWhite,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SegmentedChip(
                            label = "Yr.no (MET)",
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

                    Spacer(modifier = Modifier.height(10.dp))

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

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF23212A))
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

                    Spacer(modifier = Modifier.height(14.dp))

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
                            IconButton(
                                onClick = onRefreshWeather,
                                modifier = Modifier.size(34.dp)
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

            // 6. Google Calendar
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

            // 7. Hidden Apps
            item {
                SettingsCard(title = strings.hiddenAppsSection) {
                    if (state.hiddenApps.isEmpty()) {
                        Text(
                            text = strings.noHiddenApps,
                            color = MnmlColors.MutedWhite,
                            fontSize = 14.sp
                        )
                    } else {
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

            // 8. Appearance & Language
            item {
                SettingsCard(title = strings.appearanceSection) {
                    LabeledSlider(
                        label = "${strings.wallpaperDim} (${(prefs.wallpaperScrimAlpha * 100).toInt()}%)",
                        value = prefs.wallpaperScrimAlpha,
                        range = 0f..0.45f,
                        onValueChange = onScrimChange
                    )

                    Spacer(modifier = Modifier.height(6.dp))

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

            // 9. Updates (GitHub Releases OTA)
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
                            Text(
                                text = "${strings.updateAvailable}: ${status.release.tagName}",
                                color = MnmlColors.PureWhite,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (status.release.releaseNotes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = status.release.releaseNotes,
                                    color = MnmlColors.SoftWhite,
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.5.sp,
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

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Text(
        text = label,
        color = MnmlColors.SoftWhite,
        fontSize = 13.5.sp
    )
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = range,
        colors = SliderDefaults.colors(
            thumbColor = MnmlColors.PureWhite,
            activeTrackColor = MnmlColors.PureWhite
        )
    )
}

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
    onMoveFavorite: (AppInfo, Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val favoriteKeySet = favoriteApps.map { it.key }.toSet()
    val nonFavorites = allApps.filter { it.key !in favoriteKeySet && it.key !in hiddenKeys }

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
                text = strings.favoritesSection,
                color = MnmlColors.PureWhite,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold
            )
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
                itemsIndexed(items = favoriteApps, key = { _, app -> "fav_${app.key}" }) { idx, app ->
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (idx > 0) {
                                    IconButton(
                                        onClick = { onMoveFavorite(app, -1) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowUpward,
                                            contentDescription = strings.moveUp,
                                            tint = MnmlColors.SoftWhite,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (idx < favoriteApps.lastIndex) {
                                    IconButton(
                                        onClick = { onMoveFavorite(app, 1) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowDownward,
                                            contentDescription = strings.moveDown,
                                            tint = MnmlColors.SoftWhite,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onToggleFavorite(app) },
                                    modifier = Modifier.size(34.dp)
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
