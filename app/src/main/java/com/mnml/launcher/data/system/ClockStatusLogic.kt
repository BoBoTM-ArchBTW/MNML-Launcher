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
    val chargeTimeRemainingMs: Long? = null,
    val temperatureCelsius: Float? = null,
    val voltageMv: Int? = null,
    val powerWatts: Double? = null,
    val healthCode: Int = BatteryManager.BATTERY_HEALTH_UNKNOWN,
    val pluggedType: Int = 0
)

/**
 * Zero-permission helpers for reading and formatting Battery percentage, live telemetry,
 * charge ETA, and Next Alarm for the Home clock header and Battery popup.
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

    /**
     * Zero-IPC extractor reading only battery percentage and charging state directly from
     * an [Intent.ACTION_BATTERY_CHANGED] broadcast. Used to filter out high-frequency
     * voltage/temperature-only broadcasts without waking BatteryManager or triggering recompositions.
     */
    fun extractBasicBatteryState(intent: Intent?): Pair<Int, Boolean>? {
        if (intent == null) return null
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = computeBatteryPercent(level, scale) ?: return null
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        return percent to isChargingStatus(status, plugged)
    }

    fun readBatteryStatus(
        context: Context,
        batteryIntent: Intent? = null,
        includePowerWatts: Boolean = true
    ): BatteryStatus? {
        val intent = batteryIntent ?: runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull() ?: return null

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = computeBatteryPercent(level, scale) ?: return null
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val isCharging = isChargingStatus(status, plugged)

        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val temperatureCelsius = if (tempTenths != Int.MIN_VALUE && tempTenths in -400..1200) {
            tempTenths / 10f
        } else {
            null
        }

        val rawVoltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
        val voltageMv = when {
            rawVoltage in 1..99 -> rawVoltage * 1000
            rawVoltage in 1000..20000 -> rawVoltage
            else -> null
        }

        val health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
        val needsBatteryManager = (isCharging && percent < 100) || includePowerWatts || isCharging
        val bm = if (needsBatteryManager) {
            context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        } else {
            null
        }

        val remainingMs = if (isCharging && percent < 100) {
            runCatching { bm?.computeChargeTimeRemaining() }
                .getOrNull()
                ?.takeIf { it > 0L }
        } else {
            null
        }

        val watts = if ((includePowerWatts || isCharging) && voltageMv != null && bm != null) {
            val rawCurrent = runCatching {
                val instant = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
                if (instant != 0 && instant != Int.MIN_VALUE) {
                    instant
                } else {
                    bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
                }
            }.getOrDefault(0)
            BatteryHistoryLogic.computeWatts(
                voltageMv = voltageMv,
                currentRaw = rawCurrent,
                isCharging = isCharging
            )
        } else {
            null
        }

        return BatteryStatus(
            percent = percent,
            isCharging = isCharging,
            chargeTimeRemainingMs = remainingMs,
            temperatureCelsius = temperatureCelsius,
            voltageMv = voltageMv,
            powerWatts = watts,
            healthCode = health,
            pluggedType = plugged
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

    fun formatChargeCompletionTime(
        nowMillis: Long,
        remainingMs: Long?,
        use24Hour: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String? {
        if (remainingMs == null || remainingMs <= 0L) return null
        val roundedRemainingMs = ((remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L) * 60_000L
        val targetZoned = Instant.ofEpochMilli(nowMillis + roundedRemainingMs).atZone(zoneId)
        val pattern = if (use24Hour) "HH:mm" else "h:mm a"
        return targetZoned.format(DateTimeFormatter.ofPattern(pattern, Locale.US))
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
