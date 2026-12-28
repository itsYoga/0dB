//! Built-in reference IEM presets, including multi-mode switch support for the
//! hardware test bench flagship: Thieaudio Monarch MKIV (STANDARD vs. RUMBLE).

use zerodb_dsp::{FilterType, IemMode, IemProfileGroup, PeqBandParams};

pub fn builtin_iem_profiles() -> Vec<IemProfileGroup> {
    vec![IemProfileGroup {
        iem_name: "Thieaudio Monarch MKIV".to_string(),
        impedance_ohms: Some(10.0),
        sensitivity_db_mw: Some(100.0),
        // High-sensitivity IEM on unlocked 1.0 Vrms Apple USB-C Dongle: recommend -6 dB ceiling
        recommended_digital_ceiling_db: -6.0,
        modes: vec![
            IemMode {
                mode_id: "monarch_mk4_standard".to_string(),
                display_name: "STANDARD (Studio Neutral)".to_string(),
                preamp_db: -1.5,
                bands: vec![
                    PeqBandParams {
                        enabled: true,
                        filter_type: FilterType::LowShelf,
                        freq_hz: 85.0,
                        q: 0.71,
                        gain_db: 1.0,
                    },
                    PeqBandParams {
                        enabled: true,
                        filter_type: FilterType::Peak,
                        freq_hz: 2_800.0,
                        q: 2.2,
                        gain_db: -1.0,
                    },
                    PeqBandParams {
                        enabled: true,
                        filter_type: FilterType::HighShelf,
                        freq_hz: 11_000.0,
                        q: 0.71,
                        gain_db: 0.5,
                    },
                ],
            },
            IemMode {
                mode_id: "monarch_mk4_rumble".to_string(),
                display_name: "RUMBLE (Bass Boosted)".to_string(),
                preamp_db: -1.0,
                bands: vec![
                    PeqBandParams {
                        enabled: true,
                        filter_type: FilterType::Peak,
                        freq_hz: 250.0,
                        q: 1.2,
                        gain_db: -1.5,
                    },
                    PeqBandParams {
                        enabled: true,
                        filter_type: FilterType::Peak,
                        freq_hz: 3_200.0,
                        q: 2.0,
                        gain_db: 0.8,
                    },
                ],
            },
        ],
    }]
}
