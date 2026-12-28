//! AutoEq & Squiglink `ParametricEQ.txt` parser + multi-mode IEM profile grouping
//! (e.g., Thieaudio Monarch MKIV STANDARD vs. RUMBLE physical tuning switch modes).

use crate::peq::PeqBandParams;
use crate::svf::FilterType;

#[derive(Debug, Clone, PartialEq)]
pub struct ParsedEqProfile {
    pub preamp_db: Option<f64>,
    pub bands: Vec<PeqBandParams>,
}

#[derive(Debug, Clone, PartialEq)]
pub struct IemMode {
    pub mode_id: String,
    pub display_name: String,
    pub preamp_db: f64,
    pub bands: Vec<PeqBandParams>,
}

#[derive(Debug, Clone, PartialEq)]
pub struct IemProfileGroup {
    pub iem_name: String,
    pub impedance_ohms: Option<f32>,
    pub sensitivity_db_mw: Option<f32>,
    pub recommended_digital_ceiling_db: f64,
    pub modes: Vec<IemMode>,
}

/// Parses Equalizer APO / AutoEq / Squiglink `ParametricEQ.txt` content.
///
/// Supported lines:
/// - `Preamp: -4.2 dB`
/// - `Filter 1: ON PK Fc 105 Hz Gain 2.5 dB Q 0.71`
/// - `Filter 2: ON LSC Fc 80 Hz Gain 3.0 dB Q 0.707`
/// - `Filter 3: OFF HSC Fc 10000 Hz Gain -1.5 dB Q 0.71`
pub fn parse_parametric_eq_txt(input: &str) -> ParsedEqProfile {
    let mut preamp_db = None;
    let mut bands = Vec::new();

    for raw_line in input.lines() {
        let line = raw_line.trim();
        if line.is_empty() || line.starts_with('#') {
            continue;
        }

        if let Some(rest) = line.strip_prefix("Preamp:") {
            let token = rest.trim().split_whitespace().next().unwrap_or("");
            if let Ok(val) = token.parse::<f64>() {
                preamp_db = Some(val);
            }
            continue;
        }

        if line.starts_with("Filter") {
            if let Some((_, body)) = line.split_once(':') {
                let tokens: Vec<&str> = body.split_whitespace().collect();
                if tokens.len() < 4 {
                    continue;
                }
                let enabled = tokens[0].eq_ignore_ascii_case("ON");
                let filter_type = match tokens[1].to_ascii_uppercase().as_str() {
                    "PK" | "PEQ" => FilterType::Peak,
                    "LSC" | "LS" | "LSQ" => FilterType::LowShelf,
                    "HSC" | "HS" | "HSQ" => FilterType::HighShelf,
                    "LP" | "LPQ" => FilterType::LowPass,
                    "HP" | "HPQ" => FilterType::HighPass,
                    _ => continue,
                };

                let mut freq_hz = None;
                let mut gain_db = 0.0_f64;
                let mut q = 0.707_f64;

                let mut i = 2;
                while i + 1 < tokens.len() {
                    match tokens[i] {
                        "Fc" => {
                            if let Ok(v) = tokens[i + 1].parse::<f64>() {
                                freq_hz = Some(v);
                            }
                            i += 2;
                        }
                        "Gain" => {
                            if let Ok(v) = tokens[i + 1].parse::<f64>() {
                                gain_db = v;
                            }
                            i += 2;
                        }
                        "Q" => {
                            if let Ok(v) = tokens[i + 1].parse::<f64>() {
                                q = v;
                            }
                            i += 2;
                        }
                        _ => i += 1,
                    }
                }

                if let Some(fc) = freq_hz {
                    bands.push(PeqBandParams {
                        enabled,
                        filter_type,
                        freq_hz: fc,
                        q,
                        gain_db,
                    });
                }
            }
        }
    }

    ParsedEqProfile { preamp_db, bands }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_squiglink_and_autoeq_format() {
        let sample = r#"
Preamp: -4.2 dB
Filter 1: ON LSC Fc 105 Hz Gain 2.5 dB Q 0.71
Filter 2: ON PK Fc 2150 Hz Gain -1.8 dB Q 2.40
Filter 3: OFF HSC Fc 12000 Hz Gain 1.2 dB Q 0.71
"#;
        let parsed = parse_parametric_eq_txt(sample);
        assert_eq!(parsed.preamp_db, Some(-4.2));
        assert_eq!(parsed.bands.len(), 3);
        assert_eq!(parsed.bands[0].filter_type, FilterType::LowShelf);
        assert!(parsed.bands[0].enabled);
        assert_eq!(parsed.bands[1].filter_type, FilterType::Peak);
        assert!((parsed.bands[1].freq_hz - 2150.0).abs() < 1e-6);
        assert!(!parsed.bands[2].enabled);
    }
}
