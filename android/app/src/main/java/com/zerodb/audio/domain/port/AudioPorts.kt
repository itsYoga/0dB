package com.zerodb.audio.domain.port

import com.zerodb.audio.domain.model.DacDeviceInfo
import com.zerodb.audio.domain.model.DacUnlockOutcome
import com.zerodb.audio.domain.model.LibraryTrack
import com.zerodb.audio.domain.model.LiveAudioTelemetry
import com.zerodb.audio.domain.model.LoadedTrack
import com.zerodb.audio.domain.model.PlaybackPathState
import com.zerodb.audio.domain.model.SavedPeqPreset
import com.zerodb.audio.domain.model.UserPreferencesSnapshot

/**
 * Dependency Inversion (DIP) ports for 0dB.
 * ViewModel & Domain logic depend strictly on these interfaces.
 */

interface AudioEnginePort {
    fun startPlayback(
        filePath: String,
        digitalCeilingDb: Double,
        initialAutoEqTxt: String?,
        onCompleted: () -> Unit,
        onError: (String) -> Unit,
    ): PlaybackPathState?

    fun pausePlayback()
    fun resumePlayback()
    fun stopPlayback()
    fun seekSeconds(seconds: Double)
    fun applyAutoEqTxt(eqTxt: String): Double
    fun setPeqBypass(bypass: Boolean)
    fun triggerSoftFadeIn()
    fun pollTelemetry(): LiveAudioTelemetry
}

interface UsbDacPort {
    fun scanConnectedDac(): DacDeviceInfo?
    fun hasPermissionForConnectedDac(): Boolean
    fun requestPermissionForConnectedDac(): Boolean
    fun unlockConnectedDacToZeroDb(): DacUnlockOutcome
}

interface TrackLoaderPort {
    fun loadFromUriString(uriString: String): LoadedTrack?
}

interface LibraryScannerPort {
    fun scanLocalAudioLibrary(): List<LibraryTrack>
    fun loadTrackArtworkBytes(track: LibraryTrack): ByteArray?
}

interface PeqPresetStorePort {
    fun loadPreferences(): UserPreferencesSnapshot
    fun saveState(activePresetId: String, peqBypassed: Boolean, digitalCeilingDb: Double)
    fun saveCustomPreset(preset: SavedPeqPreset)
    fun deleteCustomPreset(id: String)
}

interface PlaybackServicePort {
    fun updatePlaybackNotification(
        title: String,
        artist: String,
        isPlaying: Boolean,
        artworkBytes: ByteArray?,
    )
    fun stopPlaybackService()
}
