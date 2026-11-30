package com.mnml.launcher.data.calendar

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure domain logic for selecting and formatting the single most relevant upcoming
 * calendar event from raw Android CalendarContract instance rows.
 */
object CalendarLogic {

    data class RawInstance(
        val eventId: Long,
        val calendarId: Long,
        val title: String,
        val beginMillis: Long,
        val endMillis: Long,
        val allDay: Boolean,
        val calendarColor: Int,
        val declined: Boolean = false,
        val canceled: Boolean = false
    )

    /**
     * Picks the best event to show under the clock:
     * 1. Filters out declined, canceled, blank-title, and unselected-calendar instances.
     * 2. Converts UTC all-day boundaries to the device's local timezone.
     * 3. Prefers the soonest timed event (either currently ongoing or starting within [horizonHours]).
     *    Falls back to today's or tomorrow's all-day event when no timed event is imminent.
     */
    fun pickNextEvent(
        instances: List<RawInstance>,
        selectedCalendarIds: Set<Long>,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        horizonHours: Long = 48L
    ): CalendarEvent? {
        val horizonMillis = nowMillis + horizonHours * 60L * 60L * 1000L
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val tomorrow = today.plusDays(1)

        val candidates = instances
            .asSequence()
            .filter { !it.declined && !it.canceled }
            .filter { it.title.isNotBlank() }
            .filter { selectedCalendarIds.isEmpty() || it.calendarId in selectedCalendarIds }
            .mapNotNull { raw ->
                if (raw.allDay) {
                    val startDate = Instant.ofEpochMilli(raw.beginMillis)
                        .atZone(ZoneOffset.UTC)
                        .toLocalDate()
                    val endDateExclusive = Instant.ofEpochMilli(raw.endMillis)
                        .atZone(ZoneOffset.UTC)
                        .toLocalDate()
                    val localStart = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
                    val localEnd = endDateExclusive.atStartOfDay(zoneId).toInstant().toEpochMilli()

                    val isActiveToday = !today.isBefore(startDate) && today.isBefore(endDateExclusive)
                    val isTomorrow = startDate == tomorrow
                    if (!isActiveToday && !isTomorrow) return@mapNotNull null

                    CalendarEvent(
                        eventId = raw.eventId,
                        calendarId = raw.calendarId,
                        title = raw.title.trim(),
                        startMillis = localStart,
                        endMillis = localEnd,
                        allDay = true,
                        calendarColor = raw.calendarColor,
                        isOngoing = isActiveToday
                    )
                } else {
                    if (raw.endMillis <= nowMillis || raw.beginMillis > horizonMillis) {
                        return@mapNotNull null
                    }
                    CalendarEvent(
                        eventId = raw.eventId,
                        calendarId = raw.calendarId,
                        title = raw.title.trim(),
                        startMillis = raw.beginMillis,
                        endMillis = raw.endMillis,
                        allDay = false,
                        calendarColor = raw.calendarColor,
                        isOngoing = raw.beginMillis <= nowMillis && raw.endMillis > nowMillis
                    )
                }
            }
            .toList()

        if (candidates.isEmpty()) return null

        val timed = candidates.filterNot { it.allDay }
        val allDayEvents = candidates.filter { it.allDay }

        // Prefer upcoming or ongoing timed event within next 18 hours over an all-day banner,
        // otherwise if an all-day event is active today, show it before a distant tomorrow timed event.
        val soonTimed = timed
            .sortedWith(compareBy<CalendarEvent> { !it.isOngoing }.thenBy { it.startMillis })
            .firstOrNull()

        val todayAllDay = allDayEvents.firstOrNull { it.isOngoing }
        val eighteenHoursMs = 18L * 60L * 60L * 1000L

        return when {
            soonTimed != null && (soonTimed.isOngoing || soonTimed.startMillis - nowMillis <= eighteenHoursMs) -> soonTimed
            todayAllDay != null -> todayAllDay
            soonTimed != null -> soonTimed
            else -> allDayEvents.minByOrNull { it.startMillis }
        }
    }

    fun formatEventTimePrefix(
        event: CalendarEvent,
        nowMillis: Long,
        use24Hour: Boolean,
        isCzech: Boolean = false,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val eventStartZoned = Instant.ofEpochMilli(event.startMillis).atZone(zoneId)
        val eventDate = eventStartZoned.toLocalDate()

        if (event.allDay) {
            return when {
                event.isOngoing || eventDate == today -> if (isCzech) "Celý den" else "All day"
                eventDate == today.plusDays(1) -> if (isCzech) "Zítra" else "Tomorrow"
                else -> eventDate.format(
                    DateTimeFormatter.ofPattern("EEE", if (isCzech) Locale("cs") else Locale.ENGLISH)
                )
            }
        }

        val timePattern = if (use24Hour) "HH:mm" else "h:mm a"
        val timeText = eventStartZoned.format(DateTimeFormatter.ofPattern(timePattern, Locale.ENGLISH))

        return when {
            event.isOngoing -> if (isCzech) "Právě teď" else "Now"
            eventDate == today -> timeText
            eventDate == today.plusDays(1) -> if (isCzech) "Zítra $timeText" else "Tomorrow $timeText"
            else -> {
                val day = eventDate.format(
                    DateTimeFormatter.ofPattern("EEE", if (isCzech) Locale("cs") else Locale.ENGLISH)
                )
                "$day $timeText"
            }
        }
    }
}
