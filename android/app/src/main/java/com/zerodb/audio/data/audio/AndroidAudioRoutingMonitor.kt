package com.zerodb.audio.data.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.zerodb.audio.domain.model.ActiveOutputDevice
import com.zerodb.audio.domain.model.OutputDeviceKind
import com.zerodb.audio.domain.port.AudioRoutingPort
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Real-time Android output device monitor using `AudioManager.registerAudioDeviceCallback`.
 * Powers per-device PEQ auto-switching (USB-C DAC vs Bluetooth vs Wired vs Phone Speaker).
 */
class AndroidAudioRoutingMonitor(appContext: Context) : AudioRoutingPort {

    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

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
}
