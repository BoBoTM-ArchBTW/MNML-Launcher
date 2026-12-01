package com.mnml.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.FilterDrama
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mnml.launcher.data.prefs.TemperatureUnit
import com.mnml.launcher.data.weather.HourlyForecastPoint
import com.mnml.launcher.data.weather.WeatherCodeMapper
import com.mnml.launcher.data.weather.WeatherCondition
import com.mnml.launcher.data.weather.WeatherSnapshot
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure B&W minimalist 12-hour hourly weather forecast popup shown when tapping the weather chip
 * under the Home clock.
 */
@Composable
fun WeatherForecastDialog(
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
    val zone = remember { ZoneId.systemDefault() }
    val hourFormatter = remember(use24HourClock) {
        DateTimeFormatter.ofPattern(if (use24HourClock) "HH:mm" else "h a", Locale.US)
    }
    val updatedFormatter = remember(use24HourClock) {
        DateTimeFormatter.ofPattern(if (use24HourClock) "HH:mm" else "h:mm a", Locale.US)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(MnmlColors.CardSurface)
                .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(26.dp))
                .padding(top = 18.dp, bottom = 16.dp)
        ) {
            // Top bar: Location + Refresh + Close
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = weather?.locationLabel?.ifBlank { "GPS" } ?: strings.weatherSection,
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
                        .background(MnmlColors.ElevatedSurface)
                        .clickable(enabled = !isRefreshing, onClick = onRefresh),
                    contentAlignment = Alignment.Center
                ) {
                    if (isRefreshing) {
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

            Spacer(modifier = Modifier.height(14.dp))

            // Current hero summary
            if (weather != null) {
                val conditionText = if (isCz) {
                    WeatherCodeMapper.czechDescription(weather.condition)
                } else {
                    WeatherCodeMapper.englishDescription(weather.condition)
                }
                val apparent = weather.formattedApparentTemperature(temperatureUnit)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = weather.formattedTemperature(temperatureUnit),
                        color = MnmlColors.PureWhite,
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-1.5).sp
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = popupWeatherIconFor(weather.condition),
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

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMessage,
                    color = MnmlColors.BatteryLow,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(
                color = MnmlColors.Divider,
                modifier = Modifier.padding(horizontal = 18.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))

            // 12-hour forecast section label
            Text(
                text = if (isCz) "PŘEDPOVĚĎ NA 12 HODIN" else "NEXT 12 HOURS",
                color = MnmlColors.MutedWhite,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(horizontal = 18.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            val hourly = weather?.hourlyForecast.orEmpty()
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
                            text = if (isCz) "Načítám hodinovou předpověď…" else "Loading hourly forecast…",
                            color = MnmlColors.MutedWhite,
                            fontSize = 13.sp
                        )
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
                val updatedLabel = weather?.let { w ->
                    val t = Instant.ofEpochMilli(w.updatedAtMillis).atZone(zone).format(updatedFormatter)
                    if (isCz) "Open-Meteo · $t" else "Open-Meteo · $t"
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
