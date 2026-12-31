package com.mnml.launcher.data.system

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.abs

@Immutable
data class BatterySample(
    val timestampMs: Long,
    val percent: Int,
    val isCharging: Boolean
)

@Immutable
data class BatteryHistorySnapshot(
    val samples: List<BatterySample> = emptyList(),
    val sessionStartTimeMs: Long? = null,
    val sessionStartPercent: Int? = null,
    val sessionIsCharging: Boolean? = null
)

/**
 * Pure, unit-testable telemetry math & 24-hour local battery history codec.
 * Zero extra permissions required.
 */
object BatteryHistoryLogic {

    const val WINDOW_MS: Long = 24L * 60L * 60L * 1000L
    const val PERIODIC_SAMPLE_MS: Long = 10L * 60L * 1000L
    const val MAX_SAMPLES: Int = 240

    /**
     * Computes instantaneous battery power in Watts (positive when charging, negative when discharging).
     * Handles OEM differences in [currentRaw] units (µA vs mA) and sign conventions.
     */
    fun computeWatts(voltageMv: Int, currentRaw: Int, isCharging: Boolean): Double? {
        if (voltageMv <= 0 || currentRaw == 0 || currentRaw == Int.MIN_VALUE) return null
        val normalizedMv = if (voltageMv in 1..99) voltageMv * 1000 else voltageMv
        val absRaw = abs(currentRaw.toLong())
        val amps = if (absRaw >= 10_000L) {
            absRaw / 1_000_000.0
        } else {
            absRaw / 1_000.0
        }
        val watts = (normalizedMv / 1000.0) * amps
        if (watts <= 0.01 || watts > 250.0) return null
        return if (isCharging) watts else -watts
    }

    fun formatDuration(durationMs: Long): String {
        val safe = durationMs.coerceAtLeast(0L)
        val totalMinutes = safe / 60_000L
        if (totalMinutes < 1L) return "<1m"
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return when {
            hours <= 0L -> "${mins}m"
            mins == 0L -> "${hours}h"
            else -> "${hours}h ${mins}m"
        }
    }

    fun recordSample(
        snapshot: BatteryHistorySnapshot,
        percent: Int,
        isCharging: Boolean,
        nowMs: Long
    ): BatteryHistorySnapshot {
        val clampedPct = percent.coerceIn(0, 100)
        val cutoff = nowMs - WINDOW_MS
        val pruned = snapshot.samples
            .filter { it.timestampMs in cutoff..nowMs }
            .sortedBy { it.timestampMs }

        val last = pruned.lastOrNull()
        val shouldAppend = last == null ||
            last.percent != clampedPct ||
            last.isCharging != isCharging ||
            (nowMs - last.timestampMs) >= PERIODIC_SAMPLE_MS

        val updatedSamples = if (shouldAppend) {
            (pruned + BatterySample(nowMs, clampedPct, isCharging)).takeLast(MAX_SAMPLES)
        } else {
            pruned
        }

        val sessionChanged = snapshot.sessionIsCharging == null ||
            snapshot.sessionStartTimeMs == null ||
            snapshot.sessionStartPercent == null ||
            snapshot.sessionIsCharging != isCharging ||
            snapshot.sessionStartTimeMs > nowMs

        return if (sessionChanged) {
            BatteryHistorySnapshot(
                samples = updatedSamples,
                sessionStartTimeMs = nowMs,
                sessionStartPercent = clampedPct,
                sessionIsCharging = isCharging
            )
        } else {
            snapshot.copy(samples = updatedSamples)
        }
    }

    fun encode(snapshot: BatteryHistorySnapshot): String {
        val root = JSONObject()
        snapshot.sessionStartTimeMs?.let { root.put("sessionStartTimeMs", it) }
        snapshot.sessionStartPercent?.let { root.put("sessionStartPercent", it) }
        snapshot.sessionIsCharging?.let { root.put("sessionIsCharging", it) }
        val arr = JSONArray()
        snapshot.samples.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("t", s.timestampMs)
                    put("p", s.percent)
                    put("c", s.isCharging)
                }
            )
        }
        root.put("samples", arr)
        return root.toString()
    }

    fun decode(raw: String?): BatteryHistorySnapshot {
        if (raw.isNullOrBlank()) return BatteryHistorySnapshot()
        return runCatching {
            val root = JSONObject(raw)
            val startTime = if (root.has("sessionStartTimeMs")) root.optLong("sessionStartTimeMs", -1L).takeIf { it > 0L } else null
            val startPct = if (root.has("sessionStartPercent")) root.optInt("sessionStartPercent", -1).takeIf { it in 0..100 } else null
            val isCharging = if (root.has("sessionIsCharging")) root.optBoolean("sessionIsCharging") else null
            val arr = root.optJSONArray("samples")
            val list = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val t = obj.optLong("t", -1L)
                        val p = obj.optInt("p", -1)
                        val c = obj.optBoolean("c", false)
                        if (t > 0L && p in 0..100) {
                            add(BatterySample(t, p, c))
                        }
                    }
                }
            }
            BatteryHistorySnapshot(
                samples = list,
                sessionStartTimeMs = startTime,
                sessionStartPercent = startPct,
                sessionIsCharging = isCharging
            )
        }.getOrDefault(BatteryHistorySnapshot())
    }
}

class BatteryHistoryRepository(
    context: Context,
    private val scope: CoroutineScope
) {
    private val file = File(context.filesDir, "mnml_battery_history.json")
    private val _history = MutableStateFlow(BatteryHistorySnapshot())
    val history: StateFlow<BatteryHistorySnapshot> = _history.asStateFlow()

    @Volatile
    private var loaded = false

    init {
        scope.launch(Dispatchers.IO) {
            val decoded = runCatching {
                if (file.exists()) BatteryHistoryLogic.decode(file.readText()) else BatteryHistorySnapshot()
            }.getOrDefault(BatteryHistorySnapshot())
            synchronized(this@BatteryHistoryRepository) {
                if (!loaded) {
                    _history.value = decoded
                    loaded = true
                }
            }
        }
    }

    fun record(percent: Int, isCharging: Boolean, nowMs: Long = System.currentTimeMillis()) {
        scope.launch(Dispatchers.IO) {
            val updated: BatteryHistorySnapshot
            val changed: Boolean
            synchronized(this@BatteryHistoryRepository) {
                if (!loaded) {
                    val decoded = runCatching {
                        if (file.exists()) BatteryHistoryLogic.decode(file.readText()) else BatteryHistorySnapshot()
                    }.getOrDefault(BatteryHistorySnapshot())
                    _history.value = decoded
                    loaded = true
                }
                val current = _history.value
                updated = BatteryHistoryLogic.recordSample(current, percent, isCharging, nowMs)
                changed = updated != current
                if (changed) {
                    _history.value = updated
                }
            }
            if (changed) {
                runCatching { file.writeText(BatteryHistoryLogic.encode(updated)) }
            }
        }
    }
}
