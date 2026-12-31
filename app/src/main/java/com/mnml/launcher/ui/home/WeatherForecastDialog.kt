package com.mnml.launcher.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.FilterDrama
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.prefs.TemperatureUnit
import com.mnml.launcher.data.weather.CitySearchResult
import com.mnml.launcher.data.weather.DailyForecastPoint
import com.mnml.launcher.data.weather.HourlyForecastPoint
import com.mnml.launcher.data.weather.OpenMeteoClient
import com.mnml.launcher.data.weather.WeatherCodeMapper
import com.mnml.launcher.data.weather.WeatherCondition
import com.mnml.launcher.data.weather.WeatherSnapshot
import com.mnml.launcher.ui.components.OriginExpandingPopup
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class ForecastRangeTab {
    HOURLY_12H,
    DAILY_5D
}

/**
 * Pure B&W minimalist weather forecast popup with instant 12-hour / 5-day switcher,
 * inline city lookup, and smooth origin-expanding animation from the tapped weather readout.
 */
@Composable
fun WeatherForecastDialog(
    visible: Boolean,
    anchorCenterInRoot: Offset?,
    weather: WeatherSnapshot?,
    temperatureUnit: TemperatureUnit,
    use24HourClock: Boolean,
    isRefreshing: Boolean,
    errorMessage: String?,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val isCz = strings.isCzech
    val scope = rememberCoroutineScope()
    val zone = remember { ZoneId.systemDefault() }
    val locale = remember(isCz) { if (isCz) Locale("cs", "CZ") else Locale.US }
    val hourFormatter = remember(use24HourClock) {
        DateTimeFormatter.ofPattern(if (use24HourClock) "HH:mm" else "h a", Locale.US)
    }
    val updatedFormatter = remember(use24HourClock) {
        DateTimeFormatter.ofPattern(if (use24HourClock) "HH:mm" else "h:mm a", Locale.US)
    }
    val dayOfWeekFormatter = remember(locale) {
        DateTimeFormatter.ofPattern("EEE", locale)
    }
    val shortDateFormatter = remember(isCz, locale) {
        DateTimeFormatter.ofPattern(if (isCz) "d. M." else "MMM d", locale)
    }

    var selectedTab by remember { mutableStateOf(ForecastRangeTab.HOURLY_12H) }

    // Inline temporary city lookup state (does not overwrite Home GPS/saved city)
    var isSearchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<CitySearchResult>>(emptyList()) }
    var isSearchingCities by remember { mutableStateOf(false) }
    var previewCity by remember { mutableStateOf<CitySearchResult?>(null) }
    var previewWeather by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var isLoadingPreview by remember { mutableStateOf(false) }
    var previewError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(visible) {
        if (!visible) {
            isSearchOpen = false
            searchQuery = ""
            searchResults = emptyList()
        }
    }

    LaunchedEffect(searchQuery, isSearchOpen) {
        if (!isSearchOpen) {
            searchResults = emptyList()
            isSearchingCities = false
            return@LaunchedEffect
        }
        val trimmed = searchQuery.trim()
        if (trimmed.length < 2) {
            searchResults = emptyList()
            isSearchingCities = false
            return@LaunchedEffect
        }
        isSearchingCities = true
        delay(260L)
        val found = withContext(Dispatchers.IO) {
            runCatching { OpenMeteoClient.searchCities(trimmed, count = 5) }.getOrDefault(emptyList())
        }
        searchResults = found
        isSearchingCities = false
    }

    fun loadPreviewCity(city: CitySearchResult) {
        previewCity = city
        isSearchOpen = false
        searchQuery = ""
        searchResults = emptyList()
        previewError = null
        isLoadingPreview = true
        scope.launch {
            val fetched = withContext(Dispatchers.IO) {
                runCatching {
                    OpenMeteoClient.fetchCurrentWeather(
                        latitude = city.latitude,
                        longitude = city.longitude,
                        locationLabel = city.name
                    )
                }
            }
            fetched.onSuccess { snapshot ->
                previewWeather = snapshot
                previewError = null
            }.onFailure { err ->
                previewError = err.message ?: if (isCz) "Nepodařilo se načíst počasí" else "Failed to load weather"
            }
            isLoadingPreview = false
        }
    }

    val activeWeather = if (previewCity != null) previewWeather else weather
    val activeRefreshing = if (previewCity != null) isLoadingPreview else isRefreshing
    val activeError = if (previewCity != null) previewError else errorMessage

    OriginExpandingPopup(
        visible = visible,
        anchorCenterInRoot = anchorCenterInRoot,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(MnmlColors.CardSurface)
                .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(26.dp))
                .verticalScroll(rememberScrollState())
                .padding(top = 18.dp, bottom = 16.dp)
        ) {
            // Top bar: Location + Search City + Refresh + Close
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = previewCity?.name
                        ?: activeWeather?.locationLabel?.ifBlank { "GPS" }
                        ?: strings.weatherSection,
                    color = MnmlColors.PureWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (isSearchOpen) MnmlColors.PureWhite else MnmlColors.ElevatedSurface)
                        .clickable {
                            isSearchOpen = !isSearchOpen
                            if (!isSearchOpen) {
                                searchQuery = ""
                                searchResults = emptyList()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = if (isCz) "Hledat město" else "Search city",
                        tint = if (isSearchOpen) MnmlColors.OnLight else MnmlColors.SoftWhite,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MnmlColors.ElevatedSurface)
                        .clickable(enabled = !activeRefreshing) {
                            val city = previewCity
                            if (city != null) {
                                loadPreviewCity(city)
                            } else {
                                onRefresh()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (activeRefreshing) {
                        CircularProgressIndicator(
                            strokeWidth = 1.8.dp,
                            color = MnmlColors.PureWhite,
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = strings.refreshNow,
                            tint = MnmlColors.SoftWhite,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MnmlColors.ElevatedSurface)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = strings.dismiss,
                        tint = MnmlColors.SoftWhite,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Back-to-current-location pill when previewing another city
            AnimatedVisibility(visible = previewCity != null && !isSearchOpen) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MnmlColors.ElevatedSurface)
                        .border(0.6.dp, MnmlColors.SubtleBorder, RoundedCornerShape(10.dp))
                        .clickable {
                            previewCity = null
                            previewWeather = null
                            previewError = null
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = null,
                        tint = MnmlColors.SoftWhite,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isCz) "Zpět na aktuální polohu" else "Back to current location",
                        color = MnmlColors.SoftWhite,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Expandable inline city search bar + live results
            AnimatedVisibility(visible = isSearchOpen) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(top = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MnmlColors.ElevatedSurface)
                            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MnmlColors.MutedWhite,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = if (isCz) "Hledat město (např. Praha)…" else "Search city (e.g. Prague)…",
                                    color = MnmlColors.MutedWhite,
                                    fontSize = 13.5.sp
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it.take(48) },
                                singleLine = true,
                                cursorBrush = SolidColor(MnmlColors.PureWhite),
                                textStyle = LocalTextStyle.current.copy(
                                    color = MnmlColors.PureWhite,
                                    fontSize = 13.5.sp
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (isSearchingCities) {
                            CircularProgressIndicator(
                                strokeWidth = 1.6.dp,
                                color = MnmlColors.PureWhite,
                                modifier = Modifier.size(14.dp)
                            )
                        } else if (searchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = MnmlColors.MutedWhite,
                                modifier = Modifier
                                    .size(15.dp)
                                    .clickable {
                                        searchQuery = ""
                                        searchResults = emptyList()
                                    }
                            )
                        }
                    }

                    if (searchResults.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MnmlColors.ElevatedSurface.copy(alpha = 0.85f))
                                .border(0.6.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                        ) {
                            searchResults.forEachIndexed { idx, city ->
                                if (idx > 0) {
                                    HorizontalDivider(color = MnmlColors.Divider)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { loadPreviewCity(city) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = city.displayName,
                                        color = MnmlColors.PureWhite,
                                        fontSize = 13.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    } else if (searchQuery.trim().length >= 2 && !isSearchingCities) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isCz) "Město nenalezeno" else "No cities found",
                            color = MnmlColors.MutedWhite,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Current hero summary
            if (activeWeather != null) {
                val conditionText = if (isCz) {
                    WeatherCodeMapper.czechDescription(activeWeather.condition)
                } else {
                    WeatherCodeMapper.englishDescription(activeWeather.condition)
                }
                val apparent = activeWeather.formattedApparentTemperature(temperatureUnit)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeWeather.formattedTemperature(temperatureUnit),
                        color = MnmlColors.PureWhite,
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-1.5).sp
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = popupWeatherIconFor(activeWeather.condition),
                                contentDescription = null,
                                tint = MnmlColors.PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = conditionText,
                                color = MnmlColors.PureWhite,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (apparent != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isCz) "Pocitově $apparent" else "Feels like $apparent",
                                color = MnmlColors.MutedWhite,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
            }

            if (!activeError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = activeError,
                    color = MnmlColors.BatteryLow,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(
                color = MnmlColors.Divider,
                modifier = Modifier.padding(horizontal = 18.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Segmented Switcher: 12 Hours / 5 Days
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MnmlColors.ElevatedSurface)
                    .border(0.6.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                ForecastTabPill(
                    label = if (isCz) "12 hodin" else "12 Hours",
                    selected = selectedTab == ForecastRangeTab.HOURLY_12H,
                    onClick = { selectedTab = ForecastRangeTab.HOURLY_12H },
                    modifier = Modifier.weight(1f)
                )
                ForecastTabPill(
                    label = if (isCz) "5 dní" else "5 Days",
                    selected = selectedTab == ForecastRangeTab.DAILY_5D,
                    onClick = { selectedTab = ForecastRangeTab.DAILY_5D },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                label = "forecast_tab_content"
            ) { tab ->
                when (tab) {
                    ForecastRangeTab.HOURLY_12H -> {
                        val hourly = activeWeather?.hourlyForecast.orEmpty()
                        if (hourly.isNotEmpty()) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(hourly) { index, point ->
                                    HourlyForecastTile(
                                        point = point,
                                        isFirst = index == 0,
                                        hourLabel = if (index == 0) {
                                            if (isCz) "Teď" else "Now"
                                        } else {
                                            Instant.ofEpochMilli(point.epochMillis)
                                                .atZone(zone)
                                                .format(hourFormatter)
                                        },
                                        temperatureUnit = temperatureUnit
                                    )
                                }
                            }
                        } else {
                            ForecastLoadingState(
                                isRefreshing = activeRefreshing,
                                text = if (isCz) "Načítám hodinovou předpověď…" else "Loading hourly forecast…"
                            )
                        }
                    }

                    ForecastRangeTab.DAILY_5D -> {
                        val daily = activeWeather?.dailyForecast.orEmpty()
                        if (daily.isNotEmpty()) {
                            val overallMin = daily.minOf { it.tempMinCelsius }
                            val overallMax = daily.maxOf { it.tempMaxCelsius }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                daily.forEachIndexed { index, point ->
                                    val zoned = Instant.ofEpochMilli(point.epochMillis).atZone(zone)
                                    val dayLabel = when (index) {
                                        0 -> if (isCz) "Dnes" else "Today"
                                        1 -> if (isCz) "Zítra" else "Tomorrow"
                                        else -> zoned.format(dayOfWeekFormatter)
                                            .replaceFirstChar { it.titlecase(locale) }
                                    }
                                    val dateSubLabel = zoned.format(shortDateFormatter)
                                    DailyForecastRow(
                                        point = point,
                                        dayLabel = dayLabel,
                                        dateLabel = dateSubLabel,
                                        isToday = index == 0,
                                        overallMinC = overallMin,
                                        overallMaxC = overallMax,
                                        temperatureUnit = temperatureUnit
                                    )
                                }
                            }
                        } else {
                            ForecastLoadingState(
                                isRefreshing = activeRefreshing,
                                text = if (isCz) "Načítám 5denní předpověď…" else "Loading 5-day forecast…"
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Footer: updated timestamp + Weather Settings link
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val updatedLabel = activeWeather?.let { w ->
                    val t = Instant.ofEpochMilli(w.updatedAtMillis).atZone(zone).format(updatedFormatter)
                    "Open-Meteo · $t"
                } ?: "Open-Meteo"

                Text(
                    text = updatedLabel,
                    color = MnmlColors.MutedWhite,
                    fontSize = 11.5.sp
                )

                Text(
                    text = if (isCz) "Nastavení počasí" else "Weather settings",
                    color = MnmlColors.SoftWhite,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MnmlColors.ElevatedSurface)
                        .clickable {
                            onDismiss()
                            onOpenSettings()
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun ForecastTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) MnmlColors.PureWhite else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) MnmlColors.OnLight else MnmlColors.MutedWhite,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun ForecastLoadingState(
    isRefreshing: Boolean,
    text: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isRefreshing) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = MnmlColors.PureWhite,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Text(
                text = text,
                color = MnmlColors.MutedWhite,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun DailyForecastRow(
    point: DailyForecastPoint,
    dayLabel: String,
    dateLabel: String,
    isToday: Boolean,
    overallMinC: Double,
    overallMaxC: Double,
    temperatureUnit: TemperatureUnit
) {
    val span = (overallMaxC - overallMinC).coerceAtLeast(1.0)
    val startFraction = ((point.tempMinCelsius - overallMinC) / span).toFloat().coerceIn(0f, 1f)
    val endFraction = ((point.tempMaxCelsius - overallMinC) / span).toFloat().coerceIn(startFraction, 1f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isToday) Color(0x1CFFFFFF) else MnmlColors.ElevatedSurface)
            .border(
                width = if (isToday) 0.85.dp else 0.5.dp,
                color = if (isToday) Color(0x44FFFFFF) else MnmlColors.SubtleBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.width(68.dp)) {
            Text(
                text = dayLabel,
                color = MnmlColors.PureWhite,
                fontSize = 13.sp,
                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = dateLabel,
                color = MnmlColors.MutedWhite,
                fontSize = 10.5.sp,
                maxLines = 1
            )
        }

        Row(
            modifier = Modifier.width(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = popupWeatherIconFor(point.condition),
                contentDescription = null,
                tint = MnmlColors.PureWhite,
                modifier = Modifier.size(18.dp)
            )
            val precip = point.precipitationProbability ?: 0
            if (precip > 0) {
                Text(
                    text = "$precip%",
                    color = MnmlColors.MutedWhite,
                    fontSize = 10.5.sp,
                    maxLines = 1
                )
            }
        }

        Text(
            text = point.formattedMin(temperatureUnit),
            color = MnmlColors.MutedWhite,
            fontSize = 12.5.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.width(30.dp)
        )

        Spacer(modifier = Modifier.width(8.dp))

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .height(5.dp)
                .clip(CircleShape)
                .background(Color(0x26FFFFFF))
        ) {
            val totalW = maxWidth
            val barStart = totalW * startFraction
            val barWidth = (totalW * (endFraction - startFraction)).coerceAtLeast(8.dp)
            Box(
                modifier = Modifier
                    .offset(x = barStart)
                    .width(barWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(if (isToday) MnmlColors.PureWhite else MnmlColors.SoftWhite.copy(alpha = 0.85f))
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = point.formattedMax(temperatureUnit),
            color = MnmlColors.PureWhite,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = Modifier.width(32.dp)
        )
    }
}

@Composable
private fun HourlyForecastTile(
    point: HourlyForecastPoint,
    isFirst: Boolean,
    hourLabel: String,
    temperatureUnit: TemperatureUnit
) {
    Column(
        modifier = Modifier
            .width(62.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isFirst) Color(0x22FFFFFF) else MnmlColors.ElevatedSurface)
            .border(
                width = if (isFirst) 1.dp else 0.5.dp,
                color = if (isFirst) Color(0x55FFFFFF) else MnmlColors.SubtleBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = hourLabel,
            color = if (isFirst) MnmlColors.PureWhite else MnmlColors.MutedWhite,
            fontSize = 11.5.sp,
            fontWeight = if (isFirst) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(8.dp))
        Icon(
            imageVector = popupWeatherIconFor(point.condition),
            contentDescription = null,
            tint = MnmlColors.PureWhite,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = point.formattedTemperature(temperatureUnit),
            color = MnmlColors.PureWhite,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        val precip = point.precipitationProbability ?: 0
        if (precip > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.WaterDrop,
                    contentDescription = null,
                    tint = MnmlColors.MutedWhite,
                    modifier = Modifier.size(9.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = "$precip%",
                    color = MnmlColors.MutedWhite,
                    fontSize = 10.sp
                )
            }
        } else {
            Spacer(modifier = Modifier.height(13.dp))
        }
    }
}

private fun popupWeatherIconFor(condition: WeatherCondition): ImageVector = when (condition) {
    WeatherCondition.CLEAR_DAY -> Icons.Rounded.WbSunny
    WeatherCondition.CLEAR_NIGHT -> Icons.Rounded.NightsStay
    WeatherCondition.PARTLY_CLOUDY -> Icons.Rounded.FilterDrama
    WeatherCondition.CLOUDY -> Icons.Rounded.Cloud
    WeatherCondition.FOG -> Icons.Rounded.WbCloudy
    WeatherCondition.DRIZZLE -> Icons.Rounded.Grain
    WeatherCondition.RAIN -> Icons.Rounded.WaterDrop
    WeatherCondition.SNOW -> Icons.Rounded.AcUnit
    WeatherCondition.STORM -> Icons.Rounded.Thunderstorm
}
