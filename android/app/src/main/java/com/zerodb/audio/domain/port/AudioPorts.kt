package com.zerodb.audio.domain.port

import com.zerodb.audio.domain.model.DacDeviceInfo
import com.zerodb.audio.domain.model.DacUnlockOutcome
import com.zerodb.audio.domain.model.LiveAudioTelemetry
import com.zerodb.audio.domain.model.LoadedTrack
import com.zerodb.audio.domain.model.PlaybackPathState

/**
 * Dependency Inversion (DIP) ports for 0dB.
 * `ZeroDbViewModel` depends strictly on these interfaces so platform implementations
 * (AudioTrack vs. v2 Userspace UAC, Mock tests, etc.) are completely swappable.
 */

interface AudioEnginePort {
    fun startPlayback(
        filePath: String,
        digitalCeilingDb: Double,
        initialAutoEqTxt: String?,
        onError: (String) -> Unit,
    ): PlaybackPathState?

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
