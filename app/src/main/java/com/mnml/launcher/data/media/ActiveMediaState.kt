package com.mnml.launcher.data.media

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class ActiveMediaState(
    val title: String,
    val artist: String,
    val albumArt: ImageBitmap?,
    val isPlaying: Boolean,
    val packageName: String,
    val appName: String = "",
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val positionUpdateElapsedMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val canSeek: Boolean = false
) {
    fun currentPositionMs(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Long {
        if (durationMs <= 0L) return 0L
        val base = positionMs.coerceIn(0L, durationMs)
        if (!isPlaying || positionUpdateElapsedMs <= 0L) return base
        val elapsed = (nowElapsedMs - positionUpdateElapsedMs).coerceAtLeast(0L)
        val speed = if (playbackSpeed > 0f) playbackSpeed else 1f
        return (base + (elapsed * speed).toLong()).coerceIn(0L, durationMs)
    }
}

/**
 * Pure filter helper controlling which apps are allowed to trigger the Home Media Player card.
 * When [customFilterEnabled] is false, every media session is allowed (default).
 */
object MediaPackageFilter {
    val KNOWN_MEDIA_PACKAGES: Set<String> = setOf(
        "com.google.android.apps.youtube.music",
        "com.google.android.youtube",
        "com.spotify.music",
        "com.apple.android.music",
        "com.aspiro.tidal",
        "deezer.android.app",
        "com.soundcloud.android",
        "com.amazon.mp3",
        "au.com.shiftyjelly.pocketcasts",
        "com.audible.application",
        "org.videolan.vlc",
        "com.mxtech.videoplayer.ad",
        "com.mxtech.videoplayer.pro",
        "com.bandcamp.android",
        "app.revanced.android.youtube",
        "app.revanced.android.apps.youtube.music",
        "app.rvx.android.youtube",
        "app.rvx.android.apps.youtube.music",
        "com.plexapp.android",
        "tv.twitch.android.app",
        "com.netflix.mediaclient",
        "com.hbo.hbonow",
        "com.disney.disneyplus"
    )

    fun isAllowed(
        packageName: String,
        customFilterEnabled: Boolean,
        allowedPackages: Set<String>
    ): Boolean {
        if (!customFilterEnabled) return true
        if (packageName.isBlank()) return false
        return packageName in allowedPackages
    }
}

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

    private val appLabelCache = ConcurrentHashMap<String, String>()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var isForegroundObserving: Boolean = false

    @Volatile
    private var customFilterEnabled: Boolean = false

    @Volatile
    private var allowedPackages: Set<String> = emptySet()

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

    fun clearActiveMedia() {
        _activeMedia.value = null
    }

    fun setAllowedPackagesFilter(enabled: Boolean, packages: Set<String>) {
        if (customFilterEnabled == enabled && allowedPackages == packages) return
        customFilterEnabled = enabled
        allowedPackages = packages
        val ctx = appContext
        if (ctx != null && isForegroundObserving) {
            refreshSessions(ctx)
        } else {
            val current = _activeMedia.value
            if (current != null && !MediaPackageFilter.isAllowed(current.packageName, enabled, packages)) {
                _activeMedia.value = null
            }
        }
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

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        runCatching { currentController?.transportControls?.seekTo(clamped) }
        val current = _activeMedia.value ?: return
        if (current.durationMs > 0L) {
            _activeMedia.value = current.copy(
                positionMs = clamped.coerceIn(0L, current.durationMs),
                positionUpdateElapsedMs = SystemClock.elapsedRealtime()
            )
        }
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

    /**
     * Reliably opens the app currently playing media on Android 9 through Android 15.
     * Launches the source package directly via PackageManager first (avoiding Android 14/15
     * Background Activity Launch drops on PendingIntent.send()), falling back to sessionActivity
     * with explicit BAL opt-in if the package has no launcher activity.
     */
    fun openActiveMediaApp(context: Context) {
        val ctrl = currentController
        val pkg = ctrl?.packageName?.takeIf { it.isNotBlank() }
            ?: _activeMedia.value?.packageName.orEmpty()

        if (pkg.isNotBlank()) {
            val launchedPkg = runCatching {
                val intent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                    )
                }
                if (intent != null) {
                    context.startActivity(intent)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (launchedPkg) return
        }

        val pending = ctrl?.sessionActivity ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val opts = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                    .toBundle()
                pending.send(context, 0, null, null, null, null, opts)
            } else {
                pending.send()
            }
        }
    }

    private fun resolveAppLabel(packageName: String): String {
        if (packageName.isBlank()) return ""
        appLabelCache[packageName]?.let { return it }
        val ctx = appContext ?: return ""
        val label = runCatching {
            val appInfo = ctx.packageManager.getApplicationInfo(packageName, 0)
            ctx.packageManager.getApplicationLabel(appInfo)?.toString()?.trim().orEmpty()
        }.getOrDefault("")
        if (label.isNotEmpty()) {
            appLabelCache[packageName] = label
        }
        return label
    }

    private fun bindBestController(controllers: List<MediaController>) {
        val eligible = controllers.filter {
            MediaPackageFilter.isAllowed(
                packageName = it.packageName,
                customFilterEnabled = customFilterEnabled,
                allowedPackages = allowedPackages
            )
        }
        // Prefer actively playing session; fallback to paused session with real metadata
        val playing = eligible.firstOrNull { isControllerPlaying(it) && hasDisplayMetadata(it) }
        val pausedWithMeta = eligible.firstOrNull { isControllerActiveOrPaused(it) && hasDisplayMetadata(it) }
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
        if (controller == null ||
            !isControllerActiveOrPaused(controller) ||
            !MediaPackageFilter.isAllowed(controller.packageName, customFilterEnabled, allowedPackages)
        ) {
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

        val playbackState = controller.playbackState
        val durationMs = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
        val positionMs = (playbackState?.position ?: 0L).coerceAtLeast(0L)
        val updateElapsed = playbackState?.lastPositionUpdateTime?.takeIf { it > 0L }
            ?: SystemClock.elapsedRealtime()
        val speed = playbackState?.playbackSpeed ?: 1f
        val canSeek = durationMs > 0L &&
            (((playbackState?.actions ?: 0L) and PlaybackState.ACTION_SEEK_TO) != 0L)

        _activeMedia.value = ActiveMediaState(
            title = cleanTitle,
            artist = cleanArtist,
            albumArt = scaledArt,
            isPlaying = isPlaying,
            packageName = controller.packageName,
            appName = resolveAppLabel(controller.packageName),
            durationMs = durationMs,
            positionMs = positionMs,
            positionUpdateElapsedMs = updateElapsed,
            playbackSpeed = speed,
            canSeek = canSeek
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
