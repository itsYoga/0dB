package com.zerodb.audio.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.zerodb.audio.data.audio.AndroidAudioTrackAdapter
import com.zerodb.audio.data.media.AndroidTrackLoader
import com.zerodb.audio.data.usb.AndroidUsbDacAdapter
import com.zerodb.audio.domain.port.AudioEnginePort
import com.zerodb.audio.domain.port.TrackLoaderPort
import com.zerodb.audio.domain.port.UsbDacPort

/**
 * Lightweight manual Dependency Injection container (zero framework magic, easy to read & swap).
 */
class ZeroDbAppContainer(appContext: Context) {
    private val context = appContext.applicationContext

    val audioEngine: AudioEnginePort by lazy { AndroidAudioTrackAdapter(context) }
    val usbDac: UsbDacPort by lazy { AndroidUsbDacAdapter(context) }
    val trackLoader: TrackLoaderPort by lazy { AndroidTrackLoader(context) }

    fun viewModelFactory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ZeroDbViewModel(
                audioEngine = audioEngine,
                usbDac = usbDac,
                trackLoader = trackLoader,
            ) as T
        }
    }
}
