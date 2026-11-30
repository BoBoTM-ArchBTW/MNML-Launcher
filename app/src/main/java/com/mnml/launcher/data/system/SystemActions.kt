package com.mnml.launcher.data.system

import android.annotation.SuppressLint
import android.content.Context

/**
 * System-level launcher actions such as expanding the Android notification shade.
 */
object SystemActions {

    /**
     * Expands the system notification panel using Android's `StatusBarManager.expandNotificationsPanel()`
     * (backed by the normal `android.permission.EXPAND_STATUS_BAR` permission).
     */
    @SuppressLint("WrongConstant", "PrivateApi")
    fun expandNotificationShade(context: Context): Boolean {
        return runCatching {
            val statusBarService = context.getSystemService("statusbar") ?: return@runCatching false
            val statusBarManager = Class.forName("android.app.StatusBarManager")
            val expandMethod = statusBarManager.getMethod("expandNotificationsPanel")
            expandMethod.invoke(statusBarService)
            true
        }.getOrDefault(false)
    }
}
