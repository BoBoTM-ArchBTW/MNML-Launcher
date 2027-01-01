package com.mnml.launcher

import android.os.BatteryManager
import com.mnml.launcher.data.system.ClockStatusLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ClockStatusLogicTest {

    private val pragueZone: ZoneId = ZoneId.of("Europe/Prague")

    @Test
    fun `computeBatteryPercent handles valid and invalid inputs`() {
        assertEquals(84, ClockStatusLogic.computeBatteryPercent(84, 100))
        assertEquals(100, ClockStatusLogic.computeBatteryPercent(200, 200))
        assertEquals(0, ClockStatusLogic.computeBatteryPercent(0, 100))
        assertEquals(50, ClockStatusLogic.computeBatteryPercent(5, 10))
        assertNull(ClockStatusLogic.computeBatteryPercent(-1, 100))
        assertNull(ClockStatusLogic.computeBatteryPercent(50, 0))
    }

    @Test
    fun `isChargingStatus detects active charging and plugged full`() {
        assertTrue(ClockStatusLogic.isChargingStatus(BatteryManager.BATTERY_STATUS_CHARGING, 1))
        assertTrue(ClockStatusLogic.isChargingStatus(BatteryManager.BATTERY_STATUS_FULL, 1))
        assertFalse(ClockStatusLogic.isChargingStatus(BatteryManager.BATTERY_STATUS_DISCHARGING, 0))
        assertFalse(ClockStatusLogic.isChargingStatus(BatteryManager.BATTERY_STATUS_FULL, 0))
    }

    @Test
    fun `formatChargeTimeRemaining formats minutes and hours cleanly`() {
        assertNull(ClockStatusLogic.formatChargeTimeRemaining(null))
        assertNull(ClockStatusLogic.formatChargeTimeRemaining(0L))
        assertNull(ClockStatusLogic.formatChargeTimeRemaining(-1L))
        assertEquals("1m", ClockStatusLogic.formatChargeTimeRemaining(30_000L))
        assertEquals("45m", ClockStatusLogic.formatChargeTimeRemaining(45L * 60_000L))
        assertEquals("2h", ClockStatusLogic.formatChargeTimeRemaining(120L * 60_000L))
        assertEquals("1h 15m", ClockStatusLogic.formatChargeTimeRemaining(75L * 60_000L))
    }

    @Test
    fun `formatChargeCompletionTime formats exact finish time in 24h and 12h modes`() {
        val now = ZonedDateTime.of(2027, 1, 1, 15, 48, 0, 0, pragueZone).toInstant().toEpochMilli()
        assertEquals(
            "16:30",
            ClockStatusLogic.formatChargeCompletionTime(now, 42L * 60_000L, use24Hour = true, zoneId = pragueZone)
        )
        assertEquals(
            "4:30 PM",
            ClockStatusLogic.formatChargeCompletionTime(now, 42L * 60_000L, use24Hour = false, zoneId = pragueZone)
        )
        assertNull(ClockStatusLogic.formatChargeCompletionTime(now, null, use24Hour = true, zoneId = pragueZone))
        assertNull(ClockStatusLogic.formatChargeCompletionTime(now, 0L, use24Hour = true, zoneId = pragueZone))
    }

    @Test
    fun `formatNextAlarm returns time only for today and tomorrow`() {
        // Wed 2026-12-30 12:44 -> alarm Wed 18:00 (today) & Thu 07:20 (tomorrow)
        val now = ZonedDateTime.of(2026, 12, 30, 12, 44, 0, 0, pragueZone).toInstant().toEpochMilli()
        val todayAlarm = ZonedDateTime.of(2026, 12, 30, 18, 0, 0, 0, pragueZone).toInstant().toEpochMilli()
        val tomorrowAlarm = ZonedDateTime.of(2026, 12, 31, 7, 20, 0, 0, pragueZone).toInstant().toEpochMilli()

        assertEquals("18:00", ClockStatusLogic.formatNextAlarm(todayAlarm, now, use24Hour = true, isCzech = true, zoneId = pragueZone))
        assertEquals("07:20", ClockStatusLogic.formatNextAlarm(tomorrowAlarm, now, use24Hour = true, isCzech = true, zoneId = pragueZone))
        assertEquals("7:20 AM", ClockStatusLogic.formatNextAlarm(tomorrowAlarm, now, use24Hour = false, isCzech = false, zoneId = pragueZone))
    }

    @Test
    fun `formatNextAlarm includes short weekday for day after tomorrow or later`() {
        // Wed 2026-12-30 12:44 -> alarm Fri 2027-01-01 07:20 (2 days ahead)
        val now = ZonedDateTime.of(2026, 12, 30, 12, 44, 0, 0, pragueZone).toInstant().toEpochMilli()
        val twoDaysLater = ZonedDateTime.of(2027, 1, 1, 7, 20, 0, 0, pragueZone).toInstant().toEpochMilli()

        assertEquals("Pá 07:20", ClockStatusLogic.formatNextAlarm(twoDaysLater, now, use24Hour = true, isCzech = true, zoneId = pragueZone))
        assertEquals("Fri 07:20", ClockStatusLogic.formatNextAlarm(twoDaysLater, now, use24Hour = true, isCzech = false, zoneId = pragueZone))
    }

    @Test
    fun `formatNextAlarm includes date when more than 6 days ahead`() {
        val now = ZonedDateTime.of(2026, 12, 30, 10, 0, 0, 0, pragueZone).toInstant().toEpochMilli()
        val alarm = ZonedDateTime.of(2027, 1, 10, 8, 0, 0, 0, pragueZone).toInstant().toEpochMilli()

        assertEquals("10. 1. 08:00", ClockStatusLogic.formatNextAlarm(alarm, now, use24Hour = true, isCzech = true, zoneId = pragueZone))
        assertEquals("Jan 10 08:00", ClockStatusLogic.formatNextAlarm(alarm, now, use24Hour = true, isCzech = false, zoneId = pragueZone))
    }

    @Test
    fun `formatNextAlarm returns null for past or current timestamps`() {
        val now = ZonedDateTime.of(2026, 12, 30, 10, 0, 0, 0, pragueZone).toInstant().toEpochMilli()
        assertNull(ClockStatusLogic.formatNextAlarm(now, now, use24Hour = true, isCzech = true, zoneId = pragueZone))
        assertNull(ClockStatusLogic.formatNextAlarm(now - 60_000L, now, use24Hour = true, isCzech = true, zoneId = pragueZone))
    }
}
