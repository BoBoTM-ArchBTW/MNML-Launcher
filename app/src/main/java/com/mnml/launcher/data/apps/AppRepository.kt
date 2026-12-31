package com.mnml.launcher.data.apps

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.provider.Settings
import android.view.View
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.mnml.launcher.data.icons.IconPackManager
import com.mnml.launcher.data.icons.IconStyle
import com.mnml.launcher.data.icons.InstalledIconPack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads launchable applications using [LauncherApps], listens for live package changes,
 * caches rendered [ImageBitmap] icons off the main thread (with icon pack & Nothing-style
 * monochrome rendering), and handles launching/app actions.
 */
class AppRepository(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userHandle: UserHandle = Process.myUserHandle()
    private val iconPackManager = IconPackManager(context)

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    private val _installedIconPacks = MutableStateFlow<List<InstalledIconPack>>(emptyList())
    val installedIconPacks: StateFlow<List<InstalledIconPack>> = _installedIconPacks.asStateFlow()

    @Volatile
    private var activeCacheBucket: String = ""
    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()
    private val activityCache = ConcurrentHashMap<String, LauncherActivityInfo>()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String?, user: UserHandle?) {
            packageName?.let { pkg ->
                iconCache.keys.filter { it.startsWith("$pkg/") }.forEach { iconCache.remove(it) }
            }
            refreshApps()
            refreshIconPacks()
        }

        override fun onPackageAdded(packageName: String?, user: UserHandle?) {
            refreshApps()
            refreshIconPacks()
        }

        override fun onPackageChanged(packageName: String?, user: UserHandle?) {
            packageName?.let { pkg ->
                iconCache.keys.filter { it.startsWith("$pkg/") }.forEach { iconCache.remove(it) }
            }
            refreshApps()
            refreshIconPacks()
        }

        override fun onPackagesAvailable(
            packageNames: Array<out String>?,
            user: UserHandle?,
            replacing: Boolean
        ) {
            refreshApps()
            refreshIconPacks()
        }

        override fun onPackagesUnavailable(
            packageNames: Array<out String>?,
            user: UserHandle?,
            replacing: Boolean
        ) {
            refreshApps()
            refreshIconPacks()
        }
    }

    init {
        launcherApps.registerCallback(callback)
        refreshApps()
        refreshIconPacks()
    }

    fun refreshApps() {
        scope.launch(Dispatchers.Default) {
            val ownPackage = context.packageName
            val activities = launcherApps.getActivityList(null, userHandle)
            val newActivityMap = HashMap<String, LauncherActivityInfo>(activities.size)

            val loaded = activities
                .filter { it.componentName.packageName != ownPackage }
                .map { info ->
                    val pkg = info.componentName.packageName
                    val cls = info.componentName.className
                    val label = info.label?.toString()?.trim().orEmpty().ifEmpty { pkg }
                    val appInfo = AppInfo(
                        packageName = pkg,
                        activityName = cls,
                        label = label,
                        sectionLetter = AppListLogic.sectionLetterFor(label),
                        normalizedLabel = AppListLogic.normalize(label)
                    )
                    newActivityMap[appInfo.key] = info
                    appInfo
                }
                .sortedWith(compareBy<AppInfo> { it.normalizedLabel }.thenBy { it.label })

            activityCache.clear()
            activityCache.putAll(newActivityMap)
            _apps.value = loaded
        }
    }

    fun refreshIconPacks() {
        scope.launch(Dispatchers.Default) {
            _installedIconPacks.value = iconPackManager.discoverInstalledIconPacks()
        }
    }

    private fun ensureCacheBucket(iconStyle: IconStyle, autoMonochromeUnthemed: Boolean) {
        val bucket = "${iconStyle.serialize()}|$autoMonochromeUnthemed"
        if (activeCacheBucket != bucket) {
            activeCacheBucket = bucket
            iconCache.clear()
        }
    }

    fun getCachedIcon(
        appKey: String,
        iconStyle: IconStyle,
        autoMonochromeUnthemed: Boolean
    ): ImageBitmap? {
        ensureCacheBucket(iconStyle, autoMonochromeUnthemed)
        return iconCache[appKey]
    }

    suspend fun loadIcon(
        app: AppInfo,
        iconStyle: IconStyle,
        autoMonochromeUnthemed: Boolean,
        iconSizePx: Int = 144
    ): ImageBitmap? {
        ensureCacheBucket(iconStyle, autoMonochromeUnthemed)
        iconCache[app.key]?.let { return it }

        return withContext(Dispatchers.Default) {
            ensureCacheBucket(iconStyle, autoMonochromeUnthemed)
            iconCache[app.key]?.let { return@withContext it }

            val systemDrawable = runCatching {
                activityCache[app.key]?.getIcon(0)
                    ?: context.packageManager.getActivityIcon(
                        ComponentName(app.packageName, app.activityName)
                    )
            }.getOrNull() ?: return@withContext null

            val bitmap = iconPackManager.renderIcon(
                app = app,
                systemDrawable = systemDrawable,
                iconStyle = iconStyle,
                autoMonochromeUnthemed = autoMonochromeUnthemed,
                sizePx = iconSizePx
            ).asImageBitmap()

            iconCache[app.key] = bitmap
            bitmap
        }
    }

    fun launchApp(
        app: AppInfo,
        sourceView: View? = null,
        rootBounds: Rect? = null
    ): Boolean {
        val validBounds = rootBounds?.takeIf { it.width() > 0 && it.height() > 0 }
        val screenBounds = if (sourceView != null && validBounds != null) {
            val loc = IntArray(2)
            sourceView.getLocationOnScreen(loc)
            Rect(
                validBounds.left + loc[0],
                validBounds.top + loc[1],
                validBounds.right + loc[0],
                validBounds.bottom + loc[1]
            )
        } else {
            null
        }
        val animOptions = if (sourceView != null && validBounds != null) {
            runCatching {
                ActivityOptions.makeClipRevealAnimation(
                    sourceView,
                    validBounds.left.coerceAtLeast(0),
                    validBounds.top.coerceAtLeast(0),
                    validBounds.width(),
                    validBounds.height()
                ).toBundle()
            }.getOrNull()
        } else {
            null
        }

        return runCatching {
            val component = ComponentName(app.packageName, app.activityName)
            launcherApps.startMainActivity(component, userHandle, screenBounds, animOptions)
            true
        }.getOrElse {
            runCatching {
                val launchIntent = context.packageManager.getLaunchIntentForPackage(app.packageName)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (screenBounds != null) {
                        launchIntent.sourceBounds = screenBounds
                    }
                    context.startActivity(launchIntent, animOptions)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
        }
    }

    fun openAppInfo(app: AppInfo) {
        runCatching {
            val component = ComponentName(app.packageName, app.activityName)
            launcherApps.startAppDetailsActivity(component, userHandle, null, null)
        }.onFailure {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", app.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun requestUninstall(app: AppInfo) {
        runCatching {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.parse("package:${app.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun isDefaultHomeApp(): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val resolveInfo = context.packageManager.resolveActivity(intent, 0)
        return resolveInfo?.activityInfo?.packageName == context.packageName
    }

    fun close() {
        runCatching { launcherApps.unregisterCallback(callback) }
    }
}
