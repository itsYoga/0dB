package com.zerodb.audio.presentation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.zerodb.audio.domain.model.ActiveOutputDevice
import com.zerodb.audio.domain.model.AppThemeMode
import com.zerodb.audio.domain.model.OutputDeviceKind
import com.zerodb.audio.domain.model.SavedPeqPreset
import com.zerodb.audio.domain.model.SplEstimate
import com.zerodb.audio.domain.model.SystemEqStatus
import com.zerodb.audio.ui.peq.PeqBandUi

enum class AppTab {
    SOUND,
    EQUALIZER,
    PROFILES,
}

data class NowPlayingUi(
    val appName: String,
    val title: String,
    val artist: String,
    val isPlaying: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val positionUpdatedAtElapsedMs: Long,
    val playbackSpeed: Float,
    val artwork: ImageBitmap?,
    val ambientTint: Color? = null,
)

/**
 * Single immutable UI state tree (UDF) for 0dB Streaming Companion.
 */
data class ZeroDbUiState(
    val activeTab: AppTab = AppTab.SOUND,
    val themeMode: AppThemeMode = AppThemeMode.DAYLIGHT,

    // Live Streaming Now Playing (Spotify / TIDAL / Apple Music)
    val hasNotificationAccess: Boolean = false,
    val nowPlaying: NowPlayingUi? = null,

    // System-Wide PEQ (Spotify / Tidal / Apple Music)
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
    val splEstimate: SplEstimate? = null,
    val dacVrmsOverride: Float = 0.0f,
    val iemSensitivityDbPerVrms: Float = 120.0f,
    val eqStatus: SystemEqStatus = SystemEqStatus(
        attachedAppName = null,
        activeSessionId = null,
        isGlobalMixFallback = false,
        isActive = false,
        detailText = "Play Spotify, TIDAL, or Apple Music to attach EQ",
    ),

    // USB-C DAC Hardware Volume
    val usbConnected: Boolean = false,
    val usbDeviceName: String = "No USB-C DAC Connected",
    val usbDeviceVariantBadge: String? = null,
    val usbStatusDetail: String = "Connect Apple USB-C Adapter or external UAC DAC",
    val dacUnlockedZeroDb: Boolean = false,
    val dacTargetGainDb: Float = 0.0f,
    val digitalCeilingDb: Double = 0.0,

    // Universal Headphone / IEM Profiles (Default: Flat Neutral)
    val allPresets: List<SavedPeqPreset> = emptyList(),
    val activePresetId: String = "flat_neutral",
    val activeProfileName: String = "Flat (Neutral)",
    val peqBands: List<PeqBandUi> = emptyList(),
    val selectedBandId: Int? = 1,
    val autoPreampDb: Double = 0.0,
    val macroTiltDbPerOct: Float = 0.0f,
    val macroBassShelfDb: Float = 0.0f,
)
