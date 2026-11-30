package com.mnml.launcher.data.calendar

import androidx.compose.runtime.Immutable

@Immutable
data class CalendarSource(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val color: Int
)

@Immutable
data class CalendarEvent(
    val eventId: Long,
    val calendarId: Long,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val calendarColor: Int,
    val isOngoing: Boolean = false
)
