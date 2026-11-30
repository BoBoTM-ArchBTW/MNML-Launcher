package com.mnml.launcher.data.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

/**
 * Reads Google Calendar / Android synced calendars and events directly from
 * [CalendarContract] with zero OAuth setup and instant offline availability.
 */
class CalendarRepository(private val context: Context) {

    fun hasCalendarPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * Emits whenever the system calendar database changes.
     */
    fun observeCalendarChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(
                CalendarContract.Events.CONTENT_URI,
                true,
                observer
            )
        }
        awaitClose {
            runCatching { context.contentResolver.unregisterContentObserver(observer) }
        }
    }

    suspend fun loadCalendars(): List<CalendarSource> = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission()) return@withContext emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.VISIBLE
        )
        runCatching {
            buildList {
                context.contentResolver.query(
                    CalendarContract.Calendars.CONTENT_URI,
                    projection,
                    "${CalendarContract.Calendars.VISIBLE} = 1",
                    null,
                    "${CalendarContract.Calendars.ACCOUNT_NAME} ASC, ${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                    val accountCol = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
                    val colorCol = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_COLOR)
                    while (cursor.moveToNext()) {
                        add(
                            CalendarSource(
                                id = cursor.getLong(idCol),
                                displayName = cursor.getString(nameCol).orEmpty().ifBlank { "Calendar" },
                                accountName = cursor.getString(accountCol).orEmpty(),
                                color = cursor.getInt(colorCol)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun loadNextEvent(selectedCalendarIds: Set<Long>): CalendarEvent? = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission()) return@withContext null

        val now = System.currentTimeMillis()
        // Query from -24h to +30 days so upcoming events and UTC all-day boundaries always appear.
        val queryStart = now - 24L * 60L * 60L * 1000L
        val queryEnd = now + 30L * 24L * 60L * 60L * 1000L

        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, queryStart)
        ContentUris.appendId(uriBuilder, queryEnd)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.DISPLAY_COLOR,
            CalendarContract.Instances.SELF_ATTENDEE_STATUS,
            CalendarContract.Instances.STATUS
        )

        val rawInstances = runCatching {
            buildList {
                context.contentResolver.query(
                    uriBuilder.build(),
                    projection,
                    null,
                    null,
                    "${CalendarContract.Instances.BEGIN} ASC"
                )?.use { cursor ->
                    val eventIdCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                    val calIdCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_ID)
                    val titleCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                    val beginCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                    val endCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                    val allDayCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                    val colorCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.DISPLAY_COLOR)
                    val attendeeCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.SELF_ATTENDEE_STATUS)
                    val statusCol = cursor.getColumnIndexOrThrow(CalendarContract.Instances.STATUS)

                    while (cursor.moveToNext()) {
                        val attendeeStatus = cursor.getInt(attendeeCol)
                        val eventStatus = cursor.getInt(statusCol)
                        add(
                            CalendarLogic.RawInstance(
                                eventId = cursor.getLong(eventIdCol),
                                calendarId = cursor.getLong(calIdCol),
                                title = cursor.getString(titleCol).orEmpty(),
                                beginMillis = cursor.getLong(beginCol),
                                endMillis = cursor.getLong(endCol),
                                allDay = cursor.getInt(allDayCol) == 1,
                                calendarColor = cursor.getInt(colorCol),
                                declined = attendeeStatus == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED,
                                canceled = eventStatus == CalendarContract.Events.STATUS_CANCELED
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())

        CalendarLogic.pickNextEvent(
            instances = rawInstances,
            selectedCalendarIds = selectedCalendarIds,
            nowMillis = now,
            horizonHours = 24L * 30L
        )
    }

    fun openEvent(event: CalendarEvent) {
        runCatching {
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.eventId)
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.startMillis)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endMillis)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun openCalendarApp() {
        runCatching {
            val uri = CalendarContract.CONTENT_URI.buildUpon()
                .appendPath("time")
                .appendPath(System.currentTimeMillis().toString())
                .build()
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
