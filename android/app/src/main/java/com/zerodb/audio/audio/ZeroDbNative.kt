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
     * Re-attaches Linux kernel `snd-usb-audio` driver via `USBDEVFS_CONNECT` ioctl
     * so Spotify / Tidal / system audio resumes immediately after 0 dB register unlock.
     */
    external fun nativeReattachKernelDriver(fd: Int, interfaceNumber: Int): Int

    /**
     * Fallback Linux `USBDEVFS_RESET` (ioctl 21780) to force `snd-usb-audio` re-binding
     * if `USBDEVFS_CONNECT` returns an error on strict OEM kernels.
     */
    external fun nativeResetUsbDevice(fd: Int): Int
}
