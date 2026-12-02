package com.mnml.launcher.data.quicksettings

import android.Manifest
import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.Executor

enum class QuickSettingTile(
    val id: String,
    val labelEn: String,
    val labelCs: String,
    val hintEn: String,
    val hintCs: String
) {
    FLASHLIGHT("flashlight", "Flashlight", "Svítilna", "Instant toggle", "Přímý přepínač"),
    DND("dnd", "Do Not Disturb", "Nerušit", "Instant toggle", "Přímý přepínač"),
    RINGER("ringer", "Silent / Vibrate", "Tichý / Vibrace", "Instant toggle", "Přímý přepínač"),
    AUTO_ROTATE("auto_rotate", "Auto-Rotate", "Otáčení", "Instant toggle", "Přímý přepínač"),
    VOLUME("volume", "Volume", "Hlasitost", "In-place slider", "Plovoucí posuvník"),
    WALLET("wallet", "Wallet", "Peněženka", "Quick shortcut", "Rychlá zkratka"),
    WIFI("wifi", "Wi-Fi", "Wi-Fi", "1-tap (Shizuku) or panel", "1-tap (Shizuku) nebo panel"),
    NFC("nfc", "NFC", "NFC", "1-tap (Shizuku) or panel", "1-tap (Shizuku) nebo panel"),
    HOTSPOT("hotspot", "Hotspot", "Hotspot", "1-tap (Shizuku) or settings", "1-tap (Shizuku) nebo nastavení"),
    BLUETOOTH("bluetooth", "Bluetooth", "Bluetooth", "1-tap (Shizuku) or settings", "1-tap (Shizuku) nebo nastavení"),
    BATTERY_SAVER("battery_saver", "Battery Saver", "Úspora baterie", "1-tap (Shizuku) or settings", "1-tap (Shizuku) nebo nastavení");

    fun label(isCzech: Boolean): String = if (isCzech) labelCs else labelEn

    fun hint(isCzech: Boolean): String = if (isCzech) hintCs else hintEn

    companion object {
        const val MAX_TILES = 5

        val DEFAULT_TILES: List<QuickSettingTile> = listOf(
            FLASHLIGHT,
            DND,
            RINGER,
            WIFI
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
 * Manages live state and 1-tap toggle/panel actions for the Home screen right-edge Quick Settings circles.
 * Listeners (including CameraManager torch callback and system broadcast receivers) are strictly scoped
 * to foreground lifecycle via [startListening] / [stopListening] so zero camera or broadcast hooks remain
 * active during screen-off / Always-On Display transitions. All state reads run off the main thread.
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
    private val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val nfcAdapter: NfcAdapter? by lazy {
        runCatching { NfcAdapter.getDefaultAdapter(appContext) }.getOrNull()
    }

    private val isWifiApEnabledMethod: Method? by lazy {
        runCatching {
            wifiManager?.javaClass?.getDeclaredMethod("isWifiApEnabled")?.apply {
                isAccessible = true
            }
        }.getOrNull()
    }

    private val shizukuBridge = ShizukuBridge(appContext)
    val shizukuStatus: StateFlow<ShizukuStatus> = shizukuBridge.status

    @Volatile
    private var torchCameraId: String? = null

    @Volatile
    private var isTorchOn: Boolean = false

    @Volatile
    private var lastKnownHotspotOn: Boolean? = null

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
            if (intent?.action == "android.net.wifi.WIFI_AP_STATE_CHANGED") {
                when (intent.getIntExtra("wifi_state", -1)) {
                    12, 13 -> lastKnownHotspotOn = true
                    10, 11 -> lastKnownHotspotOn = false
                }
            }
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
        shizukuBridge.startListening()
        if (!isReceiverRegistered) {
            isReceiverRegistered = true
            val filter = IntentFilter().apply {
                addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
                addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                addAction("android.net.wifi.WIFI_AP_STATE_CHANGED")
                addAction(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED)
                @Suppress("DEPRECATION")
                addAction(ConnectivityManager.CONNECTIVITY_ACTION)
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
        shizukuBridge.stopListening()
        if (isTorchCallbackRegistered) {
            isTorchCallbackRegistered = false
            runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
        }
        if (isReceiverRegistered) {
            isReceiverRegistered = false
            runCatching { appContext.unregisterReceiver(stateReceiver) }
        }
    }

    fun refreshShizukuStatus(): ShizukuStatus = shizukuBridge.refreshStatus()

    fun requestShizukuOrOpenApp() {
        shizukuBridge.requestPermissionOrOpenApp()
    }

    fun refreshState() {
        refreshJob?.cancel()
        refreshJob = scope.launch(Dispatchers.Default) {
            val active = mutableSetOf<QuickSettingTile>()
            if (isTorchOn) active += QuickSettingTile.FLASHLIGHT
            if (isDndActive()) active += QuickSettingTile.DND
            if (readHotspotActiveAsync(bindShizukuIfNeeded = false)) active += QuickSettingTile.HOTSPOT
            if (isWifiActive()) active += QuickSettingTile.WIFI
            if (isBluetoothOn()) active += QuickSettingTile.BLUETOOTH
            val ringer = runCatching { audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL }
                .getOrDefault(AudioManager.RINGER_MODE_NORMAL)
            if (ringer != AudioManager.RINGER_MODE_NORMAL) active += QuickSettingTile.RINGER
            if (isAutoRotateOn()) active += QuickSettingTile.AUTO_ROTATE
            if (isBatterySaverOn()) active += QuickSettingTile.BATTERY_SAVER
            if (isNfcOn()) active += QuickSettingTile.NFC

            _state.value = QuickSettingsUiState(
                activeTiles = active,
                ringerMode = ringer
            )
        }
    }

    fun onTileClick(tile: QuickSettingTile) {
        when (tile) {
            QuickSettingTile.FLASHLIGHT -> toggleFlashlight()
            QuickSettingTile.DND -> toggleDnd()
            QuickSettingTile.HOTSPOT -> toggleHotspot()
            QuickSettingTile.WIFI -> toggleOrOpenWifi()
            QuickSettingTile.NFC -> toggleOrOpenNfc()
            QuickSettingTile.WALLET -> openWallet()
            QuickSettingTile.BLUETOOTH -> toggleOrOpenBluetooth()
            QuickSettingTile.RINGER -> cycleRingerMode()
            QuickSettingTile.AUTO_ROTATE -> toggleAutoRotate()
            QuickSettingTile.BATTERY_SAVER -> toggleOrOpenBatterySaver()
            QuickSettingTile.VOLUME -> openVolumePanel()
        }
        if (tile == QuickSettingTile.DND || tile == QuickSettingTile.RINGER || tile == QuickSettingTile.AUTO_ROTATE) {
            refreshState()
        }
    }

    fun onTileLongClick(tile: QuickSettingTile) {
        when (tile) {
            QuickSettingTile.FLASHLIGHT -> toggleFlashlight()
            QuickSettingTile.DND -> launchIntent(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            QuickSettingTile.HOTSPOT -> openHotspotSettings()
            QuickSettingTile.WIFI -> launchIntent(Intent(Settings.ACTION_WIFI_SETTINGS))
            QuickSettingTile.NFC -> launchIntent(Intent(Settings.ACTION_NFC_SETTINGS))
            QuickSettingTile.WALLET -> launchIntent(Intent(Settings.ACTION_NFC_PAYMENT_SETTINGS))
            QuickSettingTile.BLUETOOTH -> openBluetoothSettings()
            QuickSettingTile.RINGER -> launchIntent(Intent(Settings.ACTION_SOUND_SETTINGS))
            QuickSettingTile.AUTO_ROTATE -> launchIntent(Intent(Settings.ACTION_DISPLAY_SETTINGS))
            QuickSettingTile.BATTERY_SAVER -> openBatterySaverSettings()
            QuickSettingTile.VOLUME -> launchIntent(Intent(Settings.ACTION_SOUND_SETTINGS))
        }
    }

    fun openWriteSettingsPermission(): Boolean {
        val grantIntent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${appContext.packageName}")
        )
        return launchIntent(grantIntent)
    }

    private suspend fun awaitStateChange(
        expected: Boolean,
        timeoutMs: Long = 1_100L,
        readState: suspend () -> Boolean
    ): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (readState() == expected) return true
            delay(110L)
        }
        return readState() == expected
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

    private fun toggleAutoRotate() {
        if (Settings.System.canWrite(appContext)) {
            runCatching {
                val next = if (isAutoRotateOn()) 0 else 1
                Settings.System.putInt(
                    appContext.contentResolver,
                    Settings.System.ACCELEROMETER_ROTATION,
                    next
                )
            }
        } else {
            if (!openWriteSettingsPermission()) {
                launchIntent(Intent(Settings.ACTION_DISPLAY_SETTINGS))
            }
        }
    }

    private fun toggleOrOpenWifi() {
        if (!shizukuBridge.isAuthorized()) {
            openWifiPanel()
            return
        }
        scope.launch(Dispatchers.Default) {
            val targetOn = !isWifiActive()
            val arg = if (targetOn) "enabled" else "disabled"
            val svcArg = if (targetOn) "enable" else "disable"
            shizukuBridge.execShell("cmd wifi set-wifi-enabled $arg")
            var changed = awaitStateChange(targetOn, timeoutMs = 1_100L) { isWifiActive() }
            if (!changed) {
                shizukuBridge.execShell("svc wifi $svcArg")
                changed = awaitStateChange(targetOn, timeoutMs = 900L) { isWifiActive() }
            }
            refreshState()
            if (!changed) {
                openWifiPanel()
            }
        }
    }

    private fun toggleOrOpenBluetooth() {
        if (!shizukuBridge.isAuthorized()) {
            openBluetoothSettings()
            return
        }
        scope.launch(Dispatchers.Default) {
            val targetOn = !isBluetoothOn()
            val arg = if (targetOn) "enable" else "disable"
            shizukuBridge.execShell("cmd bluetooth_manager $arg")
            var changed = awaitStateChange(targetOn, timeoutMs = 1_200L) { isBluetoothOn() }
            if (!changed) {
                shizukuBridge.execShell("svc bluetooth $arg")
                changed = awaitStateChange(targetOn, timeoutMs = 900L) { isBluetoothOn() }
            }
            refreshState()
            if (!changed) {
                openBluetoothSettings()
            }
        }
    }

    private fun toggleOrOpenNfc() {
        if (!shizukuBridge.isAuthorized()) {
            openNfcPanel()
            return
        }
        scope.launch(Dispatchers.Default) {
            val targetOn = !isNfcOn()
            val cmdArg = if (targetOn) "enable-nfc" else "disable-nfc"
            val svcArg = if (targetOn) "enable" else "disable"
            shizukuBridge.execShell("cmd nfc $cmdArg")
            var changed = awaitStateChange(targetOn, timeoutMs = 900L) { isNfcOn() }
            if (!changed) {
                shizukuBridge.execShell("svc nfc $svcArg")
                changed = awaitStateChange(targetOn, timeoutMs = 900L) { isNfcOn() }
            }
            refreshState()
            if (!changed) {
                openNfcPanel()
            }
        }
    }

    private fun toggleHotspot() {
        scope.launch(Dispatchers.Default) {
            val shizukuReady = shizukuBridge.isAuthorized()
            val currentlyOn = readHotspotActiveAsync(bindShizukuIfNeeded = shizukuReady)
            val targetOn = !currentlyOn

            if (shizukuReady) {
                val resultCode = shizukuBridge.toggleHotspot(targetOn)
                val waitMs = if (resultCode == 0) 3_500L else 1_600L
                val changed = awaitStateChange(targetOn, timeoutMs = waitMs) {
                    readHotspotActiveAsync(bindShizukuIfNeeded = true)
                }
                if (changed || resultCode == 0) {
                    if (changed) {
                        lastKnownHotspotOn = targetOn
                    }
                    refreshState()
                    return@launch
                }
            }

            if (Settings.System.canWrite(appContext)) {
                val invoked = if (currentlyOn) {
                    stopHotspotDirect()
                } else {
                    startHotspotDirect()
                }
                if (invoked) {
                    val changed = awaitStateChange(targetOn, timeoutMs = 1_500L) { isHotspotActive() }
                    refreshState()
                    if (changed) return@launch
                }
            }

            openHotspotSettings()
        }
    }

    private fun startHotspotDirect(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val tm = runCatching { appContext.getSystemService("tethering") }.getOrNull()
            if (tm != null) {
                val callbackInterface = runCatching {
                    Class.forName("android.net.TetheringManager\$StartTetheringCallback")
                }.getOrNull()
                if (callbackInterface != null && callbackInterface.isInterface) {
                    val callbackProxy = Proxy.newProxyInstance(
                        callbackInterface.classLoader,
                        arrayOf(callbackInterface)
                    ) { _, method, _ ->
                        if (method.name == "onTetheringStarted") {
                            refreshState()
                        }
                        null
                    }
                    val directExecutor = Executor { runnable -> runnable.run() }

                    val startedWithRequest = runCatching {
                        val reqClass = Class.forName("android.net.TetheringManager\$TetheringRequest")
                        val builderClass = Class.forName("android.net.TetheringManager\$TetheringRequest\$Builder")
                        val builder = builderClass.getConstructor(Int::class.javaPrimitiveType).newInstance(0)
                        runCatching {
                            builderClass
                                .getMethod("setShouldShowEntitlementUi", Boolean::class.javaPrimitiveType)
                                .invoke(builder, false)
                        }
                        val request = builderClass.getMethod("build").invoke(builder)
                        val startMethod = tm.javaClass.getMethod(
                            "startTethering",
                            reqClass,
                            Executor::class.java,
                            callbackInterface
                        )
                        startMethod.invoke(tm, request, directExecutor, callbackProxy)
                        true
                    }.getOrDefault(false)
                    if (startedWithRequest) return true

                    val startedWithType = runCatching {
                        val startMethod = tm.javaClass.getMethod(
                            "startTethering",
                            Int::class.javaPrimitiveType,
                            Executor::class.java,
                            callbackInterface
                        )
                        startMethod.invoke(tm, 0, directExecutor, callbackProxy)
                        true
                    }.getOrDefault(false)
                    if (startedWithType) return true
                }
            }
        }
        return false
    }

    private fun stopHotspotDirect(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val stoppedViaTm = runCatching {
                val tm = appContext.getSystemService("tethering") ?: return@runCatching false
                val stopMethod = tm.javaClass.getMethod("stopTethering", Int::class.javaPrimitiveType)
                stopMethod.invoke(tm, 0)
                true
            }.getOrDefault(false)
            if (stoppedViaTm) return true
        }
        return runCatching {
            val cm = connectivityManager ?: return@runCatching false
            val stopMethod = cm.javaClass.getMethod("stopTethering", Int::class.javaPrimitiveType)
            stopMethod.invoke(cm, 0)
            true
        }.getOrDefault(false)
    }

    private fun toggleOrOpenBatterySaver() {
        val hasSecureWrite = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
        if (hasSecureWrite) {
            val toggled = runCatching {
                val next = if (isBatterySaverOn()) 0 else 1
                Settings.Global.putInt(appContext.contentResolver, "low_power", next)
            }.getOrDefault(false)
            if (toggled) {
                refreshState()
                return
            }
        }
        if (!shizukuBridge.isAuthorized()) {
            openBatterySaverSettings()
            return
        }
        scope.launch(Dispatchers.Default) {
            val targetOn = !isBatterySaverOn()
            val modeArg = if (targetOn) "1" else "0"
            shizukuBridge.execShell("cmd power set-mode $modeArg")
            var changed = awaitStateChange(targetOn, timeoutMs = 800L) { isBatterySaverOn() }
            if (!changed) {
                shizukuBridge.execShell("settings put global low_power $modeArg")
                changed = awaitStateChange(targetOn, timeoutMs = 800L) { isBatterySaverOn() }
            }
            if (changed) {
                shizukuBridge.ensureWriteSecureSettingsGranted()
            }
            refreshState()
            if (!changed) {
                openBatterySaverSettings()
            }
        }
    }

    private fun openWifiPanel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (launchIntent(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))) return
            if (launchIntent(Intent(Settings.Panel.ACTION_WIFI))) return
        }
        launchIntent(Intent(Settings.ACTION_WIFI_SETTINGS))
    }

    private fun openNfcPanel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (launchIntent(Intent(Settings.Panel.ACTION_NFC))) return
        }
        if (launchIntent(Intent(Settings.ACTION_NFC_SETTINGS))) return
        launchIntent(Intent(Settings.ACTION_WIRELESS_SETTINGS))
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

    private fun openHotspotSettings() {
        val tetherIntent = Intent(Intent.ACTION_MAIN).apply {
            component = ComponentName("com.android.settings", "com.android.settings.TetherSettings")
        }
        if (launchIntent(tetherIntent)) return
        if (launchIntent(Intent(Settings.ACTION_WIRELESS_SETTINGS))) return
        launchIntent(Intent(Settings.ACTION_SETTINGS))
    }

    private fun openBluetoothSettings() {
        launchIntent(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    }

    private fun openBatterySaverSettings() {
        if (launchIntent(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))) return
        launchIntent(Intent(Settings.ACTION_SETTINGS))
    }

    private fun openVolumePanel() {
        val shown = runCatching {
            val am = audioManager ?: return@runCatching false
            am.adjustVolume(AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
            true
        }.getOrDefault(false)
        if (!shown && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            launchIntent(Intent(Settings.Panel.ACTION_VOLUME))
        }
    }

    private fun isDndActive(): Boolean = runCatching {
        val filter = notificationManager?.currentInterruptionFilter
            ?: NotificationManager.INTERRUPTION_FILTER_ALL
        filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
    }.getOrDefault(false)

    private fun isWifiActive(): Boolean = runCatching {
        val cm = connectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
            true
        } else {
            Settings.Global.getInt(appContext.contentResolver, Settings.Global.WIFI_ON, 0) != 0
        }
    }.getOrDefault(false)

    private fun isBluetoothOn(): Boolean = runCatching {
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.BLUETOOTH_ON, 0) != 0
    }.getOrDefault(false)

    private suspend fun readHotspotActiveAsync(bindShizukuIfNeeded: Boolean): Boolean {
        if (shizukuBridge.isAuthorized() && (bindShizukuIfNeeded || shizukuBridge.isServiceBound())) {
            val shizukuState = shizukuBridge.isHotspotEnabled(bindIfNeeded = bindShizukuIfNeeded)
            if (shizukuState != null) {
                lastKnownHotspotOn = shizukuState
                return shizukuState
            }
        }
        return isHotspotActive()
    }

    private fun isHotspotActive(): Boolean {
        val fromWifiManager = runCatching {
            val wm = wifiManager ?: return@runCatching null
            val method = isWifiApEnabledMethod ?: return@runCatching null
            method.invoke(wm) as? Boolean
        }.getOrNull()
        if (fromWifiManager != null) {
            lastKnownHotspotOn = fromWifiManager
            return fromWifiManager
        }

        lastKnownHotspotOn?.let { return it }

        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching false
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                val name = nif.name?.lowercase() ?: continue
                val looksLikeSoftAp = name == "ap0" ||
                    name == "swlan0" ||
                    name == "softap0" ||
                    name.startsWith("ap_br_")
                if (looksLikeSoftAp && nif.isUp && !nif.isLoopback) {
                    val hasIpv4 = nif.inetAddresses.asSequence().any { it is Inet4Address && !it.isLoopbackAddress }
                    if (hasIpv4) return@runCatching true
                }
            }
            false
        }.getOrDefault(false)
    }

    private fun isAutoRotateOn(): Boolean = runCatching {
        Settings.System.getInt(appContext.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
    }.getOrDefault(false)

    private fun isBatterySaverOn(): Boolean = runCatching {
        powerManager?.isPowerSaveMode == true
    }.getOrDefault(false)

    private fun isNfcOn(): Boolean = runCatching {
        nfcAdapter?.isEnabled == true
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
