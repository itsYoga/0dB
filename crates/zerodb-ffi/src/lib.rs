//! C-ABI & Android JNI FFI bridge for `0dB`.
//! Exposes real-time safe DSP processing and full PlaybackPipeline handles to Android (JNI/NDK)
//! and macOS/iOS (Swift/CoreAudio).

#[cfg(target_os = "android")]
mod android_jni;

use std::ffi::CStr;
use std::os::raw::c_char;
use std::slice;

use zerodb_core::PlaybackPipeline;
use zerodb_dsp::{
    parse_parametric_eq_txt, AntiBlastGuard, FilterType, PeqBandParams, PeqEngine, SafetyConfig,
};

pub struct ZeroDbDspHandle {
    peq: PeqEngine,
    safety: AntiBlastGuard,
}

pub struct ZeroDbPlayerHandle {
    pipeline: PlaybackPipeline,
}

#[repr(C)]
#[derive(Debug, Clone, Copy)]
pub enum ZeroDbFilterType {
    Peak = 0,
    LowShelf = 1,
    HighShelf = 2,
    LowPass = 3,
    HighPass = 4,
}

impl From<ZeroDbFilterType> for FilterType {
    fn from(value: ZeroDbFilterType) -> Self {
        match value {
            ZeroDbFilterType::Peak => FilterType::Peak,
            ZeroDbFilterType::LowShelf => FilterType::LowShelf,
            ZeroDbFilterType::HighShelf => FilterType::HighShelf,
            ZeroDbFilterType::LowPass => FilterType::LowPass,
            ZeroDbFilterType::HighPass => FilterType::HighPass,
        }
    }
}

#[repr(C)]
#[derive(Debug, Clone, Copy)]
pub struct ZeroDbPeqBand {
    pub enabled: bool,
    pub filter_type: ZeroDbFilterType,
    pub freq_hz: f64,
    pub q: f64,
    pub gain_db: f64,
}

// ============================================================================
// Standalone DSP C-ABI (ideal for CoreAudio IOProc / Oboe callbacks)
// ============================================================================

#[no_mangle]
pub extern "C" fn zerodb_dsp_create(
    sample_rate: f64,
    fade_in_ms: f64,
    digital_ceiling_db: f64,
) -> *mut ZeroDbDspHandle {
    let handle = Box::new(ZeroDbDspHandle {
        peq: PeqEngine::new(sample_rate),
        safety: AntiBlastGuard::new(
            sample_rate,
            SafetyConfig {
                fade_in_ms,
                digital_ceiling_db,
            },
        ),
    });
    Box::into_raw(handle)
}

/// # Safety
/// `handle` must be a valid pointer returned by `zerodb_dsp_create` and not previously freed.
#[no_mangle]
pub unsafe extern "C" fn zerodb_dsp_destroy(handle: *mut ZeroDbDspHandle) {
    if !handle.is_null() {
        drop(Box::from_raw(handle));
    }
}

/// # Safety
/// `handle` must be a valid pointer returned by `zerodb_dsp_create`.
#[no_mangle]
pub unsafe extern "C" fn zerodb_dsp_set_sample_rate(
    handle: *mut ZeroDbDspHandle,
    sample_rate: f64,
) {
    if let Some(h) = handle.as_mut() {
        h.peq.set_sample_rate(sample_rate);
        h.safety.set_sample_rate(sample_rate);
    }
}

/// # Safety
/// `handle` must be a valid pointer returned by `zerodb_dsp_create`.
#[no_mangle]
pub unsafe extern "C" fn zerodb_dsp_set_bypass(handle: *mut ZeroDbDspHandle, bypass: bool) {
    if let Some(h) = handle.as_mut() {
        h.peq.set_bypass(bypass);
    }
}

/// # Safety
/// `handle` must be valid, and `bands` must point to `count` valid `ZeroDbPeqBand` elements.
#[no_mangle]
pub unsafe extern "C" fn zerodb_dsp_set_bands(
    handle: *mut ZeroDbDspHandle,
    bands: *const ZeroDbPeqBand,
    count: usize,
) {
    let Some(h) = handle.as_mut() else { return };
    if bands.is_null() || count == 0 {
        h.peq.set_bands(&[]);
        return;
    }
    let slice = slice::from_raw_parts(bands, count);
    let converted: Vec<PeqBandParams> = slice
        .iter()
        .map(|b| PeqBandParams {
            enabled: b.enabled,
            filter_type: b.filter_type.into(),
            freq_hz: b.freq_hz,
            q: b.q,
            gain_db: b.gain_db,
        })
        .collect();
    h.peq.set_bands(&converted);
}

