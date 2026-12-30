package com.zerodb.audio.domain.model

/**
 * Pure Kotlin domain models (zero Android framework dependencies).
 */

data class DacDeviceInfo(
    val name: String,
    val vendorId: Int,
    val productId: Int,
)

data class DacUnlockOutcome(
    val success: Boolean,
    val appliedDb: Float?,
    val systemVolumeAttenuated: Boolean,
    val message: String,
)

data class SystemEqStatus(
    val attachedAppName: String?,
    val activeSessionId: Int?,
    val isGlobalMixFallback: Boolean,
    val isActive: Boolean,
    val detailText: String,
)

data class ExternalNowPlaying(
    val appName: String,
    val title: String,
    val artist: String,
    val isPlaying: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val positionUpdatedAtElapsedMs: Long,
    val playbackSpeed: Float,
    val artworkBytes: ByteArray?,
)

data class SavedPeqPreset(
    val id: String,
    val name: String,
    val category: String,
    val subtitle: String,
    val parametricEqTxt: String,
    val isBuiltIn: Boolean,
)

enum class OutputDeviceKind {
    USB_DAC,
    BLUETOOTH,
    WIRED_HEADSET,
    SPEAKER,
}

data class ActiveOutputDevice(
    val key: String,
    val displayName: String,
    val kind: OutputDeviceKind,
)

enum class AppThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(id: String?): AppThemeMode = when (id) {
            "system" -> SYSTEM
            "dark" -> DARK
            else -> LIGHT
        }
    }
}

enum class SplSafetyTier {
    SAFE,
    MODERATE,
    HIGH_RISK,
}

data class VolumeTelemetry(
    val index: Int,
    val maxIndex: Int,
    val attenuationDb: Double,
)

data class SplEstimate(
    val listeningSplDb: Double,
    val peakSplDb: Double,
    val dacVrms: Double,
    val sensitivityDbPerVrms: Double,
    val osVolumeDb: Double,
    val safeDurationLabel: String,
    val tier: SplSafetyTier,
)

data class UserPreferencesSnapshot(
    val activePresetId: String,
    val peqEnabled: Boolean,
    val globalMixEnabled: Boolean,
    val digitalCeilingDb: Double,
    val notificationControlsEnabled: Boolean = false,
    val autoSwitchByDevice: Boolean = true,
    val autoUnlockUsbOnPlug: Boolean = false,
    val btAacHeadroomEnabled: Boolean = true,
    val dacTargetGainDb: Float = 0.0f,
    val macroTiltDbPerOct: Float = 0.0f,
    val macroBassShelfDb: Float = 0.0f,
    val dacVrmsOverride: Float = 0.0f,
    val iemSensitivityDbPerVrms: Float = 120.0f,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val deviceProfileMap: Map<String, String> = emptyMap(),
    val customPresets: List<SavedPeqPreset>,
)
