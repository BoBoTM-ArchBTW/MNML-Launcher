package com.mnml.launcher.data.quicksettings

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.IBinder
import com.mnml.launcher.BuildConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

enum class ShizukuStatus {
    NOT_INSTALLED,
    NOT_RUNNING,
    NEEDS_PERMISSION,
    AUTHORIZED
}

/**
 * Optional, strictly lifecycle-scoped bridge to Shizuku (`dev.rikka.shizuku`).
 * When Shizuku is not installed or not authorized, MNML operates with zero overhead and falls
 * back to native Android panels/settings. When authorized by the user, binds
 * [MnmlShizukuUserService] lazily on-demand and unbinds cleanly on [stopListening] (screen-off).
 */
class ShizukuBridge(context: Context) {

    companion object {
        private const val REQUEST_CODE_SHIZUKU = 4108
        private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    }

    private val appContext = context.applicationContext
    private val bindMutex = Mutex()

    private val _status = MutableStateFlow(ShizukuStatus.NOT_INSTALLED)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    @Volatile
    private var isListening: Boolean = false

    @Volatile
    private var userService: IShizukuShellService? = null

    @Volatile
    private var pendingConnection: CompletableDeferred<IShizukuShellService?>? = null

    @Volatile
    private var hasAutoGrantedSecureSettings: Boolean = false

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(appContext.packageName, MnmlShizukuUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("mnml_qs")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
            .tag("mnml_qs_service")
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val iface = if (service != null && service.pingBinder()) {
                IShizukuShellService.Stub.asInterface(service)
            } else {
                null
            }
            userService = iface
            pendingConnection?.complete(iface)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            userService = null
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        userService = null
        pendingConnection?.complete(null)
        refreshStatus()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, _ ->
            if (requestCode == REQUEST_CODE_SHIZUKU) {
                refreshStatus()
            }
        }

    fun startListening() {
        if (isListening) return
        isListening = true
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        }
        refreshStatus()
    }

    fun stopListening() {
        if (!isListening) return
        isListening = false
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        }
        unbindService()
    }

    fun refreshStatus(): ShizukuStatus {
        val next = computeStatus()
        _status.value = next
        return next
    }

    fun isAuthorized(): Boolean = refreshStatus() == ShizukuStatus.AUTHORIZED

    fun requestPermissionOrOpenApp() {
        when (refreshStatus()) {
            ShizukuStatus.AUTHORIZED -> Unit
            ShizukuStatus.NEEDS_PERMISSION -> {
                runCatching {
                    Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
                }
            }
            ShizukuStatus.NOT_RUNNING -> {
                val launched = runCatching {
                    val launch = appContext.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        appContext.startActivity(launch)
                        true
                    } else {
                        false
                    }
                }.getOrDefault(false)
                if (!launched) {
                    openShizukuDownloadPage()
                }
            }
            ShizukuStatus.NOT_INSTALLED -> openShizukuDownloadPage()
        }
    }

    private fun openShizukuDownloadPage() {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        }
    }

    suspend fun execShell(command: String): Int = withContext(Dispatchers.IO) {
        val svc = getOrBindService() ?: return@withContext -1
        runCatching { svc.exec(command) }.getOrElse {
            userService = null
            -1
        }
    }

    fun isServiceBound(): Boolean {
        val existing = userService ?: return false
        return runCatching { existing.asBinder().pingBinder() }.getOrDefault(false)
    }

    suspend fun toggleHotspot(enable: Boolean): Int = withContext(Dispatchers.IO) {
        val svc = getOrBindService() ?: return@withContext -1
        runCatching { svc.toggleHotspot(enable) }.getOrElse {
            userService = null
            -1
        }
    }

    suspend fun isHotspotEnabled(bindIfNeeded: Boolean = false): Boolean? = withContext(Dispatchers.IO) {
        val svc = if (bindIfNeeded) {
            getOrBindService()
        } else {
            userService?.takeIf { runCatching { it.asBinder().pingBinder() }.getOrDefault(false) }
        } ?: return@withContext null
        val code = runCatching { svc.isHotspotEnabled() }.getOrElse {
            userService = null
            -1
        }
        when (code) {
            1 -> true
            0 -> false
            else -> null
        }
    }

    suspend fun ensureWriteSecureSettingsGranted() {
        if (hasAutoGrantedSecureSettings) return
        if (!isAuthorized()) return
        val code = execShell("pm grant ${appContext.packageName} android.permission.WRITE_SECURE_SETTINGS")
        if (code == 0) {
            hasAutoGrantedSecureSettings = true
        }
    }

    private suspend fun getOrBindService(): IShizukuShellService? {
        if (!isAuthorized()) return null
        val existing = userService
        if (existing != null && runCatching { existing.asBinder().pingBinder() }.getOrDefault(false)) {
            return existing
        }
        return bindMutex.withLock {
            val rechecked = userService
            if (rechecked != null && runCatching { rechecked.asBinder().pingBinder() }.getOrDefault(false)) {
                return@withLock rechecked
            }
            val deferred = CompletableDeferred<IShizukuShellService?>()
            pendingConnection = deferred
            val bound = runCatching {
                Shizuku.bindUserService(userServiceArgs, serviceConnection)
                true
            }.getOrDefault(false)
            if (!bound) {
                pendingConnection = null
                return@withLock null
            }
            val result = withTimeoutOrNull(2_500L) { deferred.await() }
            pendingConnection = null
            result
        }
    }

    private fun unbindService() {
        val hadService = userService != null
        userService = null
        pendingConnection?.complete(null)
        pendingConnection = null
        if (hadService) {
            runCatching {
                Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
            }
        }
    }

    private fun computeStatus(): ShizukuStatus {
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (binderAlive) {
            val granted = runCatching {
                if (Shizuku.isPreV11()) {
                    false
                } else {
                    Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
                }
            }.getOrDefault(false)
            return if (granted) ShizukuStatus.AUTHORIZED else ShizukuStatus.NEEDS_PERMISSION
        }
        val installed = runCatching {
            appContext.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        }.getOrDefault(false)
        return if (installed) ShizukuStatus.NOT_RUNNING else ShizukuStatus.NOT_INSTALLED
    }
}
