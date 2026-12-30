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
    fun `formatNextAlarm returns time only for same day alarm`() {
        // Wed 2026-12-30 06:00 -> alarm Wed 2026-12-30 07:30
        val now = ZonedDateTime.of(2026, 12, 30, 6, 0, 0, 0, pragueZone).toInstant().toEpochMilli()
        val alarm = ZonedDateTime.of(2026, 12, 30, 7, 30, 0, 0, pragueZone).toInstant().toEpochMilli()

        assertEquals("07:30", ClockStatusLogic.formatNextAlarm(alarm, now, use24Hour = true, isCzech = true, zoneId = pragueZone))
        assertEquals("7:30 AM", ClockStatusLogic.formatNextAlarm(alarm, now, use24Hour = false, isCzech = false, zoneId = pragueZone))
    }

    @Test
    fun `formatNextAlarm includes short weekday for upcoming week`() {
        // Wed 2026-12-30 22:00 -> alarm Thu 2026-12-31 06:45
        val now = ZonedDateTime.of(2026, 12, 30, 22, 0, 0, 0, pragueZone).toInstant().toEpochMilli()
        val alarm = ZonedDateTime.of(2026, 12, 31, 6, 45, 0, 0, pragueZone).toInstant().toEpochMilli()

        assertEquals("Čt 06:45", ClockStatusLogic.formatNextAlarm(alarm, now, use24Hour = true, isCzech = true, zoneId = pragueZone))
        assertEquals("Thu 06:45", ClockStatusLogic.formatNextAlarm(alarm, now, use24Hour = true, isCzech = false, zoneId = pragueZone))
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
