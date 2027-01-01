package com.mnml.launcher

import com.mnml.launcher.data.system.BatteryHistoryLogic
import com.mnml.launcher.data.system.BatteryHistorySnapshot
import com.mnml.launcher.data.system.BatterySample
import com.mnml.launcher.data.system.ChargingWattPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class BatteryHistoryLogicTest {

    private val pragueZone: ZoneId = ZoneId.of("Europe/Prague")

    @Test
    fun `computeWatts handles microamps and milliamps with charging sign`() {
        val fastCharge = BatteryHistoryLogic.computeWatts(voltageMv = 4200, currentRaw = 3_000_000, isCharging = true)
        assertNotNull(fastCharge)
        assertEquals(12.6, fastCharge!!, 0.05)

        val invertedOemCharge = BatteryHistoryLogic.computeWatts(voltageMv = 4100, currentRaw = -2_000_000, isCharging = true)
        assertNotNull(invertedOemCharge)
        assertEquals(8.2, invertedOemCharge!!, 0.05)

        val drainMa = BatteryHistoryLogic.computeWatts(voltageMv = 3850, currentRaw = 450, isCharging = false)
        assertNotNull(drainMa)
        assertEquals(-1.7325, drainMa!!, 0.05)

        assertNull(BatteryHistoryLogic.computeWatts(voltageMv = 0, currentRaw = 1_000_000, isCharging = true))
        assertNull(BatteryHistoryLogic.computeWatts(voltageMv = 4000, currentRaw = 0, isCharging = false))
        assertNull(BatteryHistoryLogic.computeWatts(voltageMv = 4000, currentRaw = Int.MIN_VALUE, isCharging = false))
    }

    @Test
    fun `formatDuration formats sub-minute, minutes, hours, and hours plus minutes`() {
        assertEquals("<1m", BatteryHistoryLogic.formatDuration(0L))
        assertEquals("<1m", BatteryHistoryLogic.formatDuration(45_000L))
        assertEquals("14m", BatteryHistoryLogic.formatDuration(14L * 60_000L))
        assertEquals("2h", BatteryHistoryLogic.formatDuration(120L * 60_000L))
        assertEquals("3h 25m", BatteryHistoryLogic.formatDuration(205L * 60_000L))
    }

    @Test
    fun `recordSample records charging watt curve and preserves last charging session after unplugging`() {
        val base = 1_700_000_000_000L
        var snap = BatteryHistorySnapshot()

        // Discharging first -> no charging session yet
        snap = BatteryHistoryLogic.recordSample(snap, percent = 40, isCharging = false, nowMs = base, powerWatts = -2.1)
        assertNull(snap.lastChargingSession)

        // Plug in at 35% with 30.0 W
        val t1 = base + 30L * 60_000L
        snap = BatteryHistoryLogic.recordSample(snap, percent = 35, isCharging = true, nowMs = t1, powerWatts = 30.0)
        assertNotNull(snap.lastChargingSession)
        assertTrue(snap.lastChargingSession!!.isActive)
        assertEquals(35, snap.lastChargingSession!!.startPercent)
        assertEquals(1, snap.lastChargingSession!!.points.size)
        assertEquals(30.0, snap.lastChargingSession!!.points[0].watts, 0.05)

        // Progress to 60% at 22.4 W and 85% at 11.2 W
        val t2 = t1 + 15L * 60_000L
        val t3 = t1 + 35L * 60_000L
        snap = BatteryHistoryLogic.recordSample(snap, percent = 60, isCharging = true, nowMs = t2, powerWatts = 22.4)
        snap = BatteryHistoryLogic.recordSample(snap, percent = 85, isCharging = true, nowMs = t3, powerWatts = 11.2)
        assertEquals(3, snap.lastChargingSession!!.points.size)
        assertEquals(listOf(35, 60, 85), snap.lastChargingSession!!.points.map { it.percent })
        assertEquals(85, snap.lastChargingSession!!.endPercent)

        // Unplug -> session is marked inactive but retained with full curve
        val t4 = t3 + 5L * 60_000L
        snap = BatteryHistoryLogic.recordSample(snap, percent = 84, isCharging = false, nowMs = t4, powerWatts = -1.5)
        assertFalse(snap.lastChargingSession!!.isActive)
        assertEquals(35, snap.lastChargingSession!!.startPercent)
        assertEquals(85, snap.lastChargingSession!!.endPercent)
        assertEquals(3, snap.lastChargingSession!!.points.size)
    }

    @Test
    fun `buildTodayPlotPoints anchors midnight and interpolateBatteryAt scrubs accurately`() {
        val preMidnight = ZonedDateTime.of(2026, 12, 30, 23, 0, 0, 0, pragueZone).toInstant().toEpochMilli()
        val morning = ZonedDateTime.of(2026, 12, 31, 1, 0, 0, 0, pragueZone).toInstant().toEpochMilli()
        val noon = ZonedDateTime.of(2026, 12, 31, 12, 0, 0, 0, pragueZone).toInstant().toEpochMilli()
        val samples = listOf(
            BatterySample(preMidnight, 90, false),
            BatterySample(morning, 80, false)
        )

        val points = BatteryHistoryLogic.buildTodayPlotPoints(
            samples = samples,
            currentPercent = 50,
            currentIsCharging = false,
            nowMs = noon,
            zoneId = pragueZone
        )

        val (startOfDay, _) = BatteryHistoryLogic.todayWindowBounds(noon, pragueZone)
        assertEquals(startOfDay, points.first().timestampMs)
        // Halfway between 23:00 (90%) and 01:00 (80%) is 00:00 (85%)
        assertEquals(85, points.first().percent)
        assertEquals(noon, points.last().timestampMs)
        assertEquals(50, points.last().percent)

        // Halfway between 01:00 (80%) and 12:00 (50%) is 06:30 (65%)
        val midTs = (morning + noon) / 2L
        val scrubbed = BatteryHistoryLogic.interpolateBatteryAt(points, midTs)
        assertNotNull(scrubbed)
        assertEquals(65, scrubbed!!.second)
    }

    @Test
    fun `interpolateWattsAt and niceWattCeiling support smooth charging curve scrubbing`() {
        val pts = listOf(
            ChargingWattPoint(20, 40.0, 1000L),
            ChargingWattPoint(60, 20.0, 2000L),
            ChargingWattPoint(90, 8.0, 3000L)
        )
        val mid = BatteryHistoryLogic.interpolateWattsAt(pts, 40f)
        assertNotNull(mid)
        assertEquals(40, mid!!.first)
        assertEquals(30.0, mid.second, 0.05)

        // Clamps to ends cleanly
        assertEquals(20, BatteryHistoryLogic.interpolateWattsAt(pts, 5f)!!.first)
        assertEquals(90, BatteryHistoryLogic.interpolateWattsAt(pts, 99f)!!.first)

        assertEquals(60, BatteryHistoryLogic.niceWattCeiling(45.0))
        assertEquals(16, BatteryHistoryLogic.niceWattCeiling(12.0))
    }

    @Test
    fun `encode and decode round trip preserves samples and charging curve`() {
        val t0 = 1_700_000_000_000L
        var snap = BatteryHistorySnapshot()
        snap = BatteryHistoryLogic.recordSample(snap, percent = 25, isCharging = true, nowMs = t0, powerWatts = 35.2)
        snap = BatteryHistoryLogic.recordSample(snap, percent = 50, isCharging = true, nowMs = t0 + 15L * 60_000L, powerWatts = 24.8)
        snap = BatteryHistoryLogic.recordSample(snap, percent = 50, isCharging = false, nowMs = t0 + 16L * 60_000L, powerWatts = -1.2)

        val encoded = BatteryHistoryLogic.encode(snap)
        val decoded = BatteryHistoryLogic.decode(encoded)

        assertEquals(snap, decoded)
        assertEquals(BatteryHistorySnapshot(), BatteryHistoryLogic.decode(null))
        assertEquals(BatteryHistorySnapshot(), BatteryHistoryLogic.decode("{invalid"))
    }

    @Test
    fun `charge limit stops at 70, 80, 90, and 100 freeze duration at peak reached time`() {
        val t0 = 1_700_000_000_000L
        var snap = BatteryHistorySnapshot()

        // Start charging at 30%
        snap = BatteryHistoryLogic.recordSample(snap, percent = 30, isCharging = true, nowMs = t0, powerWatts = 35.0)
        // Reach 90% after 40 minutes
        val tPeak = t0 + 40L * 60_000L
        snap = BatteryHistoryLogic.recordSample(snap, percent = 90, isCharging = true, nowMs = tPeak, powerWatts = 12.0)

        // 3 minutes later at 90% with active 8W -> NOT stopped yet (still climbing/topping off)
        val tStillCharging = tPeak + 3L * 60_000L
        assertFalse(BatteryHistoryLogic.isChargeLimitStopped(snap.lastChargingSession!!, tStillCharging, currentWatts = 8.0))
        assertEquals(43L * 60_000L, BatteryHistoryLogic.effectiveChargingDurationMs(snap.lastChargingSession!!, tStillCharging, currentWatts = 8.0))

        // 3 minutes later at 90% with trickle <1W -> stopped at peak (40m)!
        assertTrue(BatteryHistoryLogic.isChargeLimitStopped(snap.lastChargingSession!!, tStillCharging, currentWatts = 0.2))
        assertEquals(40L * 60_000L, BatteryHistoryLogic.effectiveChargingDurationMs(snap.lastChargingSession!!, tStillCharging, currentWatts = 0.2))

        // 6 hours later overnight, still plugged in at 90% -> stopped at peak (40m)!
        val tMorning = tPeak + 6L * 60L * 60_000L
        assertTrue(BatteryHistoryLogic.isChargeLimitStopped(snap.lastChargingSession!!, tMorning, currentWatts = null))
        assertEquals(40L * 60_000L, BatteryHistoryLogic.effectiveChargingDurationMs(snap.lastChargingSession!!, tMorning, currentWatts = null))

        // Unplugging in the morning snaps endTimeMs to tPeak -> Last charge stays 40m!
        snap = BatteryHistoryLogic.recordSample(snap, percent = 90, isCharging = false, nowMs = tMorning, powerWatts = -1.1)
        assertFalse(snap.lastChargingSession!!.isActive)
        assertEquals(40L * 60_000L, BatteryHistoryLogic.effectiveChargingDurationMs(snap.lastChargingSession!!, tMorning + 30L * 60_000L))
        assertEquals(90, snap.lastChargingSession!!.endPercent)

        // Charging to 100% stops immediately upon hitting 100%
        val t2Start = tMorning + 12L * 60L * 60_000L
        var snap100 = BatteryHistoryLogic.recordSample(BatteryHistorySnapshot(), percent = 50, isCharging = true, nowMs = t2Start, powerWatts = 25.0)
        val t2Full = t2Start + 50L * 60_000L
        snap100 = BatteryHistoryLogic.recordSample(snap100, percent = 100, isCharging = true, nowMs = t2Full, powerWatts = 2.0)
        assertTrue(BatteryHistoryLogic.isChargeLimitStopped(snap100.lastChargingSession!!, t2Full + 3L * 60L * 60_000L))
        assertEquals(50L * 60_000L, BatteryHistoryLogic.effectiveChargingDurationMs(snap100.lastChargingSession!!, t2Full + 3L * 60L * 60_000L))
    }
}
