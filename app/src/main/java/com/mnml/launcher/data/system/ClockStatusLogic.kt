package com.mnml.launcher.data.system

import android.app.ActivityOptions
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import androidx.compose.runtime.Immutable
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

@Immutable
data class BatteryStatus(
    val percent: Int,
    val isCharging: Boolean,
    val chargeTimeRemainingMs: Long? = null
)

/**
 * Zero-permission helpers for reading and formatting Battery percentage, charge ETA,
 * and Next Alarm for the Home clock header.
 */
object ClockStatusLogic {

    fun computeBatteryPercent(level: Int, scale: Int): Int? {
        if (level < 0 || scale <= 0) return null
        return ((level * 100f) / scale.toFloat()).toInt().coerceIn(0, 100)
    }

    fun isChargingStatus(status: Int, plugged: Int): Boolean {
        return status == BatteryManager.BATTERY_STATUS_CHARGING ||
            (status == BatteryManager.BATTERY_STATUS_FULL && plugged != 0)
    }

    fun readBatteryStatus(context: Context, batteryIntent: Intent? = null): BatteryStatus? {
        val intent = batteryIntent ?: runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull() ?: return null

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = computeBatteryPercent(level, scale) ?: return null
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val isCharging = isChargingStatus(status, plugged)

        val remainingMs = if (isCharging && percent < 100) {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            runCatching { bm?.computeChargeTimeRemaining() }
                .getOrNull()
                ?.takeIf { it > 0L }
        } else {
            null
        }

        return BatteryStatus(
            percent = percent,
            isCharging = isCharging,
            chargeTimeRemainingMs = remainingMs
        )
    }

    fun formatChargeTimeRemaining(remainingMs: Long?): String? {
        if (remainingMs == null || remainingMs <= 0L) return null
        val totalMinutes = ((remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return when {
            hours <= 0L -> "${mins}m"
            mins == 0L -> "${hours}h"
            else -> "${hours}h ${mins}m"
        }
    }

    fun readNextAlarmTriggerMillis(context: Context): Long? {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
        val info = runCatching { alarmManager.nextAlarmClock }.getOrNull() ?: return null
        return info.triggerTime.takeIf { it > 0L }
    }

    fun formatNextAlarm(
        triggerTimeMillis: Long,
        nowMillis: Long,
        use24Hour: Boolean,
        isCzech: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String? {
        if (triggerTimeMillis <= nowMillis) return null

        val nowZoned = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val alarmZoned = Instant.ofEpochMilli(triggerTimeMillis).atZone(zoneId)
        val timePattern = if (use24Hour) "HH:mm" else "h:mm a"
        val timeStr = alarmZoned.format(DateTimeFormatter.ofPattern(timePattern, Locale.US))

        val dayDiff = ChronoUnit.DAYS.between(nowZoned.toLocalDate(), alarmZoned.toLocalDate())
        return when {
            dayDiff <= 1L -> timeStr
            dayDiff <= 6L -> "${shortWeekday(alarmZoned.dayOfWeek, isCzech)} $timeStr"
            else -> {
                val dateStr = if (isCzech) {
                    alarmZoned.format(DateTimeFormatter.ofPattern("d. M.", Locale("cs", "CZ")))
                } else {
                    alarmZoned.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))
                }
                "$dateStr $timeStr"
            }
        }
    }

    fun openNextAlarm(context: Context) {
        val alarmsIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(alarmsIntent) }.isSuccess) {
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val showIntent = runCatching { alarmManager?.nextAlarmClock?.showIntent }.getOrNull() ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                    .toBundle()
                showIntent.send(context, 0, null, null, null, null, options)
            } else {
                showIntent.send()
            }
        }
    }

    fun openBatterySettings(context: Context) {
        val intent = Intent(Intent.ACTION_POWER_USAGE_SUMMARY).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun shortWeekday(day: DayOfWeek, isCzech: Boolean): String = if (isCzech) {
        when (day) {
            DayOfWeek.MONDAY -> "Po"
            DayOfWeek.TUESDAY -> "Út"
            DayOfWeek.WEDNESDAY -> "St"
            DayOfWeek.THURSDAY -> "Čt"
            DayOfWeek.FRIDAY -> "Pá"
            DayOfWeek.SATURDAY -> "So"
            DayOfWeek.SUNDAY -> "Ne"
        }
    } else {
        when (day) {
            DayOfWeek.MONDAY -> "Mon"
            DayOfWeek.TUESDAY -> "Tue"
            DayOfWeek.WEDNESDAY -> "Wed"
            DayOfWeek.THURSDAY -> "Thu"
            DayOfWeek.FRIDAY -> "Fri"
            DayOfWeek.SATURDAY -> "Sat"
            DayOfWeek.SUNDAY -> "Sun"
        }
    }
}
