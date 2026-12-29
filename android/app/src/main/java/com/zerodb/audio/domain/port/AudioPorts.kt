package com.zerodb.audio.domain.port

import com.zerodb.audio.domain.model.DacDeviceInfo
import com.zerodb.audio.domain.model.DacUnlockOutcome
import com.zerodb.audio.domain.model.ExternalNowPlaying
import com.zerodb.audio.domain.model.SavedPeqPreset
import com.zerodb.audio.domain.model.SystemEqStatus
import com.zerodb.audio.domain.model.UserPreferencesSnapshot

/**
 * Dependency Inversion (DIP) ports for 0dB Streaming Companion (Spotify / Tidal / Apple Music).
 */

interface SystemEqPort {
    fun onExternalAudioSessionOpened(sessionId: Int, packageName: String?)
    fun onExternalAudioSessionClosed(sessionId: Int)
    fun setGlobalMixFallback(enabled: Boolean)
    fun applyParametricCurve(
        enabled: Boolean,
        preampDb: Double,
        ceilingDb: Double,
        bandGains31Db: FloatArray,
    ): SystemEqStatus
    fun currentStatus(): SystemEqStatus
    fun release()
}

interface UsbDacPort {
    fun scanConnectedDac(): DacDeviceInfo?
    fun hasPermissionForConnectedDac(): Boolean
    fun requestPermissionForConnectedDac(): Boolean
    suspend fun unlockConnectedDacToZeroDb(
        pauseExternalPlayback: () -> Unit = {},
        resumeExternalPlayback: () -> Unit = {},
        onStatusUpdate: (String) -> Unit = {},
    ): DacUnlockOutcome
}

interface PeqPresetStorePort {
    fun loadPreferences(): UserPreferencesSnapshot
    fun saveState(
        activePresetId: String,
        peqEnabled: Boolean,
        globalMixEnabled: Boolean,
        digitalCeilingDb: Double,
        notificationControlsEnabled: Boolean,
    )
    fun saveCustomPreset(preset: SavedPeqPreset)
    fun deleteCustomPreset(id: String)
}

interface MediaObserverPort {
    fun hasNotificationAccess(): Boolean
    fun observeActiveTrack(): kotlinx.coroutines.flow.Flow<ExternalNowPlaying?>
    fun refreshNow()
    fun sendPlayPause()
    fun sendNext()
    fun sendPrevious()
    fun seekToMs(positionMs: Long)
}
