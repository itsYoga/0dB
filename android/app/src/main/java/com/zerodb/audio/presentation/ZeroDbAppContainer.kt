package com.zerodb.audio.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.zerodb.audio.data.audio.AndroidSystemEqAdapter
import com.zerodb.audio.data.media.AndroidMediaObserverAdapter
import com.zerodb.audio.data.preset.AndroidPeqPresetStore
import com.zerodb.audio.data.usb.AndroidUsbDacAdapter
import com.zerodb.audio.domain.port.MediaObserverPort
import com.zerodb.audio.domain.port.PeqPresetStorePort
import com.zerodb.audio.domain.port.SystemEqPort
import com.zerodb.audio.domain.port.UsbDacPort
import com.zerodb.audio.widget.ZeroDbGlanceWidget
import com.zerodb.audio.widget.ZeroDbWidgetStateStore

/**
 * Application-scoped manual Dependency Injection container.
 */
class ZeroDbAppContainer(appContext: Context) {
    private val context = appContext.applicationContext

    val systemEq: SystemEqPort by lazy { AndroidSystemEqAdapter() }
    val usbDac: UsbDacPort by lazy { AndroidUsbDacAdapter(context) }
    val presetStore: PeqPresetStorePort by lazy { AndroidPeqPresetStore(context) }
    val mediaObserver: MediaObserverPort by lazy { AndroidMediaObserverAdapter(context) }

    fun viewModelFactory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ZeroDbViewModel(
                systemEq = systemEq,
                usbDac = usbDac,
                presetStore = presetStore,
                mediaObserver = mediaObserver,
                onSyncWidget = { appName, title, artist, profile, dacUnlocked ->
                    ZeroDbWidgetStateStore.save(context, appName, title, artist, profile, dacUnlocked)
                    ZeroDbGlanceWidget.refreshAll(context)
                },
            ) as T
        }
    }
}
