package com.mnml.launcher.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnml.launcher.data.prefs.ClockStyle
import com.mnml.launcher.data.prefs.LauncherPreferences
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import kotlin.math.abs

/**
 * Compact live-preview bottom panel opened by long-pressing the Clock on the Home screen.
 * Intentionally uses no full-screen dark scrim so the real clock stays 100% visible above it.
 */
@Composable
fun ClockEditorSheet(
    prefs: LauncherPreferences,
    onClockStyleChange: (ClockStyle) -> Unit,
    onClockScaleChange: (Float) -> Unit,
    onClockCenteredChange: (Boolean) -> Unit,
    onClock24hChange: (Boolean) -> Unit,
    onShowWeatherChange: (Boolean) -> Unit,
    onShowCalendarChange: (Boolean) -> Unit,
    onShowBatteryChange: (Boolean) -> Unit,
    onShowNextAlarmChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val sizePresets = remember {
        listOf(
            "S" to 0.90f,
            "M" to 1.12f,
            "L" to 1.34f,
            "XL" to 1.55f
        )
    }
    val closestSize = sizePresets.minByOrNull { abs(it.second - prefs.clockScale) }?.first ?: "M"

    Box(modifier = modifier.fillMaxSize()) {
        // Tap anywhere above the panel to dismiss cleanly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(MnmlColors.SheetSurface)
                .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(26.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (strings.isCzech) "Hodiny" else "Clock",
                    color = MnmlColors.PureWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = strings.done,
                    color = MnmlColors.OnLight,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MnmlColors.PureWhite)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 1. Style chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClockStyle.entries.forEach { style ->
                    val label = when (style) {
                        ClockStyle.MINIMAL -> "Minimal"
                        ClockStyle.BOLD -> "Bold"
                        ClockStyle.STACKED -> "Stacked"
                        ClockStyle.MONO -> "Mono"
                    }
                    CompactPill(
                        label = label,
                        selected = prefs.clockStyle == style,
                        onClick = { onClockStyleChange(style) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 2. Size presets (S / M / L / XL)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sizePresets.forEach { (label, scale) ->
                    CompactPill(
                        label = label,
                        selected = closestSize == label,
                        onClick = { onClockScaleChange(scale) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3. Layout & format quick toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactPill(
                    label = if (strings.isCzech) "Na střed" else "Center",
                    selected = prefs.clockCentered,
                    onClick = { onClockCenteredChange(!prefs.clockCentered) },
                    modifier = Modifier.weight(1f)
                )
                CompactPill(
                    label = "24h",
                    selected = prefs.use24HourClock,
                    onClick = { onClock24hChange(!prefs.use24HourClock) },
                    modifier = Modifier.weight(0.78f)
                )
                CompactPill(
                    label = if (strings.isCzech) "Počasí" else "Weather",
                    selected = prefs.showWeather,
                    onClick = { onShowWeatherChange(!prefs.showWeather) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 4. Info badges toggles (Calendar, Battery, Next Alarm)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactPill(
                    label = if (strings.isCzech) "Kalendář" else "Calendar",
                    selected = prefs.showCalendar,
                    onClick = { onShowCalendarChange(!prefs.showCalendar) },
                    modifier = Modifier.weight(1f)
                )
                CompactPill(
                    label = if (strings.isCzech) "Baterie" else "Battery",
                    selected = prefs.showBattery,
                    onClick = { onShowBatteryChange(!prefs.showBattery) },
                    modifier = Modifier.weight(1f)
                )
                CompactPill(
                    label = if (strings.isCzech) "Budík" else "Alarm",
                    selected = prefs.showNextAlarm,
                    onClick = { onShowNextAlarmChange(!prefs.showNextAlarm) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CompactPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) MnmlColors.PureWhite else Color(0xFF26242E))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF141418) else MnmlColors.SoftWhite,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}
