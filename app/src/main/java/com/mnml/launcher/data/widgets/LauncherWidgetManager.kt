package com.mnml.launcher.data.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

@Immutable
data class AvailableWidgetGroup(
    val appLabel: String,
    val packageName: String,
    val widgets: List<AvailableWidgetItem>
)

@Immutable
data class AvailableWidgetItem(
    val providerInfo: AppWidgetProviderInfo,
    val label: String,
    val description: String?,
    val defaultColSpan: Int,
    val defaultRowSpan: Int
) {
    val providerKey: String get() = providerInfo.provider.flattenToShortString()
}

/**
 * Manages the Android [AppWidgetHost] and [AppWidgetManager] lifecycle and loads visual
 * widget previews (previewImage, Android 12+ previewLayout, or icon fallback) for the picker.
 */
class LauncherWidgetManager(private val context: Context) {

    companion object {
        const val APPWIDGET_HOST_ID = 1024
    }

    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context)
    val appWidgetHost: AppWidgetHost = AppWidgetHost(context, APPWIDGET_HOST_ID)

    private val previewCache = ConcurrentHashMap<String, ImageBitmap>()

    fun startListening() {
        runCatching { appWidgetHost.startListening() }
    }

    fun stopListening() {
        runCatching { appWidgetHost.stopListening() }
    }

    fun allocateAppWidgetId(): Int = appWidgetHost.allocateAppWidgetId()

    fun deleteAppWidgetId(appWidgetId: Int) {
        runCatching { appWidgetHost.deleteAppWidgetId(appWidgetId) }
    }

    fun bindIfAllowed(appWidgetId: Int, providerInfo: AppWidgetProviderInfo): Boolean {
        return runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, providerInfo.provider)
        }.getOrDefault(false)
    }

    fun getProviderInfo(appWidgetId: Int): AppWidgetProviderInfo? =
        runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }.getOrNull()

    fun createHostView(appWidgetId: Int, widthDp: Int, heightDp: Int): AppWidgetHostView? {
        val info = getProviderInfo(appWidgetId) ?: return null
        return runCatching {
            appWidgetHost.createView(context, appWidgetId, info).apply {
                setAppWidget(appWidgetId, info)
                updateWidgetSize(this, widthDp, heightDp)
            }
        }.getOrNull()
    }

    fun updateWidgetSize(view: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        runCatching {
            val safeW = widthDp.coerceAtLeast(48)
            val safeH = heightDp.coerceAtLeast(48)
            val options = Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, safeW)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, safeW)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, safeH)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, safeH)
            }
            @Suppress("DEPRECATION")
            view.updateAppWidgetSize(options, safeW, safeH, safeW, safeH)
        }
    }

    fun getCachedPreview(providerKey: String): ImageBitmap? = previewCache[providerKey]

    /**
     * Loads a visual preview bitmap for a widget provider:
     * 1. Official `previewImage` drawable if declared.
     * 2. Android 12+ `previewLayout` inflated via `RemoteViews` and rendered offscreen on main thread.
     * 3. Widget icon fallback (`loadIcon`).
     */
    suspend fun loadWidgetPreview(
        item: AvailableWidgetItem,
        maxWidthPx: Int = 520,
        maxHeightPx: Int = 300
    ): ImageBitmap? {
        previewCache[item.providerKey]?.let { return it }

        val info = item.providerInfo
        val densityDpi = context.resources.displayMetrics.densityDpi

        // 1. Try previewImage off main thread
        val previewDrawable = withContext(Dispatchers.Default) {
            runCatching { info.loadPreviewImage(context, densityDpi) }.getOrNull()
        }
        if (previewDrawable != null) {
            val bmp = withContext(Dispatchers.Default) {
                drawableToScaledBitmap(previewDrawable, maxWidthPx, maxHeightPx).asImageBitmap()
            }
            previewCache[item.providerKey] = bmp
            return bmp
        }

        // 2. Try Android 12+ previewLayout rendered via RemoteViews on Main thread
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.previewLayout != 0) {
            val layoutBmp = withContext(Dispatchers.Main.immediate) {
                renderPreviewLayout(info, item.defaultColSpan, item.defaultRowSpan, maxWidthPx, maxHeightPx)
            }
            if (layoutBmp != null) {
                val img = layoutBmp.asImageBitmap()
                previewCache[item.providerKey] = img
                return img
            }
        }

        // 3. Fallback to widget icon
        val iconDrawable = withContext(Dispatchers.Default) {
            runCatching { info.loadIcon(context, densityDpi) }.getOrNull()
        } ?: return null

        val iconBmp = withContext(Dispatchers.Default) {
            drawableToScaledBitmap(iconDrawable, 144, 144).asImageBitmap()
        }
        previewCache[item.providerKey] = iconBmp
        return iconBmp
    }

    private fun renderPreviewLayout(
        info: AppWidgetProviderInfo,
        colSpan: Int,
        rowSpan: Int,
        maxWidthPx: Int,
        maxHeightPx: Int
    ): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || info.previewLayout == 0) return null
        return runCatching {
            val parent = FrameLayout(context)
            val remoteViews = RemoteViews(info.provider.packageName, info.previewLayout)
            val view = remoteViews.apply(context, parent)

            val density = context.resources.displayMetrics.density
            val targetW = (colSpan * 82 * density).toInt().coerceIn(140, maxWidthPx)
            val targetH = (rowSpan * 78 * density).toInt().coerceIn(110, maxHeightPx)

            view.measure(
                View.MeasureSpec.makeMeasureSpec(targetW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(targetH, View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, targetW, targetH)

            val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            view.draw(canvas)
            bitmap
        }.getOrNull()
    }

    private fun drawableToScaledBitmap(drawable: Drawable, maxW: Int, maxH: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width <= maxW && src.height <= maxH) return src
            val ratio = minOf(maxW.toFloat() / src.width, maxH.toFloat() / src.height)
            val w = (src.width * ratio).toInt().coerceAtLeast(1)
            val h = (src.height * ratio).toInt().coerceAtLeast(1)
            return Bitmap.createScaledBitmap(src, w, h, true)
        }
        val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxW
        val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: maxH
        val ratio = minOf(maxW.toFloat() / intrinsicW, maxH.toFloat() / intrinsicH, 1f)
        val w = (intrinsicW * ratio).toInt().coerceAtLeast(48)
        val h = (intrinsicH * ratio).toInt().coerceAtLeast(48)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, w, h)
        drawable.draw(canvas)
        return bitmap
    }

    fun loadInstalledWidgetGroups(): List<AvailableWidgetGroup> {
        val pm = context.packageManager
        val providers = runCatching { appWidgetManager.installedProviders }.getOrDefault(emptyList())

        val grouped = LinkedHashMap<String, MutableList<AvailableWidgetItem>>()
        val appLabels = HashMap<String, String>()

        for (info in providers) {
            val pkg = info.provider.packageName
            if (pkg == context.packageName) continue

            val appLabel = appLabels.getOrPut(pkg) {
                runCatching {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(appInfo).toString()
                }.getOrDefault(pkg)
            }

            val widgetLabel = runCatching { info.loadLabel(pm) }.getOrDefault("").ifBlank { appLabel }
            val description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { info.loadDescription(context)?.toString()?.trim() }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() && it != widgetLabel }
            } else {
                null
            }
            val (cols, rows) = estimateDefaultSpan(info)

            grouped.getOrPut(pkg) { mutableListOf() }.add(
                AvailableWidgetItem(
                    providerInfo = info,
                    label = widgetLabel,
                    description = description,
                    defaultColSpan = cols,
                    defaultRowSpan = rows
                )
            )
        }

        return grouped.entries
            .map { (pkg, items) ->
                AvailableWidgetGroup(
                    appLabel = appLabels[pkg] ?: pkg,
                    packageName = pkg,
                    widgets = items.sortedBy { it.label.lowercase() }
                )
            }
            .sortedBy { it.appLabel.lowercase() }
    }

    fun estimateDefaultSpan(info: AppWidgetProviderInfo): Pair<Int, Int> {
        val cols = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0) {
            info.targetCellWidth.coerceIn(1, WidgetGridMath.COLUMNS)
        } else {
            ceil((info.minWidth + 30) / 70.0).toInt().coerceIn(1, WidgetGridMath.COLUMNS)
        }

        val rows = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellHeight > 0) {
            info.targetCellHeight.coerceIn(1, 6)
        } else {
            ceil((info.minHeight + 30) / 70.0).toInt().coerceIn(1, 6)
        }

        return cols to rows
    }
}
