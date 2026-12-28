package com.zerodb.audio.data.media

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.zerodb.audio.domain.model.ExternalNowPlaying
import com.zerodb.audio.domain.port.MediaObserverPort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream

/**
 * Minimal NotificationListenerService used strictly to authorize `MediaSessionManager`
 * and provide offline `Notification.getLargeIcon()` artwork fallback (zero INTERNET permission).
 */
class ZeroDbNotificationListener : NotificationListenerService() {
    companion object {
        @Volatile
        var instance: ZeroDbNotificationListener? = null
            private set

        @Volatile
        var onNotificationsChanged: (() -> Unit)? = null
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        onNotificationsChanged?.invoke()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        instance = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn?.notification?.category == Notification.CATEGORY_TRANSPORT ||
            sbn?.notification?.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true
        ) {
            onNotificationsChanged?.invoke()
        }
    }

    fun findLargeIconBitmap(targetPackage: String): Bitmap? {
        val active = try {
            activeNotifications ?: return null
        } catch (_: Exception) {
            return null
        }
        val match = active.firstOrNull { it.packageName == targetPackage } ?: return null
        val largeIcon: Icon? = match.notification.getLargeIcon()
        if (largeIcon != null) {
            val drawable = largeIcon.loadDrawable(this) ?: return null
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                return drawable.bitmap
            }
            val w = drawable.intrinsicWidth.coerceAtLeast(128)
            val h = drawable.intrinsicHeight.coerceAtLeast(128)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, w, h)
            drawable.draw(canvas)
            return bmp
        }
        return null
    }
}

/**
 * 0ms Event-Driven MediaSession Observer for Spotify, TIDAL, Apple Music, and YouTube Music.
 * Uses `MediaSessionManager.OnActiveSessionsChangedListener` + `MediaController.Callback`
 * with 3-tier offline artwork fallback and interpolated playback progress.
 */
class AndroidMediaObserverAdapter(private val appContext: Context) : MediaObserverPort {

    private val componentName = ComponentName(appContext, ZeroDbNotificationListener::class.java)
    private val mediaSessionManager =
        appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _activeTrack = MutableStateFlow<ExternalNowPlaying?>(null)
    private var isListenerRegistered = false
    private var activeController: MediaController? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            emitCurrentControllerState()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            emitCurrentControllerState()
        }

        override fun onSessionDestroyed() {
            refreshNow()
        }
    }

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            attachBestController(controllers.orEmpty())
        }

    init {
        ZeroDbNotificationListener.onNotificationsChanged = {
            mainHandler.post { refreshNow() }
        }
        refreshNow()
    }

    override fun hasNotificationAccess(): Boolean {
        val enabled = Settings.Secure.getString(
            appContext.contentResolver,
            "enabled_notification_listeners",
        ) ?: return false
        return enabled.contains(componentName.flattenToString()) ||
            enabled.contains(appContext.packageName)
    }

    override fun observeActiveTrack(): Flow<ExternalNowPlaying?> = _activeTrack.asStateFlow()

    override fun refreshNow() {
        if (!hasNotificationAccess()) {
            detachController()
            _activeTrack.value = null
            return
        }

        if (!isListenerRegistered) {
            try {
                mediaSessionManager.addOnActiveSessionsChangedListener(
                    sessionsChangedListener,
                    componentName,
                    mainHandler,
                )
                isListenerRegistered = true
            } catch (_: SecurityException) {
                return
            }
        }

        val controllers = try {
            mediaSessionManager.getActiveSessions(componentName)
        } catch (_: SecurityException) {
            emptyList()
        }
        attachBestController(controllers)
    }

    private fun attachBestController(controllers: List<MediaController>) {
        val best = controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: controllers.firstOrNull { it.metadata != null }
            ?: controllers.firstOrNull()

        if (best?.sessionToken != activeController?.sessionToken) {
            detachController()
            activeController = best
            best?.registerCallback(controllerCallback, mainHandler)
        }
        emitCurrentControllerState()
    }

    private fun detachController() {
        try {
            activeController?.unregisterCallback(controllerCallback)
        } catch (_: Exception) {
        }
        activeController = null
    }

    private fun emitCurrentControllerState() {
        val controller = activeController
        val meta = controller?.metadata
        if (controller == null || meta == null) {
            _activeTrack.value = null
            return
        }

        val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() } ?: run {
            _activeTrack.value = null
            return
        }
        val artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""

        val pb = controller.playbackState
        val isPlaying = pb?.state == PlaybackState.STATE_PLAYING
        val positionMs = pb?.position?.coerceAtLeast(0L) ?: 0L
        val durationMs = meta.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
        val updatedAt = pb?.lastPositionUpdateTime?.takeIf { it > 0L } ?: SystemClock.elapsedRealtime()
        val speed = pb?.playbackSpeed?.takeIf { it > 0f } ?: if (isPlaying) 1.0f else 0.0f

        // 3-tier offline-first artwork extraction (zero INTERNET permission required)
        val bmp = extractArtworkBitmap(meta, controller.packageName)
        val artBytes = bmp?.let { b ->
            ByteArrayOutputStream().use { out ->
                b.compress(Bitmap.CompressFormat.JPEG, 86, out)
                out.toByteArray()
            }
        }

        _activeTrack.value = ExternalNowPlaying(
            appName = friendlyAppName(controller.packageName),
            title = title,
            artist = artist,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = durationMs,
            positionUpdatedAtElapsedMs = updatedAt,
            playbackSpeed = speed,
            artworkBytes = artBytes,
        )
    }

    private fun extractArtworkBitmap(meta: MediaMetadata, packageName: String): Bitmap? {
        // Tier 1: Direct MediaMetadata Bitmap
        meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)?.let { return it }
        meta.getBitmap(MediaMetadata.METADATA_KEY_ART)?.let { return it }

        // Tier 2: Notification Large Icon (most reliable on Android 14/15/16 Spotify & TIDAL)
        ZeroDbNotificationListener.instance?.findLargeIconBitmap(packageName)?.let { return it }

        // Tier 3: Exported content:// URI via ContentResolver
        val uriStr = meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ART_URI)
        if (!uriStr.isNullOrBlank() && uriStr.startsWith("content://")) {
            try {
                appContext.contentResolver.openInputStream(Uri.parse(uriStr))?.use { stream ->
                    return BitmapFactory.decodeStream(stream)
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    override fun sendPlayPause() {
        val c = activeController ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) {
            c.transportControls.pause()
        } else {
            c.transportControls.play()
        }
    }

    override fun sendNext() {
        activeController?.transportControls?.skipToNext()
    }

    override fun sendPrevious() {
        activeController?.transportControls?.skipToPrevious()
    }

    override fun seekToMs(positionMs: Long) {
        activeController?.transportControls?.seekTo(positionMs.coerceAtLeast(0L))
    }

    private fun friendlyAppName(pkg: String?): String {
        if (pkg.isNullOrBlank()) return "Media"
        return when {
            pkg.contains("spotify", true) -> "Spotify"
            pkg.contains("tidal", true) -> "TIDAL"
            pkg.contains("apple.android.music", true) -> "Apple Music"
            pkg.contains("youtube.music", true) -> "YouTube Music"
            pkg.contains("youtube", true) -> "YouTube"
            pkg.contains("qobuz", true) -> "Qobuz"
            else -> pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }
}
