//! Android JNI bindings for `com.zerodb.audio.audio.ZeroDbNative`.

use jni::objects::{JClass, JFloatArray, JString};
use jni::sys::{jboolean, jdouble, jint, jlong};
use jni::JNIEnv;

use zerodb_core::PlaybackPipeline;
use zerodb_dsp::{parse_parametric_eq_txt, SafetyConfig};

use crate::ZeroDbPlayerHandle;

#[no_mangle]
pub extern "system" fn Java_com_zerodb_audio_audio_ZeroDbNative_nativeOpenPlayer(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
    output_sample_rate: jint,
    digital_ceiling_db: jdouble,
) -> jlong {
    let Ok(path_str): Result<String, _> = env.get_string(&path).map(Into::into) else {
        return 0;
    };
    let cfg = SafetyConfig {
        fade_in_ms: 400.0,
        digital_ceiling_db,
    };
    match PlaybackPipeline::open(path_str, output_sample_rate.max(0) as u32, cfg) {
        Ok(pipeline) => Box::into_raw(Box::new(ZeroDbPlayerHandle { pipeline })) as jlong,
        Err(_) => 0,
    }
}

#[no_mangle]
pub extern "system" fn Java_com_zerodb_audio_audio_ZeroDbNative_nativeClosePlayer(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle != 0 {
        unsafe {
            drop(Box::from_raw(handle as *mut ZeroDbPlayerHandle));
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_zerodb_audio_audio_ZeroDbNative_nativeGetTrackSampleRate(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jint {
    if handle == 0 {
        return 0;
    }
    let h = unsafe { &*(handle as *const ZeroDbPlayerHandle) };
    h.pipeline.track_info().sample_rate as jint
}

#[no_mangle]
pub extern "system" fn Java_com_zerodb_audio_audio_ZeroDbNative_nativeApplyAutoEqTxt(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    eq_txt: JString,
) -> jdouble {
    if handle == 0 {
        return 0.0;
    }
    let Ok(txt): Result<String, _> = env.get_string(&eq_txt).map(Into::into) else {
        return 0.0;
    };
    let h = unsafe { &mut *(handle as *mut ZeroDbPlayerHandle) };
    let parsed = parse_parametric_eq_txt(&txt);
    h.pipeline.set_peq_bands(&parsed.bands);
    h.pipeline.peq_summary().auto_preamp_db
}

#[no_mangle]
pub extern "system" fn Java_com_zerodb_audio_audio_ZeroDbNative_nativeSetPeqBypass(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    bypass: jboolean,
) {
    if handle == 0 {
        return;
    }
    let h = unsafe { &mut *(handle as *mut ZeroDbPlayerHandle) };
    h.pipeline.set_peq_bypass(bypass != 0);
}

#[no_mangle]
pub extern "system" fn Java_com_zerodb_audio_audio_ZeroDbNative_nativeTriggerSoftFadeIn(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle == 0 {
        return;
    }
    let h = unsafe { &mut *(handle as *mut ZeroDbPlayerHandle) };
    h.pipeline.trigger_soft_fade_in();
}

#[no_mangle]
pub extern "system" fn Java_com_zerodb_audio_audio_ZeroDbNative_nativeRenderF32(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
    out_buffer: JFloatArray,
) -> jint {
    if handle == 0 {
        return 0;
    }
    let Ok(len) = env.get_array_length(&out_buffer) else {
        return 0;
    };
    if len <= 0 {
        return 0;
    }
    let mut tmp = vec![0.0f32; len as usize];
    let h = unsafe { &mut *(handle as *mut ZeroDbPlayerHandle) };
    let frames = h.pipeline.render_interleaved_f32(&mut tmp).unwrap_or(0);
    if frames > 0 {
        let _ = env.set_float_array_region(&out_buffer, 0, &tmp[..frames * 2]);
    }
    frames as jint
}

#[no_mangle]
pub extern "system" fn Java_com_zerodb_audio_audio_ZeroDbNative_nativeSeekSeconds(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    seconds: jdouble,
) {
    if handle != 0 {
        let h = unsafe { &mut *(handle as *mut ZeroDbPlayerHandle) };
        let _ = h.pipeline.seek_seconds(seconds);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_zerodb_audio_audio_ZeroDbNative_nativeGetPositionSeconds(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jdouble {
    if handle == 0 {
        return 0.0;
    }
    let h = unsafe { &*(handle as *const ZeroDbPlayerHandle) };
    h.pipeline.position_seconds()
}

#[no_mangle]
pub extern "system" fn Java_com_zerodb_audio_audio_ZeroDbNative_nativeGetDurationSeconds(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jdouble {
    if handle == 0 {
        return 0.0;
    }
    let h = unsafe { &*(handle as *const ZeroDbPlayerHandle) };
    h.pipeline.duration_seconds()
}

#[no_mangle]
pub extern "system" fn Java_com_zerodb_audio_audio_ZeroDbNative_nativeGetPeakDbL(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jdouble {
    if handle == 0 {
        return -96.0;
    }
    let h = unsafe { &*(handle as *const ZeroDbPlayerHandle) };
    h.pipeline.peak_levels_db().0
}

#[no_mangle]
pub extern "system" fn Java_com_zerodb_audio_audio_ZeroDbNative_nativeGetPeakDbR(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jdouble {
    if handle == 0 {
        return -96.0;
    }
    let h = unsafe { &*(handle as *const ZeroDbPlayerHandle) };
    h.pipeline.peak_levels_db().1
}

#[no_mangle]
pub extern "system" fn Java_com_zerodb_audio_audio_ZeroDbNative_nativeGetClippedSamples(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jlong {
    if handle == 0 {
        return 0;
    }
    let h = unsafe { &*(handle as *const ZeroDbPlayerHandle) };
    h.pipeline.clipped_samples() as jlong
}

// ============================================================================
// Linux usbfs Kernel Driver Re-Attach (`USBDEVFS_CONNECT`) & Fallback Reset
// Fixes silent Spotify/Tidal audio after Android `claimInterface(iface, true)`
// detaches `snd-usb-audio` to write 0 dB to USB DAC Feature Units.
// ============================================================================

#[repr(C)]
struct UsbDevFsIoctl {
    ifno: i32,
    ioctl_code: i32,
    data: *mut std::ffi::c_void,
}

extern "C" {
    // Android Bionic ioctl signature: int ioctl(int fd, int request, ...)
    fn ioctl(fd: i32, request: i32, ...) -> i32;
}

/// Calls Linux `USBDEVFS_IOCTL` with `USBDEVFS_CONNECT` (`_IO('U', 23) = 0x5517`)
/// to re-bind Android's `snd-usb-audio` kernel driver after `releaseInterface()`.
/// Returns `>= 0` on success, or `-errno` on failure.
#[no_mangle]
pub extern "system" fn Java_com_zerodb_audio_audio_ZeroDbNative_nativeReattachKernelDriver(
    _env: JNIEnv,
    _class: JClass,
    fd: jint,
    interface_number: jint,
) -> jint {
    if fd < 0 || interface_number < 0 {
        return -22; // -EINVAL
    }
    // _IOWR('U', 18, struct usbdevfs_ioctl)
    const USBDEVFS_IOCTL: i32 = ((3u32 << 30)
        | ((std::mem::size_of::<UsbDevFsIoctl>() as u32) << 16)
        | (0x55u32 << 8)
        | 18u32) as i32;
    // _IO('U', 23)
    const USBDEVFS_CONNECT: i32 = ((0x55u32 << 8) | 23u32) as i32;

    let mut cmd = UsbDevFsIoctl {
        ifno: interface_number,
        ioctl_code: USBDEVFS_CONNECT,
        data: std::ptr::null_mut(),
    };

    let rc = unsafe { ioctl(fd, USBDEVFS_IOCTL, &mut cmd as *mut UsbDevFsIoctl) };
    if rc >= 0 {
        rc
    } else {
        -std::io::Error::last_os_error().raw_os_error().unwrap_or(1)
    }
}

/// Calls Linux `USBDEVFS_RESET` (`_IO('U', 20) = 0x5514 = 21780`) as a fallback
/// when `USBDEVFS_CONNECT` is blocked or returns an error, forcing Linux USB core
/// to re-bind `snd-usb-audio` across Interfaces 0, 1, and 2.
/// Returns `0` on success, or `-errno` on failure.
#[no_mangle]
pub extern "system" fn Java_com_zerodb_audio_audio_ZeroDbNative_nativeResetUsbDevice(
    _env: JNIEnv,
    _class: JClass,
    fd: jint,
) -> jint {
    if fd < 0 {
        return -22; // -EINVAL
    }
    const USBDEVFS_RESET: i32 = ((0x55u32 << 8) | 20u32) as i32; // 21780
    let rc = unsafe { ioctl(fd, USBDEVFS_RESET, 0usize) };
    if rc >= 0 {
        0
    } else {
        -std::io::Error::last_os_error().raw_os_error().unwrap_or(1)
    }
}
