package com.mnml.launcher

import com.mnml.launcher.data.calendar.CalendarLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class CalendarLogicTest {

    private val zone = ZoneId.of("Europe/Prague")

    private fun millisAt(date: LocalDate, hour: Int, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun pickNextEventSkipsDeclinedCanceledAndUnselectedCalendars() {
        val today = LocalDate.of(2026, 11, 30)
        val now = millisAt(today, 11, 0)

        val instances = listOf(
            CalendarLogic.RawInstance(
                eventId = 1, calendarId = 10, title = "Declined Meeting",
                beginMillis = millisAt(today, 11, 30), endMillis = millisAt(today, 12, 0),
                allDay = false, calendarColor = 0, declined = true
            ),
            CalendarLogic.RawInstance(
                eventId = 2, calendarId = 20, title = "Unselected Calendar Event",
                beginMillis = millisAt(today, 11, 45), endMillis = millisAt(today, 12, 30),
                allDay = false, calendarColor = 0
            ),
            CalendarLogic.RawInstance(
                eventId = 3, calendarId = 10, title = "Team Sync",
                beginMillis = millisAt(today, 14, 0), endMillis = millisAt(today, 15, 0),
                allDay = false, calendarColor = 0xFF4285F4.toInt()
            )
        )

        val picked = CalendarLogic.pickNextEvent(
            instances = instances,
            selectedCalendarIds = setOf(10L),
            nowMillis = now,
            zoneId = zone
        )

        assertNotNull(picked)
        assertEquals("Team Sync", picked!!.title)
        assertEquals("14:00", CalendarLogic.formatEventTimePrefix(picked, now, use24Hour = true, zoneId = zone))
    }

    @Test
    fun pickNextEventPrefersOngoingEventAndFormatsNow() {
        val today = LocalDate.of(2026, 11, 30)
        val now = millisAt(today, 11, 15)

        val instances = listOf(
            CalendarLogic.RawInstance(
                eventId = 1, calendarId = 1, title = "Design Review",
                beginMillis = millisAt(today, 11, 0), endMillis = millisAt(today, 12, 0),
                allDay = false, calendarColor = 0
            ),
            CalendarLogic.RawInstance(
                eventId = 2, calendarId = 1, title = "Lunch",
                beginMillis = millisAt(today, 12, 30), endMillis = millisAt(today, 13, 30),
                allDay = false, calendarColor = 0
            )
        )

        val picked = CalendarLogic.pickNextEvent(instances, emptySet(), now, zone)
        assertNotNull(picked)
        assertEquals("Design Review", picked!!.title)
        assertTrue(picked.isOngoing)
        assertEquals("Now", CalendarLogic.formatEventTimePrefix(picked, now, use24Hour = true, zoneId = zone))
    }

    @Test
    fun pickNextEventHandlesAllDayUtcEventCorrectly() {
        val today = LocalDate.of(2026, 11, 30)
        val now = millisAt(today, 11, 0)
        val utcStart = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val utcEnd = today.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        val instances = listOf(
            CalendarLogic.RawInstance(
                eventId = 99, calendarId = 1, title = "Birthday",
                beginMillis = utcStart, endMillis = utcEnd,
                allDay = true, calendarColor = 0
            )
        )

        val picked = CalendarLogic.pickNextEvent(instances, emptySet(), now, zone)
        assertNotNull(picked)
        assertEquals("Birthday", picked!!.title)
        assertEquals("All day", CalendarLogic.formatEventTimePrefix(picked, now, use24Hour = true, zoneId = zone))
    }

    @Test
    fun pickNextEventFindsEventsBeyond48HoursAndIncludesDate() {
        val today = LocalDate.of(2026, 11, 30)
        val futureDay = today.plusDays(10) // Dec 10, 2026
        val now = millisAt(today, 11, 0)

        val instances = listOf(
            CalendarLogic.RawInstance(
                eventId = 42, calendarId = 1, title = "Dentist",
                beginMillis = millisAt(futureDay, 9, 30), endMillis = millisAt(futureDay, 10, 30),
                allDay = false, calendarColor = 0
            )
        )

        val picked = CalendarLogic.pickNextEvent(instances, emptySet(), now, zone)
        assertNotNull(picked)
        assertEquals("Dentist", picked!!.title)

        val enPrefix = CalendarLogic.formatEventTimePrefix(picked, now, use24Hour = true, isCzech = false, zoneId = zone)
        val csPrefix = CalendarLogic.formatEventTimePrefix(picked, now, use24Hour = true, isCzech = true, zoneId = zone)
        assertTrue("Expected date & time in EN prefix, got: $enPrefix", enPrefix.contains("10") && enPrefix.contains("09:30"))
        assertTrue("Expected date & time in CS prefix, got: $csPrefix", csPrefix.contains("10") && csPrefix.contains("09:30"))
    }
}
