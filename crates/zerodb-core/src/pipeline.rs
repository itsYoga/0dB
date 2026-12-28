//! End-to-end 0dB audio playback pipeline:
//! AudioFileDecoder (Symphonia) -> HqResampler (Rubato) -> PeqEngine (f64 TPT SVF + Auto Preamp)
//! -> AntiBlastGuard (Soft Fade-In + Digital Ceiling) -> TpdfDither -> PCM output.

use std::path::Path;

use zerodb_dsp::{AntiBlastGuard, PeqBandParams, PeqEngine, PeqSummary, SafetyConfig, TpdfDither};

use crate::decoder::{AudioFileDecoder, DecodeError, TrackInfo};
use crate::resampler::HqResampler;

pub struct PlaybackPipeline {
    decoder: AudioFileDecoder,
    resampler: HqResampler,
    peq: PeqEngine,
    safety: AntiBlastGuard,
    dither: TpdfDither,
    output_sample_rate: u32,
    frames_rendered: u64,
    peak_left_linear: f64,
    peak_right_linear: f64,
    raw_scratch: Vec<f64>,
    resampled_queue: Vec<f64>,
    queue_cursor: usize,
}

impl PlaybackPipeline {
    pub fn open<P: AsRef<Path>>(
        path: P,
        output_sample_rate: u32,
        safety_config: SafetyConfig,
    ) -> Result<Self, DecodeError> {
        let decoder = AudioFileDecoder::open(path)?;
        let src_sr = decoder.info().sample_rate;
        let out_sr = if output_sample_rate == 0 {
            src_sr
        } else {
            output_sample_rate
        };

        let resampler = HqResampler::new(src_sr, out_sr)
            .map_err(DecodeError::CodecError)?;
        let peq = PeqEngine::new(out_sr as f64);
        let mut safety = AntiBlastGuard::new(out_sr as f64, safety_config);
        safety.trigger_soft_fade_in();

        Ok(Self {
            decoder,
            resampler,
            peq,
            safety,
            dither: TpdfDither::default(),
            output_sample_rate: out_sr,
            frames_rendered: 0,
            peak_left_linear: 0.0,
            peak_right_linear: 0.0,
            raw_scratch: Vec::with_capacity(8192),
            resampled_queue: Vec::with_capacity(16384),
            queue_cursor: 0,
        })
    }

    pub fn track_info(&self) -> &TrackInfo {
        self.decoder.info()
    }

    pub fn output_sample_rate(&self) -> u32 {
        self.output_sample_rate
    }

    pub fn is_resampling(&self) -> bool {
        !self.resampler.is_passthrough()
    }

    pub fn set_peq_bands(&mut self, bands: &[PeqBandParams]) {
        self.peq.set_bands(bands);
    }

    pub fn set_peq_bypass(&mut self, bypass: bool) {
        self.peq.set_bypass(bypass);
    }

    pub fn peq_summary(&self) -> PeqSummary {
        self.peq.summary()
    }

    pub fn set_digital_ceiling_db(&mut self, db: f64) {
        self.safety.set_digital_ceiling_db(db);
    }

    pub fn trigger_soft_fade_in(&mut self) {
        self.safety.trigger_soft_fade_in();
    }

    pub fn clipped_samples(&self) -> u64 {
        self.safety.clipped_samples()
    }

    pub fn position_seconds(&self) -> f64 {
        self.frames_rendered as f64 / (self.output_sample_rate.max(1) as f64)
    }

    pub fn duration_seconds(&self) -> f64 {
        match self.decoder.info().total_frames {
            Some(total) => total as f64 / (self.decoder.info().sample_rate.max(1) as f64),
            None => 0.0,
        }
    }

    /// Returns instantaneous peak levels in dBFS `(left_db, right_db)`, clamped to `[-96.0, 0.0]`.
    pub fn peak_levels_db(&self) -> (f64, f64) {
        let to_db = |lin: f64| -> f64 {
            if lin <= 1e-5 {
                -96.0
            } else {
                (20.0 * lin.log10()).clamp(-96.0, 0.0)
            }
        };
        (to_db(self.peak_left_linear), to_db(self.peak_right_linear))
    }

    pub fn seek_seconds(&mut self, seconds: f64) -> Result<(), DecodeError> {
        let clamped = seconds.max(0.0);
        self.decoder.seek_seconds(clamped)?;
        self.resampler.reset();
        self.peq.reset_states();
        self.safety.trigger_soft_fade_in();
        self.resampled_queue.clear();
        self.queue_cursor = 0;
        self.frames_rendered = (clamped * self.output_sample_rate as f64) as u64;
        Ok(())
    }

    fn ensure_frames(&mut self, needed_frames: usize) -> Result<(), DecodeError> {
        let needed_samples = needed_frames * 2;
        if self.queue_cursor > 8192 {
            self.resampled_queue.drain(..self.queue_cursor);
            self.queue_cursor = 0;
        }

        while (self.resampled_queue.len() - self.queue_cursor) < needed_samples
            && !self.decoder.is_eof()
        {
            self.raw_scratch.clear();
            let decoded_frames = self.decoder.decode_next_packet_stereo(&mut self.raw_scratch)?;
            if decoded_frames == 0 {
                break;
            }
            self.resampler
                .process_interleaved(&self.raw_scratch, &mut self.resampled_queue)
                .map_err(DecodeError::CodecError)?;
        }
        Ok(())
    }

