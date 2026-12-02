package com.mnml.launcher.data.quicksettings

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class QuickSettingTile(
    val id: String,
    val labelEn: String,
    val labelCs: String,
    val hintEn: String,
    val hintCs: String
) {
    FLASHLIGHT("flashlight", "Flashlight", "Svítilna", "Instant toggle", "Přímý přepínač"),
    WALLET("wallet", "Wallet", "Peněženka", "Quick shortcut", "Rychlá zkratka"),
    DND("dnd", "Do Not Disturb", "Nerušit", "Instant toggle", "Přímý přepínač"),
    RINGER("ringer", "Silent / Vibrate", "Tichý / Vibrace", "Instant toggle", "Přímý přepínač");

    fun label(isCzech: Boolean): String = if (isCzech) labelCs else labelEn

    fun hint(isCzech: Boolean): String = if (isCzech) hintCs else hintEn

    companion object {
        const val MAX_TILES = 4

        val DEFAULT_TILES: List<QuickSettingTile> = listOf(
            FLASHLIGHT,
            WALLET,
            DND,
            RINGER
        )

        fun fromId(id: String): QuickSettingTile? = entries.firstOrNull { it.id == id }

        fun decodeList(raw: String?): List<QuickSettingTile> {
            if (raw.isNullOrBlank()) return DEFAULT_TILES
            val parsed = raw.split(",")
                .mapNotNull { fromId(it.trim()) }
                .distinct()
                .take(MAX_TILES)
            return if (parsed.isEmpty()) DEFAULT_TILES else parsed
        }

        fun encodeList(tiles: List<QuickSettingTile>): String =
            tiles.distinct().take(MAX_TILES).joinToString(",") { it.id }
    }
}

@Immutable
data class QuickSettingsUiState(
    val activeTiles: Set<QuickSettingTile> = emptySet(),
    val ringerMode: Int = AudioManager.RINGER_MODE_NORMAL
)

/**
 * Lightweight, zero-hassle Quick Settings controller for the Home screen right-edge circles.
 * Supports only instant native actions (Flashlight, Wallet, Do Not Disturb, Silent/Vibrate).
 * All listeners (CameraManager torch callback and DND/ringer receiver) are strictly foreground-scoped
 * via [startListening] / [stopListening] for instant screen-off / Always-On Display handoff.
 */
