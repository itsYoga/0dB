package com.zerodb.audio.data.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.zerodb.audio.domain.model.ActiveOutputDevice
import com.zerodb.audio.domain.model.OutputDeviceKind
import com.zerodb.audio.domain.model.VolumeTelemetry
import com.zerodb.audio.domain.port.AudioRoutingPort
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.log10

/**
 * Real-time Android output device & calibrated stream volume monitor.
 * Uses `AudioManager.getStreamVolumeDb` (API 28+) for exact OS digital attenuation in dB.
 */
class AndroidAudioRoutingMonitor(appContext: Context) : AudioRoutingPort {

    private val context = appContext.applicationContext
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    override fun currentOutputDevice(): ActiveOutputDevice {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)

        val usb = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_HEADSET || it.type == AudioDeviceInfo.TYPE_USB_DEVICE
        }
        if (usb != null) {
            val name = usb.productName?.toString()?.trim().takeUnless { it.isNullOrBlank() } ?: "USB-C Audio DAC"
            return ActiveOutputDevice("usb:$name", name, OutputDeviceKind.USB_DAC)
        }

        val bt = outputs.firstOrNull { dev ->
            dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }
        if (bt != null) {
            val name = bt.productName?.toString()?.trim().takeUnless { it.isNullOrBlank() } ?: "Bluetooth Audio"
            return ActiveOutputDevice("bt:$name", name, OutputDeviceKind.BLUETOOTH)
        }

        val wired = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
        }
        if (wired != null) {
            val name = wired.productName?.toString()?.trim().takeUnless { it.isNullOrBlank() } ?: "Wired Headphones"
            return ActiveOutputDevice("wired:$name", name, OutputDeviceKind.WIRED_HEADSET)
        }

        return ActiveOutputDevice("speaker:builtin", "Phone Speaker", OutputDeviceKind.SPEAKER)
    }

    override fun observeActiveOutputDevice(): Flow<ActiveOutputDevice> = callbackFlow {
        val emitNow = { trySend(currentOutputDevice()) }
        emitNow()

        val cb = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                emitNow()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                emitNow()
            }
        }
        audioManager.registerAudioDeviceCallback(cb, Handler(Looper.getMainLooper()))

        awaitClose {
            try {
                audioManager.unregisterAudioDeviceCallback(cb)
            } catch (_: Exception) {
            }
        }
    }.distinctUntilChanged()

    override fun currentMediaVolume(): VolumeTelemetry {
        val idx = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val devType = when (currentOutputDevice().kind) {
            OutputDeviceKind.USB_DAC -> AudioDeviceInfo.TYPE_USB_HEADSET
            OutputDeviceKind.BLUETOOTH -> AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
            OutputDeviceKind.WIRED_HEADSET -> AudioDeviceInfo.TYPE_WIRED_HEADSET
            OutputDeviceKind.SPEAKER -> AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        }
        val db = try {
            if (idx <= 0) {
                -72.0
            } else {
                val raw = audioManager.getStreamVolumeDb(AudioManager.STREAM_MUSIC, idx, devType)
                if (raw.isFinite() && raw <= 0.1f && raw >= -96f) raw.toDouble()
                else 40.0 * log10(idx.toDouble() / max.toDouble())
            }
        } catch (_: Exception) {
            if (idx <= 0) -72.0 else 40.0 * log10(idx.toDouble() / max.toDouble())
        }
        return VolumeTelemetry(index = idx, maxIndex = max, attenuationDb = db.coerceIn(-72.0, 0.0))
    }

    override fun observeMediaVolume(): Flow<VolumeTelemetry> = callbackFlow {
        val emitNow = { trySend(currentMediaVolume()) }
        emitNow()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                emitNow()
            }
        }
        val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)

        awaitClose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }.distinctUntilChanged()
}
