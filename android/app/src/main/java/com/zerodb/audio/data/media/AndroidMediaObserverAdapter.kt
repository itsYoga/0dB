package com.zerodb.audio.data.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import com.zerodb.audio.domain.model.ExternalNowPlaying
import com.zerodb.audio.domain.port.MediaObserverPort
import java.io.ByteArrayOutputStream

/**
 * Minimal NotificationListenerService used ONLY to authorize `MediaSessionManager.getActiveSessions()`
 * so 0dB can display currently playing Spotify / TIDAL / Apple Music tracks & controls.
 * Never reads, stores, or transmits regular notifications.
 */
class ZeroDbNotificationListener : NotificationListenerService()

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

        val bmp = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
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
