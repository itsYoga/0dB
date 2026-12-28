//! High-precision f64 Sinc sample-rate converter powered by `rubato` (MIT / Apache-2.0).
//! Acts as a zero-overhead pass-through when `source_rate == target_rate`.

use rubato::{
    Resampler, SincFixedIn, SincInterpolationParameters, SincInterpolationType, WindowFunction,
};

const CHUNK_FRAMES: usize = 1024;

pub struct HqResampler {
    source_rate: u32,
    target_rate: u32,
    inner: Option<SincFixedIn<f64>>,
    in_left: Vec<f64>,
    in_right: Vec<f64>,
}

impl HqResampler {
    pub fn new(source_rate: u32, target_rate: u32) -> Result<Self, String> {
        if source_rate == target_rate {
            return Ok(Self {
                source_rate,
                target_rate,
                inner: None,
                in_left: Vec::new(),
                in_right: Vec::new(),
            });
        }

        let ratio = (target_rate as f64) / (source_rate as f64);
        let params = SincInterpolationParameters {
            sinc_len: 256,
            f_cutoff: 0.95,
            interpolation: SincInterpolationType::Linear,
            oversampling_factor: 256,
            window: WindowFunction::BlackmanHarris2,
        };

        let inner = SincFixedIn::<f64>::new(ratio, 2.0, params, CHUNK_FRAMES, 2)
            .map_err(|e| format!("rubato init error: {e}"))?;

        Ok(Self {
            source_rate,
            target_rate,
            inner: Some(inner),
            in_left: Vec::with_capacity(CHUNK_FRAMES * 2),
            in_right: Vec::with_capacity(CHUNK_FRAMES * 2),
        })
    }

    pub fn is_passthrough(&self) -> bool {
        self.inner.is_none()
    }

    pub fn source_rate(&self) -> u32 {
        self.source_rate
    }

    pub fn target_rate(&self) -> u32 {
        self.target_rate
    }

    /// Processes interleaved stereo f64 samples and appends resampled interleaved stereo f64 to `out_stereo`.
    pub fn process_interleaved(
        &mut self,
        input_stereo: &[f64],
        out_stereo: &mut Vec<f64>,
    ) -> Result<usize, String> {
        let Some(resampler) = self.inner.as_mut() else {
            out_stereo.extend_from_slice(input_stereo);
            return Ok(input_stereo.len() / 2);
        };

        for chunk in input_stereo.chunks_exact(2) {
            self.in_left.push(chunk[0]);
            self.in_right.push(chunk[1]);
        }

        let mut produced_frames = 0;
        while self.in_left.len() >= CHUNK_FRAMES {
            let chunk_l: Vec<f64> = self.in_left.drain(..CHUNK_FRAMES).collect();
            let chunk_r: Vec<f64> = self.in_right.drain(..CHUNK_FRAMES).collect();
            let waves_in = [chunk_l, chunk_r];

            let waves_out = resampler
                .process(&waves_in, None)
                .map_err(|e| format!("rubato process error: {e}"))?;

            let frames = waves_out[0].len();
            out_stereo.reserve(frames * 2);
            for i in 0..frames {
                out_stereo.push(waves_out[0][i]);
                out_stereo.push(waves_out[1][i]);
            }
            produced_frames += frames;
        }

        Ok(produced_frames)
    }

    pub fn reset(&mut self) {
        self.in_left.clear();
        self.in_right.clear();
        if let Some(resampler) = self.inner.as_mut() {
            resampler.reset();
        }
    }
}
