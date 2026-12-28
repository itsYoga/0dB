//! Cytomic / Andrew Simper Topology-Preserving Transform (TPT) State Variable Filter (f64).
//!
//! Designed for audiophile PEQ:
//! - Superior numerical stability at low frequencies (20–40 Hz) and high sample rates (192–384 kHz).
//! - Click-free real-time parameter updates via per-sample linear smoothing of SVF coefficients.

use std::f64::consts::PI;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum FilterType {
    Peak,
    LowShelf,
    HighShelf,
    LowPass,
    HighPass,
}

#[derive(Debug, Clone, Copy)]
struct SvfCoeffs {
    a1: f64,
    a2: f64,
    a3: f64,
    m0: f64,
    m1: f64,
    m2: f64,
}

impl SvfCoeffs {
    const BYPASS: Self = Self {
        a1: 0.0,
        a2: 0.0,
        a3: 0.0,
        m0: 1.0,
        m1: 0.0,
        m2: 0.0,
    };

    /// Computes Cytomic SVF coefficients (Andrew Simper, 2013).
    fn compute(filter_type: FilterType, freq_hz: f64, q: f64, gain_db: f64, sample_rate: f64) -> Self {
        let sr = sample_rate.max(8_000.0);
        let nyquist = sr * 0.495;
        let fc = freq_hz.clamp(5.0, nyquist);
        let q = q.clamp(0.05, 40.0);
        let a_amp = 10.0_f64.powf(gain_db / 40.0);

        match filter_type {
            FilterType::Peak => {
                let g = (PI * fc / sr).tan();
                let k = 1.0 / (q * a_amp);
                let a1 = 1.0 / (1.0 + g * (g + k));
                let a2 = g * a1;
                let a3 = g * a2;
                let m0 = 1.0;
                let m1 = k * (a_amp * a_amp - 1.0);
                let m2 = 0.0;
                Self { a1, a2, a3, m0, m1, m2 }
            }
            FilterType::LowShelf => {
                let g = (PI * fc / sr).tan() / a_amp.sqrt();
                let k = 1.0 / q;
                let a1 = 1.0 / (1.0 + g * (g + k));
                let a2 = g * a1;
                let a3 = g * a2;
                let m0 = 1.0;
                let m1 = k * (a_amp - 1.0);
                let m2 = a_amp * a_amp - 1.0;
                Self { a1, a2, a3, m0, m1, m2 }
            }
            FilterType::HighShelf => {
                let g = (PI * fc / sr).tan() * a_amp.sqrt();
                let k = 1.0 / q;
                let a1 = 1.0 / (1.0 + g * (g + k));
                let a2 = g * a1;
                let a3 = g * a2;
                let m0 = a_amp * a_amp;
                let m1 = k * (1.0 - a_amp) * a_amp;
                let m2 = 1.0 - a_amp * a_amp;
                Self { a1, a2, a3, m0, m1, m2 }
            }
            FilterType::LowPass => {
                let g = (PI * fc / sr).tan();
                let k = 1.0 / q;
                let a1 = 1.0 / (1.0 + g * (g + k));
                let a2 = g * a1;
                let a3 = g * a2;
                Self {
                    a1,
                    a2,
                    a3,
                    m0: 0.0,
                    m1: 0.0,
                    m2: 1.0,
                }
            }
            FilterType::HighPass => {
                let g = (PI * fc / sr).tan();
                let k = 1.0 / q;
                let a1 = 1.0 / (1.0 + g * (g + k));
                let a2 = g * a1;
                let a3 = g * a2;
                Self {
                    a1,
                    a2,
                    a3,
                    m0: 1.0,
                    m1: -k,
                    m2: -1.0,
                }
            }
        }
    }

