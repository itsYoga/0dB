//! Anti-Blast hearing protection for high-sensitivity / low-impedance IEMs
//! (e.g., Thieaudio Monarch MKIV @ 9-10 Ohm, 100 dB/1kHz on an unlocked 1.0 Vrms Apple USB-C Dongle).

use std::f64::consts::PI;

#[derive(Debug, Clone, Copy)]
pub struct SafetyConfig {
    /// Duration of the soft cosine fade-in ramp after unlock/play/track change (default: 400 ms).
    pub fade_in_ms: f64,
    /// Optional digital output ceiling in dBFS (e.g., -6.0 dB for ultra-sensitive IEMs; 0.0 = off).
    pub digital_ceiling_db: f64,
}

impl Default for SafetyConfig {
    fn default() -> Self {
        Self {
            fade_in_ms: 400.0,
            digital_ceiling_db: 0.0,
        }
    }
}

#[derive(Debug, Clone)]
pub struct AntiBlastGuard {
    sample_rate: f64,
    config: SafetyConfig,
    ceiling_linear: f64,
    ramp_samples_total: u64,
    ramp_samples_elapsed: u64,
    clipped_samples_count: u64,
}

impl AntiBlastGuard {
    pub fn new(sample_rate: f64, config: SafetyConfig) -> Self {
        let sr = sample_rate.max(8_000.0);
        let ramp_samples_total = ((sr * (config.fade_in_ms.clamp(0.0, 2000.0) / 1000.0)) as u64).max(1);
        let ceiling_linear = 10.0_f64.powf(config.digital_ceiling_db.clamp(-36.0, 0.0) / 20.0);
        Self {
            sample_rate: sr,
            config,
            ceiling_linear,
            ramp_samples_total,
            ramp_samples_elapsed: ramp_samples_total,
            clipped_samples_count: 0,
        }
    }

    pub fn set_sample_rate(&mut self, sample_rate: f64) {
        self.sample_rate = sample_rate.max(8_000.0);
        self.ramp_samples_total =
            ((self.sample_rate * (self.config.fade_in_ms.clamp(0.0, 2000.0) / 1000.0)) as u64).max(1);
    }

    pub fn set_digital_ceiling_db(&mut self, db: f64) {
        self.config.digital_ceiling_db = db.clamp(-36.0, 0.0);
        self.ceiling_linear = 10.0_f64.powf(self.config.digital_ceiling_db / 20.0);
    }

    /// Triggers a fresh soft fade-in ramp (call on playback start, DAC attach, or 0 dB unlock).
    pub fn trigger_soft_fade_in(&mut self) {
        self.ramp_samples_elapsed = 0;
    }

    pub fn clipped_samples(&self) -> u64 {
        self.clipped_samples_count
    }

    pub fn reset_clip_counter(&mut self) {
        self.clipped_samples_count = 0;
    }

    /// Applies soft cosine ramp + digital ceiling + hard safety clamp.
    #[inline(always)]
    pub fn process_stereo(&mut self, left: f64, right: f64) -> (f64, f64) {
        let ramp_gain = if self.ramp_samples_elapsed < self.ramp_samples_total {
            let t = self.ramp_samples_elapsed as f64 / self.ramp_samples_total as f64;
            self.ramp_samples_elapsed += 1;
            // Smooth raised-cosine curve from 0.0 to 1.0
            0.5 * (1.0 - (PI * t).cos())
        } else {
            1.0
        };

        let gain = ramp_gain * self.ceiling_linear;
        let mut l = left * gain;
        let mut r = right * gain;

        if l.abs() > 1.0 {
            self.clipped_samples_count = self.clipped_samples_count.saturating_add(1);
            l = l.clamp(-1.0, 1.0);
        }
        if r.abs() > 1.0 {
            self.clipped_samples_count = self.clipped_samples_count.saturating_add(1);
            r = r.clamp(-1.0, 1.0);
        }
        (l, r)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn fade_in_starts_silent_and_reaches_unity() {
        let mut guard = AntiBlastGuard::new(48_000.0, SafetyConfig::default());
        guard.trigger_soft_fade_in();
        let (l0, _) = guard.process_stereo(1.0, 1.0);
        assert!(l0.abs() < 1e-6);

        let mut last = 0.0;
        for _ in 0..20_000 {
            let (l, _) = guard.process_stereo(1.0, 1.0);
            last = l;
        }
        assert!((last - 1.0).abs() < 1e-6);
    }
}
