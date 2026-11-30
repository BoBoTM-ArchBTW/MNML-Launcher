package com.mnml.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.FilterDrama
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.calendar.CalendarEvent
import com.mnml.launcher.data.calendar.CalendarLogic
import com.mnml.launcher.data.prefs.TemperatureUnit
import com.mnml.launcher.data.weather.WeatherCondition
import com.mnml.launcher.data.weather.WeatherSnapshot
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import com.mnml.launcher.ui.theme.WallpaperTextShadow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun AtAGlanceHeader(
    nowMillis: Long,
    use24HourClock: Boolean,
    temperatureUnit: TemperatureUnit,
    weather: WeatherSnapshot?,
    weatherNeedsPermission: Boolean,
    weatherNeedsManualCity: Boolean,
    nextEvent: CalendarEvent?,
    calendarNeedsPermission: Boolean,
    showDefaultHomeBanner: Boolean,
    onClockClick: () -> Unit,
    onDateClick: () -> Unit,
    onWeatherClick: () -> Unit,
    onEventClick: (CalendarEvent) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onSetDefaultHomeClick: () -> Unit,
    onDismissHomeBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val locale = if (strings.isCzech) Locale("cs") else Locale.ENGLISH
    val zonedNow = remember(nowMillis) {
        Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault())
    }

    val timeText = remember(zonedNow, use24HourClock) {
        val pattern = if (use24HourClock) "HH:mm" else "h:mm"
        zonedNow.format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
    }

    val dateText = remember(zonedNow, locale) {
        zonedNow.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale))
    }

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        // Large minimalist clock
        Text(
            text = timeText,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClockClick)
                .padding(vertical = 2.dp),
            style = TextStyle(
                color = MnmlColors.PureWhite,
                fontSize = 56.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = (-1.5).sp,
                fontFeatureSettings = "tnum",
                shadow = WallpaperTextShadow
            )
        )

        Spacer(modifier = Modifier.height(2.dp))

        // Date + Weather row directly under clock
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = dateText,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onDateClick)
                    .padding(vertical = 3.dp),
                style = TextStyle(
                    color = MnmlColors.SoftWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    shadow = WallpaperTextShadow
                )
            )

            Text(
                text = "  ·  ",
                style = TextStyle(
                    color = MnmlColors.MutedWhite,
                    fontSize = 15.sp,
                    shadow = WallpaperTextShadow
                )
            )

            if (weather != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onWeatherClick)
                        .padding(vertical = 3.dp, horizontal = 2.dp)
                ) {
                    Icon(
                        imageVector = weatherIconFor(weather.condition),
                        contentDescription = null,
                        tint = MnmlColors.SoftWhite,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = weather.formattedTemperature(temperatureUnit),
                        style = TextStyle(
                            color = MnmlColors.SoftWhite,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal,
                            shadow = WallpaperTextShadow
                        )
                    )
                }
            } else if (weatherNeedsPermission || weatherNeedsManualCity) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onWeatherClick)
                        .padding(vertical = 3.dp, horizontal = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MnmlColors.MutedWhite,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.setWeather,
                        style = TextStyle(
                            color = MnmlColors.MutedWhite,
                            fontSize = 14.sp,
                            shadow = WallpaperTextShadow
                        )
                    )
                }
            }
        }

        // Next Google Calendar event directly under Date & Weather
        if (nextEvent != null) {
            Spacer(modifier = Modifier.height(5.dp))
            val timePrefix = remember(nextEvent, nowMillis, use24HourClock, strings.isCzech) {
                CalendarLogic.formatEventTimePrefix(
                    event = nextEvent,
                    nowMillis = nowMillis,
                    use24Hour = use24HourClock,
                    isCzech = strings.isCzech
                )
            }
            val dotColor = remember(nextEvent.calendarColor) {
                if (nextEvent.calendarColor != 0) Color(nextEvent.calendarColor) else MnmlColors.SoftWhite
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onEventClick(nextEvent) }
                    .padding(vertical = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "$timePrefix · ${nextEvent.title}",
                    style = TextStyle(
                        color = MnmlColors.SoftWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal,
                        shadow = WallpaperTextShadow
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else if (calendarNeedsPermission) {
            Spacer(modifier = Modifier.height(5.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onRequestCalendarPermission)
                    .padding(vertical = 3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarToday,
                    contentDescription = null,
                    tint = MnmlColors.MutedWhite,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.connectCalendar,
                    style = TextStyle(
                        color = MnmlColors.MutedWhite,
                        fontSize = 13.sp,
                        shadow = WallpaperTextShadow
                    )
                )
            }
        }

        // Optional Niagara-style frosted banner when MNML is not yet default home screen
        if (showDefaultHomeBanner) {
            Spacer(modifier = Modifier.height(14.dp))
            DefaultHomeBanner(
                onSetAsHome = onSetDefaultHomeClick,
                onDismiss = onDismissHomeBanner
            )
        }
    }
}

@Composable
private fun DefaultHomeBanner(
    onSetAsHome: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MnmlColors.FrostedCard)
            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Color(0x33FFFFFF)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = null,
                    tint = MnmlColors.PureWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = strings.welcomeTitle,
                color = MnmlColors.PureWhite,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Normal
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.dismiss,
                color = MnmlColors.MutedWhite,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = strings.setAsHome,
                color = MnmlColors.PureWhite,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSetAsHome)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

fun weatherIconFor(condition: WeatherCondition): ImageVector = when (condition) {
    WeatherCondition.CLEAR_DAY -> Icons.Rounded.WbSunny
    WeatherCondition.CLEAR_NIGHT -> Icons.Rounded.NightsStay
    WeatherCondition.PARTLY_CLOUDY -> Icons.Rounded.FilterDrama
    WeatherCondition.CLOUDY -> Icons.Rounded.Cloud
    WeatherCondition.FOG -> Icons.Rounded.Cloud
    WeatherCondition.DRIZZLE -> Icons.Rounded.Grain
    WeatherCondition.RAIN -> Icons.Rounded.WaterDrop
    WeatherCondition.SNOW -> Icons.Rounded.AcUnit
    WeatherCondition.STORM -> Icons.Rounded.Thunderstorm
}
