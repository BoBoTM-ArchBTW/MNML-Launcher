package com.mnml.launcher.data.battery

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Phase 1 local battery provider reporting the current device's live battery level.
 */
class LocalBatteryRepository(private val context: Context) : BatteryRepository {

    override val isCloudSynced: Boolean = false

    private val _devices = MutableStateFlow(listOf(readCurrentPhoneBattery()))

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
                _devices.value = listOf(parseBatteryIntent(intent))
            }
        }
    }

    init {
        runCatching {
            context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }
    }

    override fun observeDevices(): Flow<List<DeviceBattery>> = _devices.asStateFlow()

    override suspend fun refresh() {
        _devices.value = listOf(readCurrentPhoneBattery())
    }

    fun close() {
        runCatching { context.unregisterReceiver(receiver) }
    }

    private fun readCurrentPhoneBattery(): DeviceBattery {
        val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (sticky != null) {
            return parseBatteryIntent(sticky)
        }
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 0
        val charging = bm?.isCharging ?: false
        return DeviceBattery(
            id = "local_phone",
            name = "Phone",
            percentage = pct,
            isCharging = charging,
            lastUpdatedMillis = System.currentTimeMillis()
        )
    }

    private fun parseBatteryIntent(intent: Intent): DeviceBattery {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return DeviceBattery(
            id = "local_phone",
            name = "Phone",
            percentage = pct,
            isCharging = isCharging,
            lastUpdatedMillis = System.currentTimeMillis()
        )
    }
}
