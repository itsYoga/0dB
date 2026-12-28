# 0dB for macOS (Phase 2)

此目錄保留給 Phase 2 macOS 原生 SwiftUI + CoreAudio HAL 前端：
- 直接連結 `crates/zerodb-ffi` 編譯之 `libzerodb_ffi.a` 與 `crates/zerodb-ffi/include/zerodb.h`。
- 透過編譯旗標區分：
  - **MAS Sandbox 版**：遵守 App Sandbox，採樣率受限時優雅降級至 Rust 重採樣。
  - **GitHub Notarized DMG 版**：Hardened Runtime，支援 `kAudioDevicePropertyNominalSampleRate` 自動切換與可選 `kAudioDevicePropertyHogMode`。
