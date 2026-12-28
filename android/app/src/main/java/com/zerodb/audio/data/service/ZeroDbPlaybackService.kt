package com.zerodb.audio.data.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import com.zerodb.audio.MainActivity
import com.zerodb.audio.domain.port.PlaybackServicePort

/**
 * Android 14+ compliant Foreground Media Playback Service (`mediaPlayback`).
 * Provides:
 * - Screen-off background lossless playback
 * - System MediaSession (lockscreen album artwork, Bluetooth/wired headset controls)
 * - Notification media transport controls (Prev / Play-Pause / Next)
 * - `ACTION_AUDIO_BECOMING_NOISY` auto-pause (Anti-Blast safety on headphone/DAC unplug)
 */
class ZeroDbPlaybackService : Service() {

    companion object {
        private const val CHANNEL_ID = "zerodb_playback_channel"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_UPDATE = "com.zerodb.audio.SERVICE_UPDATE"
        const val ACTION_PREV = "com.zerodb.audio.MEDIA_PREV"
        const val ACTION_PLAY_PAUSE = "com.zerodb.audio.MEDIA_PLAY_PAUSE"
        const val ACTION_NEXT = "com.zerodb.audio.MEDIA_NEXT"

        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_ARTIST = "extra_artist"
        const val EXTRA_IS_PLAYING = "extra_is_playing"

        @Volatile
        var currentArtworkBytes: ByteArray? = null

        @Volatile
        var onTransportAction: ((String) -> Unit)? = null
    }

    private var mediaSession: MediaSession? = null

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                onTransportAction?.invoke(ACTION_PLAY_PAUSE)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))

        mediaSession = MediaSession(this, "0dB-MediaSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { onTransportAction?.invoke(ACTION_PLAY_PAUSE) }
                override fun onPause() { onTransportAction?.invoke(ACTION_PLAY_PAUSE) }
                override fun onSkipToNext() { onTransportAction?.invoke(ACTION_NEXT) }
                override fun onSkipToPrevious() { onTransportAction?.invoke(ACTION_PREV) }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PREV, ACTION_PLAY_PAUSE, ACTION_NEXT -> {
                onTransportAction?.invoke(intent.action!!)
            }
            ACTION_UPDATE -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "0dB"
                val artist = intent.getStringExtra(EXTRA_ARTIST) ?: ""
                val isPlaying = intent.getBooleanExtra(EXTRA_IS_PLAYING, false)
                updateSessionAndNotification(title, artist, isPlaying)
            }
        }
        return START_NOT_STICKY
    }

    private fun updateSessionAndNotification(title: String, artist: String, isPlaying: Boolean) {
        val artwork = currentArtworkBytes?.let { bytes ->
            try {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } catch (_: Exception) {
                null
            }
        }

        val session = mediaSession
        if (session != null) {
            val metaBuilder = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
            if (artwork != null) {
                metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork)
            }
            session.setMetadata(metaBuilder.build())

            val state = PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS,
                )
                .setState(
                    if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    PlaybackState.PLAYBACK_POSITION_UNKNOWN,
                    if (isPlaying) 1.0f else 0.0f,
                )
                .build()
            session.setPlaybackState(state)
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val prevPi = serviceActionPi(ACTION_PREV, 1)
        val playPausePi = serviceActionPi(ACTION_PLAY_PAUSE, 2)
        val nextPi = serviceActionPi(ACTION_NEXT, 3)

        val playPauseIcon = if (isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }

        val mediaStyle = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        session?.sessionToken?.let { mediaStyle.setMediaSession(it) }

        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(artist.ifBlank { "0dB · 64-bit Lossless Audio" })
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setLargeIcon(artwork)
            .setContentIntent(openAppIntent)
            .setOngoing(isPlaying)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_previous, "Previous", prevPi).build())
            .addAction(Notification.Action.Builder(playPauseIcon, if (isPlaying) "Pause" else "Play", playPausePi).build())
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_next, "Next", nextPi).build())
            .setStyle(mediaStyle)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun serviceActionPi(action: String, reqCode: Int): PendingIntent {
        val i = Intent(this, ZeroDbPlaybackService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            reqCode,
            i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "0dB Playback",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Active lossless audio playback controls"
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(noisyReceiver)
        } catch (_: Exception) {
        }
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

class AndroidPlaybackServiceAdapter(private val appContext: Context) : PlaybackServicePort {
    override fun updatePlaybackNotification(
        title: String,
        artist: String,
        isPlaying: Boolean,
        artworkBytes: ByteArray?,
    ) {
        ZeroDbPlaybackService.currentArtworkBytes = artworkBytes
        val intent = Intent(appContext, ZeroDbPlaybackService::class.java).apply {
            action = ZeroDbPlaybackService.ACTION_UPDATE
            putExtra(ZeroDbPlaybackService.EXTRA_TITLE, title)
            putExtra(ZeroDbPlaybackService.EXTRA_ARTIST, artist)
            putExtra(ZeroDbPlaybackService.EXTRA_IS_PLAYING, isPlaying)
        }
        try {
            appContext.startForegroundService(intent)
        } catch (_: Exception) {
        }
    }

    override fun stopPlaybackService() {
        appContext.stopService(Intent(appContext, ZeroDbPlaybackService::class.java))
    }
}
