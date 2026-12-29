package com.zerodb.audio.presentation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.zerodb.audio.data.audio.AndroidAudioRoutingMonitor
import com.zerodb.audio.data.audio.AndroidSystemEqAdapter
import com.zerodb.audio.data.media.AndroidMediaObserverAdapter
import com.zerodb.audio.data.preset.AndroidPeqPresetStore
import com.zerodb.audio.data.usb.AndroidUsbDacAdapter
import com.zerodb.audio.domain.port.AudioRoutingPort
import com.zerodb.audio.domain.port.MediaObserverPort
import com.zerodb.audio.domain.port.PeqPresetStorePort
import com.zerodb.audio.domain.port.SystemEqPort
import com.zerodb.audio.domain.port.UsbDacPort
import com.zerodb.audio.system.QuickSettingsHelper
import com.zerodb.audio.system.ZeroDbCompanionService
import com.zerodb.audio.widget.ZeroDbGlanceWidget
import com.zerodb.audio.widget.ZeroDbWidgetStateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application-scoped manual Dependency Injection container.
 */
class ZeroDbAppContainer(appContext: Context) {
    private val context = appContext.applicationContext
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val systemEq: SystemEqPort by lazy { AndroidSystemEqAdapter() }
    val usbDac: UsbDacPort by lazy { AndroidUsbDacAdapter(context) }
    val audioRouting: AudioRoutingPort by lazy { AndroidAudioRoutingMonitor(context) }
    val presetStore: PeqPresetStorePort by lazy { AndroidPeqPresetStore(context) }
    val mediaObserver: MediaObserverPort by lazy { AndroidMediaObserverAdapter(context) }

    val audioController: ZeroDbAudioController by lazy {
        ZeroDbAudioController(
            systemEq = systemEq,
            usbDac = usbDac,
            audioRouting = audioRouting,
            presetStore = presetStore,
            mediaObserver = mediaObserver,
            canAutoUnlockUsbInBackground = {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
            },
            onExternalSurfacesChanged = { engineState ->
                QuickSettingsHelper.requestTileRefresh(context)
                ZeroDbCompanionService.syncNotificationIfRunning(context)
                ioScope.launch {
                    val prev = ZeroDbWidgetStateStore.read(context)
                    ZeroDbWidgetStateStore.save(
                        context = context,
                        appName = prev.appName,
                        trackTitle = prev.trackTitle,
                        trackArtist = prev.trackArtist,
                        profileName = engineState.activeProfileName,
                        dacUnlocked = engineState.dacUnlockedZeroDb,
                    )
                    ZeroDbGlanceWidget.refreshAll(context)
                }
            },
            onNotificationControlsToggled = { enabled ->
                if (enabled) ZeroDbCompanionService.start(context)
                else ZeroDbCompanionService.stop(context)
            },
        )
    }

    fun viewModelFactory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ZeroDbViewModel(
                controller = audioController,
                mediaObserver = mediaObserver,
                onSyncWidget = { appName, title, artist, profile, dacUnlocked ->
                    ZeroDbWidgetStateStore.save(context, appName, title, artist, profile, dacUnlocked)
                    ZeroDbGlanceWidget.refreshAll(context)
                },
            ) as T
        }
    }
}
