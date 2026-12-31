package com.mnml.launcher.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bolt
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.calendar.CalendarEvent
import com.mnml.launcher.data.calendar.CalendarLogic
import com.mnml.launcher.data.prefs.ClockStyle
import com.mnml.launcher.data.prefs.TemperatureUnit
import com.mnml.launcher.data.system.BatteryStatus
import com.mnml.launcher.data.system.ClockStatusLogic
import com.mnml.launcher.data.weather.WeatherCondition
import com.mnml.launcher.data.weather.WeatherSnapshot
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import com.mnml.launcher.ui.theme.WallpaperTextShadow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun AtAGlanceHeader(
    nowMillis: Long,
    use24HourClock: Boolean,
    clockStyle: ClockStyle,
    clockScale: Float,
    clockCentered: Boolean,
    showWeather: Boolean,
    showCalendar: Boolean,
    showBattery: Boolean,
    showNextAlarm: Boolean,
    temperatureUnit: TemperatureUnit,
    weather: WeatherSnapshot?,
    weatherNeedsPermission: Boolean,
    weatherNeedsManualCity: Boolean,
    batteryStatus: BatteryStatus?,
    nextAlarmTriggerMillis: Long?,
    nextEvent: CalendarEvent?,
    calendarNeedsPermission: Boolean,
    showDefaultHomeBanner: Boolean,
    onClockClick: () -> Unit,
    onClockLongClick: () -> Unit,
    onDateClick: () -> Unit,
    onWeatherClick: (Offset?) -> Unit,
    onBatteryClick: (Offset?) -> Unit,
    onAlarmClick: () -> Unit,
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

    val hourText = remember(zonedNow, use24HourClock) {
        zonedNow.format(DateTimeFormatter.ofPattern(if (use24HourClock) "HH" else "h", Locale.ENGLISH))
    }
    val minuteText = remember(zonedNow) {
        zonedNow.format(DateTimeFormatter.ofPattern("mm", Locale.ENGLISH))
    }
    val timeText = "$hourText:$minuteText"

    val dateText = remember(zonedNow, locale) {
        zonedNow.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale))
    }

    val formattedAlarm = remember(nextAlarmTriggerMillis, nowMillis, use24HourClock, strings.isCzech) {
        nextAlarmTriggerMillis?.let { trigger ->
            ClockStatusLogic.formatNextAlarm(
                triggerTimeMillis = trigger,
                nowMillis = nowMillis,
                use24Hour = use24HourClock,
                isCzech = strings.isCzech
            )
        }
    }

    var batteryAnchor by remember { mutableStateOf<Offset?>(null) }
    var weatherAnchor by remember { mutableStateOf<Offset?>(null) }

    val colAlignment = if (clockCentered) Alignment.CenterHorizontally else Alignment.Start
    val rowArrangement = if (clockCentered) Arrangement.Center else Arrangement.Start
    val flowArrangement = if (clockCentered) {
        Arrangement.Center
    } else {
        Arrangement.Start
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = colAlignment
    ) {
        val appFont = com.mnml.launcher.ui.theme.LocalAppFontFamily.current

        // Next Alarm cleanly above the Clock (matching date typography)
        if (showNextAlarm && formattedAlarm != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = rowArrangement,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAlarmClick)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Alarm,
                    contentDescription = null,
                    tint = MnmlColors.SoftWhite,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = formattedAlarm,
                    style = TextStyle(
                        fontFamily = appFont,
                        color = MnmlColors.SoftWhite,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Normal,
                        fontFeatureSettings = "tnum",
                        shadow = WallpaperTextShadow
                    )
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
        }

        // Styled Clock (tap = Clock app, long-press = Live Clock Editor)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .combinedClickable(
                    onClick = onClockClick,
                    onLongClick = onClockLongClick
                )
                .padding(vertical = 2.dp)
        ) {
            when (clockStyle) {
                ClockStyle.MINIMAL -> {
                    Text(
                        text = timeText,
                        style = TextStyle(
                            fontFamily = appFont,
                            color = MnmlColors.PureWhite,
                            fontSize = (58f * clockScale).sp,
                            fontWeight = FontWeight.Light,
                            letterSpacing = (-2f * clockScale).sp,
                            fontFeatureSettings = "tnum",
                            shadow = WallpaperTextShadow
                        )
                    )
                }

                ClockStyle.BOLD -> {
                    Text(
                        text = timeText,
                        style = TextStyle(
                            fontFamily = appFont,
                            color = MnmlColors.PureWhite,
                            fontSize = (62f * clockScale).sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-2.4f * clockScale).sp,
                            fontFeatureSettings = "tnum",
                            shadow = WallpaperTextShadow
                        )
                    )
                }

                ClockStyle.STACKED -> {
                    val stackedSize = (64f * clockScale).sp
                    Column(horizontalAlignment = colAlignment) {
                        Text(
                            text = hourText,
                            style = TextStyle(
                                fontFamily = appFont,
                                color = MnmlColors.PureWhite,
                                fontSize = stackedSize,
                                lineHeight = (58f * clockScale).sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-2.5f * clockScale).sp,
                                fontFeatureSettings = "tnum",
                                shadow = WallpaperTextShadow
                            )
                        )
                        Text(
                            text = minuteText,
                            style = TextStyle(
                                fontFamily = appFont,
                                color = MnmlColors.SoftWhite,
                                fontSize = stackedSize,
                                lineHeight = (58f * clockScale).sp,
                                fontWeight = FontWeight.Light,
                                letterSpacing = (-2.5f * clockScale).sp,
                                fontFeatureSettings = "tnum",
                                shadow = WallpaperTextShadow
                            )
                        )
                    }
                }

                ClockStyle.MONO -> {
                    Text(
                        text = timeText,
                        style = TextStyle(
                            color = MnmlColors.PureWhite,
                            fontFamily = FontFamily.Monospace,
                            fontSize = (52f * clockScale).sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.5.sp,
                            fontFeatureSettings = "tnum",
                            shadow = WallpaperTextShadow
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Info row below Clock: Date · Battery (with Bolt + ETA when charging) · Weather
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = flowArrangement,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = dateText,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onDateClick)
                    .padding(vertical = 3.dp),
                style = TextStyle(
                    fontFamily = appFont,
                    color = MnmlColors.SoftWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    shadow = WallpaperTextShadow
                )
            )

            if (showBattery && batteryStatus != null) {
                val isLow = !batteryStatus.isCharging && batteryStatus.percent <= 15
                val tint = if (isLow) MnmlColors.BatteryLow else MnmlColors.SoftWhite
                val chargeEta = remember(batteryStatus) {
                    if (batteryStatus.isCharging) {
                        ClockStatusLogic.formatChargeTimeRemaining(batteryStatus.chargeTimeRemainingMs)
                    } else {
                        null
                    }
                }
                val batteryText = if (chargeEta != null) {
                    "${batteryStatus.percent}% ($chargeEta)"
                } else {
                    "${batteryStatus.percent}%"
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "  ·  ",
                        style = TextStyle(
                            fontFamily = appFont,
                            color = MnmlColors.MutedWhite,
                            fontSize = 15.sp,
                            shadow = WallpaperTextShadow
                        )
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .onGloballyPositioned { coords ->
                                batteryAnchor = coords.boundsInRoot().center
                            }
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onBatteryClick(batteryAnchor) }
                            .padding(vertical = 3.dp, horizontal = 2.dp)
                    ) {
                        if (batteryStatus.isCharging) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                        }
                        Text(
                            text = batteryText,
                            style = TextStyle(
                                fontFamily = appFont,
                                color = tint,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Normal,
                                fontFeatureSettings = "tnum",
                                shadow = WallpaperTextShadow
                            )
                        )
                    }
                }
            }

            if (showWeather) {
                if (weather != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "  ·  ",
                            style = TextStyle(
                                fontFamily = appFont,
                                color = MnmlColors.MutedWhite,
                                fontSize = 15.sp,
                                shadow = WallpaperTextShadow
                            )
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .onGloballyPositioned { coords ->
                                    weatherAnchor = coords.boundsInRoot().center
                                }
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onWeatherClick(weatherAnchor) }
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
                                    fontFamily = appFont,
                                    color = MnmlColors.SoftWhite,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Normal,
                                    shadow = WallpaperTextShadow
                                )
                            )
                        }
                    }
                } else if (weatherNeedsPermission || weatherNeedsManualCity) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "  ·  ",
                            style = TextStyle(
                                fontFamily = appFont,
                                color = MnmlColors.MutedWhite,
                                fontSize = 15.sp,
                                shadow = WallpaperTextShadow
                            )
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .onGloballyPositioned { coords ->
                                    weatherAnchor = coords.boundsInRoot().center
                                }
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onWeatherClick(weatherAnchor) }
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
                                    fontFamily = appFont,
                                    color = MnmlColors.MutedWhite,
                                    fontSize = 14.sp,
                                    shadow = WallpaperTextShadow
                                )
                            )
                        }
                    }
                }
            }
        }

        // Next Google Calendar event
        if (showCalendar) {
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
                    horizontalArrangement = rowArrangement,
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
                            fontFamily = appFont,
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
                    horizontalArrangement = rowArrangement,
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
                            fontFamily = appFont,
                            color = MnmlColors.MutedWhite,
                            fontSize = 13.5.sp,
                            shadow = WallpaperTextShadow
                        )
                    )
                }
            }
        }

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
