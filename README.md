<div align="center">

# 0dB

**Minimal, Open-Source System-Wide Parametric EQ & USB-C DAC Hardware Volume Unlock**

*Built for Spotify, TIDAL, Apple Music, and YouTube Music — with zero ads, zero telemetry, and hearing-first protection.*

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Rust](https://img.shields.io/badge/Core-Rust_f64_DSP-orange.svg)](crates/zerodb-dsp)
[![Android](https://img.shields.io/badge/Android-10%2B_(Jetpack_Compose)-3DDC84.svg)](android)
[![macOS](https://img.shields.io/badge/macOS-Phase_2_Planned-lightgrey.svg)](macos)

</div>

---

## Why 0dB?

External USB-C DACs (such as the **Apple USB-C to 3.5 mm Adapter**) boot at an attenuated internal hardware volume on Android, leaving headphones and IEMs underpowered even at 100% media volume. Meanwhile, audiophile Parametric EQ tools are either closed-source, cluttered, or require paying extra just to import standard AutoEq / Squiglink curves.

**0dB** solves both problems cleanly in a single open-source app designed with minimal, Apple HIG–inspired clarity:

- **Works with your streaming apps** — Hooks directly into **Spotify**, **TIDAL**, **Apple Music**, and **YouTube Music** via Android `DynamicsProcessing` (31-band ISO 1/3-octave filterbank + Auto Preamp + Output Limiter). No need to manage local MP3/FLAC files.
- **USB-C DAC `0 dB` Unlock without killing audio** — Dynamically parses UAC 1.0 / 2.0 descriptors to locate the playback Feature Unit, unlocks hardware attenuation to `0.0 dB`, and immediately re-attaches Android's `snd-usb-audio` kernel driver via Linux `USBDEVFS_CONNECT` (`ioctl`) so streaming playback continues uninterrupted.
- **Anti-Blast Hearing Protection** — Automatically caps Android media volume to `<= 25%` *before* writing `0 dB` to your DAC, paired with a configurable digital output limiter (`Off` / `-3` / `-6` / `-12 dB`) to protect your ears on sensitive IEMs.
- **Universal Headphone & IEM Profiles** — Defaults to **Flat (Neutral · 0.0 dB)** for any headphone, includes curated presets (Over-Ear, IEM, Wireless/TWS), and supports 1-tap paste/import of any **`ParametricEQ.txt`** from [AutoEq.app](https://autoeq.app) or [Squiglink](https://squig.link).
- **64-bit Rust DSP Core (`0db-dsp`)** — Shared Cytomic TPT State Variable Filter (`f64`), Auto Preamp calculator (with 1.0 dB Inter-Sample Peak margin), and TPDF Dither engineered for cross-platform reuse across Android, macOS, and future iOS releases.

---

## Architecture

0dB strictly follows **Clean Architecture** and **SOLID** principles with a shared zero-allocation Rust DSP core:

```mermaid
flowchart LR
    subgraph UI["Android UI (Jetpack Compose · Apple HIG Dark)"]
        S["Sound Dashboard"]
        E["Interactive PEQ"]
        P["Universal Profiles"]
    end

    subgraph Pres["Presentation (UDF)"]
        VM["ZeroDbViewModel\nStateFlow<ZeroDbUiState>"]
    end

    subgraph Domain["Domain (Pure Kotlin · DIP Ports)"]
        EQP["SystemEqPort"]
        DACP["UsbDacPort"]
        PREF["PeqPresetStorePort"]
    end

    subgraph Data["Platform & Native Rust Layer"]
        DP["AndroidSystemEqAdapter\n(DynamicsProcessing 31-band)"]
        USB["AndroidUsbDacAdapter\n(UAC 1.0/2.0 + Anti-Blast)"]
        RUST["libzerodb_ffi.so (Rust)\n• USBDEVFS_CONNECT ioctl\n• f64 Cytomic TPT SVF DSP"]
    end

    UI --> VM
    VM --> Domain
    EQP -.-> DP
    DACP -.-> USB
    USB --> RUST
```

### Repository Layout

```text
0db/
├── crates/
│   ├── zerodb-dsp/          # Pure Rust f64 Cytomic TPT SVF PEQ, AutoEq parser, Anti-Blast & TPDF Dither
│   ├── zerodb-core/         # Cross-platform AudioBackend trait, lock-free SPSC ring buffer, Symphonia/Rubato core
│   └── zerodb-ffi/          # C-ABI + Android JNI bridge (includes Linux USBDEVFS_CONNECT kernel re-attach)
├── android/
│   └── app/src/main/java/com/zerodb/audio/
│       ├── domain/          # Pure Kotlin models & DIP port interfaces (zero Android imports)
│       ├── data/            # DynamicsProcessing EQ, UAC USB controller, persistent preset store
│       ├── presentation/    # Unidirectional Data Flow ViewModel, immutable UiState, manual DI
│       └── ui/              # Apple HIG minimal dark theme, unified inset-grouped components & PEQ canvas
├── macos/                   # Phase 2: SwiftUI + CoreAudio HAL sample-rate switching & PEQ
└── scripts/
    └── build-android-rust.sh
```

---

## Building from Source

### Prerequisites
- **Rust** (`rustup` + `aarch64-linux-android` & `armv7-linux-androideabi` targets)
- **`cargo-ndk`** (`cargo install cargo-ndk`)
- **Android SDK & NDK** (API 35, NDK 27+)

### 1. Test the Rust DSP & Core Workspace
```bash
cargo test --workspace
```

### 2. Cross-Compile Native Android Libraries (`libzerodb_ffi.so`)
```bash
./scripts/build-android-rust.sh
```

### 3. Build Android Debug APK
```bash
cd android
./gradlew assembleDebug
```
The compiled APK is output to `android/app/build/outputs/apk/debug/app-debug.apk`.

---

## Hardware Notes & Privacy

- **Why `RECORD_AUDIO` is requested only on USB DAC unlock**: Composite USB-C adapters (like Apple's USB-C to 3.5 mm Dongle) advertise an inline microphone ADC. Android 11+ requires `RECORD_AUDIO` before `UsbManager` permits sending UAC control transfers to devices with audio capture descriptors. **0dB never records, stores, or transmits audio.**
- **Zero Internet Permission**: 0dB does not request `INTERNET` permission—100% offline, zero analytics, zero telemetry.

---

## Roadmap

- [x] **Phase 1 (Android MVP)**: System-wide PEQ for Spotify/TIDAL/Apple Music, UAC 1.0/2.0 `0 dB` unlock + `USBDEVFS_CONNECT` driver restore, Anti-Blast volume guard, universal AutoEq/Squiglink import, Apple HIG minimal dark UI.
- [ ] **Phase 1.5 (Google Play Release)**: Automatic background USB DAC attach unlock, ADB/Shizuku enhanced session tracking for TIDAL, 12-tester closed testing, and Google Play release.
- [ ] **Phase 2 (macOS)**: Native SwiftUI + CoreAudio HAL automatic sample-rate switching (MacBook Pro 96 kHz jack & external USB DACs) + dual distribution (Sandboxed Mac App Store + Notarized GitHub DMG).
- [ ] **Phase 3 (iOS)**: Shared Rust core + SwiftUI frontend for Apple App Store.

---

## License & Trademarks

- Source code is licensed under the **[Apache License, Version 2.0](LICENSE)**.
- The **`0dB`** name, application icon, and official store identifiers are reserved under **[TRADEMARKS.md](TRADEMARKS.md)** to prevent unauthorized commercial repackaging on Google Play and the Apple App Store.
