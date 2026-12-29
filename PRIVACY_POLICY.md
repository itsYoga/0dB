# Privacy Policy for 0dB

**Effective Date:** December 29, 2026  
**Project:** 0dB — Hi-Res Audio & Parametric EQ (`com.zerodb.audio`)  
**Repository:** [https://github.com/itsYoga/0dB](https://github.com/itsYoga/0dB)

## 1. Zero Data Collection & Offline-First Guarantee
**0dB does not collect, store, sell, or transmit any personal data.**

- The Android application declares **zero `INTERNET` permission** in `AndroidManifest.xml` and is physically incapable of transmitting network telemetry, analytics, crash logs, or user data to any server.
- All Parametric EQ profiles, AutoEq headphone catalogs, per-device routing preferences, and USB DAC settings remain 100% locally on your device.

## 2. Permission Disclosures (Android)
To interact safely with Android's audio and USB subsystems, 0dB requests only the minimal permissions required for user-initiated features:

- **`MODIFY_AUDIO_SETTINGS`**: Required by Android's `DynamicsProcessing` API to apply system-wide Parametric EQ to streaming apps (Spotify, TIDAL, Apple Music, YouTube Music).
- **`RECORD_AUDIO` (Runtime, Optional — USB-C DAC Unlock Only)**: Android 11+ (`UsbManager`) enforces `RECORD_AUDIO` before granting USB Host access to composite USB audio adapters that expose a built-in microphone ADC (such as the Apple USB-C to 3.5 mm Adapter). **0dB never opens an audio capture stream, never records microphone input, and never transmits audio.**
- **Notification Access (`BIND_NOTIFICATION_LISTENER_SERVICE`, Optional)**: Used strictly to read active `MediaSession` metadata (song title, artist, playback position, and local album artwork) from music players so 0dB can display and control Now Playing locally. **0dB never reads, stores, or inspects personal messages or non-media notifications.**
- **`POST_NOTIFICATIONS` & `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (Optional)**: Used only if you explicitly enable *Notification Shade Controls* to provide silent one-tap EQ/profile toggles and prevent aggressive background termination of active EQ effects.

## 3. macOS Application
The macOS companion application interacts solely with local macOS CoreAudio HAL properties (such as sample rate and output device format) and local `ParametricEQ.txt` files chosen by the user. It performs zero network requests and collects zero telemetry.

## 4. Open-Source Transparency & Contact
0dB is open-source software licensed under the Apache License 2.0. Anyone can inspect the full source code to verify these privacy guarantees. For privacy inquiries, please open an issue on the official GitHub repository.
