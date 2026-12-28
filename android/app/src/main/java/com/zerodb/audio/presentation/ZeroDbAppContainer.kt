package com.zerodb.audio.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.zerodb.audio.data.audio.AndroidAudioTrackAdapter
import com.zerodb.audio.data.media.AndroidLibraryScanner
import com.zerodb.audio.data.media.AndroidTrackLoader
import com.zerodb.audio.data.preset.AndroidPeqPresetStore
import com.zerodb.audio.data.service.AndroidPlaybackServiceAdapter
import com.zerodb.audio.data.usb.AndroidUsbDacAdapter
import com.zerodb.audio.domain.port.AudioEnginePort
import com.zerodb.audio.domain.port.LibraryScannerPort
import com.zerodb.audio.domain.port.PeqPresetStorePort
import com.zerodb.audio.domain.port.PlaybackServicePort
import com.zerodb.audio.domain.port.TrackLoaderPort
import com.zerodb.audio.domain.port.UsbDacPort

/**
 * Application-scoped manual Dependency Injection container (zero magic, 100% swappable for tests).
 */
class ZeroDbAppContainer(appContext: Context) {
    private val context = appContext.applicationContext

    val audioEngine: AudioEnginePort by lazy { AndroidAudioTrackAdapter(context) }
    val usbDac: UsbDacPort by lazy { AndroidUsbDacAdapter(context) }
    val trackLoader: TrackLoaderPort by lazy { AndroidTrackLoader(context) }
    val libraryScanner: LibraryScannerPort by lazy { AndroidLibraryScanner(context) }
    val presetStore: PeqPresetStorePort by lazy { AndroidPeqPresetStore(context) }
    val playbackService: PlaybackServicePort by lazy { AndroidPlaybackServiceAdapter(context) }

    fun viewModelFactory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ZeroDbViewModel(
                audioEngine = audioEngine,
                usbDac = usbDac,
                trackLoader = trackLoader,
                libraryScanner = libraryScanner,
                presetStore = presetStore,
                playbackService = playbackService,
            ) as T
        }
    }
}
