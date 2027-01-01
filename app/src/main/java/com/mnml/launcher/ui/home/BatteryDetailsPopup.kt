package com.mnml.launcher.ui.home

import android.os.BatteryManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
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
import com.mnml.launcher.data.system.ChargingSessionRecord
import com.mnml.launcher.data.system.ChargingWattPoint
import com.mnml.launcher.data.system.ClockStatusLogic
import com.mnml.launcher.ui.components.OriginExpandingPopup
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure B&W minimalist Battery telemetry & today's (0:00-24:00) interactive history popup
 * that smoothly expands from the tapped Battery percentage readout on Home.
 */
@Composable
fun BatteryDetailsPopup(
    visible: Boolean,
    anchorCenterInRoot: Offset?,
    battery: BatteryStatus?,
    history: BatteryHistorySnapshot,
    temperatureUnit: TemperatureUnit,
    use24HourClock: Boolean,
    nowMillis: Long,
    onRefreshLive: () -> Unit,
    onOpenChargingCurve: (Offset?) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val isCz = LocalStrings.current.isCzech
    val lifecycleOwner = LocalLifecycleOwner.current
    var powerTileAnchor by remember { mutableStateOf<Offset?>(null) }

    // Live-poll Watts & temperature every 3s strictly while this popup is visible & RESUMED
    LaunchedEffect(visible, lifecycleOwner) {
        if (!visible) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                onRefreshLive()
                delay(3_000L)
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
                        Text(
                            text = batterySourceLabel(battery, isCz),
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

                // Hero readout: Percentage + Full-in ETA (with clock time) + Current/Last Charging session
                val isLow = !battery.isCharging && battery.percent <= 15
                val activeSession = history.lastChargingSession
                val limitStopped = remember(battery, activeSession, nowMillis) {
                    battery.isCharging &&
                        activeSession != null &&
                        activeSession.isActive &&
                        BatteryHistoryLogic.isChargeLimitStopped(activeSession, nowMillis, battery.powerWatts)
                }
                val chargeEta = remember(battery, limitStopped) {
                    if (battery.isCharging && !limitStopped) {
                        ClockStatusLogic.formatChargeTimeRemaining(battery.chargeTimeRemainingMs)
                    } else {
                        null
                    }
                }
                val chargeCompletionTime = remember(battery, nowMillis, use24HourClock, limitStopped) {
                    if (battery.isCharging && !limitStopped) {
                        ClockStatusLogic.formatChargeCompletionTime(
                            nowMillis = nowMillis,
                            remainingMs = battery.chargeTimeRemainingMs,
                            use24Hour = use24HourClock
                        )
                    } else {
                        null
                    }
                }
                val chargingSummary = remember(battery, activeSession, nowMillis, isCz) {
                    buildChargingSessionSummary(battery, activeSession, nowMillis, isCz)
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
                            val etaWithTime = if (chargeCompletionTime != null) {
                                "$chargeEta ($chargeCompletionTime)"
                            } else {
                                chargeEta
                            }
                            Text(
                                text = if (isCz) "Do plna za $etaWithTime" else "Full in $etaWithTime",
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
                        } else if (limitStopped && activeSession != null) {
                            Text(
                                text = if (isCz) {
                                    "Limit nabíjení (${activeSession.peakPercent}%)"
                                } else {
                                    "Charge limit (${activeSession.peakPercent}%)"
                                },
                                color = MnmlColors.PureWhite,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                            )
                        }
                        if (chargingSummary != null) {
                            Text(
                                text = chargingSummary.first,
                                color = MnmlColors.MutedWhite,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = chargingSummary.second,
                                color = MnmlColors.SoftWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2-column live telemetry tiles (Power W [clickable -> Charging curve] & Temperature)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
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

                    TelemetryStatTile(
                        label = if (isCz) "VÝKON" else "POWER",
                        value = powerLabel,
                        sublabel = if (battery.isCharging) {
                            if (isCz) "Příkon · křivka" else "Input · curve"
                        } else {
                            if (isCz) "Odběr · křivka" else "Drain · curve"
                        },
                        showChartHint = true,
                        onClick = { onOpenChargingCurve(powerTileAnchor) },
                        modifier = Modifier
                            .weight(1f)
                            .onGloballyPositioned { coords ->
                                val b = coords.boundsInRoot()
                                if (b.width > 0f && b.height > 0f) {
                                    powerTileAnchor = b.center
                                }
                            }
                    )
                    TelemetryStatTile(
                        label = if (isCz) "TEPLOTA" else "TEMP",
                        value = tempLabel,
                        sublabel = batteryTempNote(battery.temperatureCelsius, isCz),
                        showChartHint = false,
                        onClick = null,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(
                    color = MnmlColors.Divider,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))

                // Today's interactive 0:00-24:00 Battery Graph with left 0-100% axis & finger scrubbing
                TodayBatteryGraph(
                    samples = history.samples,
                    currentPercent = battery.percent,
                    currentIsCharging = battery.isCharging,
                    nowMillis = nowMillis,
                    use24HourClock = use24HourClock,
                    animateReveal = visible,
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

/**
 * Secondary Pure B&W popup opened by tapping the Power (Watts) tile in [BatteryDetailsPopup].
 * Displays the charging power curve (Watts vs Battery %) of the current or last charging session
 * with interactive finger scrubbing.
 */
@Composable
fun ChargingCurvePopup(
    visible: Boolean,
    anchorCenterInRoot: Offset?,
    session: ChargingSessionRecord?,
    nowMillis: Long,
    currentWatts: Double? = null,
    onDismiss: () -> Unit
) {
    val isCz = LocalStrings.current.isCzech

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
                .padding(top = 18.dp, bottom = 18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isCz) "Nabíjecí křivka" else "Charging curve",
                        color = MnmlColors.PureWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = remember(session, nowMillis, currentWatts, isCz) {
                        if (session == null) {
                            if (isCz) "Poslední nabíjení" else "Last charging session"
                        } else {
                            val dur = BatteryHistoryLogic.formatDuration(
                                BatteryHistoryLogic.effectiveChargingDurationMs(session, nowMillis, currentWatts)
                            )
                            val topPct = maxOf(session.endPercent, session.peakPercent)
                            val prefix = if (session.isActive) {
                                if (isCz) "Aktuální nabíjení" else "Active charge"
                            } else {
                                if (isCz) "Poslední nabíjení" else "Last charge"
                            }
                            "$prefix · ${session.startPercent}% → $topPct% ($dur)"
                        }
                    }
                    Text(
                        text = subtitle,
                        color = MnmlColors.MutedWhite,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                    )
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

            val points = session?.points.orEmpty()

            if (session == null || points.isEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MnmlColors.ElevatedSurface)
                        .border(0.6.dp, MnmlColors.SubtleBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 18.dp, vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isCz) {
                            "Zatím nebylo zaznamenáno žádné nabíjení. Křivka výkonu (W) podle procent se uloží automaticky při příštím nabíjení."
                        } else {
                            "No charging session recorded yet. The Watt-by-percent curve will be captured automatically next time you charge."
                        },
                        color = MnmlColors.MutedWhite,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val peakPoint = remember(points) { points.maxBy { it.watts } }
                val avgWatts = remember(points) { points.map { it.watts }.average() }
                val gained = (session.endPercent - session.startPercent).coerceAtLeast(0)

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryStatTile(
                        label = if (isCz) "ŠPIČKA" else "PEAK",
                        value = String.format(Locale.US, "%.1f W", peakPoint.watts),
                        sublabel = if (isCz) "při ${peakPoint.percent}%" else "at ${peakPoint.percent}%",
                        showChartHint = false,
                        onClick = null,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatTile(
                        label = if (isCz) "PRŮMĚR" else "AVERAGE",
                        value = String.format(Locale.US, "%.1f W", avgWatts),
                        sublabel = "+$gained% (${points.size} ${if (isCz) "bodů" else "pts"})",
                        showChartHint = false,
                        onClick = null,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    color = MnmlColors.Divider,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))

                ChargingWattGraph(
                    points = points,
                    animateReveal = visible,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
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
    showChartHint: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MnmlColors.ElevatedSurface)
            .border(0.6.dp, MnmlColors.SubtleBorder, RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 13.dp, vertical = 11.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = MnmlColors.MutedWhite,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.7.sp,
                maxLines = 1
            )
            if (showChartHint) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                    contentDescription = null,
                    tint = MnmlColors.MutedWhite,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            color = MnmlColors.PureWhite,
            fontSize = 17.sp,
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
private fun TodayBatteryGraph(
    samples: List<BatterySample>,
    currentPercent: Int,
    currentIsCharging: Boolean,
    nowMillis: Long,
    use24HourClock: Boolean,
    animateReveal: Boolean,
    modifier: Modifier = Modifier
) {
    val zone = remember { ZoneId.systemDefault() }
    val (startOfDay, endOfDay) = remember(nowMillis, zone) {
        BatteryHistoryLogic.todayWindowBounds(nowMillis, zone)
    }
    val daySpanMs = (endOfDay - startOfDay).coerceAtLeast(1L)

    val plotPoints = remember(samples, currentPercent, currentIsCharging, nowMillis, zone) {
        BatteryHistoryLogic.buildTodayPlotPoints(
            samples = samples,
            currentPercent = currentPercent,
            currentIsCharging = currentIsCharging,
            nowMs = nowMillis,
            zoneId = zone
        )
    }

    val drawProgress = remember { Animatable(0f) }
    LaunchedEffect(animateReveal) {
        if (animateReveal) {
            drawProgress.snapTo(0f)
            delay(110L)
            drawProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
            )
        }
    }

    val timeFormatter = remember(use24HourClock) {
        DateTimeFormatter.ofPattern(if (use24HourClock) "HH:mm" else "h:mm a", Locale.US)
    }

    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    var plotWidthPx by remember { mutableFloatStateOf(0f) }
    var tooltipWidthPx by remember { mutableIntStateOf(0) }

    val scrubbedPoint = remember(scrubFraction, plotPoints, startOfDay, daySpanMs) {
        val frac = scrubFraction ?: return@remember null
        val targetTs = startOfDay + (frac * daySpanMs).toLong()
        BatteryHistoryLogic.interpolateBatteryAt(plotPoints, targetTs)
    }

    val yAxisWidth = 34.dp
    val yAxisGap = 8.dp
    val graphHeight = 144.dp
    val verticalInset = 8.dp

    Column(modifier = modifier) {
        // Floating scrub readout above the vertical cursor line (fixed height so layout never jumps)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = yAxisWidth + yAxisGap)
                .height(22.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (scrubbedPoint != null && plotWidthPx > 0f) {
                val (ts, pct) = scrubbedPoint
                val timeStr = remember(ts, timeFormatter, zone) {
                    Instant.ofEpochMilli(ts).atZone(zone).format(timeFormatter)
                }
                val cursorX = (((ts - startOfDay).toFloat() / daySpanMs.toFloat()).coerceIn(0f, 1f)) * plotWidthPx
                val maxOffset = (plotWidthPx - tooltipWidthPx).coerceAtLeast(0f)
                val offsetX = (cursorX - tooltipWidthPx / 2f).coerceIn(0f, maxOffset)

                Text(
                    text = "$pct%  $timeStr",
                    color = MnmlColors.PureWhite,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                    modifier = Modifier
                        .onSizeChanged { tooltipWidthPx = it.width }
                        .offset { IntOffset(offsetX.roundToInt(), 0) }
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Left Y-axis labels (100, 75, 50, 25, 0%) + Interactive Canvas
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(graphHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .width(yAxisWidth)
                    .fillMaxHeight()
                    .padding(vertical = 1.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                listOf("100%", "75%", "50%", "25%", "0%").forEach { lbl ->
                    Text(
                        text = lbl,
                        color = MnmlColors.MutedWhite,
                        fontSize = 10.sp,
                        maxLines = 1,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                    )
                }
            }

            Spacer(modifier = Modifier.width(yAxisGap))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onSizeChanged { plotWidthPx = it.width.toFloat() }
                    // Keyed on Unit so live telemetry refreshes never cancel an active finger scrub
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            if (size.width > 0) {
                                scrubFraction = (down.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            }
                            var pointerId = down.id
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == pointerId }
                                        ?: event.changes.firstOrNull()
                                    if (change == null || !change.pressed) {
                                        break
                                    }
                                    pointerId = change.id
                                    if (size.width > 0) {
                                        scrubFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    }
                                    change.consume()
                                }
                            } finally {
                                scrubFraction = null
                            }
                        }
                    }
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = verticalInset)
                ) {
                    val w = size.width
                    val h = size.height
                    val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))

                    // 100%, 75%, 50%, 25%, 0% horizontal reference lines
                    listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                        val y = h * frac
                        drawLine(
                            color = if (frac == 0f || frac == 1f) Color(0x28FFFFFF) else Color(0x1CFFFFFF),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = if (frac == 0.5f) dash else null
                        )
                    }

                    fun xFor(ts: Long): Float {
                        val f = ((ts - startOfDay).toFloat() / daySpanMs.toFloat()).coerceIn(0f, 1f)
                        return f * w
                    }

                    fun yFor(pct: Int): Float {
                        val f = pct.coerceIn(0, 100) / 100f
                        return h - f * h
                    }

                    val reveal = drawProgress.value.coerceIn(0f, 1f)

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

                        val firstX = xFor(plotPoints.first().timestampMs)
                        val lastX = xFor(plotPoints.last().timestampMs)
                        areaPath.lineTo(lastX, h)
                        areaPath.close()

                        val revealRight = firstX + (lastX - firstX) * reveal
                        val pad = 4.dp.toPx()

                        clipRect(
                            left = -pad,
                            top = -pad,
                            right = revealRight + 2.dp.toPx(),
                            bottom = h + pad
                        ) {
                            drawPath(
                                path = areaPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color(0x32FFFFFF), Color(0x04FFFFFF))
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

                            // Slightly thicker stroke for charging intervals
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
                    }

                    val activeScrub = scrubbedPoint
                    if (activeScrub != null) {
                        val cx = xFor(activeScrub.first)
                        val cy = yFor(activeScrub.second)
                        drawLine(
                            color = Color(0xCCFFFFFF),
                            start = Offset(cx, 0f),
                            end = Offset(cx, h),
                            strokeWidth = 1.25.dp.toPx()
                        )
                        drawCircle(
                            color = Color(0x44FFFFFF),
                            radius = 7.dp.toPx(),
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 3.6.dp.toPx(),
                            center = Offset(cx, cy)
                        )
                    } else {
                        val lastPt = plotPoints.lastOrNull()
                        val dotAlpha = if (plotPoints.size >= 2) {
                            ((reveal - 0.85f) / 0.15f).coerceIn(0f, 1f)
                        } else {
                            reveal
                        }
                        if (lastPt != null && dotAlpha > 0.01f) {
                            val cx = xFor(lastPt.timestampMs)
                            val cy = yFor(lastPt.percent)
                            drawCircle(
                                color = Color(0x38FFFFFF).copy(alpha = 0.22f * dotAlpha),
                                radius = 6.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = dotAlpha),
                                radius = 3.2.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Bottom X-axis labels aligned with plot area (00:00 - 12:00 - 24:00)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = yAxisWidth + yAxisGap),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (use24HourClock) "00:00" else "12 AM",
                color = MnmlColors.MutedWhite,
                fontSize = 10.5.sp,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
            )
            Text(
                text = if (use24HourClock) "12:00" else "12 PM",
                color = MnmlColors.MutedWhite,
                fontSize = 10.5.sp,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
            )
            Text(
                text = if (use24HourClock) "24:00" else "12 AM",
                color = MnmlColors.MutedWhite,
                fontSize = 10.5.sp,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
            )
        }
    }
}

@Composable
private fun ChargingWattGraph(
    points: List<ChargingWattPoint>,
    animateReveal: Boolean,
    modifier: Modifier = Modifier
) {
    val sorted = remember(points) { points.sortedBy { it.percent } }
    val ceilingW = remember(sorted) {
        val peak = sorted.maxOfOrNull { it.watts } ?: 10.0
        BatteryHistoryLogic.niceWattCeiling(peak)
    }

    val drawProgress = remember { Animatable(0f) }
    LaunchedEffect(animateReveal) {
        if (animateReveal) {
            drawProgress.snapTo(0f)
            delay(110L)
            drawProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
            )
        }
    }

    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    var plotWidthPx by remember { mutableFloatStateOf(0f) }
    var tooltipWidthPx by remember { mutableIntStateOf(0) }

    val scrubbedPoint = remember(scrubFraction, sorted) {
        val frac = scrubFraction ?: return@remember null
        val targetPct = frac * 100f
        BatteryHistoryLogic.interpolateWattsAt(sorted, targetPct)
    }

    val yAxisWidth = 40.dp
    val yAxisGap = 8.dp
    val graphHeight = 152.dp
    val verticalInset = 8.dp

    val yLabels = remember(ceilingW) {
        listOf(
            "${ceilingW}W",
            "${(ceilingW * 3) / 4}W",
            "${ceilingW / 2}W",
            "${ceilingW / 4}W",
            "0W"
        )
    }

    Column(modifier = modifier) {
        // Floating scrub readout above vertical cursor line
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = yAxisWidth + yAxisGap)
                .height(22.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (scrubbedPoint != null && plotWidthPx > 0f) {
                val (pct, watts) = scrubbedPoint
                val cursorX = (pct / 100f).coerceIn(0f, 1f) * plotWidthPx
                val maxOffset = (plotWidthPx - tooltipWidthPx).coerceAtLeast(0f)
                val offsetX = (cursorX - tooltipWidthPx / 2f).coerceIn(0f, maxOffset)

                Text(
                    text = String.format(Locale.US, "%.1f W  ·  %d%%", watts, pct),
                    color = MnmlColors.PureWhite,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                    modifier = Modifier
                        .onSizeChanged { tooltipWidthPx = it.width }
                        .offset { IntOffset(offsetX.roundToInt(), 0) }
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(graphHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .width(yAxisWidth)
                    .fillMaxHeight()
                    .padding(vertical = 1.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                yLabels.forEach { lbl ->
                    Text(
                        text = lbl,
                        color = MnmlColors.MutedWhite,
                        fontSize = 10.sp,
                        maxLines = 1,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                    )
                }
            }

            Spacer(modifier = Modifier.width(yAxisGap))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onSizeChanged { plotWidthPx = it.width.toFloat() }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            if (size.width > 0) {
                                scrubFraction = (down.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            }
                            var pointerId = down.id
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == pointerId }
                                        ?: event.changes.firstOrNull()
                                    if (change == null || !change.pressed) {
                                        break
                                    }
                                    pointerId = change.id
                                    if (size.width > 0) {
                                        scrubFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    }
                                    change.consume()
                                }
                            } finally {
                                scrubFraction = null
                            }
                        }
                    }
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = verticalInset)
                ) {
                    val w = size.width
                    val h = size.height
                    val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))

                    listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                        val y = h * frac
                        drawLine(
                            color = if (frac == 0f || frac == 1f) Color(0x28FFFFFF) else Color(0x1CFFFFFF),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = if (frac == 0.5f) dash else null
                        )
                    }

                    fun xFor(pct: Int): Float = (pct.coerceIn(0, 100) / 100f) * w
                    fun yFor(watts: Double): Float {
                        val f = (watts / ceilingW.toDouble()).toFloat().coerceIn(0f, 1f)
                        return h - f * h
                    }

                    val reveal = drawProgress.value.coerceIn(0f, 1f)

                    if (sorted.size >= 2) {
                        val linePath = Path()
                        val areaPath = Path()

                        sorted.forEachIndexed { idx, pt ->
                            val px = xFor(pt.percent)
                            val py = yFor(pt.watts)
                            if (idx == 0) {
                                linePath.moveTo(px, py)
                                areaPath.moveTo(px, h)
                                areaPath.lineTo(px, py)
                            } else {
                                linePath.lineTo(px, py)
                                areaPath.lineTo(px, py)
                            }
                        }

                        val firstX = xFor(sorted.first().percent)
                        val lastX = xFor(sorted.last().percent)
                        areaPath.lineTo(lastX, h)
                        areaPath.close()

                        val revealRight = firstX + (lastX - firstX) * reveal
                        val pad = 4.dp.toPx()

                        clipRect(
                            left = -pad,
                            top = -pad,
                            right = revealRight + 2.dp.toPx(),
                            bottom = h + pad
                        ) {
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
                                    width = 2.2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }

                    val activeScrub = scrubbedPoint
                    if (activeScrub != null) {
                        val cx = xFor(activeScrub.first)
                        val cy = yFor(activeScrub.second)
                        drawLine(
                            color = Color(0xCCFFFFFF),
                            start = Offset(cx, 0f),
                            end = Offset(cx, h),
                            strokeWidth = 1.25.dp.toPx()
                        )
                        drawCircle(
                            color = Color(0x44FFFFFF),
                            radius = 7.dp.toPx(),
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 3.6.dp.toPx(),
                            center = Offset(cx, cy)
                        )
                    } else if (sorted.isNotEmpty()) {
                        val dotAlpha = if (sorted.size >= 2) {
                            ((reveal - 0.85f) / 0.15f).coerceIn(0f, 1f)
                        } else {
                            reveal
                        }
                        if (dotAlpha > 0.01f) {
                            val lastPt = sorted.last()
                            val cx = xFor(lastPt.percent)
                            val cy = yFor(lastPt.watts)
                            drawCircle(
                                color = Color(0x38FFFFFF).copy(alpha = 0.22f * dotAlpha),
                                radius = 6.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = dotAlpha),
                                radius = 3.2.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Bottom X-axis: Battery % (0%, 25%, 50%, 75%, 100%)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = yAxisWidth + yAxisGap),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("0%", "25%", "50%", "75%", "100%").forEach { lbl ->
                Text(
                    text = lbl,
                    color = MnmlColors.MutedWhite,
                    fontSize = 10.5.sp,
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

private fun buildChargingSessionSummary(
    battery: BatteryStatus,
    session: ChargingSessionRecord?,
    nowMillis: Long,
    isCzech: Boolean
): Pair<String, String>? {
    if (session == null) return null
    val active = battery.isCharging && session.isActive
    val currentWatts = if (active) battery.powerWatts else null
    val limitStopped = active && BatteryHistoryLogic.isChargeLimitStopped(session, nowMillis, currentWatts)
    val elapsed = BatteryHistoryLogic.effectiveChargingDurationMs(session, nowMillis, currentWatts)
    val dur = BatteryHistoryLogic.formatDuration(elapsed)
    val topPct = if (active) {
        maxOf(battery.percent, session.peakPercent)
    } else {
        maxOf(session.endPercent, session.peakPercent)
    }
    val gained = (topPct - session.startPercent).coerceAtLeast(0)

    return when {
        active && limitStopped -> {
            val label = if (isCzech) "Nabíjelo se" else "Charged in"
            label to "$dur · +$gained%"
        }
        active -> {
            val label = if (isCzech) "Nabíjení" else "Charging"
            label to "$dur · +$gained%"
        }
        else -> {
            val label = if (isCzech) "Poslední nabíjení" else "Last charge"
            label to "$dur · +$gained%"
        }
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

private fun batteryTempNote(tempC: Float?, isCzech: Boolean): String? {
    if (tempC == null) return null
    return when {
        tempC >= 42f -> if (isCzech) "Teplá" else "Warm"
        tempC <= 12f -> if (isCzech) "Chladná" else "Cool"
        else -> if (isCzech) "Normální" else "Normal"
    }
}
