package com.zerodb.audio.presentation

import com.zerodb.audio.data.audio.AndroidSystemEqAdapter
import com.zerodb.audio.data.preset.AndroidPeqPresetStore
import com.zerodb.audio.domain.model.DacDeviceInfo
import com.zerodb.audio.domain.model.SavedPeqPreset
import com.zerodb.audio.domain.model.SystemEqStatus
import com.zerodb.audio.domain.port.MediaObserverPort
import com.zerodb.audio.domain.port.PeqPresetStorePort
import com.zerodb.audio.domain.port.SystemEqPort
import com.zerodb.audio.domain.port.UsbDacPort
import com.zerodb.audio.ui.peq.PeqBandUi
import com.zerodb.audio.ui.peq.PeqFilterKind
import com.zerodb.audio.ui.peq.PeqMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Immutable engine state shared across:
 * 1. Main Compose UI (`ZeroDbViewModel`)
 * 2. Quick Settings Panel Tiles (`ZeroDbPeqTileService`, `ZeroDbDacTileService`)
 * 3. Notification Shade Companion Service (`ZeroDbCompanionService`)
 * 4. Jetpack Glance Home Screen Widget (`ZeroDbGlanceWidget`)
 */
data class ZeroDbEngineState(
    val peqEnabled: Boolean = false,
    val globalMixEnabled: Boolean = false,
    val notificationControlsEnabled: Boolean = false,
    val eqStatus: SystemEqStatus = SystemEqStatus(
        attachedAppName = null,
        activeSessionId = null,
        isGlobalMixFallback = false,
        isActive = false,
        detailText = "Play Spotify, TIDAL, or Apple Music to attach EQ",
    ),
    val usbConnected: Boolean = false,
    val usbDeviceName: String = "No USB-C DAC Connected",
    val usbDeviceVariantBadge: String? = null,
    val usbStatusDetail: String = "Connect Apple USB-C Adapter or external UAC DAC",
    val dacUnlockedZeroDb: Boolean = false,
    val isUnlockingDac: Boolean = false,
    val digitalCeilingDb: Double = 0.0,
    val allPresets: List<SavedPeqPreset> = emptyList(),
    val activePresetId: String = "flat_neutral",
    val activeProfileName: String = "Flat (Neutral)",
    val peqBands: List<PeqBandUi> = emptyList(),
    val selectedBandId: Int? = 1,
    val autoPreampDb: Double = 0.0,
)

/**
 * Application-scoped audio & USB DAC controller (Single Source of Truth).
 * Survives Activity destruction so Quick Settings Tiles and Notification Shade actions
 * stay 100% synchronized with the live DynamicsProcessing instance and USB DAC state.
 */
