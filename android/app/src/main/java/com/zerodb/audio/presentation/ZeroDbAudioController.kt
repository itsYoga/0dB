package com.zerodb.audio.presentation

import com.zerodb.audio.data.audio.AndroidSystemEqAdapter
import com.zerodb.audio.data.preset.AndroidPeqPresetStore
import com.zerodb.audio.domain.model.ActiveOutputDevice
import com.zerodb.audio.domain.model.AppThemeMode
import com.zerodb.audio.domain.model.DacDeviceInfo
import com.zerodb.audio.domain.model.OutputDeviceKind
import com.zerodb.audio.domain.model.SavedPeqPreset
import com.zerodb.audio.domain.model.SplEstimate
import com.zerodb.audio.domain.model.SplSafetyTier
import com.zerodb.audio.domain.model.SystemEqStatus
import com.zerodb.audio.domain.model.VolumeTelemetry
import com.zerodb.audio.domain.port.AudioRoutingPort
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
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.log10

/**
 * Immutable engine state shared across Main UI, Quick Settings Tiles, Notification Shade, and Glance Widget.
 */
data class ZeroDbEngineState(
    val peqEnabled: Boolean = false,
    val temporaryAbBypass: Boolean = false,
    val globalMixEnabled: Boolean = false,
    val notificationControlsEnabled: Boolean = false,
    val autoSwitchByDevice: Boolean = true,
    val autoUnlockUsbOnPlug: Boolean = false,
    val btAacHeadroomEnabled: Boolean = true,
    val btAacHeadroomActive: Boolean = false,
    val activeOutputDevice: ActiveOutputDevice = ActiveOutputDevice("speaker:builtin", "Phone Speaker", OutputDeviceKind.SPEAKER),
    val deviceProfileMap: Map<String, String> = emptyMap(),
    val volumeTelemetry: VolumeTelemetry = VolumeTelemetry(0, 15, -24.0),
    val splEstimate: SplEstimate? = null,
    val dacVrmsOverride: Float = 0.0f,
    val detectedDacVrms: Float = 1.0f,
    val iemSensitivityDbPerVrms: Float = 120.0f,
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
    val dacTargetGainDb: Float = 0.0f,
    val isUnlockingDac: Boolean = false,
    val digitalCeilingDb: Double = 0.0,
    val allPresets: List<SavedPeqPreset> = emptyList(),
    val activePresetId: String = "flat_neutral",
    val activeProfileName: String = "Flat (Neutral)",
    val peqBands: List<PeqBandUi> = emptyList(),
    val selectedBandId: Int? = 1,
    val autoPreampDb: Double = 0.0,
    val macroTiltDbPerOct: Float = 0.0f,
    val macroBassShelfDb: Float = 0.0f,
    val themeMode: AppThemeMode = AppThemeMode.DAYLIGHT,
)

/**
 * Application-scoped audio & USB DAC controller (Single Source of Truth).
 */
