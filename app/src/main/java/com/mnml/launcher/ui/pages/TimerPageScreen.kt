package com.mnml.launcher.ui.pages

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import com.mnml.launcher.ui.theme.WallpaperTextShadow
import com.mnml.launcher.ui.theme.rememberMnmlWindowLayout
import kotlinx.coroutines.delay

private enum class TimerTab {
    TIMER,
    STOPWATCH
}

private data class StopwatchLap(
    val lapNumber: Int,
    val splitMs: Long,
    val totalMs: Long
)

@Composable
fun TimerPageScreen(
    isActivePage: Boolean,
    modifier: Modifier = Modifier
) {
    val isCz = LocalStrings.current.isCzech
    val layout = rememberMnmlWindowLayout()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var activeTab by remember { mutableStateOf(TimerTab.TIMER) }

    // Timer state (anchored to SystemClock.elapsedRealtime so lock/unlock stays accurate)
    var totalDurationMs by remember { mutableLongStateOf(25L * 60_000L) }
    var remainingMs by remember { mutableLongStateOf(25L * 60_000L) }
    var timerRunning by remember { mutableStateOf(false) }
    var timerEndElapsedMs by remember { mutableLongStateOf(0L) }
    var timerFinishedFlash by remember { mutableStateOf(false) }

    // Stopwatch state
    var swRunning by remember { mutableStateOf(false) }
    var swAccumulatedMs by remember { mutableLongStateOf(0L) }
    var swStartElapsedMs by remember { mutableLongStateOf(0L) }
    var swDisplayMs by remember { mutableLongStateOf(0L) }
    var laps by remember { mutableStateOf<List<StopwatchLap>>(emptyList()) }

    // Foreground-only ticker (pauses rendering offscreen/asleep while elapsedRealtime stays exact)
    LaunchedEffect(lifecycleOwner, isActivePage, timerRunning, swRunning) {
        if (!isActivePage || (!timerRunning && !swRunning)) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val now = SystemClock.elapsedRealtime()
                if (timerRunning) {
                    val left = (timerEndElapsedMs - now).coerceAtLeast(0L)
                    remainingMs = left
                    if (left == 0L) {
                        timerRunning = false
                        timerFinishedFlash = true
                        vibrateTimerDone(context)
                    }
                }
                if (swRunning) {
                    swDisplayMs = swAccumulatedMs + (now - swStartElapsedMs)
                }
                delay(if (swRunning) 40L else 120L)
            }
        }
    }

    fun selectPresetMinutes(minutes: Int) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        timerRunning = false
        timerFinishedFlash = false
        val ms = minutes * 60_000L
        totalDurationMs = ms
        remainingMs = ms
    }

    fun adjustTimerSeconds(deltaSec: Int) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        timerFinishedFlash = false
        val next = (remainingMs + deltaSec * 1_000L).coerceIn(10_000L, 180L * 60_000L)
        remainingMs = next
        if (!timerRunning) {
            totalDurationMs = next
        } else {
            timerEndElapsedMs = SystemClock.elapsedRealtime() + next
            if (next > totalDurationMs) totalDurationMs = next
        }
    }

    @Composable
    fun TimerDisplayCard() {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MnmlColors.FrostedCardStrong)
                .border(
                    if (timerFinishedFlash) 1.2.dp else 0.85.dp,
                    if (timerFinishedFlash) MnmlColors.PureWhite else MnmlColors.SubtleBorder,
                    RoundedCornerShape(24.dp)
                )
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = formatTimerMs(remainingMs),
                color = MnmlColors.PureWhite,
                fontSize = 54.sp,
                fontWeight = FontWeight.Light,
                style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                textAlign = TextAlign.Center
            )
            if (timerFinishedFlash) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isCz) "Čas vypršel" else "Time's up",
                    color = MnmlColors.SoftWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            val progress = if (totalDurationMs > 0L) {
                (remainingMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MnmlColors.PureWhite,
                trackColor = Color(0x26FFFFFF),
                strokeCap = StrokeCap.Round
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("-1m" to -60, "+10s" to 10, "+1m" to 60, "+5m" to 300).forEach { (lbl, sec) ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x18FFFFFF))
                            .clickable { adjustTimerSeconds(sec) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = lbl,
                            color = MnmlColors.SoftWhite,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                        )
                    }
                }
            }
        }
    }

    @Composable
    fun TimerPresetsSection() {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (isCz) "Rychlé předvolby" else "Quick Presets",
                color = MnmlColors.MutedWhite,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
            val presets = listOf(1, 3, 5, 10, 15, 25)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { mins ->
                            val isSelected = !timerRunning && totalDurationMs == mins * 60_000L && remainingMs == totalDurationMs
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) MnmlColors.PureWhite else MnmlColors.FrostedCard)
                                    .border(
                                        0.75.dp,
                                        if (isSelected) Color.Transparent else MnmlColors.SubtleBorder,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectPresetMinutes(mins) }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (mins == 25) "25m · Pomo" else "${mins}m",
                                    color = if (isSelected) MnmlColors.OnLight else MnmlColors.SoftWhite,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun TimerControlsRow() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(MnmlColors.FrostedCardStrong)
                    .border(0.85.dp, MnmlColors.SubtleBorder, CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        timerRunning = false
                        timerFinishedFlash = false
                        remainingMs = totalDurationMs
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = if (isCz) "Reset" else "Reset",
                    tint = MnmlColors.SoftWhite,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(20.dp))

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MnmlColors.PureWhite)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        timerFinishedFlash = false
                        if (timerRunning) {
                            remainingMs = (timerEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                            timerRunning = false
                        } else {
                            val startMs = if (remainingMs <= 0L) totalDurationMs else remainingMs
                            remainingMs = startMs
                            timerEndElapsedMs = SystemClock.elapsedRealtime() + startMs
                            timerRunning = true
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (timerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = MnmlColors.OnLight,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }

    @Composable
    fun StopwatchDisplayCard() {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MnmlColors.FrostedCardStrong)
                .border(0.85.dp, MnmlColors.SubtleBorder, RoundedCornerShape(24.dp))
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = formatStopwatchMs(swDisplayMs),
                color = MnmlColors.PureWhite,
                fontSize = 48.sp,
                fontWeight = FontWeight.Light,
                style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                textAlign = TextAlign.Center
            )
        }
    }

    @Composable
    fun StopwatchControlsRow() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(MnmlColors.FrostedCardStrong)
                    .border(0.85.dp, MnmlColors.SubtleBorder, CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (swRunning) {
                            val currentTotal = swAccumulatedMs + (SystemClock.elapsedRealtime() - swStartElapsedMs)
                            val prevTotal = laps.firstOrNull()?.totalMs ?: 0L
                            val lap = StopwatchLap(
                                lapNumber = laps.size + 1,
                                splitMs = (currentTotal - prevTotal).coerceAtLeast(0L),
                                totalMs = currentTotal
                            )
                            laps = listOf(lap) + laps
                        } else {
                            swAccumulatedMs = 0L
                            swDisplayMs = 0L
                            laps = emptyList()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (swRunning) Icons.Rounded.Flag else Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = MnmlColors.SoftWhite,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(20.dp))

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MnmlColors.PureWhite)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val now = SystemClock.elapsedRealtime()
                        if (swRunning) {
                            swAccumulatedMs += (now - swStartElapsedMs)
                            swDisplayMs = swAccumulatedMs
                            swRunning = false
                        } else {
                            swStartElapsedMs = now
                            swRunning = true
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (swRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = MnmlColors.OnLight,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }

    @Composable
    fun StopwatchLapsList(modifier: Modifier = Modifier) {
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(laps) { _, lap ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MnmlColors.FrostedCard)
                        .border(0.65.dp, MnmlColors.SubtleBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "#${lap.lapNumber}",
                        color = MnmlColors.MutedWhite,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.width(36.dp)
                    )
                    Text(
                        text = "+${formatStopwatchMs(lap.splitMs)}",
                        color = MnmlColors.SoftWhite,
                        fontSize = 14.sp,
                        style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatStopwatchMs(lap.totalMs),
                        color = MnmlColors.PureWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = if (layout.isExpandedLandscape) 920.dp else 560.dp)
                .fillMaxSize()
                .padding(horizontal = if (layout.isExpandedLandscape) 24.dp else 18.dp)
                .padding(bottom = 14.dp)
        ) {
            Text(
                text = if (isCz) "Časovač a stopky" else "Timer & Stopwatch",
                color = MnmlColors.PureWhite,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 14.dp)
            )

            // Segmented switch
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MnmlColors.FrostedCardStrong)
                        .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        TimerTab.TIMER to if (isCz) "Časovač" else "Timer",
                        TimerTab.STOPWATCH to if (isCz) "Stopky" else "Stopwatch"
                    ).forEach { (tab, label) ->
                        val selected = activeTab == tab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) MnmlColors.PureWhite else Color.Transparent)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeTab = tab
                                }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (selected) MnmlColors.OnLight else MnmlColors.MutedWhite,
                                fontSize = 13.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (layout.isExpandedLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (activeTab == TimerTab.TIMER) {
                        Column(
                            modifier = Modifier.weight(0.52f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            TimerDisplayCard()
                            Spacer(modifier = Modifier.height(22.dp))
                            TimerControlsRow()
                        }
                        Column(
                            modifier = Modifier.weight(0.48f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            TimerPresetsSection()
                        }
                    } else {
                        Column(
                            modifier = Modifier.weight(0.50f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            StopwatchDisplayCard()
                            Spacer(modifier = Modifier.height(22.dp))
                            StopwatchControlsRow()
                        }
                        Box(
                            modifier = Modifier
                                .weight(0.50f)
                                .fillMaxHeight()
                        ) {
                            if (laps.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isCz) "Mezičasy se zobrazí zde" else "Laps will appear here",
                                        color = MnmlColors.MutedWhite,
                                        fontSize = 13.sp
                                    )
                                }
                            } else {
                                StopwatchLapsList(modifier = Modifier.fillMaxSize())
                            }
                        }
                    }
                }
            } else {
                if (activeTab == TimerTab.TIMER) {
                    TimerDisplayCard()
                    Spacer(modifier = Modifier.height(14.dp))
                    TimerPresetsSection()
                    Spacer(modifier = Modifier.weight(1f))
                    TimerControlsRow()
                    Spacer(modifier = Modifier.height(10.dp))
                } else {
                    StopwatchDisplayCard()
                    Spacer(modifier = Modifier.height(14.dp))
                    StopwatchLapsList(modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.height(12.dp))
                    StopwatchControlsRow()
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}

private fun formatTimerMs(ms: Long): String {
    val totalSec = ((ms + 999L) / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", m, s)
    }
}

private fun formatStopwatchMs(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val minutes = safe / 60_000L
    val seconds = (safe % 60_000L) / 1000L
    val centis = (safe % 1000L) / 10L
    return String.format(java.util.Locale.US, "%02d:%02d.%02d", minutes, seconds, centis)
}

private fun vibrateTimerDone(context: Context) {
    runCatching {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        if (!vibrator.hasVibrator()) return
        val timings = longArrayOf(0, 180, 120, 180, 120, 260)
        val amplitudes = intArrayOf(0, 180, 0, 180, 0, 220)
        vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }
}
