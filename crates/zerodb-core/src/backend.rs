//! Cross-platform swappable `AudioBackend` trait boundary.
//!
//! Implementations:
//! - Phase 1 (Android MVP): `AndroidAudioTrackBackend` (Route A opportunistic bit-perfect + fallback)
//! - Phase 1 v2: `AndroidUsbDirectBackend` (Route B pure-Rust `usbfs` Userspace UAC1/UAC2)
//! - Phase 2 (macOS): `MacCoreAudioHalBackend` (CoreAudio HAL IOProc + DMG HogMode/SampleRate switching)
//! - Phase 3 (iOS): `IosAvAudioBackend`

use std::fmt;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum SampleFormat {
    I16,
    /// 3-byte signed little-endian packed PCM (`ENCODING_PCM_24BIT_PACKED` / UAC2).
    I24Packed,
    I32,
    F32,
}

impl SampleFormat {
    pub fn bytes_per_sample(self) -> usize {
        match self {
            SampleFormat::I16 => 2,
            SampleFormat::I24Packed => 3,
            SampleFormat::I32 | SampleFormat::F32 => 4,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct StreamConfig {
    pub sample_rate: u32,
    pub channels: u16,
    pub format: SampleFormat,
    pub exclusive_or_bit_perfect: bool,
    pub buffer_frames: u32,
}

#[derive(Debug, Clone, PartialEq)]
pub struct OutputStatus {
    pub actual_sample_rate: u32,
    pub actual_format: SampleFormat,
    pub is_bit_perfect_active: bool,
    pub is_hog_mode_active: bool,
    pub hardware_volume_db: Option<f32>,
    pub device_name: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum BackendError {
    DeviceNotFound,
    UnsupportedFormat,
    Unsupported,
    PermissionDenied(String),
    SandboxRestricted(String),
    PlatformError(String),
}

impl fmt::Display for BackendError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            BackendError::DeviceNotFound => write!(f, "audio output device not found"),
            BackendError::UnsupportedFormat => write!(f, "unsupported audio stream format"),
            BackendError::Unsupported => write!(f, "operation unsupported by current backend"),
            BackendError::PermissionDenied(msg) => write!(f, "permission denied: {msg}"),
            BackendError::SandboxRestricted(msg) => write!(f, "sandbox restricted: {msg}"),
            BackendError::PlatformError(msg) => write!(f, "platform audio error: {msg}"),
        }
    }
}

impl std::error::Error for BackendError {}

/// Real-time audio render callback signature: `(output_bytes, frame_count)`.
/// Implementations MUST guarantee zero heap allocation and lock-free execution inside this callback.
pub type RenderCallback = Box<dyn FnMut(&mut [u8], usize) + Send + 'static>;

pub trait AudioBackend: Send + Sync {
    fn probe_capabilities(&self) -> Result<Vec<StreamConfig>, BackendError>;

    fn open_stream(
        &mut self,
        config: StreamConfig,
        render_cb: RenderCallback,
    ) -> Result<OutputStatus, BackendError>;

    fn start(&mut self) -> Result<(), BackendError>;
    fn pause(&mut self) -> Result<(), BackendError>;
    fn stop_and_close(&mut self) -> Result<(), BackendError>;

    fn set_hardware_volume_db(&mut self, _db: f32) -> Result<(), BackendError> {
        Err(BackendError::Unsupported)
    }
}
