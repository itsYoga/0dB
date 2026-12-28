//! Multi-band 64-bit Parametric EQ engine with automatic preamp calculation
//! (targeting 0 dBFS ceiling minus configurable Inter-Sample Peak headroom).

use crate::svf::{FilterType, TptSvf};

pub const MAX_PEQ_BANDS: usize = 32;
const AUTO_PREAMP_GRID_POINTS: usize = 1024;

#[derive(Debug, Clone, Copy, PartialEq)]
pub struct PeqBandParams {
    pub enabled: bool,
    pub filter_type: FilterType,
    pub freq_hz: f64,
    pub q: f64,
    pub gain_db: f64,
}

#[derive(Debug, Clone, Copy, PartialEq)]
pub struct PeqSummary {
    pub active_bands: usize,
    pub max_positive_gain_db: f64,
    pub auto_preamp_db: f64,
    pub isp_headroom_db: f64,
}

#[derive(Debug, Clone)]
pub struct PeqEngine {
    sample_rate: f64,
    bypass: bool,
    auto_preamp_enabled: bool,
    manual_preamp_db: f64,
    isp_headroom_db: f64,
    effective_preamp_linear: f64,
    bands: Vec<TptSvf>,
    band_params: Vec<PeqBandParams>,
}

impl PeqEngine {
    pub fn new(sample_rate: f64) -> Self {
        let mut engine = Self {
            sample_rate: sample_rate.max(8_000.0),
            bypass: false,
            auto_preamp_enabled: true,
            manual_preamp_db: 0.0,
            isp_headroom_db: 1.0, // Default 1.0 dB Inter-Sample Peak margin
            effective_preamp_linear: 1.0,
            bands: Vec::with_capacity(MAX_PEQ_BANDS),
            band_params: Vec::with_capacity(MAX_PEQ_BANDS),
        };
        engine.recalculate_preamp();
        engine
    }

    pub fn set_sample_rate(&mut self, sample_rate: f64) {
        self.sample_rate = sample_rate.max(8_000.0);
        for (svf, params) in self.bands.iter_mut().zip(self.band_params.iter()) {
            svf.update_params(
                params.enabled,
                params.filter_type,
                params.freq_hz,
                params.q,
                params.gain_db,
                self.sample_rate,
            );
        }
        self.recalculate_preamp();
    }

    pub fn set_bypass(&mut self, bypass: bool) {
        self.bypass = bypass;
    }

    pub fn set_auto_preamp(&mut self, enabled: bool, isp_headroom_db: f64) {
        self.auto_preamp_enabled = enabled;
        self.isp_headroom_db = isp_headroom_db.clamp(0.0, 6.0);
        self.recalculate_preamp();
    }

    pub fn set_manual_preamp_db(&mut self, db: f64) {
        self.manual_preamp_db = db.clamp(-30.0, 12.0);
        self.recalculate_preamp();
    }

    pub fn set_bands(&mut self, params: &[PeqBandParams]) {
        let count = params.len().min(MAX_PEQ_BANDS);
        self.band_params.clear();
        self.band_params.extend_from_slice(&params[..count]);

        // Reuse existing TptSvf instances where possible to preserve state & smooth transitions
        self.bands.truncate(count);
        for (idx, p) in self.band_params.iter().enumerate() {
            if let Some(existing) = self.bands.get_mut(idx) {
                existing.update_params(
                    p.enabled,
                    p.filter_type,
                    p.freq_hz,
                    p.q,
                    p.gain_db,
                    self.sample_rate,
                );
            } else {
                self.bands.push(TptSvf::new(
                    p.enabled,
                    p.filter_type,
                    p.freq_hz,
                    p.q,
                    p.gain_db,
                    self.sample_rate,
                ));
            }
        }
        self.recalculate_preamp();
    }

    pub fn reset_states(&mut self) {
        for band in &mut self.bands {
            band.reset_state();
        }
    }

    /// Evaluates composite PEQ magnitude response in dB at a given frequency.
    pub fn composite_magnitude_db(&self, freq_hz: f64) -> f64 {
        self.bands
            .iter()
            .map(|b| b.magnitude_db_at(freq_hz))
            .sum()
    }

    /// Computes summary metrics including worst-case positive gain across a 1024-pt log grid.
    pub fn summary(&self) -> PeqSummary {
        let min_f = 10.0_f64;
        let max_f = (self.sample_rate * 0.49).max(20_000.0_f64.min(self.sample_rate * 0.49));
        let log_min = min_f.ln();
        let log_max = max_f.ln();

        let mut max_gain_db = 0.0_f64;
        for i in 0..AUTO_PREAMP_GRID_POINTS {
            let t = i as f64 / (AUTO_PREAMP_GRID_POINTS - 1) as f64;
            let f = (log_min + t * (log_max - log_min)).exp();
            let mag = self.composite_magnitude_db(f);
            if mag > max_gain_db {
                max_gain_db = mag;
            }
        }

        let active_bands = self.band_params.iter().filter(|b| b.enabled).count();
        let auto_preamp_db = if active_bands == 0 {
            0.0
        } else {
            -(max_gain_db + self.isp_headroom_db)
        };

        PeqSummary {
            active_bands,
            max_positive_gain_db: max_gain_db,
            auto_preamp_db,
            isp_headroom_db: self.isp_headroom_db,
        }
    }

    fn recalculate_preamp(&mut self) {
        let preamp_db = if self.auto_preamp_enabled {
            self.summary().auto_preamp_db
        } else {
            self.manual_preamp_db
        };
        self.effective_preamp_linear = 10.0_f64.powf(preamp_db / 20.0);
    }

    /// Processes a single stereo frame in-place on the real-time audio thread (zero allocation).
    #[inline(always)]
    pub fn process_stereo(&mut self, left: f64, right: f64) -> (f64, f64) {
        if self.bypass {
            return (left, right);
        }
        let mut l = left * self.effective_preamp_linear;
        let mut r = right * self.effective_preamp_linear;
        for band in &mut self.bands {
            (l, r) = band.process_stereo(l, r);
        }
        (l, r)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn auto_preamp_prevents_digital_clipping_with_isp_margin() {
        let mut peq = PeqEngine::new(48_000.0);
        peq.set_bands(&[
            PeqBandParams {
                enabled: true,
                filter_type: FilterType::LowShelf,
                freq_hz: 105.0,
                q: 0.71,
                gain_db: 5.0,
            },
            PeqBandParams {
                enabled: true,
                filter_type: FilterType::Peak,
                freq_hz: 3_000.0,
                q: 2.0,
                gain_db: 3.0,
            },
        ]);
        let s = peq.summary();
        assert!(s.max_positive_gain_db >= 4.9, "max_gain={}", s.max_positive_gain_db);
        assert!(s.auto_preamp_db <= -5.9, "auto_preamp={}", s.auto_preamp_db);
    }
}
