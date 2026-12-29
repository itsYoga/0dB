package com.zerodb.audio.data.usb

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import com.zerodb.audio.domain.model.DacDeviceInfo
import com.zerodb.audio.domain.model.DacUnlockOutcome
import com.zerodb.audio.domain.port.UsbDacPort
import com.zerodb.audio.usb.UsbDacVolumeController

/**
 * Android `UsbManager` adapter implementing `UsbDacPort`.
 */
class AndroidUsbDacAdapter(appContext: Context) : UsbDacPort {

    private val usbManager = appContext.getSystemService(Context.USB_SERVICE) as UsbManager
    private val volumeController = UsbDacVolumeController(appContext)

    private fun findUsbAudioDevice(): UsbDevice? {
        return usbManager.deviceList.values.firstOrNull { dev ->
            (0 until dev.interfaceCount).any { idx ->
                dev.getInterface(idx).interfaceClass == UsbConstants.USB_CLASS_AUDIO
            }
        }
    }

    override fun scanConnectedDac(): DacDeviceInfo? {
        val dev = findUsbAudioDevice() ?: return null
        return DacDeviceInfo(
            name = dev.productName ?: "USB Audio DAC",
            vendorId = dev.vendorId,
            productId = dev.productId,
        )
    }

    override fun hasPermissionForConnectedDac(): Boolean {
        val dev = findUsbAudioDevice() ?: return false
        return usbManager.hasPermission(dev)
    }

    override fun requestPermissionForConnectedDac(): Boolean {
        val dev = findUsbAudioDevice() ?: return false
        volumeController.requestPermission(usbManager, dev)
        return true
    }

    override suspend fun unlockConnectedDacToZeroDb(
        targetGainDb: Float,
        pauseExternalPlayback: () -> Unit,
        resumeExternalPlayback: () -> Unit,
        onStatusUpdate: (String) -> Unit,
    ): DacUnlockOutcome {
        val dev = findUsbAudioDevice()
            ?: return DacUnlockOutcome(false, null, false, "No USB Audio DAC connected")
        val res = volumeController.unlockToZeroDb(
            usbManager = usbManager,
            device = dev,
            targetGainDb = targetGainDb,
            pauseExternalPlayback = pauseExternalPlayback,
            resumeExternalPlayback = resumeExternalPlayback,
            onStatusUpdate = onStatusUpdate,
        )
        return DacUnlockOutcome(
            success = res.success,
            appliedDb = res.appliedDb,
            systemVolumeAttenuated = res.systemVolumeAttenuated,
            message = res.message,
        )
    }
}
