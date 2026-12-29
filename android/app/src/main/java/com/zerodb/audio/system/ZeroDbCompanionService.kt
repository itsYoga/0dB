package com.zerodb.audio.system

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.usb.UsbManager
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.zerodb.audio.MainActivity
import com.zerodb.audio.R
import com.zerodb.audio.ZeroDbApplication

/**
 * Optional, silent Foreground Service (`mediaPlayback`) that provides:
 * 1. One-tap Notification Shade controls (`PEQ On/Off`, `Next Profile`, `Unlock 0 dB`).
 * 2. Background resilience on Samsung One UI so `DynamicsProcessing` stays attached to Spotify / TIDAL
 *    even after swiping the UI away from Recents.
 */
class ZeroDbCompanionService : Service() {

    companion object {
        private const val CHANNEL_ID = "zerodb_controls_silent"
        private const val NOTIFICATION_ID = 9001

        const val ACTION_START_OR_SYNC = "com.zerodb.audio.action.COMPANION_SYNC"
        const val ACTION_TOGGLE_PEQ = "com.zerodb.audio.action.TOGGLE_PEQ"
        const val ACTION_NEXT_PROFILE = "com.zerodb.audio.action.NEXT_PROFILE"
        const val ACTION_UNLOCK_DAC = "com.zerodb.audio.action.UNLOCK_DAC"
        const val ACTION_STOP = "com.zerodb.audio.action.COMPANION_STOP"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, ZeroDbCompanionService::class.java).apply {
                action = ACTION_START_OR_SYNC
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            if (!isRunning) return
            val intent = Intent(context, ZeroDbCompanionService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }

        fun syncNotificationIfRunning(context: Context) {
            if (!isRunning) return
            val intent = Intent(context, ZeroDbCompanionService::class.java).apply {
                action = ACTION_START_OR_SYNC
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }

    private var receiverRegistered = false

    private val backgroundAudioReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val controller = (application as? ZeroDbApplication)?.container?.audioController ?: return
            when (intent.action) {
                AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                    val sid = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
                    val pkg = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME)
                    controller.onAudioSessionOpened(sid, pkg)
                }
                AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> {
                    val sid = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
                    controller.onAudioSessionClosed(sid)
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> controller.refreshConnectedUsbDac()
                UsbManager.ACTION_USB_DEVICE_DETACHED -> controller.onUsbDetached()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        ensureSilentChannel()
        registerBackgroundReceivers()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val controller = (application as? ZeroDbApplication)?.container?.audioController

        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PEQ -> controller?.togglePeqEnabled()
            ACTION_NEXT_PROFILE -> controller?.cycleNextProfile()
            ACTION_UNLOCK_DAC -> handleNotificationDacUnlock()
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        return START_STICKY
    }

    private fun handleNotificationDacUnlock() {
        val controller = (application as? ZeroDbApplication)?.container?.audioController ?: return
        controller.refreshConnectedUsbDac()
        val s = controller.state.value
        if (!s.usbConnected) return

        val hasMicPerm = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        if (hasMicPerm && controller.hasUsbPermission()) {
            controller.proceedWithDacUnlock()
        } else {
            val openIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_AUTO_UNLOCK_DAC, true)
            }
            startActivity(openIntent)
        }
    }

    private fun buildNotification(): Notification {
        val s = (application as? ZeroDbApplication)?.container?.audioController?.state?.value

        val peqOn = s?.peqEnabled == true
        val profile = s?.activeProfileName ?: "Flat (Neutral)"
        val dacSummary = when {
            s == null || !s.usbConnected -> "No USB DAC"
            s.isUnlockingDac -> "Unlocking DAC…"
            s.dacUnlockedZeroDb -> "DAC 0.0 dB" + (s.usbDeviceVariantBadge?.let { " ($it)" } ?: "")
            else -> "DAC Locked"
        }

        val title = if (peqOn) "0dB · $profile" else "0dB · PEQ Off"
        val text = if (peqOn) {
            "$dacSummary · ${s?.eqStatus?.attachedAppName ?: "Ready"}"
        } else {
            "$dacSummary · Tap below to enable"
        }

        val openAppPi = PendingIntent.getActivity(
            this,
            2000,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_peq)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                0,
                if (peqOn) "PEQ Off" else "PEQ On",
                serviceActionPi(ACTION_TOGGLE_PEQ, 2001),
            )
            .addAction(
                0,
                "Next Profile",
                serviceActionPi(ACTION_NEXT_PROFILE, 2002),
            )

        if (s?.usbConnected == true && !s.isUnlockingDac) {
            builder.addAction(
                0,
                if (s.dacUnlockedZeroDb) "Re-lock 0 dB" else "Unlock 0 dB",
                serviceActionPi(ACTION_UNLOCK_DAC, 2003),
            )
        }

        return builder.build()
    }

    private fun serviceActionPi(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, ZeroDbCompanionService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun ensureSilentChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "0dB Quick Controls",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Silent notification shade controls for Parametric EQ, profiles, and USB-C DAC 0 dB unlock."
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
        }
        nm.createNotificationChannel(channel)
    }

    private fun registerBackgroundReceivers() {
        if (receiverRegistered) return
        try {
            val sessionFilter = IntentFilter().apply {
                addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
                addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
            }
            ContextCompat.registerReceiver(this, backgroundAudioReceiver, sessionFilter, ContextCompat.RECEIVER_EXPORTED)

            val usbFilter = IntentFilter().apply {
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            }
            ContextCompat.registerReceiver(this, backgroundAudioReceiver, usbFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
            receiverRegistered = true
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        isRunning = false
        if (receiverRegistered) {
            try {
                unregisterReceiver(backgroundAudioReceiver)
            } catch (_: Exception) {
            }
            receiverRegistered = false
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
