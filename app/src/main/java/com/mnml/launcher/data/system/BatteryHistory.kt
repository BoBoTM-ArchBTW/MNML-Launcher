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
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

@Immutable
data class BatterySample(
    val timestampMs: Long,
    val percent: Int,
    val isCharging: Boolean
)

@Immutable
data class ChargingWattPoint(
    val percent: Int,
    val watts: Double,
    val timestampMs: Long
)

@Immutable
data class ChargingSessionRecord(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val startPercent: Int,
    val endPercent: Int,
    val isActive: Boolean,
    val points: List<ChargingWattPoint> = emptyList(),
    val peakPercent: Int = endPercent,
    val peakReachedTimeMs: Long = endTimeMs
)

@Immutable
data class BatteryHistorySnapshot(
    val samples: List<BatterySample> = emptyList(),
    val lastChargingSession: ChargingSessionRecord? = null
)

/**
 * Pure, unit-testable battery telemetry math, today (0:00-24:00) history curve,
 * charging Watt-vs-% session recorder, and local JSON codec.
 * Zero extra permissions required.
 */
object BatteryHistoryLogic {

    const val RETENTION_MS: Long = 48L * 60L * 60L * 1000L
    const val PERIODIC_SAMPLE_MS: Long = 30L * 60L * 1000L
    const val MAX_SAMPLES: Int = 360
    val CHARGE_LIMIT_STOPS: Set<Int> = setOf(70, 80, 90, 100)
    const val CHARGE_LIMIT_HOLD_MS: Long = 8L * 60L * 1000L
    const val CHARGE_LIMIT_TRICKLE_HOLD_MS: Long = 2L * 60L * 1000L
    const val CHARGE_LIMIT_TRICKLE_WATTS: Double = 1.0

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

