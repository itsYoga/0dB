package com.zerodb.audio.presentation

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.palette.graphics.Palette
import com.zerodb.audio.data.preset.AndroidPeqPresetStore
import com.zerodb.audio.data.service.ZeroDbPlaybackService
import com.zerodb.audio.domain.model.LibraryTrack
import com.zerodb.audio.domain.model.LiveAudioTelemetry
import com.zerodb.audio.domain.model.SavedPeqPreset
import com.zerodb.audio.domain.port.AudioEnginePort
import com.zerodb.audio.domain.port.LibraryScannerPort
import com.zerodb.audio.domain.port.PeqPresetStorePort
import com.zerodb.audio.domain.port.PlaybackServicePort
import com.zerodb.audio.domain.port.TrackLoaderPort
import com.zerodb.audio.domain.port.UsbDacPort
import com.zerodb.audio.ui.peq.PeqBandUi
import com.zerodb.audio.ui.peq.PeqFilterKind
import com.zerodb.audio.ui.peq.PeqMath
import com.zerodb.audio.ui.theme.ZeroDbColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Clean Architecture ViewModel — strictly depends on domain ports (DIP).
 * Orchestrates local library scanning, playback queue, dynamic Palette artwork colors,
 * background MediaSession notifications, persistent PEQ presets, and USB-C DAC 0 dB unlock.
 */
