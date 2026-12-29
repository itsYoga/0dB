package com.zerodb.audio.audio

/**
 * JNI bridge to the Rust `zerodb-ffi` shared library (`libzerodb_ffi.so`).
 */
object ZeroDbNative {
    @Volatile
    var isLoaded: Boolean = false
        private set

    init {
        isLoaded = try {
            System.loadLibrary("zerodb_ffi")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    external fun nativeOpenPlayer(
        path: String,
        outputSampleRate: Int,
        digitalCeilingDb: Double,
    ): Long

    external fun nativeClosePlayer(handle: Long)

    external fun nativeGetTrackSampleRate(handle: Long): Int

    external fun nativeApplyAutoEqTxt(handle: Long, eqTxt: String): Double

    external fun nativeSetPeqBypass(handle: Long, bypass: Boolean)

    external fun nativeTriggerSoftFadeIn(handle: Long)

    /**
     * Renders up to `outBuffer.size / 2` stereo frames into `outBuffer`.
     * Returns stereo frame count rendered (0 = EOF).
     */
    external fun nativeRenderF32(handle: Long, outBuffer: FloatArray): Int

    external fun nativeSeekSeconds(handle: Long, seconds: Double)

    external fun nativeGetPositionSeconds(handle: Long): Double

    external fun nativeGetDurationSeconds(handle: Long): Double

    external fun nativeGetPeakDbL(handle: Long): Double

    external fun nativeGetPeakDbR(handle: Long): Double

    external fun nativeGetClippedSamples(handle: Long): Long

    /**
     * Pure-Rust Linux `usbfs` USB DAC 0 dB unlock:
     * direct 0x20 attempt with readback -> reverse-order detach all interfaces ->
     * claim AudioControl ONLY -> unmute + SET_CUR 0x0000 + readback -> release ->
     * USBDEVFS_CONNECT AudioControl & non-audio (HID) interfaces.
     * Never calls USBDEVFS_RESET so Android does not drop the USB DAC off the bus.
     */
    external fun nativeUnlockUsbDacZeroDb(
        fd: Int,
        acInterface: Int,
        featureUnitId: Int,
        uacVersion: Int,
        targetQ88: Int,
        allInterfaces: IntArray,
        nonAudioInterfaces: IntArray,
    ): String
}