    /// Evaluates the exact discrete-time magnitude response |H(e^{jω})| in dB.
    /// Uses the bilinear-mapped analog prototype equivalent to the TPT SVF.
    fn magnitude_db(
        filter_type: FilterType,
        freq_hz: f64,
        q: f64,
        gain_db: f64,
        eval_freq_hz: f64,
        sample_rate: f64,
    ) -> f64 {
        let sr = sample_rate.max(8_000.0);
        let nyquist = sr * 0.495;
        let fc = freq_hz.clamp(5.0, nyquist);
        let q = q.clamp(0.05, 40.0);
        let a = 10.0_f64.powf(gain_db / 40.0);

        let w = (PI * eval_freq_hz.clamp(1.0, nyquist) / sr).tan();
        let g = (PI * fc / sr).tan();

        // Evaluate H(s) at s = j * w with warped cutoff g
        let (num_re, num_im, den_re, den_im) = match filter_type {
            FilterType::Peak => {
                let k = 1.0 / (q * a);
                // H(s) = (s^2 + g*(k*a^2)*s + g^2) / (s^2 + g*k*s + g^2)
                let common_re = g * g - w * w;
                (common_re, g * k * a * a * w, common_re, g * k * w)
            }
            FilterType::LowShelf => {
                let gs = g / a.sqrt();
                let k = 1.0 / q;
                // H(s) = (s^2 + gs*k*a*s + gs^2*a^2) / (s^2 + gs*k*s + gs^2)
                (
                    gs * gs * a * a - w * w,
                    gs * k * a * w,
                    gs * gs - w * w,
                    gs * k * w,
                )
            }
            FilterType::HighShelf => {
                let gs = g * a.sqrt();
                let k = 1.0 / q;
                // H(s) = (a^2*s^2 + gs*k*a*s + gs^2) / (s^2 + gs*k*s + gs^2)
                (
                    gs * gs - a * a * w * w,
                    gs * k * a * w,
                    gs * gs - w * w,
                    gs * k * w,
                )
            }
            FilterType::LowPass => {
                let k = 1.0 / q;
                (g * g, 0.0, g * g - w * w, g * k * w)
            }
            FilterType::HighPass => {
                let k = 1.0 / q;
                (-w * w, 0.0, g * g - w * w, g * k * w)
            }
        };

        let num_mag_sq = num_re * num_re + num_im * num_im;
        let den_mag_sq = (den_re * den_re + den_im * den_im).max(1e-30);
        10.0 * (num_mag_sq / den_mag_sq).max(1e-30).log10()
    }
}

/// Stereo Cytomic TPT SVF filter with click-free coefficient smoothing.
#[derive(Debug, Clone)]
pub struct TptSvf {
    enabled: bool,
    filter_type: FilterType,
    freq_hz: f64,
    q: f64,
    gain_db: f64,
    sample_rate: f64,

    current: SvfCoeffs,
    target: SvfCoeffs,
    smooth_steps_remaining: u32,
    smooth_total_steps: u32,

    // Stereo integrator states (L = 0, R = 1)
    ic1eq: [f64; 2],
    ic2eq: [f64; 2],
}

impl TptSvf {
    pub fn new(
        enabled: bool,
        filter_type: FilterType,
        freq_hz: f64,
        q: f64,
        gain_db: f64,
        sample_rate: f64,
    ) -> Self {
        let target = if enabled {
            SvfCoeffs::compute(filter_type, freq_hz, q, gain_db, sample_rate)
        } else {
            SvfCoeffs::BYPASS
        };
        let smooth_total_steps = ((sample_rate * 0.015) as u32).max(64); // ~15 ms smoothing
        Self {
            enabled,
            filter_type,
            freq_hz,
            q,
            gain_db,
            sample_rate,
            current: target,
            target,
            smooth_steps_remaining: 0,
            smooth_total_steps,
            ic1eq: [0.0; 2],
            ic2eq: [0.0; 2],
        }
    }

