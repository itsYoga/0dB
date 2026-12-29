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
// Pure-Rust Linux `usbfs` USB DAC 0 dB Hardware Volume Unlock
// Exact non-destructive sequence (zero USBDEVFS_RESET bus drop):
//   1. Try Direct Device-recipient (0x20/0xA0) with GET_CUR readback verification
//   2. USBDEVFS_DISCONNECT ALL interfaces in reverse order (N-1 -> 0: HID, Streaming, Control)
//   3. USBDEVFS_CLAIMINTERFACE on AudioControl interface ONLY (0)
//   4. Read GET_CUR (before), clear Master Mute (0x0100, best-effort),
//      write SET_CUR 0x0000 to Left (0x0201) & Right (0x0202) (or Master 0x0200 fallback),
//      read GET_CUR (after) to verify actual hardware gain change
//   5. USBDEVFS_RELEASEINTERFACE on AudioControl interface (0)
//   6. USBDEVFS_CONNECT on AudioControl (0 -> snd-usb-audio rebuilds full ALSA card)
//      AND all non-audio interfaces (e.g., HID 3, 4 for inline buttons & jack detect)
// ============================================================================

#[repr(C)]
struct UsbDevFsIoctl {
    ifno: i32,
    ioctl_code: i32,
    data: *mut std::ffi::c_void,
}

#[repr(C)]
struct UsbDevFsCtrlTransfer {
    b_request_type: u8,
    b_request: u8,
    w_value: u16,
    w_index: u16,
    w_length: u16,
    timeout: u32,
    data: *mut std::ffi::c_void,
}

extern "C" {
    fn ioctl(fd: i32, request: i32, ...) -> i32;
}

const USBDEVFS_CONTROL: i32 = ((3u32 << 30)
    | ((std::mem::size_of::<UsbDevFsCtrlTransfer>() as u32) << 16)
    | (0x55u32 << 8)
    | 0u32) as i32;
const USBDEVFS_CLAIMINTERFACE: i32 = ((2u32 << 30) | (4u32 << 16) | (0x55u32 << 8) | 15u32) as i32;
const USBDEVFS_RELEASEINTERFACE: i32 = ((2u32 << 30) | (4u32 << 16) | (0x55u32 << 8) | 16u32) as i32;
const USBDEVFS_IOCTL: i32 = ((3u32 << 30)
    | ((std::mem::size_of::<UsbDevFsIoctl>() as u32) << 16)
    | (0x55u32 << 8)
    | 18u32) as i32;
const USBDEVFS_DISCONNECT: i32 = ((0x55u32 << 8) | 22u32) as i32;
const USBDEVFS_CONNECT: i32 = ((0x55u32 << 8) | 23u32) as i32;

fn last_neg_errno() -> i32 {
    -std::io::Error::last_os_error().raw_os_error().unwrap_or(1)
}

fn usbfs_driver_ioctl(fd: i32, ifno: i32, code: i32) -> i32 {
    let mut cmd = UsbDevFsIoctl {
        ifno,
        ioctl_code: code,
        data: std::ptr::null_mut(),
    };
    let rc = unsafe { ioctl(fd, USBDEVFS_IOCTL, &mut cmd as *mut UsbDevFsIoctl) };
    if rc >= 0 { rc } else { last_neg_errno() }
}

fn usbfs_ctrl(
    fd: i32,
    req_type: u8,
    req: u8,
    w_value: u16,
    w_index: u16,
    data: &mut [u8],
) -> i32 {
    let mut ctrl = UsbDevFsCtrlTransfer {
        b_request_type: req_type,
        b_request: req,
        w_value,
        w_index,
        w_length: data.len() as u16,
        timeout: 500,
        data: data.as_mut_ptr() as *mut std::ffi::c_void,
    };
    let rc = unsafe { ioctl(fd, USBDEVFS_CONTROL, &mut ctrl as *mut UsbDevFsCtrlTransfer) };
    if rc >= 0 { rc } else { last_neg_errno() }
}

