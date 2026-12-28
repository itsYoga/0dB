package com.zerodb.audio.presentation

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.palette.graphics.Palette
import com.zerodb.audio.data.audio.AndroidSystemEqAdapter
import com.zerodb.audio.data.preset.AndroidPeqPresetStore
import com.zerodb.audio.domain.model.SavedPeqPreset
import com.zerodb.audio.domain.port.MediaObserverPort
import com.zerodb.audio.domain.port.PeqPresetStorePort
import com.zerodb.audio.domain.port.SystemEqPort
import com.zerodb.audio.domain.port.UsbDacPort
import com.zerodb.audio.ui.peq.PeqBandUi
import com.zerodb.audio.ui.peq.PeqFilterKind
import com.zerodb.audio.ui.peq.PeqMath
import com.zerodb.audio.ui.theme.AppleColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Clean Architecture ViewModel — strictly depends on pure Kotlin domain ports (DIP).
 * Uses 0ms event-driven MediaSession callbacks, Palette ambient extraction, and Glance widget sync.
 */
class ZeroDbViewModel(
    private val systemEq: SystemEqPort,
    private val usbDac: UsbDacPort,
    private val presetStore: PeqPresetStorePort,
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
    private var isUnlockingDac: Boolean = false

    init {
        restorePreferences()
        refreshConnectedUsbDac()
        observeExternalMedia()
    }

    fun onAppResumed() {
        val hasAccess = mediaObserver.hasNotificationAccess()
        _uiState.update { it.copy(hasNotificationAccess = hasAccess) }
        mediaObserver.refreshNow()
        refreshConnectedUsbDac()
    }

    private fun observeExternalMedia() {
        viewModelScope.launch(Dispatchers.IO) {
            mediaObserver.observeActiveTrack().collectLatest { track ->
                val hasAccess = mediaObserver.hasNotificationAccess()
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
        // Subtle, refined Apple Music style dark ambient blend over #16181D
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

    fun sendMediaPlayPause() = mediaObserver.sendPlayPause()
    fun sendMediaNext() = mediaObserver.sendNext()
    fun sendMediaPrevious() = mediaObserver.sendPrevious()

    private fun restorePreferences() {
        val snap = presetStore.loadPreferences()
        val combined = snap.customPresets + AndroidPeqPresetStore.BUILTIN_PRESETS
        val activePreset = combined.firstOrNull { it.id == snap.activePresetId } ?: combined.first()
        val bands = PeqMath.parseParametricEqTxt(activePreset.parametricEqTxt)

        systemEq.setGlobalMixFallback(snap.globalMixEnabled)
        val preamp = computeAutoPreampDb(bands)
        val eqStatus = systemEq.applyParametricCurve(
            enabled = snap.peqEnabled,
            preampDb = preamp,
            ceilingDb = snap.digitalCeilingDb,
            bandGains31Db = sampleIso31Gains(bands),
        )

        _uiState.update {
            it.copy(
                hasNotificationAccess = mediaObserver.hasNotificationAccess(),
                peqEnabled = snap.peqEnabled,
                globalMixEnabled = snap.globalMixEnabled,
                digitalCeilingDb = snap.digitalCeilingDb,
                allPresets = combined,
                activePresetId = activePreset.id,
                activeProfileName = activePreset.name,
                peqBands = bands,
                selectedBandId = bands.firstOrNull()?.id,
                autoPreampDb = preamp,
                eqStatus = eqStatus,
            )
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    // =========================================================================
    // External Streaming Session Hooks (Spotify / Tidal / Apple Music / YT Music)
    // =========================================================================

    fun onAudioSessionOpened(sessionId: Int, packageName: String?) {
        systemEq.onExternalAudioSessionOpened(sessionId, packageName)
        pushEqToSystem(_uiState.value.peqBands)
    }

    fun onAudioSessionClosed(sessionId: Int) {
        systemEq.onExternalAudioSessionClosed(sessionId)
        _uiState.update { it.copy(eqStatus = systemEq.currentStatus()) }
    }

    fun setPeqEnabled(enabled: Boolean) {
        _uiState.update { it.copy(peqEnabled = enabled) }
        pushEqToSystem(_uiState.value.peqBands)
        persistState()
    }

    fun setGlobalMixEnabled(enabled: Boolean) {
        systemEq.setGlobalMixFallback(enabled)
        _uiState.update { it.copy(globalMixEnabled = enabled) }
        pushEqToSystem(_uiState.value.peqBands)
        persistState()
    }

    fun setDigitalCeilingDb(db: Double) {
        _uiState.update { it.copy(digitalCeilingDb = db) }
        pushEqToSystem(_uiState.value.peqBands)
        persistState()
    }

    // =========================================================================
    // USB-C DAC Hardware Gain Unlock
    // =========================================================================

    fun refreshConnectedUsbDac() {
        val dev = usbDac.scanConnectedDac()
        _uiState.update { s ->
            if (dev != null) {
                s.copy(
                    usbDeviceName = dev.name,
                    usbStatusDetail = if (s.dacUnlockedZeroDb) s.usbStatusDetail else "Connected · Ready to unlock hardware gain to 0 dB",
                )
            } else {
                s.copy(
                    usbDeviceName = "No USB-C DAC Connected",
                    usbStatusDetail = "Connect Apple USB-C Adapter or external UAC DAC",
                    dacUnlockedZeroDb = false,
                )
            }
        }
        syncHomeScreenWidget()
    }

    fun onUsbDetached() {
        _uiState.update {
            it.copy(
                dacUnlockedZeroDb = false,
                usbDeviceName = "No USB-C DAC Connected",
                usbStatusDetail = "USB DAC disconnected",
            )
        }
        syncHomeScreenWidget()
    }

    fun onUsbPermissionResult(granted: Boolean) {
        if (granted) unlockConnectedDac()
        else _uiState.update { it.copy(usbStatusDetail = "USB permission denied") }
    }

    fun onRecordAudioDenied() {
        _uiState.update {
            it.copy(usbStatusDetail = "Android 11+ requires microphone permission to access composite USB headsets")
        }
    }

    fun proceedWithDacUnlock() {
        val dev = usbDac.scanConnectedDac()
        if (dev == null) {
            _uiState.update { it.copy(usbStatusDetail = "Connect a USB-C DAC first") }
            return
        }
        if (usbDac.hasPermissionForConnectedDac()) {
            unlockConnectedDac()
        } else {
            usbDac.requestPermissionForConnectedDac()
        }
    }

    private fun unlockConnectedDac() {
        if (isUnlockingDac) return
        isUnlockingDac = true
        viewModelScope.launch {
            try {
                val outcome = usbDac.unlockConnectedDacToZeroDb(
                    pauseExternalPlayback = {
                        if (_uiState.value.nowPlaying?.isPlaying == true) {
                            mediaObserver.sendPlayPause()
                        }
                    },
                    resumeExternalPlayback = {
                        if (_uiState.value.nowPlaying?.isPlaying != true) {
                            mediaObserver.sendPlayPause()
                        }
                    },
                    onStatusUpdate = { status ->
                        _uiState.update { it.copy(usbStatusDetail = status) }
                    },
                )
                val guardNote = if (outcome.systemVolumeAttenuated) " · Media vol capped <= 25%" else ""
                _uiState.update {
                    it.copy(
                        dacUnlockedZeroDb = outcome.success,
                        usbStatusDetail = "${outcome.message}$guardNote",
                    )
                }
                syncHomeScreenWidget()
            } finally {
                isUnlockingDac = false
            }
        }
    }

    // =========================================================================
    // Parametric EQ & Universal Profile Management
    // =========================================================================

    fun selectBand(id: Int) {
        _uiState.update { it.copy(selectedBandId = id) }
    }

    fun updateBand(updated: PeqBandUi) {
        val newBands = _uiState.value.peqBands.map { if (it.id == updated.id) updated else it }
        pushEqToSystem(newBands)
    }

    fun addBand() {
        val current = _uiState.value.peqBands
        if (current.size >= 16) return
        val nextId = (current.maxOfOrNull { it.id } ?: 0) + 1
        val added = PeqBandUi(nextId, true, PeqFilterKind.PEAK, 1000.0, 0.0, 1.41)
        _uiState.update { it.copy(selectedBandId = nextId) }
        pushEqToSystem(current + added)
    }

    fun deleteBand(id: Int) {
        val remaining = _uiState.value.peqBands.filterNot { it.id == id }
        if (remaining.isEmpty()) return
        _uiState.update { it.copy(selectedBandId = remaining.first().id) }
        pushEqToSystem(remaining)
    }

    fun resetToFlat() {
        val flat = AndroidPeqPresetStore.BUILTIN_PRESETS.first { it.id == "flat_neutral" }
        selectPreset(flat)
    }

    fun selectPreset(preset: SavedPeqPreset) {
        val parsed = PeqMath.parseParametricEqTxt(preset.parametricEqTxt)
        if (parsed.isEmpty()) return
        _uiState.update {
            it.copy(
                activePresetId = preset.id,
                activeProfileName = preset.name,
                selectedBandId = parsed.first().id,
            )
        }
        pushEqToSystem(parsed)
        persistState()
        syncHomeScreenWidget()
    }

    fun saveCurrentAsCustomPreset(name: String) {
        val id = "custom_${System.currentTimeMillis()}"
        val eqTxt = PeqMath.toParametricEqTxt(_uiState.value.peqBands)
        val preset = SavedPeqPreset(
            id = id,
            name = name,
            category = "Saved",
            subtitle = "${_uiState.value.peqBands.size} bands · Custom PEQ",
            parametricEqTxt = eqTxt,
            isBuiltIn = false,
        )
        presetStore.saveCustomPreset(preset)
        val refreshed = presetStore.loadPreferences().customPresets + AndroidPeqPresetStore.BUILTIN_PRESETS
        _uiState.update {
            it.copy(
                allPresets = refreshed,
                activePresetId = id,
                activeProfileName = name,
            )
        }
        persistState()
        syncHomeScreenWidget()
    }

    fun deleteCustomPreset(id: String) {
        presetStore.deleteCustomPreset(id)
        val refreshed = presetStore.loadPreferences().customPresets + AndroidPeqPresetStore.BUILTIN_PRESETS
        _uiState.update { it.copy(allPresets = refreshed) }
    }

    fun importAutoEqTxt(raw: String) {
        val parsed = PeqMath.parseParametricEqTxt(raw)
        if (parsed.isEmpty()) return
        _uiState.update {
            it.copy(
                activePresetId = "imported_temp",
                activeProfileName = "Imported AutoEq (${parsed.size} bands)",
                selectedBandId = parsed.first().id,
            )
        }
        pushEqToSystem(parsed)
        syncHomeScreenWidget()
    }

    private fun pushEqToSystem(bands: List<PeqBandUi>) {
        val preamp = computeAutoPreampDb(bands)
        val gains31 = sampleIso31Gains(bands)
        val s = _uiState.value
        val status = systemEq.applyParametricCurve(
            enabled = s.peqEnabled,
            preampDb = preamp,
            ceilingDb = s.digitalCeilingDb,
            bandGains31Db = gains31,
        )
        _uiState.update {
            it.copy(
                peqBands = bands,
                autoPreampDb = preamp,
                eqStatus = status,
            )
        }
    }

    private fun sampleIso31Gains(bands: List<PeqBandUi>): FloatArray {
        val freqs = AndroidSystemEqAdapter.ISO_31_FREQS
        return FloatArray(freqs.size) { i ->
            PeqMath.compositeMagnitudeDb(bands, freqs[i].toDouble()).toFloat()
        }
    }

    private fun computeAutoPreampDb(bands: List<PeqBandUi>): Double {
        if (bands.none { it.enabled }) return 0.0
        var maxGain = 0.0
        for (i in 0..256) {
            val f = PeqMath.normXToFreq(i / 256f)
            val mag = PeqMath.compositeMagnitudeDb(bands, f)
            if (mag > maxGain) maxGain = mag
        }
        return if (maxGain <= 0.05) 0.0 else -(maxGain + 1.0)
    }

    private fun persistState() {
        val s = _uiState.value
        presetStore.saveState(s.activePresetId, s.peqEnabled, s.globalMixEnabled, s.digitalCeilingDb)
    }
}
