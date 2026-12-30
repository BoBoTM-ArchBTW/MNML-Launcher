package com.mnml.launcher.data.system

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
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
    val isCharging: Boolean
)

/**
 * Zero-permission helpers for reading and formatting Battery percentage and Next Alarm
 * for the Home clock header (just like the Android lock screen).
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
        return BatteryStatus(
            percent = percent,
            isCharging = isChargingStatus(status, plugged)
        )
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
            dayDiff <= 0L -> timeStr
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
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val showIntent = runCatching { alarmManager?.nextAlarmClock?.showIntent }.getOrNull()
        if (showIntent != null) {
            val sent = runCatching { showIntent.send() }.isSuccess
            if (sent) return
        }
        val fallback = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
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
