package com.mnml.launcher.ui.home

import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.mnml.launcher.data.prefs.TemperatureUnit
import com.mnml.launcher.data.system.BatteryHistoryLogic
import com.mnml.launcher.data.system.BatteryHistorySnapshot
import com.mnml.launcher.data.system.BatterySample
import com.mnml.launcher.data.system.BatteryStatus
import com.mnml.launcher.data.system.ClockStatusLogic
import com.mnml.launcher.ui.components.OriginExpandingPopup
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

/**
 * Pure B&W minimalist Battery telemetry & 24-hour history popup that smoothly expands
 * from the tapped Battery percentage readout on Home.
 */
@Composable
fun BatteryDetailsPopup(
    visible: Boolean,
    anchorCenterInRoot: Offset?,
    battery: BatteryStatus?,
    history: BatteryHistorySnapshot,
    temperatureUnit: TemperatureUnit,
    nowMillis: Long,
    onRefreshLive: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val isCz = LocalStrings.current.isCzech
    val lifecycleOwner = LocalLifecycleOwner.current

    // Live-poll Watts & temperature every 2s strictly while this popup is visible & RESUMED
    LaunchedEffect(visible, lifecycleOwner) {
        if (!visible) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                onRefreshLive()
                delay(2_000L)
            }
        }
    }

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
            // Header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isCz) "Baterie" else "Battery",
                        color = MnmlColors.PureWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (battery != null) {
                        val subtitle = batterySourceLabel(battery, isCz)
                        Text(
                            text = subtitle,
                            color = MnmlColors.MutedWhite,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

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
                        contentDescription = if (isCz) "Zavřít" else "Close",
                        tint = MnmlColors.SoftWhite,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (battery == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isCz) "Údaje o baterii nejsou k dispozici" else "Battery data unavailable",
                        color = MnmlColors.MutedWhite,
                        fontSize = 13.5.sp
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(14.dp))

                // Hero readout: Percentage + Charging ETA + Session summary
                val isLow = !battery.isCharging && battery.percent <= 15
                val chargeEta = remember(battery) {
                    if (battery.isCharging) {
                        ClockStatusLogic.formatChargeTimeRemaining(battery.chargeTimeRemainingMs)
                    } else {
                        null
                    }
                }
                val sessionSummary = remember(battery, history, nowMillis, isCz) {
                    buildSessionSummary(battery, history, nowMillis, isCz)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (battery.isCharging) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MnmlColors.PureWhite,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = "${battery.percent}%",
                        color = if (isLow) MnmlColors.BatteryLow else MnmlColors.PureWhite,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Light,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                    )

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        if (chargeEta != null) {
                            Text(
                                text = if (isCz) "Do plna za $chargeEta" else "Full in $chargeEta",
                                color = MnmlColors.PureWhite,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                            )
                        } else if (battery.isCharging && battery.percent >= 100) {
                            Text(
                                text = if (isCz) "Plně nabito" else "Fully charged",
                                color = MnmlColors.PureWhite,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (sessionSummary != null) {
                            Text(
                                text = sessionSummary,
                                color = MnmlColors.MutedWhite,
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 3-column live telemetry tiles (Power W / Temperature / Voltage & Health)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val powerLabel = battery.powerWatts?.let { w ->
                        val sign = if (w >= 0) "+" else "−"
                        String.format(Locale.US, "%s%.1f W", sign, abs(w))
                    } ?: "—"

                    val tempLabel = battery.temperatureCelsius?.let { c ->
                        when (temperatureUnit) {
                            TemperatureUnit.CELSIUS -> String.format(Locale.US, "%.1f°C", c)
                            TemperatureUnit.FAHRENHEIT -> String.format(Locale.US, "%.1f°F", c * 9f / 5f + 32f)
                        }
                    } ?: "—"

                    val voltLabel = battery.voltageMv?.let { mv ->
                        String.format(Locale.US, "%.2f V", mv / 1000.0)
                    } ?: "—"

                    val healthSub = batteryHealthLabel(battery.healthCode, isCz)

                    TelemetryStatTile(
                        label = if (isCz) "VÝKON" else "POWER",
                        value = powerLabel,
                        sublabel = if (battery.isCharging) {
                            if (isCz) "Příkon" else "Input"
                        } else {
                            if (isCz) "Odběr" else "Drain"
                        },
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatTile(
                        label = if (isCz) "TEPLOTA" else "TEMP",
                        value = tempLabel,
                        sublabel = batteryTempNote(battery.temperatureCelsius, isCz),
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatTile(
                        label = if (isCz) "NAPĚTÍ" else "VOLTAGE",
                        value = voltLabel,
                        sublabel = healthSub,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(
                    color = MnmlColors.Divider,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))

                // 24-Hour Minimalist Battery Graph
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCz) "PRŮBĚH ZA 24 HODIN" else "24-HOUR HISTORY",
                        color = MnmlColors.MutedWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    )
                    if (history.samples.size >= 2) {
                        val minPct = history.samples.minOf { it.percent }
                        val maxPct = history.samples.maxOf { it.percent }
                        Text(
                            text = "$minPct% – $maxPct%",
                            color = MnmlColors.MutedWhite,
                            fontSize = 11.5.sp,
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                BatteryHistoryGraph(
                    samples = history.samples,
                    currentPercent = battery.percent,
                    currentIsCharging = battery.isCharging,
                    nowMillis = nowMillis,
                    isCzech = isCz,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Footer button -> System Battery Settings
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MnmlColors.ElevatedSurface)
                    .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                    .clickable {
                        onDismiss()
                        onOpenBatterySettings()
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isCz) "Nastavení baterie" else "Battery settings",
                    color = MnmlColors.PureWhite,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.width(7.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = MnmlColors.SoftWhite,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun TelemetryStatTile(
    label: String,
    value: String,
    sublabel: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MnmlColors.ElevatedSurface)
            .border(0.6.dp, MnmlColors.SubtleBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 11.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            color = MnmlColors.MutedWhite,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            color = MnmlColors.PureWhite,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
        )
        if (!sublabel.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = sublabel,
                color = MnmlColors.MutedWhite,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BatteryHistoryGraph(
    samples: List<BatterySample>,
    currentPercent: Int,
    currentIsCharging: Boolean,
    nowMillis: Long,
    isCzech: Boolean,
    modifier: Modifier = Modifier
) {
    val windowMs = BatteryHistoryLogic.WINDOW_MS
    val startMs = nowMillis - windowMs

    val plotPoints = remember(samples, currentPercent, currentIsCharging, nowMillis) {
        val valid = samples.filter { it.timestampMs in startMs..nowMillis }.sortedBy { it.timestampMs }
        val last = valid.lastOrNull()
        if (last == null || nowMillis - last.timestampMs > 30_000L || last.percent != currentPercent) {
            valid + BatterySample(nowMillis, currentPercent, currentIsCharging)
        } else {
            valid
        }
    }

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MnmlColors.ElevatedSurface)
                .border(0.6.dp, MnmlColors.SubtleBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

                // Subtle 100% / 50% / 0% reference lines
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = h * frac
                    drawLine(
                        color = Color(0x20FFFFFF),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (frac == 0.5f) dash else null
                    )
                }

                fun xFor(ts: Long): Float {
                    val f = ((ts - startMs).toFloat() / windowMs.toFloat()).coerceIn(0f, 1f)
                    return f * w
                }

                fun yFor(pct: Int): Float {
                    val f = (pct.coerceIn(0, 100) / 100f)
                    return h - f * h
                }

                if (plotPoints.size >= 2) {
                    val linePath = Path()
                    val areaPath = Path()

                    plotPoints.forEachIndexed { idx, pt ->
                        val px = xFor(pt.timestampMs)
                        val py = yFor(pt.percent)
                        if (idx == 0) {
                            linePath.moveTo(px, py)
                            areaPath.moveTo(px, h)
                            areaPath.lineTo(px, py)
                        } else {
                            linePath.lineTo(px, py)
                            areaPath.lineTo(px, py)
                        }
                    }

                    val lastX = xFor(plotPoints.last().timestampMs)
                    areaPath.lineTo(lastX, h)
                    areaPath.close()

                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0x36FFFFFF), Color(0x04FFFFFF))
                        )
                    )

                    drawPath(
                        path = linePath,
                        color = Color.White,
                        style = Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    // Highlight charging segments subtly brighter/thicker
                    for (i in 1 until plotPoints.size) {
                        val a = plotPoints[i - 1]
                        val b = plotPoints[i]
                        if (a.isCharging && b.isCharging) {
                            drawLine(
                                color = Color.White,
                                start = Offset(xFor(a.timestampMs), yFor(a.percent)),
                                end = Offset(xFor(b.timestampMs), yFor(b.percent)),
                                strokeWidth = 3.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                // Current point glowing dot
                val lastPt = plotPoints.lastOrNull()
                if (lastPt != null) {
                    val cx = xFor(lastPt.timestampMs)
                    val cy = yFor(lastPt.percent)
                    drawCircle(
                        color = Color(0x38FFFFFF),
                        radius = 6.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3.2.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("-24h", color = MnmlColors.MutedWhite, fontSize = 10.5.sp)
            Text("-12h", color = MnmlColors.MutedWhite, fontSize = 10.5.sp)
            Text(if (isCzech) "Teď" else "Now", color = MnmlColors.SoftWhite, fontSize = 10.5.sp)
        }

        if (samples.size < 2) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isCzech) {
                    "Graf se postupně naplní během dne podle změn baterie."
                } else {
                    "Graph fills in automatically through the day as battery level changes."
                },
                color = MnmlColors.MutedWhite,
                fontSize = 11.sp
            )
        }
    }
}

private fun buildSessionSummary(
    battery: BatteryStatus,
    history: BatteryHistorySnapshot,
    nowMillis: Long,
    isCzech: Boolean
): String? {
    val startMs = history.sessionStartTimeMs ?: return null
    val startPct = history.sessionStartPercent ?: return null
    if (history.sessionIsCharging != battery.isCharging) return null
    val elapsed = (nowMillis - startMs).coerceAtLeast(0L)
    val dur = BatteryHistoryLogic.formatDuration(elapsed)

    return if (battery.isCharging) {
        val gained = (battery.percent - startPct).coerceAtLeast(0)
        if (isCzech) "Nabíjí se $dur · +$gained%" else "Charging $dur · +$gained%"
    } else {
        val used = (startPct - battery.percent).coerceAtLeast(0)
        if (isCzech) "Na baterii $dur · −$used%" else "On battery $dur · −$used%"
    }
}

private fun batterySourceLabel(battery: BatteryStatus, isCzech: Boolean): String {
    if (!battery.isCharging) {
        return if (isCzech) "Na baterii" else "Discharging"
    }
    val via = when (battery.pluggedType) {
        BatteryManager.BATTERY_PLUGGED_AC -> if (isCzech) "ze sítě (AC)" else "AC adapter"
        BatteryManager.BATTERY_PLUGGED_USB -> "USB"
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> if (isCzech) "bezdrátově" else "Wireless"
        else -> if (isCzech) "nabíječka" else "Plugged in"
    }
    return if (isCzech) "Nabíjení · $via" else "Charging · $via"
}

private fun batteryHealthLabel(health: Int, isCzech: Boolean): String = when (health) {
    BatteryManager.BATTERY_HEALTH_GOOD -> if (isCzech) "Stav dobrý" else "Good health"
    BatteryManager.BATTERY_HEALTH_OVERHEAT -> if (isCzech) "Přehřátá" else "Overheat"
    BatteryManager.BATTERY_HEALTH_COLD -> if (isCzech) "Studená" else "Cold"
    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> if (isCzech) "Přepětí" else "Over-voltage"
    BatteryManager.BATTERY_HEALTH_DEAD -> if (isCzech) "Vadná" else "Dead"
    else -> if (isCzech) "Baterie" else "Battery"
}

private fun batteryTempNote(tempC: Float?, isCzech: Boolean): String? {
    if (tempC == null) return null
    return when {
        tempC >= 42f -> if (isCzech) "Teplá" else "Warm"
        tempC <= 12f -> if (isCzech) "Chladná" else "Cool"
        else -> if (isCzech) "Normální" else "Normal"
    }
}
