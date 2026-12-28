package com.zerodb.audio.presentation

import androidx.compose.ui.graphics.ImageBitmap
import com.zerodb.audio.domain.model.LiveAudioTelemetry
import com.zerodb.audio.domain.model.PlaybackPathState
import com.zerodb.audio.ui.peq.PeqBandUi
import com.zerodb.audio.ui.peq.PeqMath

enum class StudioTab(val label: String) {
    PLAYER("PLAYER"),
    PEQ("PEQ"),
    OUTPUT("OUTPUT"),
}

/**
 * Single immutable UI state tree (Unidirectional Data Flow).
 */
data class ZeroDbUiState(
    val activeTab: StudioTab = StudioTab.PLAYER,

    // USB-C DAC State
    val usbDeviceName: String = "No USB-C DAC Attached",
    val usbStatusDetail: String = "Plug in Apple USB-C Dongle or external UAC DAC",
    val dacUnlockedZeroDb: Boolean = false,

    // Track & Playback State
    val trackTitle: String = "No Track Loaded",
    val artistAlbum: String = "",
    val albumArt: ImageBitmap? = null,
    val loadedFilePath: String? = null,
    val isPlaying: Boolean = false,
    val digitalCeilingDb: Double = -6.0,
    val pathState: PlaybackPathState = PlaybackPathState(),
    val telemetry: LiveAudioTelemetry = LiveAudioTelemetry(),

    // PEQ State
    val peqBands: List<PeqBandUi> = PeqMath.monarchMk4Standard(),
    val selectedBandId: Int? = 1,
    val activeIemMode: String = "MONARCH MKIV · STANDARD",
    val peqBypassed: Boolean = false,
    val autoPreampDb: Double = -2.0,
)
