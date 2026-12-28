package com.zerodb.audio.presentation

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerodb.audio.domain.model.LiveAudioTelemetry
import com.zerodb.audio.domain.port.AudioEnginePort
import com.zerodb.audio.domain.port.TrackLoaderPort
import com.zerodb.audio.domain.port.UsbDacPort
import com.zerodb.audio.ui.peq.PeqBandUi
import com.zerodb.audio.ui.peq.PeqFilterKind
import com.zerodb.audio.ui.peq.PeqMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Clean Architecture ViewModel — depends strictly on domain ports (DIP).
 * Holds all playback, PEQ, and USB DAC state across configuration changes.
 */
class ZeroDbViewModel(
    private val audioEngine: AudioEnginePort,
    private val usbDac: UsbDacPort,
    private val trackLoader: TrackLoaderPort,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ZeroDbUiState())
    val uiState: StateFlow<ZeroDbUiState> = _uiState.asStateFlow()

    private var telemetryJob: Job? = null

    init {
        refreshConnectedUsbDac()
    }

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun refreshConnectedUsbDac() {
        val dev = usbDac.scanConnectedDac()
        _uiState.update { s ->
            if (dev != null) {
                s.copy(
                    usbDeviceName = dev.name,
                    usbStatusDetail = "VID:0x${dev.vendorId.toString(16)} PID:0x${dev.productId.toString(16)} · Ready for 0 dB unlock",
                )
            } else {
                s.copy(
                    usbDeviceName = "No USB-C DAC Attached",
                    usbStatusDetail = "Plug in Apple USB-C Dongle or external UAC DAC",
                    dacUnlockedZeroDb = false,
                )
            }
        }
    }

    fun onUsbDetached() {
        stopPlayback()
        _uiState.update {
            it.copy(
                dacUnlockedZeroDb = false,
                usbDeviceName = "USB DAC Disconnected",
                usbStatusDetail = "Playback auto-paused (Anti-Blast Guard)",
            )
        }
    }

    fun onUsbPermissionResult(granted: Boolean) {
        if (granted) {
            unlockConnectedDac()
        } else {
            _uiState.update { it.copy(usbStatusDetail = "USB permission denied by user") }
        }
    }

    fun onRecordAudioDenied() {
        _uiState.update {
            it.copy(usbStatusDetail = "RECORD_AUDIO required by Android 11+ for composite mic USB DACs")
        }
    }

    /**
     * Called once `RECORD_AUDIO` is granted. Requests USB permission if needed, or unlocks immediately.
     */
    fun proceedWithDacUnlock() {
        val dev = usbDac.scanConnectedDac()
        if (dev == null) {
            _uiState.update { it.copy(usbStatusDetail = "No USB Audio DAC found") }
            return
        }
        if (usbDac.hasPermissionForConnectedDac()) {
            unlockConnectedDac()
        } else {
            usbDac.requestPermissionForConnectedDac()
        }
    }

    private fun unlockConnectedDac() {
        val outcome = usbDac.unlockConnectedDacToZeroDb()
        audioEngine.triggerSoftFadeIn()
        val guardNote = if (outcome.systemVolumeAttenuated) " · System vol capped <= 25%" else ""
        _uiState.update {
            it.copy(
                dacUnlockedZeroDb = outcome.success,
                usbStatusDetail = "${outcome.message}$guardNote",
            )
        }
    }

    fun loadTrackFromUri(uriString: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = trackLoader.loadFromUriString(uriString) ?: return@launch
            val artBitmap = loaded.embeddedArtworkBytes?.let { bytes ->
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }
            _uiState.update {
                it.copy(
                    loadedFilePath = loaded.localFilePath,
                    trackTitle = loaded.title,
                    artistAlbum = loaded.artistAlbum,
                    albumArt = artBitmap,
                )
            }
        }
    }

    fun togglePlayback(onNeedPickFile: () -> Unit) {
        val s = _uiState.value
        if (s.isPlaying) {
            stopPlayback()
            return
        }
        val path = s.loadedFilePath
        if (path == null) {
            onNeedPickFile()
            return
        }

        val eqTxt = PeqMath.toParametricEqTxt(s.peqBands)
        val pathState = audioEngine.startPlayback(
            filePath = path,
            digitalCeilingDb = s.digitalCeilingDb,
            initialAutoEqTxt = eqTxt,
            onError = { err -> _uiState.update { it.copy(usbStatusDetail = err) } },
        ) ?: return

        audioEngine.setPeqBypass(s.peqBypassed)
        val actualPreamp = audioEngine.applyAutoEqTxt(eqTxt)

        _uiState.update {
            it.copy(
                isPlaying = true,
                pathState = pathState,
                autoPreampDb = actualPreamp,
            )
        }
        startTelemetryLoop()
    }

    fun stopPlayback() {
        telemetryJob?.cancel()
        telemetryJob = null
        audioEngine.stopPlayback()
        _uiState.update {
            it.copy(
                isPlaying = false,
                telemetry = LiveAudioTelemetry(),
            )
        }
    }

    fun seekSeconds(seconds: Double) {
        audioEngine.seekSeconds(seconds)
        _uiState.update { it.copy(telemetry = it.telemetry.copy(positionSec = seconds)) }
    }

    fun setDigitalCeilingDb(db: Double) {
        _uiState.update { it.copy(digitalCeilingDb = db) }
    }

    fun selectBand(id: Int) {
        _uiState.update { it.copy(selectedBandId = id) }
    }

    fun updateBand(updated: PeqBandUi) {
        val newBands = _uiState.value.peqBands.map { if (it.id == updated.id) updated else it }
        applyPeqBands(newBands)
    }

    fun addBand() {
        val current = _uiState.value.peqBands
        if (current.size >= 16) return
        val nextId = (current.maxOfOrNull { it.id } ?: 0) + 1
        val added = PeqBandUi(nextId, true, PeqFilterKind.PEAK, 1000.0, 0.0, 1.41)
        _uiState.update { it.copy(selectedBandId = nextId) }
        applyPeqBands(current + added)
    }

    fun deleteBand(id: Int) {
        val remaining = _uiState.value.peqBands.filterNot { it.id == id }
        if (remaining.isEmpty()) return
        _uiState.update { it.copy(selectedBandId = remaining.first().id) }
        applyPeqBands(remaining)
    }

    fun selectMonarchPreset(mode: String) {
        val (label, bands) = if (mode == "STANDARD") {
            "MONARCH MKIV · STANDARD" to PeqMath.monarchMk4Standard()
        } else {
            "MONARCH MKIV · RUMBLE" to PeqMath.monarchMk4Rumble()
        }
        _uiState.update { it.copy(activeIemMode = label, selectedBandId = bands.first().id) }
        applyPeqBands(bands)
    }

    fun importAutoEqTxt(raw: String) {
        val parsed = PeqMath.parseParametricEqTxt(raw)
        if (parsed.isEmpty()) return
        _uiState.update {
            it.copy(
                activeIemMode = "CUSTOM AUTOEQ (${parsed.size} BANDS)",
                selectedBandId = parsed.first().id,
            )
        }
        applyPeqBands(parsed)
    }

    fun togglePeqBypass() {
        val next = !_uiState.value.peqBypassed
        audioEngine.setPeqBypass(next)
        _uiState.update { it.copy(peqBypassed = next) }
    }

    private fun applyPeqBands(bands: List<PeqBandUi>) {
        val txt = PeqMath.toParametricEqTxt(bands)
        val preampDb = if (_uiState.value.isPlaying) {
            audioEngine.applyAutoEqTxt(txt)
        } else {
            estimateAutoPreampDb(bands)
        }
        _uiState.update { it.copy(peqBands = bands, autoPreampDb = preampDb) }
    }

    private fun estimateAutoPreampDb(bands: List<PeqBandUi>): Double {
        if (bands.none { it.enabled }) return 0.0
        var maxGain = 0.0
        for (i in 0..256) {
            val f = PeqMath.normXToFreq(i / 256f)
            val mag = PeqMath.compositeMagnitudeDb(bands, f)
            if (mag > maxGain) maxGain = mag
        }
        return -(maxGain + 1.0)
    }

    private fun startTelemetryLoop() {
        telemetryJob?.cancel()
        telemetryJob = viewModelScope.launch {
            while (_uiState.value.isPlaying) {
                val t = audioEngine.pollTelemetry()
                _uiState.update { it.copy(telemetry = t) }
                delay(33L)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        telemetryJob?.cancel()
        audioEngine.stopPlayback()
    }
}