class ZeroDbViewModel(
    private val audioEngine: AudioEnginePort,
    private val usbDac: UsbDacPort,
    private val trackLoader: TrackLoaderPort,
    private val libraryScanner: LibraryScannerPort,
    private val presetStore: PeqPresetStorePort,
    private val playbackService: PlaybackServicePort,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ZeroDbUiState())
    val uiState: StateFlow<ZeroDbUiState> = _uiState.asStateFlow()

    private var telemetryJob: Job? = null
    private var currentArtBytes: ByteArray? = null

    init {
        restoreSavedPreferences()
        refreshConnectedUsbDac()
        ZeroDbPlaybackService.onTransportAction = { action ->
            viewModelScope.launch(Dispatchers.Main) {
                when (action) {
                    ZeroDbPlaybackService.ACTION_PLAY_PAUSE -> togglePlayPause(onNeedPickFile = {})
                    ZeroDbPlaybackService.ACTION_NEXT -> skipNext()
                    ZeroDbPlaybackService.ACTION_PREV -> skipPrevious()
                }
            }
        }
    }

    private fun restoreSavedPreferences() {
        val snap = presetStore.loadPreferences()
        val combined = snap.customPresets + AndroidPeqPresetStore.BUILTIN_PRESETS
        val activePreset = combined.firstOrNull { it.id == snap.activePresetId } ?: combined.first()
        val bands = PeqMath.parseParametricEqTxt(activePreset.parametricEqTxt)
            .ifEmpty { PeqMath.monarchMk4Standard() }

        _uiState.update {
            it.copy(
                allPresets = combined,
                activePresetId = activePreset.id,
                activeIemMode = "${activePreset.name} · ${activePreset.subtitle.substringBefore('·').trim()}",
                peqBands = bands,
                selectedBandId = bands.firstOrNull()?.id,
                peqBypassed = snap.peqBypassed,
                digitalCeilingDb = snap.digitalCeilingDb,
                autoPreampDb = estimateAutoPreampDb(bands),
            )
        }
    }

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setPlayerExpanded(expanded: Boolean) {
        _uiState.update { it.copy(isPlayerExpanded = expanded) }
    }

    // =========================================================================
    // Local Music Library & Queue
    // =========================================================================

    fun onLibraryPermissionUpdated(granted: Boolean) {
        _uiState.update { it.copy(hasLibraryPermission = granted) }
        if (granted) scanLocalLibrary()
    }

    fun scanLocalLibrary() {
        viewModelScope.launch(Dispatchers.IO) {
            val scanned = libraryScanner.scanLocalAudioLibrary()
            _uiState.update { it.copy(libraryTracks = scanned, hasLibraryPermission = true) }
        }
    }

    fun playFromQueue(queue: List<LibraryTrack>, index: Int) {
        if (index !in queue.indices) return
        _uiState.update { it.copy(queue = queue, queueIndex = index) }
        startLibraryTrack(queue[index])
    }

    fun jumpToQueueIndex(index: Int) {
        val q = _uiState.value.queue
        if (index !in q.indices) return
        _uiState.update { it.copy(queueIndex = index) }
        startLibraryTrack(q[index])
    }

    fun skipNext() {
        val s = _uiState.value
        if (s.queue.isEmpty()) return
        val nextIdx = if (s.queueIndex + 1 < s.queue.size) s.queueIndex + 1 else 0
        jumpToQueueIndex(nextIdx)
    }

    fun skipPrevious() {
        val s = _uiState.value
        if (s.telemetry.positionSec > 3.5) {
            seekSeconds(0.0)
            return
        }
        if (s.queue.isEmpty()) return
        val prevIdx = if (s.queueIndex - 1 >= 0) s.queueIndex - 1 else s.queue.lastIndex
        jumpToQueueIndex(prevIdx)
    }

    private fun startLibraryTrack(track: LibraryTrack) {
        viewModelScope.launch(Dispatchers.IO) {
            // Prefer direct filesystem path when readable (zero copy, instant start); fall back to content URI cache
            val directFile = track.filePath?.let { File(it) }?.takeIf { it.exists() && it.canRead() }
            val playablePath = directFile?.absolutePath
                ?: trackLoader.loadFromUriString(track.contentUri)?.localFilePath
                ?: return@launch

            val artBytes = libraryScanner.loadTrackArtworkBytes(track)
            currentArtBytes = artBytes
            val (imgBitmap, ambient, miniTint) = decodeArtworkAndPalette(artBytes)

            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        hasActiveTrack = true,
                        activeTrackId = track.id,
                        loadedFilePath = playablePath,
                        trackTitle = track.title,
                        artistAlbum = "${track.artist} · ${track.album}",
                        albumArt = imgBitmap,
                        ambientColor = ambient,
                        miniPlayerTint = miniTint,
                    )
                }
                startEngineForCurrentTrack()
            }
        }
    }

    fun loadTrackFromUri(uriString: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = trackLoader.loadFromUriString(uriString) ?: return@launch
            currentArtBytes = loaded.embeddedArtworkBytes
            val (imgBitmap, ambient, miniTint) = decodeArtworkAndPalette(loaded.embeddedArtworkBytes)

            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        hasActiveTrack = true,
                        activeTrackId = null,
                        queue = emptyList(),
                        queueIndex = -1,
                        loadedFilePath = loaded.localFilePath,
                        trackTitle = loaded.title,
                        artistAlbum = loaded.artistAlbum,
                        albumArt = imgBitmap,
                        ambientColor = ambient,
                        miniPlayerTint = miniTint,
                        isPlayerExpanded = true,
                    )
                }
                startEngineForCurrentTrack()
            }
        }
    }

    private fun decodeArtworkAndPalette(bytes: ByteArray?): Triple<androidx.compose.ui.graphics.ImageBitmap?, Color, Color> {
        if (bytes == null) {
            return Triple(null, Color(0xFF1F2430), ZeroDbColors.ChassisSurface)
        }
        val bmp: Bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: return Triple(null, Color(0xFF1F2430), ZeroDbColors.ChassisSurface)

        val palette = Palette.from(bmp).generate()
        val rawColor = palette.getDarkVibrantColor(
            palette.getDarkMutedColor(
                palette.getDominantColor(0xFF1F2430.toInt()),
            ),
        )
        val ambient = Color(rawColor)
        // Subtle darkened tint for the floating mini-player (Spotify style)
        val miniTint = Color(
            red = (ambient.red * 0.42f + 0.06f).coerceIn(0f, 1f),
            green = (ambient.green * 0.42f + 0.06f).coerceIn(0f, 1f),
            blue = (ambient.blue * 0.42f + 0.08f).coerceIn(0f, 1f),
            alpha = 1f,
        )
        return Triple(bmp.asImageBitmap(), ambient, miniTint)
    }

    // =========================================================================
    // Playback Transport (True Pause/Resume + Background Media Notification)
    // =========================================================================

    fun togglePlayPause(onNeedPickFile: () -> Unit) {
        val s = _uiState.value
        if (s.isPlaying) {
            audioEngine.pausePlayback()
            _uiState.update { it.copy(isPlaying = false) }
            playbackService.updatePlaybackNotification(s.trackTitle, s.artistAlbum, false, currentArtBytes)
            return
        }

        if (s.hasStartedSession && s.loadedFilePath != null) {
            audioEngine.resumePlayback()
            _uiState.update { it.copy(isPlaying = true) }
            playbackService.updatePlaybackNotification(s.trackTitle, s.artistAlbum, true, currentArtBytes)
            startTelemetryLoop()
            return
        }

        if (s.loadedFilePath == null) {
            onNeedPickFile()
            return
        }
        startEngineForCurrentTrack()
    }

    private fun startEngineForCurrentTrack() {
        val s = _uiState.value
        val path = s.loadedFilePath ?: return
        val eqTxt = PeqMath.toParametricEqTxt(s.peqBands)

        val pathState = audioEngine.startPlayback(
            filePath = path,
            digitalCeilingDb = s.digitalCeilingDb,
            initialAutoEqTxt = eqTxt,
            onCompleted = {
                viewModelScope.launch(Dispatchers.Main) {
                    if (_uiState.value.queue.size > 1) {
                        skipNext()
                    } else {
                        _uiState.update { it.copy(isPlaying = false, hasStartedSession = false) }
                        playbackService.updatePlaybackNotification(
                            _uiState.value.trackTitle,
                            _uiState.value.artistAlbum,
                            false,
                            currentArtBytes,
                        )
                    }
                }
            },
            onError = { err -> _uiState.update { it.copy(usbStatusDetail = err) } },
        ) ?: return

        audioEngine.setPeqBypass(s.peqBypassed)
        val actualPreamp = audioEngine.applyAutoEqTxt(eqTxt)

        _uiState.update {
            it.copy(
                isPlaying = true,
                hasStartedSession = true,
                pathState = pathState,
                autoPreampDb = actualPreamp,
            )
        }
        playbackService.updatePlaybackNotification(s.trackTitle, s.artistAlbum, true, currentArtBytes)
        startTelemetryLoop()
    }

    fun stopPlayback() {
        telemetryJob?.cancel()
        telemetryJob = null
        audioEngine.stopPlayback()
        playbackService.stopPlaybackService()
        _uiState.update {
            it.copy(
                isPlaying = false,
                hasStartedSession = false,
                telemetry = LiveAudioTelemetry(),
            )
        }
    }

    fun seekSeconds(seconds: Double) {
        audioEngine.seekSeconds(seconds)
        _uiState.update { it.copy(telemetry = it.telemetry.copy(positionSec = seconds)) }
    }

    // =========================================================================
    // USB-C DAC & Anti-Blast Safety
    // =========================================================================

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
        if (_uiState.value.isPlaying) {
            audioEngine.pausePlayback()
        }
        _uiState.update {
            it.copy(
                isPlaying = false,
                dacUnlockedZeroDb = false,
                usbDeviceName = "USB DAC Disconnected",
                usbStatusDetail = "Playback auto-paused (Anti-Blast Guard)",
            )
        }
    }

    fun onUsbPermissionResult(granted: Boolean) {
        if (granted) unlockConnectedDac()
        else _uiState.update { it.copy(usbStatusDetail = "USB permission denied by user") }
    }

    fun onRecordAudioDenied() {
        _uiState.update {
            it.copy(usbStatusDetail = "RECORD_AUDIO required by Android 11+ for composite mic USB DACs")
        }
    }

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

    fun setDigitalCeilingDb(db: Double) {
        _uiState.update { it.copy(digitalCeilingDb = db) }
        persistCurrentState()
    }

    // =========================================================================
    // PEQ Studio & Persistent Presets
    // =========================================================================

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

    fun selectPreset(preset: SavedPeqPreset) {
        val parsed = PeqMath.parseParametricEqTxt(preset.parametricEqTxt)
        if (parsed.isEmpty()) return
        _uiState.update {
            it.copy(
                activePresetId = preset.id,
                activeIemMode = "${preset.name} · ${preset.subtitle.substringBefore('·').trim()}",
                selectedBandId = parsed.first().id,
            )
        }
        applyPeqBands(parsed)
        persistCurrentState()
    }

    fun saveCurrentAsCustomPreset(name: String) {
        val id = "custom_${System.currentTimeMillis()}"
        val eqTxt = PeqMath.toParametricEqTxt(_uiState.value.peqBands)
        val preset = SavedPeqPreset(
            id = id,
            name = name,
            subtitle = "Custom · ${_uiState.value.peqBands.size} bands",
            parametricEqTxt = eqTxt,
            isBuiltIn = false,
        )
        presetStore.saveCustomPreset(preset)
        val refreshed = presetStore.loadPreferences().customPresets + AndroidPeqPresetStore.BUILTIN_PRESETS
        _uiState.update {
            it.copy(
                allPresets = refreshed,
                activePresetId = id,
                activeIemMode = name,
            )
        }
        persistCurrentState()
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
                activeIemMode = "Imported AutoEq (${parsed.size} bands)",
                selectedBandId = parsed.first().id,
            )
        }
        applyPeqBands(parsed)
    }

    fun togglePeqBypass() {
        val next = !_uiState.value.peqBypassed
        audioEngine.setPeqBypass(next)
        _uiState.update { it.copy(peqBypassed = next) }
        persistCurrentState()
    }

    private fun applyPeqBands(bands: List<PeqBandUi>) {
        val txt = PeqMath.toParametricEqTxt(bands)
        val preampDb = if (_uiState.value.hasStartedSession) {
            audioEngine.applyAutoEqTxt(txt)
        } else {
            estimateAutoPreampDb(bands)
        }
        _uiState.update { it.copy(peqBands = bands, autoPreampDb = preampDb) }
    }

    private fun persistCurrentState() {
        val s = _uiState.value
        presetStore.saveState(s.activePresetId, s.peqBypassed, s.digitalCeilingDb)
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
    }
}