class QuickSettingsController(
    context: Context,
    private val scope: CoroutineScope
) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val notificationManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    @Volatile
    private var torchCameraId: String? = null

    @Volatile
    private var isTorchOn: Boolean = false

    private var isReceiverRegistered: Boolean = false
    private var isTorchCallbackRegistered: Boolean = false
    private var refreshJob: Job? = null

    private val _state = MutableStateFlow(QuickSettingsUiState())
    val state: StateFlow<QuickSettingsUiState> = _state.asStateFlow()

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (torchCameraId == null || cameraId == torchCameraId) {
                isTorchOn = enabled
                refreshState()
            }
        }
    }

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshState()
        }
    }

    private fun findBackFlashCameraId(): String? = runCatching {
        val cm = cameraManager ?: return null
        cm.cameraIdList.firstOrNull { id ->
            val chars = cm.getCameraCharacteristics(id)
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            val lensFacing = chars.get(CameraCharacteristics.LENS_FACING)
            hasFlash && lensFacing == CameraCharacteristics.LENS_FACING_BACK
        } ?: cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }.getOrNull()

    fun startListening(observeTorch: Boolean) {
        if (!isReceiverRegistered) {
            isReceiverRegistered = true
            val filter = IntentFilter().apply {
                addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
                addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    appContext.registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    @Suppress("UnspecifiedRegisterReceiverFlag")
                    appContext.registerReceiver(stateReceiver, filter)
                }
            }
        }
        updateTorchObservation(observeTorch)
        refreshState()
    }

    fun updateTorchObservation(observeTorch: Boolean) {
        if (observeTorch && !isTorchCallbackRegistered) {
            isTorchCallbackRegistered = true
            scope.launch(Dispatchers.Default) {
                if (torchCameraId == null) {
                    torchCameraId = findBackFlashCameraId()
                }
                if (isTorchCallbackRegistered) {
                    runCatching {
                        cameraManager?.registerTorchCallback(torchCallback, mainHandler)
                    }
                }
            }
        } else if (!observeTorch && isTorchCallbackRegistered) {
            isTorchCallbackRegistered = false
            runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
        }
    }

    fun stopListening() {
        refreshJob?.cancel()
        refreshJob = null
        if (isTorchCallbackRegistered) {
            isTorchCallbackRegistered = false
            runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
        }
        if (isReceiverRegistered) {
            isReceiverRegistered = false
            runCatching { appContext.unregisterReceiver(stateReceiver) }
        }
    }

    fun refreshState() {
        refreshJob?.cancel()
        refreshJob = scope.launch(Dispatchers.Default) {
            val active = mutableSetOf<QuickSettingTile>()
            if (isTorchOn) active += QuickSettingTile.FLASHLIGHT
            if (isDndActive()) active += QuickSettingTile.DND
            val ringer = runCatching { audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL }
                .getOrDefault(AudioManager.RINGER_MODE_NORMAL)
            if (ringer != AudioManager.RINGER_MODE_NORMAL) active += QuickSettingTile.RINGER

            _state.value = QuickSettingsUiState(
                activeTiles = active,
                ringerMode = ringer
            )
        }
    }

    fun onTileClick(tile: QuickSettingTile) {
        when (tile) {
            QuickSettingTile.FLASHLIGHT -> toggleFlashlight()
            QuickSettingTile.WALLET -> openWallet()
            QuickSettingTile.DND -> toggleDnd()
            QuickSettingTile.RINGER -> cycleRingerMode()
        }
        if (tile == QuickSettingTile.DND || tile == QuickSettingTile.RINGER) {
            refreshState()
        }
    }

    fun onTileLongClick(tile: QuickSettingTile) {
        when (tile) {
            QuickSettingTile.FLASHLIGHT -> toggleFlashlight()
            QuickSettingTile.WALLET -> launchIntent(Intent(Settings.ACTION_NFC_PAYMENT_SETTINGS))
            QuickSettingTile.DND -> launchIntent(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            QuickSettingTile.RINGER -> launchIntent(Intent(Settings.ACTION_SOUND_SETTINGS))
        }
    }

    private fun toggleFlashlight() {
        val cm = cameraManager ?: return
        scope.launch(Dispatchers.Default) {
            val id = torchCameraId ?: findBackFlashCameraId().also { torchCameraId = it } ?: return@launch
            runCatching {
                val next = !isTorchOn
                cm.setTorchMode(id, next)
                isTorchOn = next
            }
            refreshState()
        }
    }

    private fun toggleDnd() {
        val nm = notificationManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) {
            launchIntent(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            return
        }
        runCatching {
            val currentlyActive = isDndActive()
            nm.setInterruptionFilter(
                if (currentlyActive) {
                    NotificationManager.INTERRUPTION_FILTER_ALL
                } else {
                    NotificationManager.INTERRUPTION_FILTER_PRIORITY
                }
            )
        }
    }

    private fun cycleRingerMode() {
        val am = audioManager ?: return
        runCatching {
            val current = am.ringerMode
            val canSilent = notificationManager?.isNotificationPolicyAccessGranted == true
            val next = when (current) {
                AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                AudioManager.RINGER_MODE_VIBRATE -> if (canSilent) AudioManager.RINGER_MODE_SILENT else AudioManager.RINGER_MODE_NORMAL
                else -> AudioManager.RINGER_MODE_NORMAL
            }
            am.ringerMode = next
        }
    }

    private fun openWallet() {
        val pm = appContext.packageManager
        val walletPackages = listOf(
            "com.google.android.apps.walletnfcrel",
            "com.google.android.apps.nbu.paisa.user",
            "com.samsung.android.spay"
        )
        for (pkg in walletPackages) {
            val intent = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull()
            if (intent != null && launchIntent(intent)) return
        }
        if (launchIntent(Intent(Settings.ACTION_NFC_PAYMENT_SETTINGS))) return
        launchIntent(Intent(Settings.ACTION_NFC_SETTINGS))
    }

    private fun isDndActive(): Boolean = runCatching {
        val filter = notificationManager?.currentInterruptionFilter
            ?: NotificationManager.INTERRUPTION_FILTER_ALL
        filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
    }.getOrDefault(false)

    private fun launchIntent(intent: Intent): Boolean = runCatching {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    fun close() {
        stopListening()
    }
}
