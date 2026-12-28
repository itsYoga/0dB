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