class ZeroDbAudioController(
    private val systemEq: SystemEqPort,
    private val usbDac: UsbDacPort,
    private val audioRouting: AudioRoutingPort,
    private val presetStore: PeqPresetStorePort,
    private val mediaObserver: MediaObserverPort,
    private val canAutoUnlockUsbInBackground: () -> Boolean,
    private val onExternalSurfacesChanged: (ZeroDbEngineState) -> Unit,
    private val onNotificationControlsToggled: (Boolean) -> Unit,
) {
    companion object {
        private const val BT_AAC_HEADROOM_DB = -2.0
        // Spotify / TIDAL Loudness Normalization reference (-14 LUFS crest factor)
        private const val STREAMING_CREST_FACTOR_DB = 14.0
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(ZeroDbEngineState())
    val state: StateFlow<ZeroDbEngineState> = _state.asStateFlow()

    @Volatile
    var isExternalMediaPlaying: Boolean = false

    private var lastObservedDeviceKey: String? = null

    init {
        restorePreferences()
        refreshConnectedUsbDac()
        observeOutputRouting()
        observeSystemVolume()
    }

    private fun notifySurfaces() {
        onExternalSurfacesChanged(_state.value)
    }

    private fun restorePreferences() {
        val snap = presetStore.loadPreferences()
        val catalog = presetStore.loadBuiltInCatalog()
        val combined = snap.customPresets + catalog
        val activePreset = combined.firstOrNull { it.id == snap.activePresetId } ?: combined.first()
        val bands = PeqMath.parseParametricEqTxt(activePreset.parametricEqTxt)
        val initialDev = audioRouting.currentOutputDevice()
        val initialVol = audioRouting.currentMediaVolume()
        lastObservedDeviceKey = initialDev.key

        systemEq.setGlobalMixFallback(snap.globalMixEnabled)
        val btActive = initialDev.kind == OutputDeviceKind.BLUETOOTH && snap.btAacHeadroomEnabled
        val basePreamp = computeAutoPreampDb(bands, snap.macroTiltDbPerOct.toDouble(), snap.macroBassShelfDb.toDouble())
        val totalPreamp = basePreamp + if (btActive) BT_AAC_HEADROOM_DB else 0.0
        val eqStatus = systemEq.applyParametricCurve(
            enabled = snap.peqEnabled,
            preampDb = totalPreamp,
            ceilingDb = snap.digitalCeilingDb,
            bandGains31Db = sampleIso31Gains(bands, snap.macroTiltDbPerOct.toDouble(), snap.macroBassShelfDb.toDouble()),
        )

        _state.update {
            it.copy(
                peqEnabled = snap.peqEnabled,
                globalMixEnabled = snap.globalMixEnabled,
                notificationControlsEnabled = snap.notificationControlsEnabled,
                autoSwitchByDevice = snap.autoSwitchByDevice,
                autoUnlockUsbOnPlug = snap.autoUnlockUsbOnPlug,
                btAacHeadroomEnabled = snap.btAacHeadroomEnabled,
                btAacHeadroomActive = btActive,
                dacTargetGainDb = snap.dacTargetGainDb,
                macroTiltDbPerOct = snap.macroTiltDbPerOct,
                macroBassShelfDb = snap.macroBassShelfDb,
                dacVrmsOverride = snap.dacVrmsOverride,
                iemSensitivityDbPerVrms = snap.iemSensitivityDbPerVrms,
                themeMode = snap.themeMode,
                activeOutputDevice = initialDev,
                volumeTelemetry = initialVol,
                deviceProfileMap = snap.deviceProfileMap,
                digitalCeilingDb = snap.digitalCeilingDb,
                allPresets = combined,
                activePresetId = activePreset.id,
                activeProfileName = activePreset.name,
                peqBands = bands,
                selectedBandId = bands.firstOrNull()?.id,
                autoPreampDb = totalPreamp,
                eqStatus = eqStatus,
            )
        }
        recomputeSplEstimate()
        notifySurfaces()
    }

    private fun observeOutputRouting() {
        scope.launch {
            audioRouting.observeActiveOutputDevice().collectLatest { device ->
                val changed = lastObservedDeviceKey != null && lastObservedDeviceKey != device.key
                lastObservedDeviceKey = device.key
                _state.update { it.copy(activeOutputDevice = device) }

                if (changed) {
                    val s = _state.value
                    if (s.autoSwitchByDevice) {
                        val boundId = s.deviceProfileMap[device.key]
                        if (boundId != null) {
                            val preset = s.allPresets.firstOrNull { it.id == boundId }
                            if (preset != null && preset.id != s.activePresetId) {
                                selectPreset(preset)
                            }
                        } else if (device.kind == OutputDeviceKind.SPEAKER && s.activePresetId != "flat_neutral") {
                            resetToFlat()
                        }
                    }

                    if (device.kind == OutputDeviceKind.USB_DAC) {
                        refreshConnectedUsbDac()
                        if (_state.value.autoUnlockUsbOnPlug && canAutoUnlockUsbInBackground() && usbDac.hasPermissionForConnectedDac()) {
                            unlockConnectedDac()
                        }
                    }
                }
                // Re-apply EQ so Bluetooth AAC -2 dB headroom activates/deactivates immediately
                pushEqToSystem(_state.value.peqBands)
                recomputeSplEstimate()
                notifySurfaces()
            }
        }
    }

    private fun observeSystemVolume() {
        scope.launch {
            audioRouting.observeMediaVolume().collectLatest { vol ->
                _state.update { it.copy(volumeTelemetry = vol) }
                recomputeSplEstimate()
            }
        }
    }

    private fun recomputeSplEstimate() {
        val s = _state.value
        val effectiveVrms = (if (s.dacVrmsOverride > 0.05f) s.dacVrmsOverride else s.detectedDacVrms).toDouble()
            .coerceIn(0.2, 8.0)
        val sensitivity = s.iemSensitivityDbPerVrms.toDouble()
        val dacHwGainDb = when {
            !s.usbConnected -> 0.0
            s.dacUnlockedZeroDb -> s.dacTargetGainDb.toDouble()
            else -> -20.0 // Default un-unlocked Android UAC attenuation on Apple Dongle
        }
        val effectivePreamp = if (s.peqEnabled && !s.temporaryAbBypass) s.autoPreampDb else 0.0
        val peakSpl = sensitivity + 20.0 * log10(effectiveVrms) + dacHwGainDb + s.volumeTelemetry.attenuationDb + effectivePreamp
        val listeningSpl = (peakSpl - STREAMING_CREST_FACTOR_DB).coerceIn(20.0, 130.0)

        val (tier, safeLabel) = when {
            listeningSpl < 75.0 -> SplSafetyTier.SAFE to "Safe · 8h+ daily"
            listeningSpl < 82.0 -> SplSafetyTier.MODERATE to "Moderate · 4–8h safe"
            listeningSpl < 85.0 -> SplSafetyTier.MODERATE to "Loud · 2–4h safe"
            listeningSpl < 91.0 -> SplSafetyTier.HIGH_RISK to "High SPL · < 2h limit"
            else -> SplSafetyTier.HIGH_RISK to "Hearing Risk · Lower volume"
        }

        _state.update {
            it.copy(
                splEstimate = SplEstimate(
                    listeningSplDb = listeningSpl,
                    peakSplDb = peakSpl.coerceIn(30.0, 140.0),
                    dacVrms = effectiveVrms,
                    sensitivityDbPerVrms = sensitivity,
                    osVolumeDb = s.volumeTelemetry.attenuationDb,
                    safeDurationLabel = safeLabel,
                    tier = tier,
                ),
            )
        }
    }

    // =========================================================================
    // System-Wide PEQ, Macro Taste, Hold-to-Compare A/B, & Bluetooth Headroom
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
        _state.update { it.copy(peqEnabled = enabled, temporaryAbBypass = false) }
        pushEqToSystem(_state.value.peqBands)
        recomputeSplEstimate()
        persistState()
    }

    fun togglePeqEnabled() = setPeqEnabled(!_state.value.peqEnabled)

    fun setTemporaryAbBypass(bypassed: Boolean) {
        if (_state.value.temporaryAbBypass == bypassed) return
        _state.update { it.copy(temporaryAbBypass = bypassed) }
        pushEqToSystem(_state.value.peqBands)
    }

    fun setGlobalMixEnabled(enabled: Boolean) {
        systemEq.setGlobalMixFallback(enabled)
        _state.update { it.copy(globalMixEnabled = enabled) }
        pushEqToSystem(_state.value.peqBands)
        persistState()
    }

    fun setBtAacHeadroomEnabled(enabled: Boolean) {
        _state.update { it.copy(btAacHeadroomEnabled = enabled) }
        pushEqToSystem(_state.value.peqBands)
        recomputeSplEstimate()
        persistState()
    }

    fun setMacroTiltDbPerOct(tilt: Float) {
        val clamped = (kotlin.math.round(tilt * 10f) / 10f).coerceIn(-2.0f, 2.0f)
        _state.update { it.copy(macroTiltDbPerOct = clamped) }
        pushEqToSystem(_state.value.peqBands)
        recomputeSplEstimate()
        persistState()
    }

    fun setMacroBassShelfDb(bassDb: Float) {
        val clamped = (kotlin.math.round(bassDb * 2f) / 2f).coerceIn(-6.0f, 6.0f)
        _state.update { it.copy(macroBassShelfDb = clamped) }
        pushEqToSystem(_state.value.peqBands)
        recomputeSplEstimate()
        persistState()
    }

    fun resetMacroTaste() {
        _state.update { it.copy(macroTiltDbPerOct = 0.0f, macroBassShelfDb = 0.0f) }
        pushEqToSystem(_state.value.peqBands)
        recomputeSplEstimate()
        persistState()
    }

    fun setDacVrmsOverride(vrms: Float) {
        _state.update { it.copy(dacVrmsOverride = vrms.coerceIn(0f, 8f)) }
        recomputeSplEstimate()
        persistState()
    }

    fun setIemSensitivityDbPerVrms(dbPerVrms: Float) {
        _state.update { it.copy(iemSensitivityDbPerVrms = dbPerVrms.coerceIn(85f, 135f)) }
        recomputeSplEstimate()
        persistState()
    }

    fun setThemeMode(mode: AppThemeMode) {
        _state.update { it.copy(themeMode = mode) }
        persistState()
    }

    fun setNotificationControlsEnabled(enabled: Boolean) {
        _state.update { it.copy(notificationControlsEnabled = enabled) }
        persistState()
        onNotificationControlsToggled(enabled)
        notifySurfaces()
    }

    fun setAutoSwitchByDevice(enabled: Boolean) {
        _state.update { it.copy(autoSwitchByDevice = enabled) }
        persistState()
    }

    fun setAutoUnlockUsbOnPlug(enabled: Boolean) {
        _state.update { it.copy(autoUnlockUsbOnPlug = enabled) }
        persistState()
    }

    fun bindCurrentProfileToActiveDevice() {
        val s = _state.value
        val devKey = s.activeOutputDevice.key
        presetStore.saveDeviceProfileBinding(devKey, s.activePresetId)
        _state.update { it.copy(deviceProfileMap = it.deviceProfileMap + (devKey to s.activePresetId)) }
    }

    fun clearBindingForActiveDevice() {
        val devKey = _state.value.activeOutputDevice.key
        presetStore.clearDeviceProfileBinding(devKey)
        _state.update { it.copy(deviceProfileMap = it.deviceProfileMap - devKey) }
    }

    fun setDigitalCeilingDb(db: Double) {
        _state.update { it.copy(digitalCeilingDb = db) }
        pushEqToSystem(_state.value.peqBands)
        persistState()
    }

    // =========================================================================
    // USB-C DAC Hardware Gain Unlock & Slider (-30.0 dB .. 0.0 dB)
    // =========================================================================

    fun hasUsbPermission(): Boolean = usbDac.hasPermissionForConnectedDac()

    fun setDacTargetGainDb(db: Float) {
        val clamped = db.coerceIn(-30f, 0f)
        _state.update { it.copy(dacTargetGainDb = clamped) }
        recomputeSplEstimate()
        persistState()
    }

    fun refreshConnectedUsbDac() {
        val dev = usbDac.scanConnectedDac()
        _state.update { s ->
            if (dev != null) {
                s.copy(
                    usbConnected = true,
                    usbDeviceName = dev.name,
                    usbDeviceVariantBadge = detectVariantBadge(dev),
                    detectedDacVrms = detectDacVrms(dev),
                    usbStatusDetail = if (s.dacUnlockedZeroDb) s.usbStatusDetail else "Connected · Ready to apply hardware gain",
                )
            } else {
                s.copy(
                    usbConnected = false,
                    usbDeviceName = "No USB-C DAC Connected",
                    usbDeviceVariantBadge = null,
                    detectedDacVrms = 1.0f,
                    usbStatusDetail = "Connect Apple USB-C Adapter or external UAC DAC",
                    dacUnlockedZeroDb = false,
                    isUnlockingDac = false,
                )
            }
        }
        recomputeSplEstimate()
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
                detectedDacVrms = 1.0f,
                usbStatusDetail = "USB DAC disconnected",
            )
        }
        recomputeSplEstimate()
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
        val targetGain = _state.value.dacTargetGainDb
        _state.update { it.copy(isUnlockingDac = true) }
        notifySurfaces()

        scope.launch {
            try {
                val outcome = usbDac.unlockConnectedDacToZeroDb(
                    targetGainDb = targetGain,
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
                recomputeSplEstimate()
                notifySurfaces()
            }
        }
    }

    private fun detectDacVrms(dev: DacDeviceInfo): Float {
        return when {
            dev.vendorId == 0x05AC && dev.productId == 0x110A -> 1.0f
            dev.vendorId == 0x05AC && dev.productId == 0x110B -> 0.5f
            else -> 2.0f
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
    // Parametric EQ, Ear-Canal Resonance Notch Injection, & AutoEq Export
    // =========================================================================

    fun selectBand(id: Int) {
        _state.update { it.copy(selectedBandId = id) }
    }

    fun updateBand(updated: PeqBandUi) {
        val newBands = _state.value.peqBands.map { if (it.id == updated.id) updated else it }
        pushEqToSystem(newBands)
        recomputeSplEstimate()
    }

    fun addBand() {
        val current = _state.value.peqBands
        if (current.size >= 16) return
        val nextId = (current.maxOfOrNull { it.id } ?: 0) + 1
        val added = PeqBandUi(nextId, true, PeqFilterKind.PEAK, 1000.0, 0.0, 1.41)
        _state.update { it.copy(selectedBandId = nextId) }
        pushEqToSystem(current + added)
    }

    /**
     * Injects a precision high-Q resonance notch from the 60-second Ear-Canal Sweep Calibrator.
     */
    fun injectResonanceNotchBand(freqHz: Double, cutDb: Double = -3.0, q: Double = 5.0) {
        val current = _state.value.peqBands
        if (current.size >= 16) return
        val nextId = (current.maxOfOrNull { it.id } ?: 0) + 1
        val notch = PeqBandUi(
            id = nextId,
            enabled = true,
            type = PeqFilterKind.PEAK,
            freqHz = freqHz.coerceIn(1500.0, 14_000.0),
            gainDb = cutDb.coerceIn(-9.0, -0.5),
            q = q.coerceIn(2.0, 10.0),
        )
        _state.update { it.copy(selectedBandId = nextId, peqEnabled = true) }
        pushEqToSystem(current + notch)
        recomputeSplEstimate()
        persistState()
    }

    fun deleteBand(id: Int) {
        val remaining = _state.value.peqBands.filterNot { it.id == id }
        if (remaining.isEmpty()) return
        _state.update { it.copy(selectedBandId = remaining.first().id) }
        pushEqToSystem(remaining)
        recomputeSplEstimate()
    }

    fun resetToFlat() {
        val flat = _state.value.allPresets.firstOrNull { it.id == "flat_neutral" } ?: return
        selectPreset(flat)
    }

    fun selectPreset(preset: SavedPeqPreset) {
        val parsed = PeqMath.parseParametricEqTxt(preset.parametricEqTxt)
        if (parsed.isEmpty()) return
        val autoSens = AndroidPeqPresetStore.defaultSensitivityDbPerVrms(preset.id, preset.category)
        _state.update {
            it.copy(
                activePresetId = preset.id,
                activeProfileName = preset.name,
                selectedBandId = parsed.first().id,
                iemSensitivityDbPerVrms = autoSens,
            )
        }
        pushEqToSystem(parsed)
        recomputeSplEstimate()
        persistState()
    }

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
        val refreshed = presetStore.loadPreferences().customPresets + presetStore.loadBuiltInCatalog()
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
        val refreshed = presetStore.loadPreferences().customPresets + presetStore.loadBuiltInCatalog()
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
        recomputeSplEstimate()
    }

    fun buildExportParametricEqTxt(): String {
        val s = _state.value
        val header = buildString {
            appendLine("# 0dB Parametric EQ Export — ${s.activeProfileName}")
            if (kotlin.math.abs(s.macroTiltDbPerOct) > 0.01f || kotlin.math.abs(s.macroBassShelfDb) > 0.01f) {
                appendLine("# Macro Taste: Tilt %+.1f dB/oct, Sub-Bass %+.1f dB".format(s.macroTiltDbPerOct, s.macroBassShelfDb))
            }
            appendLine("Preamp: %.1f dB".format(s.autoPreampDb))
        }
        return header + PeqMath.toParametricEqTxt(s.peqBands)
    }

    private fun pushEqToSystem(bands: List<PeqBandUi>) {
        val s = _state.value
        val tilt = s.macroTiltDbPerOct.toDouble()
        val bass = s.macroBassShelfDb.toDouble()
        val btActive = s.activeOutputDevice.kind == OutputDeviceKind.BLUETOOTH && s.btAacHeadroomEnabled
        val basePreamp = computeAutoPreampDb(bands, tilt, bass)
        val totalPreamp = basePreamp + if (btActive) BT_AAC_HEADROOM_DB else 0.0
        val gains31 = sampleIso31Gains(bands, tilt, bass)
        val effectiveEnabled = s.peqEnabled && !s.temporaryAbBypass
        val status = systemEq.applyParametricCurve(
            enabled = effectiveEnabled,
            preampDb = totalPreamp,
            ceilingDb = s.digitalCeilingDb,
            bandGains31Db = gains31,
        )
        _state.update {
            it.copy(
                peqBands = bands,
                autoPreampDb = totalPreamp,
                btAacHeadroomActive = btActive,
                eqStatus = status,
            )
        }
        notifySurfaces()
    }

    private fun sampleIso31Gains(bands: List<PeqBandUi>, tilt: Double, bass: Double): FloatArray {
        val freqs = AndroidSystemEqAdapter.ISO_31_FREQS
        return FloatArray(freqs.size) { i ->
            PeqMath.compositeMagnitudeDb(
                bands = bands,
                evalFreqHz = freqs[i].toDouble(),
                macroTiltDbPerOct = tilt,
                macroBassShelfDb = bass,
            ).toFloat()
        }
    }

    private fun computeAutoPreampDb(bands: List<PeqBandUi>, tilt: Double, bass: Double): Double {
        if (bands.none { it.enabled } && kotlin.math.abs(tilt) <= 0.01 && kotlin.math.abs(bass) <= 0.01) {
            return 0.0
        }
        var maxGain = 0.0
        for (i in 0..256) {
            val f = PeqMath.normXToFreq(i / 256f)
            val mag = PeqMath.compositeMagnitudeDb(bands, f, macroTiltDbPerOct = tilt, macroBassShelfDb = bass)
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
            autoSwitchByDevice = s.autoSwitchByDevice,
            autoUnlockUsbOnPlug = s.autoUnlockUsbOnPlug,
            btAacHeadroomEnabled = s.btAacHeadroomEnabled,
            dacTargetGainDb = s.dacTargetGainDb,
            macroTiltDbPerOct = s.macroTiltDbPerOct,
            macroBassShelfDb = s.macroBassShelfDb,
            dacVrmsOverride = s.dacVrmsOverride,
            iemSensitivityDbPerVrms = s.iemSensitivityDbPerVrms,
            themeMode = s.themeMode,
        )
    }
}
