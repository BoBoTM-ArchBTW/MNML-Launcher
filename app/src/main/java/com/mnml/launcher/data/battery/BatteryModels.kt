package com.mnml.launcher.data.battery

import androidx.compose.runtime.Immutable

enum class BatteryLevelTier {
    GOOD,    // >= 50% (green)
    MEDIUM,  // 20%..49% (yellow/amber)
    LOW      // < 20% (red)
}

@Immutable
data class DeviceBattery(
    val id: String,
    val name: String,
    val percentage: Int,
    val isCharging: Boolean,
    val lastUpdatedMillis: Long
) {
    val tier: BatteryLevelTier
        get() = BatteryFormatter.levelTier(percentage)
}

object BatteryFormatter {

    fun levelTier(percentage: Int): BatteryLevelTier = when {
        percentage >= 50 -> BatteryLevelTier.GOOD
        percentage >= 20 -> BatteryLevelTier.MEDIUM
        else -> BatteryLevelTier.LOW
    }

    fun formatRelativeTime(
        lastUpdatedMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        isCzech: Boolean = false
    ): String {
        val diffSeconds = ((nowMillis - lastUpdatedMillis) / 1000L).coerceAtLeast(0L)
        val minutes = diffSeconds / 60L
        val hours = minutes / 60L
        val days = hours / 24L

        return if (isCzech) {
            when {
                minutes < 1 -> "právě teď"
                minutes < 60 -> "před $minutes min"
                hours < 24 -> "před $hours h"
                else -> "před $days d"
            }
        } else {
            when {
                minutes < 1 -> "just now"
                minutes < 60 -> "${minutes} min ago"
                hours < 24 -> "${hours} h ago"
                else -> "${days} d ago"
            }
        }
    }
}
