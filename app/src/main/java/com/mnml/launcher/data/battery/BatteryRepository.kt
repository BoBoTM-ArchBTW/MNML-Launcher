package com.mnml.launcher.data.battery

import kotlinx.coroutines.flow.Flow

/**
 * Abstraction for the Battery panel data source.
 * Phase 1 uses [LocalBatteryRepository] (this phone's live battery).
 * Phase 2 can drop in a Firebase Realtime Database / Firestore implementation with zero UI changes.
 */
interface BatteryRepository {
    val isCloudSynced: Boolean
    fun observeDevices(): Flow<List<DeviceBattery>>
    suspend fun refresh()
}