class ZeroDbAudioController(
    private val systemEq: SystemEqPort,
    private val usbDac: UsbDacPort,
    private val presetStore: PeqPresetStorePort,
    private val mediaObserver: MediaObserverPort,
    private val onExternalSurfacesChanged: (ZeroDbEngineState) -> Unit,
    private val onNotificationControlsToggled: (Boolean) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(ZeroDbEngineState())
    val state: StateFlow<ZeroDbEngineState> = _state.asStateFlow()

    @Volatile
    var isExternalMediaPlaying: Boolean = false

    init {
        restorePreferences()
        refreshConnectedUsbDac()
    }

    private fun notifySurfaces() {
        onExternalSurfacesChanged(_state.value)
    }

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

        _state.update {
            it.copy(
                peqEnabled = snap.peqEnabled,
                globalMixEnabled = snap.globalMixEnabled,
                notificationControlsEnabled = snap.notificationControlsEnabled,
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
        notifySurfaces()
    }

    // =========================================================================
    // System-Wide PEQ & Audio Session Hooks
    // =========================================================================

    fun onAudioSessionOpened(sessionId: Int, packageName: String?) {
        systemEq.onExternalAudioSessionOpened(sessionId, packageName)
        pushEqToSystem(_state.value.peqBands)
    }

    fun onAudioSessionClosed(sessionId: Int) {
        systemEq.onExternalAudioSessionClosed(sessionId)
        _state.update { it.copy(eqStatus = systemEq.currentStatus()) }
        notifySurfaces()
    }

    fun setPeqEnabled(enabled: Boolean) {
        _state.update { it.copy(peqEnabled = enabled) }
        pushEqToSystem(_state.value.peqBands)
        persistState()
    }

    fun togglePeqEnabled() {
        setPeqEnabled(!_state.value.peqEnabled)
    }

    fun setGlobalMixEnabled(enabled: Boolean) {
        systemEq.setGlobalMixFallback(enabled)
        _state.update { it.copy(globalMixEnabled = enabled) }
        pushEqToSystem(_state.value.peqBands)
        persistState()
    }

    fun setNotificationControlsEnabled(enabled: Boolean) {
        _state.update { it.copy(notificationControlsEnabled = enabled) }
        persistState()
        onNotificationControlsToggled(enabled)
        notifySurfaces()
    }

    fun setDigitalCeilingDb(db: Double) {
        _state.update { it.copy(digitalCeilingDb = db) }
        pushEqToSystem(_state.value.peqBands)
        persistState()
    }

    // =========================================================================
    // USB-C DAC Hardware Gain Unlock & Variant Detection
    // =========================================================================

    fun hasUsbPermission(): Boolean = usbDac.hasPermissionForConnectedDac()

    fun refreshConnectedUsbDac() {
        val dev = usbDac.scanConnectedDac()
        _state.update { s ->
            if (dev != null) {
                s.copy(
                    usbConnected = true,
                    usbDeviceName = dev.name,
                    usbDeviceVariantBadge = detectVariantBadge(dev),
                    usbStatusDetail = if (s.dacUnlockedZeroDb) s.usbStatusDetail else "Connected · Ready to unlock hardware gain to 0 dB",
                )
            } else {
                s.copy(
                    usbConnected = false,
                    usbDeviceName = "No USB-C DAC Connected",
                    usbDeviceVariantBadge = null,
                    usbStatusDetail = "Connect Apple USB-C Adapter or external UAC DAC",
                    dacUnlockedZeroDb = false,
                    isUnlockingDac = false,
                )
            }
        }
        notifySurfaces()
    }

    fun onUsbDetached() {
        _state.update {
            it.copy(
                usbConnected = false,
                dacUnlockedZeroDb = false,
                isUnlockingDac = false,
                usbDeviceName = "No USB-C DAC Connected",
                usbDeviceVariantBadge = null,
                usbStatusDetail = "USB DAC disconnected",
            )
        }
        notifySurfaces()
    }

    fun onUsbPermissionResult(granted: Boolean) {
        if (granted) {
            unlockConnectedDac()
        } else {
            _state.update { it.copy(usbStatusDetail = "USB permission denied") }
            notifySurfaces()
        }
    }

    fun onRecordAudioDenied() {
        _state.update {
            it.copy(usbStatusDetail = "Android 11+ requires microphone permission to access composite USB headsets")
        }
        notifySurfaces()
    }

    fun proceedWithDacUnlock() {
        val dev = usbDac.scanConnectedDac()
        if (dev == null) {
            _state.update { it.copy(usbStatusDetail = "Connect a USB-C DAC first") }
            notifySurfaces()
            return
        }
        if (usbDac.hasPermissionForConnectedDac()) {
            unlockConnectedDac()
        } else {
            usbDac.requestPermissionForConnectedDac()
        }
    }

    private fun unlockConnectedDac() {
        if (_state.value.isUnlockingDac) return
        _state.update { it.copy(isUnlockingDac = true) }
        notifySurfaces()

        scope.launch {
            try {
                val outcome = usbDac.unlockConnectedDacToZeroDb(
                    pauseExternalPlayback = {
                        if (isExternalMediaPlaying) {
                            mediaObserver.sendPlayPause()
                        }
                    },
                    resumeExternalPlayback = {
                        if (!isExternalMediaPlaying) {
                            mediaObserver.sendPlayPause()
                        }
                    },
                    onStatusUpdate = { status ->
                        _state.update { it.copy(usbStatusDetail = status) }
                        notifySurfaces()
                    },
                )
                val guardNote = if (outcome.systemVolumeAttenuated) " · Media vol capped <= 25%" else ""
                _state.update {
                    it.copy(
                        dacUnlockedZeroDb = outcome.success,
                        usbStatusDetail = "${outcome.message}$guardNote",
                    )
                }
            } finally {
                _state.update { it.copy(isUnlockingDac = false) }
                notifySurfaces()
            }
        }
    }

    private fun detectVariantBadge(dev: DacDeviceInfo): String {
        val pidHex = "0x%04X".format(dev.productId)
        val vidHex = "0x%04X".format(dev.vendorId)
        return when {
            dev.vendorId == 0x05AC && dev.productId == 0x110A -> "PID $pidHex · US 1.0 Vrms"
            dev.vendorId == 0x05AC && dev.productId == 0x110B -> "PID $pidHex · EU/TW 0.5 Vrms"
            else -> "PID $pidHex · VID $vidHex"
        }
    }

    // =========================================================================
    // Parametric EQ & Profile Management
    // =========================================================================

    fun selectBand(id: Int) {
        _state.update { it.copy(selectedBandId = id) }
    }

    fun updateBand(updated: PeqBandUi) {
        val newBands = _state.value.peqBands.map { if (it.id == updated.id) updated else it }
        pushEqToSystem(newBands)
    }

    fun addBand() {
        val current = _state.value.peqBands
        if (current.size >= 16) return
        val nextId = (current.maxOfOrNull { it.id } ?: 0) + 1
        val added = PeqBandUi(nextId, true, PeqFilterKind.PEAK, 1000.0, 0.0, 1.41)
        _state.update { it.copy(selectedBandId = nextId) }
        pushEqToSystem(current + added)
    }

    fun deleteBand(id: Int) {
        val remaining = _state.value.peqBands.filterNot { it.id == id }
        if (remaining.isEmpty()) return
        _state.update { it.copy(selectedBandId = remaining.first().id) }
        pushEqToSystem(remaining)
    }

    fun resetToFlat() {
        val flat = AndroidPeqPresetStore.BUILTIN_PRESETS.first { it.id == "flat_neutral" }
        selectPreset(flat)
    }

    fun selectPreset(preset: SavedPeqPreset) {
        val parsed = PeqMath.parseParametricEqTxt(preset.parametricEqTxt)
        if (parsed.isEmpty()) return
        _state.update {
            it.copy(
                activePresetId = preset.id,
                activeProfileName = preset.name,
                selectedBandId = parsed.first().id,
            )
        }
        pushEqToSystem(parsed)
        persistState()
    }

    /**
     * One-tap profile cycling for the Notification Shade action button.
     */
    fun cycleNextProfile() {
        val list = _state.value.allPresets
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == _state.value.activePresetId }
        val next = list[(idx + 1) % list.size]
        selectPreset(next)
    }

    fun saveCurrentAsCustomPreset(name: String) {
        val id = "custom_${System.currentTimeMillis()}"
        val eqTxt = PeqMath.toParametricEqTxt(_state.value.peqBands)
        val preset = SavedPeqPreset(
            id = id,
            name = name,
            category = "Saved",
            subtitle = "${_state.value.peqBands.size} bands · Custom PEQ",
            parametricEqTxt = eqTxt,
            isBuiltIn = false,
        )
        presetStore.saveCustomPreset(preset)
        val refreshed = presetStore.loadPreferences().customPresets + AndroidPeqPresetStore.BUILTIN_PRESETS
        _state.update {
            it.copy(
                allPresets = refreshed,
                activePresetId = id,
                activeProfileName = name,
            )
        }
        persistState()
        notifySurfaces()
    }

    fun deleteCustomPreset(id: String) {
        presetStore.deleteCustomPreset(id)
        val refreshed = presetStore.loadPreferences().customPresets + AndroidPeqPresetStore.BUILTIN_PRESETS
        _state.update { it.copy(allPresets = refreshed) }
    }

    fun importAutoEqTxt(raw: String) {
        val parsed = PeqMath.parseParametricEqTxt(raw)
        if (parsed.isEmpty()) return
        _state.update {
            it.copy(
                activePresetId = "imported_temp",
                activeProfileName = "Imported AutoEq (${parsed.size} bands)",
                selectedBandId = parsed.first().id,
            )
        }
        pushEqToSystem(parsed)
    }

    private fun pushEqToSystem(bands: List<PeqBandUi>) {
        val preamp = computeAutoPreampDb(bands)
        val gains31 = sampleIso31Gains(bands)
        val s = _state.value
        val status = systemEq.applyParametricCurve(
            enabled = s.peqEnabled,
            preampDb = preamp,
            ceilingDb = s.digitalCeilingDb,
            bandGains31Db = gains31,
        )
        _state.update {
            it.copy(
                peqBands = bands,
                autoPreampDb = preamp,
                eqStatus = status,
            )
        }
        notifySurfaces()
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
        val s = _state.value
        presetStore.saveState(
            activePresetId = s.activePresetId,
            peqEnabled = s.peqEnabled,
            globalMixEnabled = s.globalMixEnabled,
            digitalCeilingDb = s.digitalCeilingDb,
            notificationControlsEnabled = s.notificationControlsEnabled,
        )
    }
}
