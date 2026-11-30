package com.mnml.launcher.data.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.compose.runtime.Immutable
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
    val defaultColSpan: Int,
    val defaultRowSpan: Int
)

/**
 * Manages the Android [AppWidgetHost] and [AppWidgetManager] lifecycle so users can host
 * any real system or 3rd-party widget (including Nothing widgets, Battery widgets, Spotify, etc.)
 * inside MNML's 4-column scrollable Widgets space.
 */
class LauncherWidgetManager(private val context: Context) {

    companion object {
        const val APPWIDGET_HOST_ID = 1024
    }

    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context)
    val appWidgetHost: AppWidgetHost = AppWidgetHost(context, APPWIDGET_HOST_ID)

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
            val (cols, rows) = estimateDefaultSpan(info)

            grouped.getOrPut(pkg) { mutableListOf() }.add(
                AvailableWidgetItem(
                    providerInfo = info,
                    label = widgetLabel,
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
