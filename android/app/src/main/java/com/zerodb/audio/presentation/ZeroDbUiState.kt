package com.zerodb.audio.presentation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.zerodb.audio.domain.model.LibraryTrack
import com.zerodb.audio.domain.model.LiveAudioTelemetry
import com.zerodb.audio.domain.model.PlaybackPathState
import com.zerodb.audio.domain.model.SavedPeqPreset
import com.zerodb.audio.ui.peq.PeqBandUi
import com.zerodb.audio.ui.peq.PeqMath
import com.zerodb.audio.ui.theme.ZeroDbColors

enum class StudioTab {
    LIBRARY,
    PEQ,
    OUTPUT,
}

/**
 * Single immutable UI state tree (Unidirectional Data Flow).
 */
data class ZeroDbUiState(
    val activeTab: StudioTab = StudioTab.LIBRARY,
    val isPlayerExpanded: Boolean = false,

    // Library & Queue
    val hasLibraryPermission: Boolean = false,
    val libraryTracks: List<LibraryTrack> = emptyList(),
    val queue: List<LibraryTrack> = emptyList(),
    val queueIndex: Int = -1,
    val activeTrackId: Long? = null,

    // USB-C DAC State
    val usbDeviceName: String = "No USB-C DAC Attached",
    val usbStatusDetail: String = "Plug in Apple USB-C Dongle or external UAC DAC",
    val dacUnlockedZeroDb: Boolean = false,

    // Active Track & Dynamic Palette Visuals
    val hasActiveTrack: Boolean = false,
    val trackTitle: String = "No Track Loaded",
    val artistAlbum: String = "",
    val albumArt: ImageBitmap? = null,
    val ambientColor: Color = Color(0xFF1F2430),
    val miniPlayerTint: Color = ZeroDbColors.ChassisSurface,
    val loadedFilePath: String? = null,
    val isPlaying: Boolean = false,
    val hasStartedSession: Boolean = false,
    val digitalCeilingDb: Double = -6.0,
    val pathState: PlaybackPathState = PlaybackPathState(),
    val telemetry: LiveAudioTelemetry = LiveAudioTelemetry(),

    // PEQ & Persistent Presets
    val allPresets: List<SavedPeqPreset> = emptyList(),
    val activePresetId: String = "monarch_mk4_standard",
    val peqBands: List<PeqBandUi> = PeqMath.monarchMk4Standard(),
    val selectedBandId: Int? = 1,
    val activeIemMode: String = "Thieaudio Monarch MKIV · STANDARD",
    val peqBypassed: Boolean = false,
    val autoPreampDb: Double = -2.0,
)
