//! Triangular Probability Density Function (TPDF) Dither for f64 -> integer PCM quantization.
//! Eliminates low-level harmonic quantization distortion on sensitive IEMs.

#[derive(Debug, Clone)]
pub struct TpdfDither {
    state: u64,
}

impl Default for TpdfDither {
    fn default() -> Self {
        Self::new(0x5EED_0DB0_CAFE_BABE)
    }
}

impl TpdfDither {
    pub fn new(seed: u64) -> Self {
        Self {
            state: if seed == 0 { 0x9E37_79B9_7F4A_7C15 } else { seed },
        }
    }

    /// Fast xorshift64* PRNG returning uniform value in [-0.5, 0.5).
    #[inline(always)]
    fn next_uniform(&mut self) -> f64 {
        let mut x = self.state;
        x ^= x >> 12;
        x ^= x << 25;
        x ^= x >> 27;
        self.state = x;
        let bits = x.wrapping_mul(0x2545_F491_4F6C_DD1D) >> 11;
        // Convert 53-bit integer to [0.0, 1.0) then shift to [-0.5, 0.5)
        (bits as f64) * (1.0 / ((1u64 << 53) as f64)) - 0.5
    }

    /// Returns a 1-LSB TPDF noise sample in [-1.0, 1.0).
    #[inline(always)]
    fn next_tpdf(&mut self) -> f64 {
        self.next_uniform() + self.next_uniform()
    }

    #[inline(always)]
    pub fn quantize_i16(&mut self, sample: f64) -> i16 {
        let scaled = sample.clamp(-1.0, 1.0) * 32767.0 + self.next_tpdf();
        scaled.round().clamp(-32768.0, 32767.0) as i16
    }

    /// Quantizes to signed 24-bit integer stored in 3 little-endian bytes (`PCM_24BIT_PACKED`).
    #[inline(always)]
    pub fn quantize_i24_le(&mut self, sample: f64) -> [u8; 3] {
        let scaled = sample.clamp(-1.0, 1.0) * 8_388_607.0 + self.next_tpdf();
        let v = scaled.round().clamp(-8_388_608.0, 8_388_607.0) as i32;
        [
            (v & 0xFF) as u8,
            ((v >> 8) & 0xFF) as u8,
            ((v >> 16) & 0xFF) as u8,
        ]
    }

    #[inline(always)]
    pub fn quantize_i32(&mut self, sample: f64) -> i32 {
        let scaled = sample.clamp(-1.0, 1.0) * 2_147_483_647.0 + self.next_tpdf();
        scaled.round().clamp(-2_147_483_648.0, 2_147_483_647.0) as i32
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn i24_full_scale_bounds() {
        let mut d = TpdfDither::default();
        let pos = d.quantize_i24_le(1.0);
        let neg = d.quantize_i24_le(-1.0);
        // Positive near 0x7FFFFF, negative near 0x800000
        let pos_i32 = (pos[0] as i32) | ((pos[1] as i32) << 8) | ((pos[2] as i8 as i32) << 16);
        let neg_i32 = (neg[0] as i32) | ((neg[1] as i32) << 8) | ((neg[2] as i8 as i32) << 16);
        assert!(pos_i32 > 8_388_600);
        assert!(neg_i32 < -8_388_600);
    }
}
