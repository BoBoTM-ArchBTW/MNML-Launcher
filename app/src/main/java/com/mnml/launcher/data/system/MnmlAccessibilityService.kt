package com.mnml.launcher.data.system

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Lightweight zero-content AccessibilityService used solely to perform
 * [AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN] on double-tap of empty home space
 * (preserving biometric/fingerprint unlock on Android 9+).
 */
class MnmlAccessibilityService : AccessibilityService() {

    companion object {
        private const val LOCK_DEBOUNCE_MS = 350L

        @Volatile
        private var activeInstance: MnmlAccessibilityService? = null

        @Volatile
        private var lastLockElapsedMs: Long = 0L

        fun isEnabled(): Boolean = activeInstance != null

        fun lockScreen(): Boolean {
            val service = activeInstance ?: return false
            val now = SystemClock.elapsedRealtime()
            if (now - lastLockElapsedMs < LOCK_DEBOUNCE_MS) return true
            lastLockElapsedMs = now
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) }.getOrDefault(false)
            } else {
                false
            }
        }

        fun openAccessibilitySettings(context: Context) {
            runCatching {
                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        activeInstance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        activeInstance = null
        super.onDestroy()
    }
}
