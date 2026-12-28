package com.zerodb.audio.data.media

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import com.zerodb.audio.domain.model.ExternalNowPlaying
import com.zerodb.audio.domain.port.MediaObserverPort
import java.io.ByteArrayOutputStream

/**
 * Minimal NotificationListenerService used strictly to authorize `MediaSessionManager.getActiveSessions()`
 * and extract media notification `EXTRA_LARGE_ICON` artwork fallback on Android 14/15/16
 * (keeping 0dB 100% offline with zero INTERNET permission).
 */
class ZeroDbNotificationListener : NotificationListenerService() {
    companion object {
        @Volatile
        var instance: ZeroDbNotificationListener? = null
            private set
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        instance = null
    }

    fun findLargeIconBitmap(targetPackage: String): Bitmap? {
        val active = try {
            activeNotifications ?: return null
        } catch (_: Exception) {
            return null
        }
        val match = active.firstOrNull { it.packageName == targetPackage } ?: return null
        val extras = match.notification.extras ?: return null

        val largeIcon: Icon? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelable(Notification.EXTRA_LARGE_ICON, Icon::class.java)
                ?: match.notification.getLargeIcon()
        } else {
            @Suppress("DEPRECATION")
            match.notification.getLargeIcon()
        }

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

        @Suppress("DEPRECATION")
        return extras.getParcelable(Notification.EXTRA_LARGE_ICON) as? Bitmap
    }
}

class AndroidMediaObserverAdapter(private val appContext: Context) : MediaObserverPort {

    private val componentName = ComponentName(appContext, ZeroDbNotificationListener::class.java)
    private val mediaSessionManager =
        appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager

    override fun hasNotificationAccess(): Boolean {
        val enabled = Settings.Secure.getString(
            appContext.contentResolver,
            "enabled_notification_listeners",
        ) ?: return false
        return enabled.contains(componentName.flattenToString()) ||
            enabled.contains(appContext.packageName)
    }

    private fun pickActiveController(): MediaController? {
        if (!hasNotificationAccess()) return null
        val list = try {
            mediaSessionManager.getActiveSessions(componentName)
        } catch (_: SecurityException) {
            return null
        }
        if (list.isEmpty()) return null
        return list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: list.firstOrNull { it.metadata != null }
            ?: list.first()
    }

    override fun pollActiveStreamingTrack(): ExternalNowPlaying? {
        val controller = pickActiveController() ?: return null
        val meta = controller.metadata ?: return null
        val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() } ?: return null
        val artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING

        // Tier 1: MediaMetadata Bitmap; Tier 2: Notification EXTRA_LARGE_ICON (Android 15/16 offline fallback)
        val bmp = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: ZeroDbNotificationListener.instance?.findLargeIconBitmap(controller.packageName)

        val artBytes = bmp?.let { b ->
            ByteArrayOutputStream().use { out ->
                b.compress(Bitmap.CompressFormat.JPEG, 85, out)
                out.toByteArray()
            }
        }

        return ExternalNowPlaying(
            appName = friendlyAppName(controller.packageName),
            title = title,
            artist = artist,
            isPlaying = isPlaying,
            artworkBytes = artBytes,
        )
    }

    override fun sendPlayPause() {
        val c = pickActiveController() ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) {
            c.transportControls.pause()
        } else {
            c.transportControls.play()
        }
    }

    override fun sendNext() {
        pickActiveController()?.transportControls?.skipToNext()
    }

    override fun sendPrevious() {
        pickActiveController()?.transportControls?.skipToPrevious()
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
