package com.mnml.launcher

import com.mnml.launcher.data.system.BatteryHistoryLogic
import com.mnml.launcher.data.system.BatteryHistorySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryHistoryLogicTest {

    @Test
    fun `computeWatts handles microamps and milliamps with charging sign`() {
        // 4.2V * 3.0A (3,000,000 uA) = +12.6W charging
        val fastCharge = BatteryHistoryLogic.computeWatts(voltageMv = 4200, currentRaw = 3_000_000, isCharging = true)
        assertNotNull(fastCharge)
        assertEquals(12.6, fastCharge!!, 0.05)

        // OEM reporting negative current in uA while charging -> still positive watts
        val invertedOemCharge = BatteryHistoryLogic.computeWatts(voltageMv = 4100, currentRaw = -2_000_000, isCharging = true)
        assertNotNull(invertedOemCharge)
        assertEquals(8.2, invertedOemCharge!!, 0.05)

        // Discharging in mA (450 mA at 3.85V) = -1.73W
        val drainMa = BatteryHistoryLogic.computeWatts(voltageMv = 3850, currentRaw = 450, isCharging = false)
        assertNotNull(drainMa)
        assertEquals(-1.7325, drainMa!!, 0.05)

        // Invalid readings return null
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
    fun `recordSample tracks sessions, deduplicates unchanged readings, and prunes beyond 24h`() {
        val base = 1_700_000_000_000L
        var snap = BatteryHistorySnapshot()

        // First discharging sample at 80%
        snap = BatteryHistoryLogic.recordSample(snap, percent = 80, isCharging = false, nowMs = base)
        assertEquals(1, snap.samples.size)
        assertEquals(80, snap.sessionStartPercent)
        assertEquals(base, snap.sessionStartTimeMs)
        assertEquals(false, snap.sessionIsCharging)

        // Same % and state 2 minutes later -> deduplicated
        snap = BatteryHistoryLogic.recordSample(snap, percent = 80, isCharging = false, nowMs = base + 2L * 60_000L)
        assertEquals(1, snap.samples.size)

        // Periodic sample after 10 minutes -> appended, session preserved
        snap = BatteryHistoryLogic.recordSample(snap, percent = 80, isCharging = false, nowMs = base + 10L * 60_000L)
        assertEquals(2, snap.samples.size)
        assertEquals(base, snap.sessionStartTimeMs)

        // Plugged in at 72% -> starts new charging session
        val chargeStart = base + 60L * 60_000L
        snap = BatteryHistoryLogic.recordSample(snap, percent = 72, isCharging = true, nowMs = chargeStart)
        assertEquals(3, snap.samples.size)
        assertEquals(true, snap.sessionIsCharging)
        assertEquals(72, snap.sessionStartPercent)
        assertEquals(chargeStart, snap.sessionStartTimeMs)

        // Charging progresses to 88% -> session start stays at 72%
        val chargeMid = chargeStart + 20L * 60_000L
        snap = BatteryHistoryLogic.recordSample(snap, percent = 88, isCharging = true, nowMs = chargeMid)
        assertEquals(4, snap.samples.size)
        assertEquals(72, snap.sessionStartPercent)
        assertEquals(chargeStart, snap.sessionStartTimeMs)

        // 25 hours after base -> base and base+10m are pruned, while chargeStart (base+1h) and chargeMid (base+1h20m) stay
        val nextDay = base + 25L * 60L * 60L * 1000L
        snap = BatteryHistoryLogic.recordSample(snap, percent = 64, isCharging = false, nowMs = nextDay)
        assertTrue(snap.samples.all { it.timestampMs >= nextDay - BatteryHistoryLogic.WINDOW_MS })
        assertEquals(3, snap.samples.size)
        assertEquals(64, snap.samples.last().percent)

        // 25 hours after nextDay -> all older samples are pruned, leaving only the new reading
        val dayAfter = nextDay + 25L * 60L * 60L * 1000L
        snap = BatteryHistoryLogic.recordSample(snap, percent = 55, isCharging = false, nowMs = dayAfter)
        assertEquals(1, snap.samples.size)
        assertEquals(55, snap.samples.first().percent)
    }

    @Test
    fun `encode and decode round trip preserves samples and session metadata`() {
        val t0 = 1_700_000_000_000L
        var snap = BatteryHistorySnapshot()
        snap = BatteryHistoryLogic.recordSample(snap, percent = 45, isCharging = true, nowMs = t0)
        snap = BatteryHistoryLogic.recordSample(snap, percent = 62, isCharging = true, nowMs = t0 + 15L * 60_000L)

        val encoded = BatteryHistoryLogic.encode(snap)
        val decoded = BatteryHistoryLogic.decode(encoded)

        assertEquals(snap, decoded)
        assertEquals(BatteryHistorySnapshot(), BatteryHistoryLogic.decode(null))
        assertEquals(BatteryHistorySnapshot(), BatteryHistoryLogic.decode("{invalid"))
    }
}
