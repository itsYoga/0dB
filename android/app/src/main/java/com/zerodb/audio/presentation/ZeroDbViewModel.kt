package com.zerodb.audio.presentation

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.palette.graphics.Palette
import com.zerodb.audio.domain.model.SavedPeqPreset
import com.zerodb.audio.domain.port.MediaObserverPort
import com.zerodb.audio.ui.peq.PeqBandUi
import com.zerodb.audio.ui.theme.AppleColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Clean Architecture ViewModel (UDF):
 * Combines Application-scoped `ZeroDbAudioController` state (shared with Quick Settings Tiles &
 * Notification Shade Controls) with 0ms event-driven `MediaSession` artwork + Palette ambient glow.
 */
class ZeroDbViewModel(
    private val controller: ZeroDbAudioController,
    private val mediaObserver: MediaObserverPort,
    private val onSyncWidget: suspend (
        appName: String,
        title: String,
        artist: String,
        profile: String,
        dacUnlocked: Boolean,
    ) -> Unit = { _, _, _, _, _ -> },
) : ViewModel() {

    private val _uiState = MutableStateFlow(ZeroDbUiState())
    val uiState: StateFlow<ZeroDbUiState> = _uiState.asStateFlow()

    private var lastArtKey: String? = null
    private var cachedArtBitmap: androidx.compose.ui.graphics.ImageBitmap? = null
    private var cachedAmbientTint: Color = AppleColors.SecondarySurface

    init {
        observeEngineState()
        observeExternalMedia()
    }

    fun onAppResumed() {
        val hasAccess = mediaObserver.hasNotificationAccess()
        _uiState.update { it.copy(hasNotificationAccess = hasAccess) }
        mediaObserver.refreshNow()
        controller.refreshConnectedUsbDac()
    }

    private fun observeEngineState() {
        viewModelScope.launch {
            controller.state.collectLatest { eng ->
                _uiState.update { cur ->
                    cur.copy(
                        peqEnabled = eng.peqEnabled,
                        temporaryAbBypass = eng.temporaryAbBypass,
                        globalMixEnabled = eng.globalMixEnabled,
                        notificationControlsEnabled = eng.notificationControlsEnabled,
                        autoSwitchByDevice = eng.autoSwitchByDevice,
                        autoUnlockUsbOnPlug = eng.autoUnlockUsbOnPlug,
                        btAacHeadroomEnabled = eng.btAacHeadroomEnabled,
                        btAacHeadroomActive = eng.btAacHeadroomActive,
                        activeOutputDevice = eng.activeOutputDevice,
                        deviceProfileMap = eng.deviceProfileMap,
                        splEstimate = eng.splEstimate,
                        dacVrmsOverride = eng.dacVrmsOverride,
                        iemSensitivityDbPerVrms = eng.iemSensitivityDbPerVrms,
                        eqStatus = eng.eqStatus,
                        usbConnected = eng.usbConnected,
                        usbDeviceName = eng.usbDeviceName,
                        usbDeviceVariantBadge = eng.usbDeviceVariantBadge,
                        usbStatusDetail = eng.usbStatusDetail,
                        dacUnlockedZeroDb = eng.dacUnlockedZeroDb,
                        dacTargetGainDb = eng.dacTargetGainDb,
                        digitalCeilingDb = eng.digitalCeilingDb,
                        allPresets = eng.allPresets,
                        activePresetId = eng.activePresetId,
                        activeProfileName = eng.activeProfileName,
                        peqBands = eng.peqBands,
                        selectedBandId = eng.selectedBandId,
                        autoPreampDb = eng.autoPreampDb,
                        macroTiltDbPerOct = eng.macroTiltDbPerOct,
                        macroBassShelfDb = eng.macroBassShelfDb,
                    )
                }
            }
        }
    }

    private fun observeExternalMedia() {
        viewModelScope.launch(Dispatchers.IO) {
            mediaObserver.observeActiveTrack().collectLatest { track ->
                val hasAccess = mediaObserver.hasNotificationAccess()
                controller.isExternalMediaPlaying = track?.isPlaying == true
                val mapped = track?.let { t ->
                    val artKey = "${t.appName}|${t.title}|${t.artist}|${t.artworkBytes?.size ?: 0}"
                    if (artKey != lastArtKey) {
                        lastArtKey = artKey
                        val (bmp, tint) = decodeArtworkAndPalette(t.artworkBytes)
                        cachedArtBitmap = bmp
                        cachedAmbientTint = tint
                    }
                    NowPlayingUi(
                        appName = t.appName,
                        title = t.title,
                        artist = t.artist,
                        isPlaying = t.isPlaying,
                        positionMs = t.positionMs,
                        durationMs = t.durationMs,
                        positionUpdatedAtElapsedMs = t.positionUpdatedAtElapsedMs,
                        playbackSpeed = t.playbackSpeed,
                        artwork = cachedArtBitmap,
                        ambientTint = cachedAmbientTint,
                    )
                }

                _uiState.update {
                    it.copy(
                        hasNotificationAccess = hasAccess,
                        nowPlaying = mapped,
                    )
                }
                syncHomeScreenWidget()
            }
        }
    }

    private fun decodeArtworkAndPalette(bytes: ByteArray?): Pair<androidx.compose.ui.graphics.ImageBitmap?, Color> {
        if (bytes == null) return null to AppleColors.SecondarySurface
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: return null to AppleColors.SecondarySurface

        val palette = Palette.from(bmp).generate()
        val rawInt = palette.getDarkVibrantColor(
            palette.getDarkMutedColor(
                palette.getDominantColor(0xFF16181D.toInt()),
            ),
        )
        val raw = Color(rawInt)
        val blended = Color(
            red = (raw.red * 0.28f + 0.086f).coerceIn(0f, 1f),
            green = (raw.green * 0.28f + 0.094f).coerceIn(0f, 1f),
            blue = (raw.blue * 0.28f + 0.114f).coerceIn(0f, 1f),
            alpha = 1f,
        )
        return bmp.asImageBitmap() to blended
    }

    private fun syncHomeScreenWidget() {
        val s = _uiState.value
        val np = s.nowPlaying
        viewModelScope.launch(Dispatchers.IO) {
            onSyncWidget(
                np?.appName ?: "0dB",
                np?.title ?: "No Active Playback",
                np?.artist ?: "Open Spotify or TIDAL",
                s.activeProfileName,
                s.dacUnlockedZeroDb,
            )
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun sendMediaPlayPause() = mediaObserver.sendPlayPause()
    fun sendMediaNext() = mediaObserver.sendNext()
    fun sendMediaPrevious() = mediaObserver.sendPrevious()

    // Delegate engine, DAC, & preset operations to Application-scoped Single Source of Truth
    fun onAudioSessionOpened(sessionId: Int, packageName: String?) = controller.onAudioSessionOpened(sessionId, packageName)
    fun onAudioSessionClosed(sessionId: Int) = controller.onAudioSessionClosed(sessionId)
    fun setPeqEnabled(enabled: Boolean) = controller.setPeqEnabled(enabled)
    fun setTemporaryAbBypass(bypassed: Boolean) = controller.setTemporaryAbBypass(bypassed)
    fun setGlobalMixEnabled(enabled: Boolean) = controller.setGlobalMixEnabled(enabled)
    fun setNotificationControlsEnabled(enabled: Boolean) = controller.setNotificationControlsEnabled(enabled)
    fun setAutoSwitchByDevice(enabled: Boolean) = controller.setAutoSwitchByDevice(enabled)
    fun setAutoUnlockUsbOnPlug(enabled: Boolean) = controller.setAutoUnlockUsbOnPlug(enabled)
    fun setBtAacHeadroomEnabled(enabled: Boolean) = controller.setBtAacHeadroomEnabled(enabled)
    fun setMacroTiltDbPerOct(tilt: Float) = controller.setMacroTiltDbPerOct(tilt)
    fun setMacroBassShelfDb(bassDb: Float) = controller.setMacroBassShelfDb(bassDb)
    fun resetMacroTaste() = controller.resetMacroTaste()
    fun setDacVrmsOverride(vrms: Float) = controller.setDacVrmsOverride(vrms)
    fun setIemSensitivityDbPerVrms(dbPerVrms: Float) = controller.setIemSensitivityDbPerVrms(dbPerVrms)
    fun injectResonanceNotchBand(freqHz: Double, cutDb: Double = -3.0, q: Double = 5.0) =
        controller.injectResonanceNotchBand(freqHz, cutDb, q)
    fun bindCurrentProfileToActiveDevice() = controller.bindCurrentProfileToActiveDevice()
    fun clearBindingForActiveDevice() = controller.clearBindingForActiveDevice()
    fun setDacTargetGainDb(db: Float) = controller.setDacTargetGainDb(db)
    fun setDigitalCeilingDb(db: Double) = controller.setDigitalCeilingDb(db)
    fun buildExportParametricEqTxt(): String = controller.buildExportParametricEqTxt()

    fun refreshConnectedUsbDac() = controller.refreshConnectedUsbDac()
    fun onUsbDetached() = controller.onUsbDetached()
    fun onUsbPermissionResult(granted: Boolean) = controller.onUsbPermissionResult(granted)
    fun onRecordAudioDenied() = controller.onRecordAudioDenied()
    fun proceedWithDacUnlock() = controller.proceedWithDacUnlock()

    fun selectBand(id: Int) = controller.selectBand(id)
    fun updateBand(updated: PeqBandUi) = controller.updateBand(updated)
    fun addBand() = controller.addBand()
    fun deleteBand(id: Int) = controller.deleteBand(id)
    fun resetToFlat() = controller.resetToFlat()
    fun selectPreset(preset: SavedPeqPreset) = controller.selectPreset(preset)
    fun saveCurrentAsCustomPreset(name: String) = controller.saveCurrentAsCustomPreset(name)
    fun deleteCustomPreset(id: String) = controller.deleteCustomPreset(id)
    fun importAutoEqTxt(raw: String) = controller.importAutoEqTxt(raw)
}