/// # Safety
/// `handle` must be a valid pointer returned by `zerodb_dsp_create`.
#[no_mangle]
pub unsafe extern "C" fn zerodb_dsp_trigger_soft_fade_in(handle: *mut ZeroDbDspHandle) {
    if let Some(h) = handle.as_mut() {
        h.safety.trigger_soft_fade_in();
    }
}

/// # Safety
/// `handle` must be a valid pointer returned by `zerodb_dsp_create`.
#[no_mangle]
pub unsafe extern "C" fn zerodb_dsp_get_auto_preamp_db(handle: *const ZeroDbDspHandle) -> f64 {
    handle
        .as_ref()
        .map(|h| h.peq.summary().auto_preamp_db)
        .unwrap_or(0.0)
}

/// # Safety
/// `handle` must be a valid pointer returned by `zerodb_dsp_create`.
#[no_mangle]
pub unsafe extern "C" fn zerodb_dsp_get_clipped_samples(handle: *const ZeroDbDspHandle) -> u64 {
    handle
        .as_ref()
        .map(|h| h.safety.clipped_samples())
        .unwrap_or(0)
}

/// # Safety
/// `handle` must be valid, and `interleaved_stereo` must point to `frame_count * 2` floats.
#[no_mangle]
pub unsafe extern "C" fn zerodb_dsp_process_interleaved_f32(
    handle: *mut ZeroDbDspHandle,
    interleaved_stereo: *mut f32,
    frame_count: usize,
) {
    let Some(h) = handle.as_mut() else { return };
    if interleaved_stereo.is_null() || frame_count == 0 {
        return;
    }
    let samples = slice::from_raw_parts_mut(interleaved_stereo, frame_count * 2);
    for chunk in samples.chunks_exact_mut(2) {
        let (l, r) = h.peq.process_stereo(chunk[0] as f64, chunk[1] as f64);
        let (l, r) = h.safety.process_stereo(l, r);
        chunk[0] = l as f32;
        chunk[1] = r as f32;
    }
}

// ============================================================================
// Full File Playback Pipeline C-ABI (Symphonia + Rubato + PEQ + Anti-Blast)
// ============================================================================

/// # Safety
/// `path_utf8` must be a valid null-terminated UTF-8 C string.
#[no_mangle]
pub unsafe extern "C" fn zerodb_player_open(
    path_utf8: *const c_char,
    output_sample_rate: u32,
    digital_ceiling_db: f64,
) -> *mut ZeroDbPlayerHandle {
    if path_utf8.is_null() {
        return std::ptr::null_mut();
    }
    let Ok(path_str) = CStr::from_ptr(path_utf8).to_str() else {
        return std::ptr::null_mut();
    };
    let cfg = SafetyConfig {
        fade_in_ms: 400.0,
        digital_ceiling_db,
    };
    match PlaybackPipeline::open(path_str, output_sample_rate, cfg) {
        Ok(pipeline) => Box::into_raw(Box::new(ZeroDbPlayerHandle { pipeline })),
        Err(_) => std::ptr::null_mut(),
    }
}

/// # Safety
/// `handle` must be a valid pointer returned by `zerodb_player_open`.
#[no_mangle]
pub unsafe extern "C" fn zerodb_player_destroy(handle: *mut ZeroDbPlayerHandle) {
    if !handle.is_null() {
        drop(Box::from_raw(handle));
    }
}

/// # Safety
/// `handle` and `autoeq_txt_utf8` must be valid pointers.
#[no_mangle]
pub unsafe extern "C" fn zerodb_player_apply_autoeq_txt(
    handle: *mut ZeroDbPlayerHandle,
    autoeq_txt_utf8: *const c_char,
) -> f64 {
    let Some(h) = handle.as_mut() else { return 0.0 };
    if autoeq_txt_utf8.is_null() {
        return 0.0;
    }
    let Ok(txt) = CStr::from_ptr(autoeq_txt_utf8).to_str() else {
        return 0.0;
    };
    let parsed = parse_parametric_eq_txt(txt);
    h.pipeline.set_peq_bands(&parsed.bands);
    h.pipeline.peq_summary().auto_preamp_db
}

/// # Safety
/// `handle` must be valid and `out_f32` must have capacity for `frame_count * 2` floats.
#[no_mangle]
pub unsafe extern "C" fn zerodb_player_render_f32(
    handle: *mut ZeroDbPlayerHandle,
    out_f32: *mut f32,
    frame_count: usize,
) -> usize {
    let Some(h) = handle.as_mut() else { return 0 };
    if out_f32.is_null() || frame_count == 0 {
        return 0;
    }
    let slice = slice::from_raw_parts_mut(out_f32, frame_count * 2);
    h.pipeline.render_interleaved_f32(slice).unwrap_or(0)
}
