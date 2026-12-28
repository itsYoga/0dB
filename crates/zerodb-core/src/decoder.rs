//! Lossless & lossy audio file decoder powered by pure-Rust `Symphonia` (MPL-2.0).
//! Supports FLAC, WAV/PCM, ALAC, AAC, MP3, Ogg/Vorbis, decoding directly into f64 stereo frames.

use std::fmt;
use std::fs::File;
use std::path::Path;

use symphonia::core::audio::SampleBuffer;
use symphonia::core::codecs::{Decoder, DecoderOptions, CODEC_TYPE_NULL};
use symphonia::core::errors::Error as SymphoniaError;
use symphonia::core::formats::{FormatOptions, FormatReader, SeekMode, SeekTo};
use symphonia::core::io::MediaSourceStream;
use symphonia::core::meta::MetadataOptions;
use symphonia::core::probe::Hint;
use symphonia::core::units::Time;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct TrackInfo {
    pub sample_rate: u32,
    pub channels: u16,
    pub bits_per_sample: Option<u32>,
    pub total_frames: Option<u64>,
}

#[derive(Debug)]
pub enum DecodeError {
    Io(std::io::Error),
    UnsupportedFormat(String),
    NoAudioTrack,
    CodecError(String),
}

impl fmt::Display for DecodeError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            DecodeError::Io(e) => write!(f, "I/O error: {e}"),
            DecodeError::UnsupportedFormat(s) => write!(f, "unsupported format: {s}"),
            DecodeError::NoAudioTrack => write!(f, "no decodable audio track found"),
            DecodeError::CodecError(s) => write!(f, "codec error: {s}"),
        }
    }
}

impl std::error::Error for DecodeError {}

impl From<std::io::Error> for DecodeError {
    fn from(e: std::io::Error) -> Self {
        DecodeError::Io(e)
    }
}

pub struct AudioFileDecoder {
    format: Box<dyn FormatReader>,
    decoder: Box<dyn Decoder>,
    track_id: u32,
    info: TrackInfo,
    sample_buf: Option<SampleBuffer<f64>>,
    eof: bool,
}

impl AudioFileDecoder {
    pub fn open<P: AsRef<Path>>(path: P) -> Result<Self, DecodeError> {
        let path_ref = path.as_ref();
        let file = File::open(path_ref)?;
        let mss = MediaSourceStream::new(Box::new(file), Default::default());

        let mut hint = Hint::new();
        if let Some(ext) = path_ref.extension().and_then(|e| e.to_str()) {
            hint.with_extension(ext);
        }

        let probed = symphonia::default::get_probe()
            .format(
                &hint,
                mss,
                &FormatOptions {
                    enable_gapless: true,
                    ..Default::default()
                },
                &MetadataOptions::default(),
            )
            .map_err(|e| DecodeError::UnsupportedFormat(e.to_string()))?;

        let format = probed.format;
        let track = format
            .tracks()
            .iter()
            .find(|t| t.codec_params.codec != CODEC_TYPE_NULL)
            .ok_or(DecodeError::NoAudioTrack)?;

        let track_id = track.id;
        let sample_rate = track.codec_params.sample_rate.unwrap_or(44_100);
        let channels = track
            .codec_params
            .channels
            .map(|c| c.count() as u16)
            .unwrap_or(2);
        let bits_per_sample = track.codec_params.bits_per_sample;
        let total_frames = track.codec_params.n_frames;

        let decoder = symphonia::default::get_codecs()
            .make(&track.codec_params, &DecoderOptions::default())
            .map_err(|e| DecodeError::CodecError(e.to_string()))?;

        Ok(Self {
            format,
            decoder,
            track_id,
            info: TrackInfo {
                sample_rate,
                channels,
                bits_per_sample,
                total_frames,
            },
            sample_buf: None,
            eof: false,
        })
    }

    pub fn info(&self) -> &TrackInfo {
        &self.info
    }

    pub fn is_eof(&self) -> bool {
        self.eof
    }

    pub fn seek_seconds(&mut self, seconds: f64) -> Result<(), DecodeError> {
        let secs = seconds.max(0.0);
        let whole = secs.trunc() as u64;
        let frac = secs - (whole as f64);
        self.format
            .seek(
                SeekMode::Accurate,
                SeekTo::Time {
                    time: Time::new(whole, frac),
                    track_id: Some(self.track_id),
                },
            )
            .map_err(|e| DecodeError::CodecError(e.to_string()))?;
        self.decoder.reset();
        self.eof = false;
        Ok(())
    }

    /// Decodes the next packet and appends interleaved stereo `[L, R, L, R, ...]` f64 samples into `out_stereo`.
    /// Returns the number of stereo frames decoded (`0` indicates EOF).
    pub fn decode_next_packet_stereo(&mut self, out_stereo: &mut Vec<f64>) -> Result<usize, DecodeError> {
        if self.eof {
            return Ok(0);
        }

        loop {
            let packet = match self.format.next_packet() {
                Ok(p) => p,
                Err(SymphoniaError::IoError(ref e))
                    if e.kind() == std::io::ErrorKind::UnexpectedEof =>
                {
                    self.eof = true;
                    return Ok(0);
                }
                Err(SymphoniaError::ResetRequired) => {
                    self.decoder.reset();
                    continue;
                }
                Err(e) => return Err(DecodeError::CodecError(e.to_string())),
            };

            if packet.track_id() != self.track_id {
                continue;
            }

            let decoded = match self.decoder.decode(&packet) {
                Ok(d) => d,
                Err(SymphoniaError::DecodeError(_)) => continue, // Skip corrupted packet
                Err(e) => return Err(DecodeError::CodecError(e.to_string())),
            };

            let spec = *decoded.spec();
            let ch_count = spec.channels.count().max(1);
            let capacity = decoded.capacity() as u64;

            let buf = self
                .sample_buf
                .get_or_insert_with(|| SampleBuffer::<f64>::new(capacity, spec));
            if (buf.capacity() as u64) < capacity {
                *buf = SampleBuffer::<f64>::new(capacity, spec);
            }
            buf.copy_interleaved_ref(decoded);

            let samples = buf.samples();
            let frames = samples.len() / ch_count;
            out_stereo.reserve(frames * 2);

            match ch_count {
                1 => {
                    for &mono in samples {
                        out_stereo.push(mono);
                        out_stereo.push(mono);
                    }
                }
                2 => {
                    out_stereo.extend_from_slice(samples);
                }
                n => {
                    // Take front L/R channels
                    for frame in samples.chunks_exact(n) {
                        out_stereo.push(frame[0]);
                        out_stereo.push(frame[1]);
                    }
                }
            }

            return Ok(frames);
        }
    }
}