    /// Renders up to `out_f32.len() / 2` stereo frames into `out_f32`.
    /// Returns the number of stereo frames written (`0` = EOF).
    pub fn render_interleaved_f32(&mut self, out_f32: &mut [f32]) -> Result<usize, DecodeError> {
        let max_frames = out_f32.len() / 2;
        self.ensure_frames(max_frames)?;

        let avail_frames = (self.resampled_queue.len() - self.queue_cursor) / 2;
        let frames = max_frames.min(avail_frames);

        let mut max_l = 0.0_f64;
        let mut max_r = 0.0_f64;

        for i in 0..frames {
            let l_in = self.resampled_queue[self.queue_cursor];
            let r_in = self.resampled_queue[self.queue_cursor + 1];
            self.queue_cursor += 2;

            let (l, r) = self.peq.process_stereo(l_in, r_in);
            let (l, r) = self.safety.process_stereo(l, r);

            let al = l.abs();
            let ar = r.abs();
            if al > max_l { max_l = al; }
            if ar > max_r { max_r = ar; }

            out_f32[i * 2] = l as f32;
            out_f32[i * 2 + 1] = r as f32;
        }
        self.frames_rendered = self.frames_rendered.saturating_add(frames as u64);
        // Smooth ballistic decay for visually calm studio peak meters
        self.peak_left_linear = max_l.max(self.peak_left_linear * 0.82);
        self.peak_right_linear = max_r.max(self.peak_right_linear * 0.82);
        Ok(frames)
    }

    /// Renders dithered 24-bit packed signed little-endian PCM (6 bytes per stereo frame).
    pub fn render_interleaved_i24_packed(&mut self, out_bytes: &mut [u8]) -> Result<usize, DecodeError> {
        let max_frames = out_bytes.len() / 6;
        self.ensure_frames(max_frames)?;

        let avail_frames = (self.resampled_queue.len() - self.queue_cursor) / 2;
        let frames = max_frames.min(avail_frames);

        for i in 0..frames {
            let l_in = self.resampled_queue[self.queue_cursor];
            let r_in = self.resampled_queue[self.queue_cursor + 1];
            self.queue_cursor += 2;

            let (l, r) = self.peq.process_stereo(l_in, r_in);
            let (l, r) = self.safety.process_stereo(l, r);

            let lb = self.dither.quantize_i24_le(l);
            let rb = self.dither.quantize_i24_le(r);
            let off = i * 6;
            out_bytes[off..off + 3].copy_from_slice(&lb);
            out_bytes[off + 3..off + 6].copy_from_slice(&rb);
        }
        Ok(frames)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::Write;
    use zerodb_dsp::FilterType;

    fn write_test_wav(path: &Path, sample_rate: u32, frames: usize) {
        let mut f = std::fs::File::create(path).unwrap();
        let data_bytes = (frames * 4) as u32;
        f.write_all(b"RIFF").unwrap();
        f.write_all(&(36 + data_bytes).to_le_bytes()).unwrap();
        f.write_all(b"WAVEfmt ").unwrap();
        f.write_all(&16u32.to_le_bytes()).unwrap();
        f.write_all(&1u16.to_le_bytes()).unwrap(); // PCM
        f.write_all(&2u16.to_le_bytes()).unwrap(); // Stereo
        f.write_all(&sample_rate.to_le_bytes()).unwrap();
        f.write_all(&(sample_rate * 4).to_le_bytes()).unwrap();
        f.write_all(&4u16.to_le_bytes()).unwrap();
        f.write_all(&16u16.to_le_bytes()).unwrap();
        f.write_all(b"data").unwrap();
        f.write_all(&data_bytes.to_le_bytes()).unwrap();

        for i in 0..frames {
            let t = i as f64 / sample_rate as f64;
            let s = ((2.0 * std::f64::consts::PI * 1000.0 * t).sin() * 16000.0) as i16;
            f.write_all(&s.to_le_bytes()).unwrap();
            f.write_all(&s.to_le_bytes()).unwrap();
        }
    }

    #[test]
    fn end_to_end_decode_resample_peq_and_dither() {
        let wav_path = std::env::temp_dir().join("zerodb_test_44k.wav");
        write_test_wav(&wav_path, 44_100, 4096);

        let mut pipe = PlaybackPipeline::open(&wav_path, 48_000, SafetyConfig::default()).unwrap();
        assert_eq!(pipe.track_info().sample_rate, 44_100);
        assert_eq!(pipe.output_sample_rate(), 48_000);
        assert!(pipe.is_resampling());

        pipe.set_peq_bands(&[PeqBandParams {
            enabled: true,
            filter_type: FilterType::Peak,
            freq_hz: 1_000.0,
            q: 1.4,
            gain_db: 3.0,
        }]);

        let mut buf = vec![0.0f32; 2048];
        let frames = pipe.render_interleaved_f32(&mut buf).unwrap();
        assert!(frames > 0);
        assert_eq!(pipe.clipped_samples(), 0);

        let _ = std::fs::remove_file(&wav_path);
    }
}