fn read_uac_vol_raw(fd: i32, req_in: u8, get_cur_req: u8, w_index: u16) -> Option<i16> {
    let mut buf = [0u8; 2];
    if usbfs_ctrl(fd, req_in, get_cur_req, 0x0201, w_index, &mut buf) == 2 {
        return Some(i16::from_le_bytes(buf));
    }
    if usbfs_ctrl(fd, req_in, get_cur_req, 0x0200, w_index, &mut buf) == 2 {
        return Some(i16::from_le_bytes(buf));
    }
    None
}

fn format_q88_db(raw: i16) -> String {
    format!("{:.1} dB", (raw as f32) / 256.0)
}

/// Executes the complete pure-usbfs reverse-detach -> claim-control -> unmute + SET_CUR -> release -> connect sequence.
/// `target_q88` is signed 8.8 fixed-point dB (e.g., 0 = 0.0 dB, -1536 = -6.0 dB, -5120 = -20.0 dB).
/// Returns a diagnostic string starting with `"OK:"` on success or `"ERR:"` on failure.
#[no_mangle]
pub extern "system" fn Java_com_zerodb_audio_audio_ZeroDbNative_nativeUnlockUsbDacZeroDb<'local>(
    env: JNIEnv<'local>,
    _class: JClass<'local>,
    fd: jint,
    ac_interface: jint,
    feature_unit_id: jint,
    uac_version: jint,
    target_q88: jint,
    all_interfaces: jni::objects::JIntArray<'local>,
    non_audio_interfaces: jni::objects::JIntArray<'local>,
) -> jni::objects::JString<'local> {
    let make_jstr = |msg: String| {
        env.new_string(msg)
            .unwrap_or_else(|_| env.new_string("ERR:jni").unwrap())
    };

    if fd < 0 || ac_interface < 0 || feature_unit_id < 0 {
        return make_jstr("ERR:invalid_args".to_string());
    }

    let read_int_array = |arr: &jni::objects::JIntArray<'local>| -> Vec<i32> {
        let len = env.get_array_length(arr).unwrap_or(0).max(0) as usize;
        let mut out = vec![0i32; len];
        if len > 0 {
            let _ = env.get_int_array_region(arr, 0, &mut out);
        }
        out
    };

    let mut all_ifaces = read_int_array(&all_interfaces);
    if !all_ifaces.contains(&ac_interface) {
        all_ifaces.push(ac_interface);
    }
    // Reverse order (e.g., 4 -> 3 -> 2 -> 1 -> 0) so HID & AudioStreaming detach before AudioControl
    all_ifaces.sort_unstable_by(|a, b| b.cmp(a));
    all_ifaces.dedup();

    let mut non_audio_ifaces = read_int_array(&non_audio_interfaces);
    non_audio_ifaces.sort_unstable();
    non_audio_ifaces.dedup();

    let w_index = (((feature_unit_id as u16) << 8) | ((ac_interface as u16) & 0xFF)) as u16;
    let get_cur_req: u8 = if uac_version >= 2 { 0x01 } else { 0x81 };
    let target_i16: i16 = target_q88.clamp(-15360, 0) as i16;
    let target_bytes: [u8; 2] = target_i16.to_le_bytes();

    // Step 1: Try direct Device-recipient (0x20/0xA0) WITHOUT detaching kernel driver (zero dropout).
    // Only accept if readback confirms the DAC actually accepted target gain within 1 dB step.
    let before_direct = read_uac_vol_raw(fd, 0xA0, get_cur_req, w_index);
    let mut p_dl = target_bytes;
    let mut p_dr = target_bytes;
    let d1 = usbfs_ctrl(fd, 0x20, 0x01, 0x0201, w_index, &mut p_dl);
    let d2 = usbfs_ctrl(fd, 0x20, 0x01, 0x0202, w_index, &mut p_dr);
    if d1 == 2 && d2 == 2 {
        if let Some(after_direct) = read_uac_vol_raw(fd, 0xA0, get_cur_req, w_index) {
            if (after_direct as i32 - target_i16 as i32).abs() <= 256 {
                let change = match before_direct {
                    Some(b) => format!("{} -> {}", format_q88_db(b), format_q88_db(after_direct)),
                    None => format_q88_db(after_direct),
                };
                return make_jstr(format!("OK:{change} applied (direct · zero dropout)"));
            }
        }
    }

    // Step 2: Detach kernel drivers from ALL interfaces in reverse order (HID + Streaming -> Control)
    let mut detach_log = String::new();
    for &ifno in &all_ifaces {
        let rc = usbfs_driver_ioctl(fd, ifno, USBDEVFS_DISCONNECT);
        detach_log.push_str(&format!("d{ifno}={rc} "));
    }

    // Step 3: Claim ONLY the AudioControl interface (IF#0)
    let mut ac_u32 = ac_interface as u32;
    let claim_rc = unsafe { ioctl(fd, USBDEVFS_CLAIMINTERFACE, &mut ac_u32 as *mut u32) };
    let claim_status = if claim_rc >= 0 { 0 } else { last_neg_errno() };

    let mut before_raw: Option<i16> = None;
    let mut after_raw: Option<i16> = None;
    let mut w_left = -99;
    let mut w_right = -99;
    let mut w_master = -99;

    if claim_status == 0 {
        before_raw = read_uac_vol_raw(fd, 0xA1, get_cur_req, w_index);

        // Best-effort clear Master Mute (FU_MUTE_CONTROL = 0x01, ch 0 = 0x00)
        let mut unmute = [0x00u8];
        let _ = usbfs_ctrl(fd, 0x21, 0x01, 0x0100, w_index, &mut unmute);

        let mut p_l = target_bytes;
        let mut p_r = target_bytes;
        w_left = usbfs_ctrl(fd, 0x21, 0x01, 0x0201, w_index, &mut p_l);
        w_right = usbfs_ctrl(fd, 0x21, 0x01, 0x0202, w_index, &mut p_r);
        if w_left < 0 && w_right < 0 {
            let mut p_m = target_bytes;
            w_master = usbfs_ctrl(fd, 0x21, 0x01, 0x0200, w_index, &mut p_m);
        }

        after_raw = read_uac_vol_raw(fd, 0xA1, get_cur_req, w_index);

        // Step 4: Release ONLY the AudioControl interface (IF#0)
        unsafe { ioctl(fd, USBDEVFS_RELEASEINTERFACE, &mut ac_u32 as *mut u32) };
    }

    // Step 5: Re-attach `snd-usb-audio` to AudioControl (IF#0 -> probes & claims IF#1 & IF#2)
    // AND re-attach `usbhid` to any non-audio interfaces (e.g., IF#3, IF#4) — ZERO USBDEVFS_RESET.
    let conn_rc = usbfs_driver_ioctl(fd, ac_interface, USBDEVFS_CONNECT);
    for &ifno in &non_audio_ifaces {
        if ifno != ac_interface {
            let _ = usbfs_driver_ioctl(fd, ifno, USBDEVFS_CONNECT);
        }
    }

    let wrote_ok = (w_left == 2 && w_right == 2) || w_master == 2;
    if wrote_ok {
        let gain_str = match (before_raw, after_raw) {
            (Some(b), Some(a)) => format!("{} -> {}", format_q88_db(b), format_q88_db(a)),
            (None, Some(a)) => format_q88_db(a),
            _ => format_q88_db(target_i16),
        };
        let status = if conn_rc >= 0 {
            format!("OK:{gain_str} applied · driver restored")
        } else {
            format!("OK:{gain_str} written · rebind err={conn_rc} ({detach_log}c={claim_status})")
        };
        make_jstr(status)
    } else {
        make_jstr(format!(
            "ERR:write failed (L={w_left} R={w_right} M={w_master} c={claim_status} conn={conn_rc} {detach_log})"
        ))
    }
}
