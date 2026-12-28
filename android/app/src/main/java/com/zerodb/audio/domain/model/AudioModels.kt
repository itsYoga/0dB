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

data class PlaybackPathState(
    val deviceName: String = "Default Output",
    val trackSampleRate: Int = 0,
    val outputSampleRate: Int = 48_000,
    val isBitPerfectActive: Boolean = false,
    val isUsbDevice: Boolean = false,
)

data class LiveAudioTelemetry(
    val positionSec: Double = 0.0,
    val durationSec: Double = 0.0,
    val peakLDb: Double = -96.0,
    val peakRDb: Double = -96.0,
    val clippedSamples: Long = 0L,
)

data class LoadedTrack(
    val localFilePath: String,
    val title: String,
    val artistAlbum: String,
    val embeddedArtworkBytes: ByteArray?,
)

/**
 * Local audio file discovered by `LibraryScannerPort` (MediaStore).
 */
data class LibraryTrack(
    val id: Long,
    val contentUri: String,
    val filePath: String?,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val folderName: String,
    val durationMs: Long,
    val formatTag: String,
    val isLossless: Boolean,
)

data class SavedPeqPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val parametricEqTxt: String,
    val isBuiltIn: Boolean,
)

data class UserPreferencesSnapshot(
    val activePresetId: String,
    val peqBypassed: Boolean,
    val digitalCeilingDb: Double,
    val customPresets: List<SavedPeqPreset>,
)
