package com.mnml.launcher.data.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class ActiveMediaState(
    val title: String,
    val artist: String,
    val albumArt: ImageBitmap?,
    val isPlaying: Boolean,
    val packageName: String
)

/**
 * Observes active Android MediaSessions via [MnmlMediaNotificationListener] so MNML can
 * display the spinning-vinyl media player widget above Favorites whenever media is playing.
 * Strictly lifecycle-scoped via [startObserving] / [stopObserving] so zero callbacks fire while
 * the screen is off.
 */
object MnmlMediaController {

    private val mainHandler = Handler(Looper.getMainLooper())

    private val _activeMedia = MutableStateFlow<ActiveMediaState?>(null)
    val activeMedia: StateFlow<ActiveMediaState?> = _activeMedia.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var isForegroundObserving: Boolean = false

    @Volatile
    private var currentController: MediaController? = null

    @Volatile
    private var sessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null

    @Volatile
    private var dismissedSignature: String? = null

    @Volatile
    private var dismissedAtMillis: Long = 0L

    @Volatile
    private var cachedArtKey: String? = null

    @Volatile
    private var cachedArtBitmap: ImageBitmap? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            if (!isForegroundObserving) return
            updateStateFromController(currentController)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            if (!isForegroundObserving) return
            updateStateFromController(currentController)
        }

        override fun onSessionDestroyed() {
            if (!isForegroundObserving) return
            appContext?.let { refreshSessions(it) } ?: run {
                detachCurrentController()
                _activeMedia.value = null
            }
        }
    }

    fun isListenerEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        val cn = ComponentName(context, MnmlMediaNotificationListener::class.java)
        return enabled.contains(cn.flattenToString()) || enabled.contains(cn.flattenToShortString())
    }

    fun openNotificationListenerSettings(context: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun onServiceConnected(context: Context) {
        appContext = context.applicationContext
        if (isForegroundObserving) {
            startObserving(context)
        }
    }

    fun onServiceDisconnected() {
        detachListenersOnly()
        _activeMedia.value = null
        cachedArtKey = null
        cachedArtBitmap = null
    }

    fun startObserving(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        isForegroundObserving = true
        if (!isListenerEnabled(appCtx)) {
            detachListenersOnly()
            _activeMedia.value = null
            return
        }
        val msm = appCtx.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        val component = ComponentName(appCtx, MnmlMediaNotificationListener::class.java)

        runCatching {
            sessionsListener?.let { msm.removeOnActiveSessionsChangedListener(it) }
            val listener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
                if (isForegroundObserving) {
                    bindBestController(controllers.orEmpty())
                }
            }
            sessionsListener = listener
            msm.addOnActiveSessionsChangedListener(listener, component, mainHandler)
            bindBestController(msm.getActiveSessions(component))
        }
    }

    fun refreshSessions(context: Context) {
        if (!isForegroundObserving) return
        val appCtx = context.applicationContext
        appContext = appCtx
        if (!isListenerEnabled(appCtx)) {
            detachListenersOnly()
            _activeMedia.value = null
            return
        }
        val msm = appCtx.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        val component = ComponentName(appCtx, MnmlMediaNotificationListener::class.java)
        runCatching {
            bindBestController(msm.getActiveSessions(component))
        }
    }

    fun stopObserving() {
        isForegroundObserving = false
        detachListenersOnly()
    }

    private fun detachListenersOnly() {
        val ctx = appContext
        if (ctx != null) {
            val msm = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            sessionsListener?.let { listener ->
                runCatching { msm?.removeOnActiveSessionsChangedListener(listener) }
            }
        }
        sessionsListener = null
        detachCurrentController()
    }

    fun skipToPrevious() {
        dismissedSignature = null
        runCatching { currentController?.transportControls?.skipToPrevious() }
    }

    fun togglePlayPause() {
        dismissedSignature = null
        val ctrl = currentController ?: return
        val playing = isControllerPlaying(ctrl)
        runCatching {
            if (playing) ctrl.transportControls.pause() else ctrl.transportControls.play()
        }
    }

    fun skipToNext() {
        dismissedSignature = null
        runCatching { currentController?.transportControls?.skipToNext() }
    }

    /**
     * Dismisses the media card like swiping away an Android media notification:
     * pauses playback if currently playing and hides this track until a new track starts or playback resumes.
     */
    fun dismissCurrentMedia() {
        val current = _activeMedia.value
        if (current != null) {
            dismissedSignature = "${current.packageName}|${current.title}|${current.artist}"
            dismissedAtMillis = System.currentTimeMillis()
        }
        currentController?.let { ctrl ->
            if (isControllerPlaying(ctrl)) {
                runCatching { ctrl.transportControls.pause() }
            }
        }
        _activeMedia.value = null
    }

    fun openActiveMediaApp(context: Context) {
        val ctrl = currentController ?: return
        val launchedPending = runCatching {
            ctrl.sessionActivity?.send()
            ctrl.sessionActivity != null
        }.getOrDefault(false)
        if (launchedPending) return

        val pkg = ctrl.packageName
        if (pkg.isNotBlank()) {
            runCatching {
                context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(this)
                }
            }
        }
    }

    private fun bindBestController(controllers: List<MediaController>) {
        // Prefer actively playing session; fallback to paused session with real metadata
        val playing = controllers.firstOrNull { isControllerPlaying(it) && hasDisplayMetadata(it) }
        val pausedWithMeta = controllers.firstOrNull { isControllerActiveOrPaused(it) && hasDisplayMetadata(it) }
        val chosen = playing ?: pausedWithMeta

        if (chosen?.sessionToken != currentController?.sessionToken) {
            detachCurrentController()
            currentController = chosen
            if (chosen != null) {
                runCatching { chosen.registerCallback(controllerCallback, mainHandler) }
            }
        }
        updateStateFromController(chosen)
    }

    private fun detachCurrentController() {
        currentController?.let { prev ->
            runCatching { prev.unregisterCallback(controllerCallback) }
        }
        currentController = null
    }

    private fun updateStateFromController(controller: MediaController?) {
        if (controller == null || !isControllerActiveOrPaused(controller)) {
            _activeMedia.value = null
            return
        }
        val meta = controller.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        if (title.isBlank()) {
            _activeMedia.value = null
            return
        }
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""

        val cleanTitle = title.trim()
        val cleanArtist = artist.trim()
        val isPlaying = isControllerPlaying(controller)
        val signature = "${controller.packageName}|$cleanTitle|$cleanArtist"

        val dismissed = dismissedSignature
        if (dismissed != null) {
            val elapsedSinceDismiss = System.currentTimeMillis() - dismissedAtMillis
            if (signature != dismissed || (isPlaying && elapsedSinceDismiss > 900L)) {
                dismissedSignature = null
            } else {
                _activeMedia.value = null
                return
            }
        }

        val rawArt: Bitmap? = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

        val artKey = if (rawArt != null) {
            "$signature|${rawArt.width}x${rawArt.height}|${rawArt.generationId}"
        } else {
            null
        }

        val scaledArt = when {
            rawArt == null -> {
                cachedArtKey = null
                cachedArtBitmap = null
                null
            }
            artKey == cachedArtKey && cachedArtBitmap != null -> cachedArtBitmap
            else -> runCatching {
                if (rawArt.width > 320 || rawArt.height > 320) {
                    Bitmap.createScaledBitmap(rawArt, 320, 320, true)
                } else {
                    rawArt
                }.asImageBitmap()
            }.getOrNull().also { bmp ->
                cachedArtKey = artKey
                cachedArtBitmap = bmp
            }
        }

        _activeMedia.value = ActiveMediaState(
            title = cleanTitle,
            artist = cleanArtist,
            albumArt = scaledArt,
            isPlaying = isPlaying,
            packageName = controller.packageName
        )
    }

    private fun isControllerPlaying(controller: MediaController): Boolean {
        val s = controller.playbackState?.state ?: return false
        return s == PlaybackState.STATE_PLAYING || s == PlaybackState.STATE_BUFFERING
    }

    private fun isControllerActiveOrPaused(controller: MediaController): Boolean {
        val s = controller.playbackState?.state ?: return false
        return s == PlaybackState.STATE_PLAYING ||
            s == PlaybackState.STATE_PAUSED ||
            s == PlaybackState.STATE_BUFFERING
    }

    private fun hasDisplayMetadata(controller: MediaController): Boolean {
        val meta = controller.metadata ?: return false
        val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        return !title.isNullOrBlank()
    }
}
