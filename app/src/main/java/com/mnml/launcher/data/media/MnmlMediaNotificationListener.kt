package com.mnml.launcher.data.media

import android.service.notification.NotificationListenerService

/**
 * Minimal NotificationListenerService required by Android's [android.media.session.MediaSessionManager]
 * to read active media metadata, album artwork, and playback controls.
 * Does NOT read, store, or transmit personal notifications.
 */
class MnmlMediaNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        MnmlMediaController.onServiceConnected(applicationContext)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        MnmlMediaController.onServiceDisconnected()
    }
}