    pub fn update_params(
        &mut self,
        enabled: bool,
        filter_type: FilterType,
        freq_hz: f64,
        q: f64,
        gain_db: f64,
        sample_rate: f64,
    ) {
        self.enabled = enabled;
        self.filter_type = filter_type;
        self.freq_hz = freq_hz;
        self.q = q;
        self.gain_db = gain_db;
        self.sample_rate = sample_rate;
        self.smooth_total_steps = ((sample_rate * 0.015) as u32).max(64);
        self.target = if enabled {
            SvfCoeffs::compute(filter_type, freq_hz, q, gain_db, sample_rate)
        } else {
            SvfCoeffs::BYPASS
        };
        self.smooth_steps_remaining = self.smooth_total_steps;
    }

    pub fn reset_state(&mut self) {
        self.ic1eq = [0.0; 2];
        self.ic2eq = [0.0; 2];
    }

    pub fn magnitude_db_at(&self, eval_freq_hz: f64) -> f64 {
        if !self.enabled {
            return 0.0;
        }
        SvfCoeffs::magnitude_db(
            self.filter_type,
            self.freq_hz,
            self.q,
            self.gain_db,
            eval_freq_hz,
            self.sample_rate,
        )
    }

    #[inline(always)]
    fn step_smoothing(&mut self) {
        if self.smooth_steps_remaining == 0 {
            return;
        }
        let inv = 1.0 / (self.smooth_steps_remaining as f64);
        self.current.a1 += (self.target.a1 - self.current.a1) * inv;
        self.current.a2 += (self.target.a2 - self.current.a2) * inv;
        self.current.a3 += (self.target.a3 - self.current.a3) * inv;
        self.current.m0 += (self.target.m0 - self.current.m0) * inv;
        self.current.m1 += (self.target.m1 - self.current.m1) * inv;
        self.current.m2 += (self.target.m2 - self.current.m2) * inv;
        self.smooth_steps_remaining -= 1;
    }

    /// Processes one stereo frame in-place without heap allocation.
    #[inline(always)]
    pub fn process_stereo(&mut self, left: f64, right: f64) -> (f64, f64) {
        if !self.enabled && self.smooth_steps_remaining == 0 {
            return (left, right);
        }
        self.step_smoothing();
        let c = self.current;

        let out_l = Self::tick_channel(left, &mut self.ic1eq[0], &mut self.ic2eq[0], &c);
        let out_r = Self::tick_channel(right, &mut self.ic1eq[1], &mut self.ic2eq[1], &c);
        (out_l, out_r)
    }

    #[inline(always)]
    fn tick_channel(v0: f64, ic1eq: &mut f64, ic2eq: &mut f64, c: &SvfCoeffs) -> f64 {
        let v3 = v0 - *ic2eq;
        let v1 = c.a1 * *ic1eq + c.a2 * v3;
        let v2 = *ic2eq + c.a2 * *ic1eq + c.a3 * v3;
        *ic1eq = 2.0 * v1 - *ic1eq;
        *ic2eq = 2.0 * v2 - *ic2eq;
        c.m0 * v0 + c.m1 * v1 + c.m2 * v2
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn peak_filter_hits_target_gain_at_center_freq() {
        let svf = TptSvf::new(true, FilterType::Peak, 1_000.0, 1.414, 6.0, 96_000.0);
        let db_center = svf.magnitude_db_at(1_000.0);
        let db_dc = svf.magnitude_db_at(10.0);
        assert!((db_center - 6.0).abs() < 0.05, "got {db_center}");
        assert!(db_dc.abs() < 0.1, "got {db_dc}");
    }

    #[test]
    fn low_shelf_stable_at_20hz_384khz() {
        let mut svf = TptSvf::new(true, FilterType::LowShelf, 25.0, 0.71, 6.0, 384_000.0);
        for _ in 0..4096 {
            let (l, r) = svf.process_stereo(0.1, -0.1);
            assert!(l.is_finite() && r.is_finite());
        }
    }
}
