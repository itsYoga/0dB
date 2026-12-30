package com.zerodb.audio.domain.port

import com.zerodb.audio.domain.model.ActiveOutputDevice
import com.zerodb.audio.domain.model.AppThemeMode
import com.zerodb.audio.domain.model.DacDeviceInfo
import com.zerodb.audio.domain.model.DacUnlockOutcome
import com.zerodb.audio.domain.model.ExternalNowPlaying
import com.zerodb.audio.domain.model.SavedPeqPreset
import com.zerodb.audio.domain.model.SystemEqStatus
import com.zerodb.audio.domain.model.UserPreferencesSnapshot
import com.zerodb.audio.domain.model.VolumeTelemetry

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
        targetGainDb: Float = 0.0f,
        pauseExternalPlayback: () -> Unit = {},
        resumeExternalPlayback: () -> Unit = {},
        onStatusUpdate: (String) -> Unit = {},
    ): DacUnlockOutcome
}

interface AudioRoutingPort {
    fun currentOutputDevice(): ActiveOutputDevice
    fun observeActiveOutputDevice(): kotlinx.coroutines.flow.Flow<ActiveOutputDevice>
    fun currentMediaVolume(): VolumeTelemetry
    fun observeMediaVolume(): kotlinx.coroutines.flow.Flow<VolumeTelemetry>
}

interface PeqPresetStorePort {
    fun loadPreferences(): UserPreferencesSnapshot
    fun loadBuiltInCatalog(): List<SavedPeqPreset>
    fun saveState(
        activePresetId: String,
        peqEnabled: Boolean,
        globalMixEnabled: Boolean,
        digitalCeilingDb: Double,
        notificationControlsEnabled: Boolean,
        autoSwitchByDevice: Boolean,
        autoUnlockUsbOnPlug: Boolean,
        btAacHeadroomEnabled: Boolean,
        dacTargetGainDb: Float,
        macroTiltDbPerOct: Float,
        macroBassShelfDb: Float,
        dacVrmsOverride: Float,
        iemSensitivityDbPerVrms: Float,
        themeMode: AppThemeMode,
    )
    fun saveDeviceProfileBinding(deviceKey: String, presetId: String)
    fun clearDeviceProfileBinding(deviceKey: String)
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
