# 0dB — Hi-Res Audio & PEQ

跨平台開源無損音訊播放器與 IEM 參數等化器（PEQ）調音應用。

## 架構概覽
- **`crates/zerodb-dsp`**：純 Rust 64-bit 浮點（`f64`）發燒級 DSP 引擎
  - Cytomic TPT State Variable Filter（無爆音即時調參、低頻高精度）
  - 10+ 段 PEQ 鏈 + 自動數位前級計算（Auto Preamp + 1.0 dB ISP 餘裕）
  - AutoEq / Squiglink `ParametricEQ.txt` 解析器與多模式 IEM 群組（內建 Thieaudio Monarch MKIV `STANDARD` / `RUMBLE` 範本）
  - 四層防爆音（Anti-Blast）軟淡入與數位天花板保護
  - TPDF Dither（`f64` → `i16` / `i24` packed / `i32`）
- **`crates/zerodb-core`**：跨平台播放核心
  - `AudioBackend` Trait 邊界（可抽換 Android AudioTrack / 未來 Userspace UAC / macOS CoreAudio HAL / iOS AVAudio）
  - 無鎖 SPSC Ring Buffer（即時音訊執行緒零配置安全）
- **`crates/zerodb-ffi`**：C-ABI FFI 橋接層（附 `include/zerodb.h`），供 Android JNI 與 macOS/iOS Swift 呼叫。
- **`android/`**：Phase 1 Android MVP（Kotlin + Jetpack Compose + UAC 1.0/2.0 `0 dB` 硬體音量解鎖與防爆音護欄）。
- **`macos/`**：Phase 2 macOS 規劃目錄（SwiftUI + CoreAudio HAL）。

## 快速驗證（Rust 核心）
```bash
cargo test --workspace
```

## 授權條款
- 程式碼採用 [Apache License 2.0](LICENSE)。
- 品牌名稱 `0dB` 與商店識別資產依 [TRADEMARKS.md](TRADEMARKS.md) 保留。