    fun todayWindowBounds(
        nowMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<Long, Long> {
        val localDate = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
        val startMs = localDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMs = localDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return startMs to endMs
    }

    /**
     * Builds the ordered plot points for today's 00:00..24:00 graph.
     * Anchors 00:00 using the last pre-midnight sample when available, and always includes
     * the live reading at [nowMs].
     */
    fun buildTodayPlotPoints(
        samples: List<BatterySample>,
        currentPercent: Int,
        currentIsCharging: Boolean,
        nowMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<BatterySample> {
        val (startOfDay, _) = todayWindowBounds(nowMs, zoneId)
        val clampedPct = currentPercent.coerceIn(0, 100)
        val sorted = samples.filter { it.timestampMs <= nowMs }.sortedBy { it.timestampMs }
        val todaySamples = sorted.filter { it.timestampMs >= startOfDay }
        val lastBeforeMidnight = sorted.lastOrNull { it.timestampMs < startOfDay }

        val result = mutableListOf<BatterySample>()
        if (lastBeforeMidnight != null) {
            val firstToday = todaySamples.firstOrNull()
            if (firstToday == null || firstToday.timestampMs > startOfDay) {
                val midnightPct = if (firstToday != null && firstToday.timestampMs > lastBeforeMidnight.timestampMs) {
                    val span = (firstToday.timestampMs - lastBeforeMidnight.timestampMs).toDouble()
                    val t = ((startOfDay - lastBeforeMidnight.timestampMs) / span).coerceIn(0.0, 1.0)
                    (lastBeforeMidnight.percent + (firstToday.percent - lastBeforeMidnight.percent) * t)
                        .roundToInt()
                        .coerceIn(0, 100)
                } else {
                    lastBeforeMidnight.percent
                }
                result.add(BatterySample(startOfDay, midnightPct, lastBeforeMidnight.isCharging))
            }
        }

        result.addAll(todaySamples)

        val last = result.lastOrNull()
        if (last == null || nowMs - last.timestampMs > 30_000L || last.percent != clampedPct || last.isCharging != currentIsCharging) {
            result.add(BatterySample(nowMs, clampedPct, currentIsCharging))
        }
        return result
    }

    /**
     * Linearly interpolates the battery percentage along [plotPoints] at [targetTimestampMs],
     * clamping to the recorded range `[first.timestampMs, last.timestampMs]`.
     */
    fun interpolateBatteryAt(
        plotPoints: List<BatterySample>,
        targetTimestampMs: Long
    ): Pair<Long, Int>? {
        if (plotPoints.isEmpty()) return null
        val first = plotPoints.first()
        val last = plotPoints.last()
        if (plotPoints.size == 1 || targetTimestampMs <= first.timestampMs) {
            return first.timestampMs to first.percent
        }
        if (targetTimestampMs >= last.timestampMs) {
            return last.timestampMs to last.percent
        }
        for (i in 1 until plotPoints.size) {
            val a = plotPoints[i - 1]
            val b = plotPoints[i]
            if (targetTimestampMs in a.timestampMs..b.timestampMs) {
                val span = (b.timestampMs - a.timestampMs).coerceAtLeast(1L).toDouble()
                val frac = ((targetTimestampMs - a.timestampMs) / span).coerceIn(0.0, 1.0)
                val pct = (a.percent + (b.percent - a.percent) * frac).roundToInt().coerceIn(0, 100)
                return targetTimestampMs to pct
            }
        }
        return last.timestampMs to last.percent
    }

    /**
     * Linearly interpolates charging power (W) along [points] (sorted by percent) at [targetPercent],
     * clamping to the recorded `%` range.
     */
    fun interpolateWattsAt(
        points: List<ChargingWattPoint>,
        targetPercent: Float
    ): Pair<Int, Double>? {
        if (points.isEmpty()) return null
        val sorted = points.sortedBy { it.percent }
        val first = sorted.first()
        val last = sorted.last()
        if (sorted.size == 1 || targetPercent <= first.percent) {
            return first.percent to first.watts
        }
        if (targetPercent >= last.percent) {
            return last.percent to last.watts
        }
        for (i in 1 until sorted.size) {
            val a = sorted[i - 1]
            val b = sorted[i]
            if (targetPercent >= a.percent && targetPercent <= b.percent) {
                val span = (b.percent - a.percent).coerceAtLeast(1).toFloat()
                val frac = ((targetPercent - a.percent) / span).coerceIn(0f, 1f)
                val w = a.watts + (b.watts - a.watts) * frac
                return targetPercent.roundToInt().coerceIn(0, 100) to w
            }
        }
        return last.percent to last.watts
    }

    /**
     * Picks a clean rounded Y-axis ceiling in Watts that divides evenly into 4 intervals (0%, 25%, 50%, 75%, 100%).
     */
    fun niceWattCeiling(maxWatts: Double): Int {
        val candidates = intArrayOf(8, 12, 16, 20, 28, 40, 60, 80, 100, 120, 160, 200, 240)
        val target = (maxWatts * 1.12).coerceAtLeast(4.0)
        return candidates.firstOrNull { it >= target } ?: (((target / 40.0).toInt() + 1) * 40)
    }

    /**
     * Detects when a charging session has parked at a standard charge limit (70%, 80%, 90%, or 100%):
     * - At 100%: immediately stops counting once 100% is reached.
     * - At 70%, 80%, or 90%: stops counting once the battery stays at that peak percentage without
     *   rising for [CHARGE_LIMIT_HOLD_MS] (8 min), OR for [CHARGE_LIMIT_TRICKLE_HOLD_MS] (2 min)
     *   when live charging power has dropped below [CHARGE_LIMIT_TRICKLE_WATTS] (1 W).
     */
    fun isChargeLimitStopped(
        session: ChargingSessionRecord,
        nowMs: Long,
        currentWatts: Double? = null
    ): Boolean {
        val peak = session.peakPercent
        if (peak !in CHARGE_LIMIT_STOPS) return false
        if (peak == 100) return true
        val refTime = if (session.isActive) maxOf(nowMs, session.endTimeMs) else session.endTimeMs
        val heldMs = (refTime - session.peakReachedTimeMs).coerceAtLeast(0L)
        if (heldMs >= CHARGE_LIMIT_HOLD_MS) return true
        if (session.isActive && heldMs >= CHARGE_LIMIT_TRICKLE_HOLD_MS &&
            currentWatts != null && currentWatts < CHARGE_LIMIT_TRICKLE_WATTS
        ) {
            return true
        }
        return false
    }

    /**
     * Returns the effective active charging duration, freezing at [ChargingSessionRecord.peakReachedTimeMs]
     * whenever the session has stopped at a 70/80/90/100% charge limit.
     */
    fun effectiveChargingDurationMs(
        session: ChargingSessionRecord,
        nowMs: Long,
        currentWatts: Double? = null
    ): Long {
        val endMs = if (isChargeLimitStopped(session, nowMs, currentWatts)) {
            session.peakReachedTimeMs
        } else if (session.isActive) {
            maxOf(nowMs, session.endTimeMs)
        } else {
            session.endTimeMs
        }
        return (endMs - session.startTimeMs).coerceAtLeast(0L)
    }

    fun recordSample(
        snapshot: BatteryHistorySnapshot,
        percent: Int,
        isCharging: Boolean,
        nowMs: Long,
        powerWatts: Double? = null
    ): BatteryHistorySnapshot {
        val clampedPct = percent.coerceIn(0, 100)
        val cutoff = nowMs - RETENTION_MS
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

        val positiveWatts = powerWatts?.takeIf { isCharging && it > 0.05 }?.let { roundTenth(it) }
        val existingSession = snapshot.lastChargingSession

        val updatedSession = if (isCharging) {
            if (existingSession == null || !existingSession.isActive || existingSession.startTimeMs > nowMs) {
                ChargingSessionRecord(
                    startTimeMs = nowMs,
                    endTimeMs = nowMs,
                    startPercent = clampedPct,
                    endPercent = clampedPct,
                    isActive = true,
                    points = positiveWatts?.let {
                        listOf(ChargingWattPoint(clampedPct, it, nowMs))
                    } ?: emptyList(),
                    peakPercent = clampedPct,
                    peakReachedTimeMs = nowMs
                )
            } else {
                val updatedPoints = if (positiveWatts != null) {
                    upsertChargingWattPoint(existingSession.points, clampedPct, positiveWatts, nowMs)
                } else {
                    existingSession.points
                }
                val newEndTime = if (shouldAppend || updatedPoints != existingSession.points || nowMs - existingSession.endTimeMs >= 60_000L) {
                    maxOf(existingSession.endTimeMs, nowMs)
                } else {
                    existingSession.endTimeMs
                }
                val reachedNewPeak = clampedPct > existingSession.peakPercent
                existingSession.copy(
                    endTimeMs = newEndTime,
                    endPercent = clampedPct,
                    isActive = true,
                    points = updatedPoints,
                    peakPercent = if (reachedNewPeak) clampedPct else existingSession.peakPercent,
                    peakReachedTimeMs = if (reachedNewPeak) nowMs else existingSession.peakReachedTimeMs
                )
            }
        } else {
            if (existingSession?.isActive == true) {
                val stoppedAtLimit = isChargeLimitStopped(existingSession, nowMs, currentWatts = null)
                val finalEndMs = if (stoppedAtLimit) {
                    existingSession.peakReachedTimeMs
                } else {
                    maxOf(existingSession.endTimeMs, nowMs)
                }
                existingSession.copy(
                    isActive = false,
                    endTimeMs = finalEndMs,
                    endPercent = maxOf(existingSession.endPercent, existingSession.peakPercent)
                )
            } else {
                existingSession
            }
        }

        return BatteryHistorySnapshot(
            samples = updatedSamples,
            lastChargingSession = updatedSession
        )
    }

    private fun upsertChargingWattPoint(
        points: List<ChargingWattPoint>,
        percent: Int,
        watts: Double,
        nowMs: Long
    ): List<ChargingWattPoint> {
        val idx = points.indexOfFirst { it.percent == percent }
        if (idx < 0) {
            return (points + ChargingWattPoint(percent, watts, nowMs)).sortedBy { it.percent }
        }
        val old = points[idx]
        val smoothed = roundTenth(old.watts * 0.6 + watts * 0.4)
        if (abs(smoothed - old.watts) < 0.1) {
            return points
        }
        val mutable = points.toMutableList()
        mutable[idx] = ChargingWattPoint(percent, smoothed, nowMs)
        return mutable
    }

    private fun roundTenth(value: Double): Double = (value * 10.0).roundToInt() / 10.0

    fun encode(snapshot: BatteryHistorySnapshot): String {
        val root = JSONObject()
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

        snapshot.lastChargingSession?.let { sess ->
            val sessObj = JSONObject().apply {
                put("startTimeMs", sess.startTimeMs)
                put("endTimeMs", sess.endTimeMs)
                put("startPercent", sess.startPercent)
                put("endPercent", sess.endPercent)
                put("peakPercent", sess.peakPercent)
                put("peakReachedTimeMs", sess.peakReachedTimeMs)
                put("isActive", sess.isActive)
                val ptsArr = JSONArray()
                sess.points.forEach { pt ->
                    ptsArr.put(
                        JSONObject().apply {
                            put("p", pt.percent)
                            put("w", pt.watts)
                            put("t", pt.timestampMs)
                        }
                    )
                }
                put("points", ptsArr)
            }
            root.put("lastChargingSession", sessObj)
        }
        return root.toString()
    }

    fun decode(raw: String?): BatteryHistorySnapshot {
        if (raw.isNullOrBlank()) return BatteryHistorySnapshot()
        return runCatching {
            val root = JSONObject(raw)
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

            val sessObj = root.optJSONObject("lastChargingSession")
            val session = if (sessObj != null) {
                val st = sessObj.optLong("startTimeMs", -1L)
                val et = sessObj.optLong("endTimeMs", st)
                val sp = sessObj.optInt("startPercent", -1)
                val ep = sessObj.optInt("endPercent", sp)
                val peakPct = sessObj.optInt("peakPercent", maxOf(sp, ep)).coerceIn(0, 100)
                val peakTime = sessObj.optLong("peakReachedTimeMs", et).coerceAtLeast(st)
                val active = sessObj.optBoolean("isActive", false)
                val ptsArr = sessObj.optJSONArray("points")
                val pts = buildList {
                    if (ptsArr != null) {
                        for (i in 0 until ptsArr.length()) {
                            val o = ptsArr.optJSONObject(i) ?: continue
                            val p = o.optInt("p", -1)
                            val w = o.optDouble("w", -1.0)
                            val t = o.optLong("t", -1L)
                            if (p in 0..100 && w > 0.0 && w <= 250.0 && t > 0L) {
                                add(ChargingWattPoint(p, w, t))
                            }
                        }
                    }
                }.sortedBy { it.percent }
                if (st > 0L && sp in 0..100 && ep in 0..100) {
                    ChargingSessionRecord(
                        startTimeMs = st,
                        endTimeMs = et.coerceAtLeast(st),
                        startPercent = sp,
                        endPercent = ep,
                        isActive = active,
                        points = pts,
                        peakPercent = peakPct,
                        peakReachedTimeMs = peakTime
                    )
                } else {
                    null
                }
            } else {
                // Graceful migration from v1.6.0-beta.1 JSON format
                val oldIsCharging = if (root.has("sessionIsCharging")) root.optBoolean("sessionIsCharging") else false
                val oldStart = root.optLong("sessionStartTimeMs", -1L)
                val oldPct = root.optInt("sessionStartPercent", -1)
                if (oldIsCharging && oldStart > 0L && oldPct in 0..100) {
                    val lastSample = list.lastOrNull()
                    val endMs = lastSample?.timestampMs?.coerceAtLeast(oldStart) ?: oldStart
                    val endPct = lastSample?.percent ?: oldPct
                    ChargingSessionRecord(
                        startTimeMs = oldStart,
                        endTimeMs = endMs,
                        startPercent = oldPct,
                        endPercent = endPct,
                        isActive = true,
                        points = emptyList(),
                        peakPercent = maxOf(oldPct, endPct),
                        peakReachedTimeMs = endMs
                    )
                } else {
                    null
                }
            }

            BatteryHistorySnapshot(
                samples = list,
                lastChargingSession = session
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

    fun record(
        percent: Int,
        isCharging: Boolean,
        nowMs: Long = System.currentTimeMillis(),
        powerWatts: Double? = null
    ) {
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
                updated = BatteryHistoryLogic.recordSample(current, percent, isCharging, nowMs, powerWatts)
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
