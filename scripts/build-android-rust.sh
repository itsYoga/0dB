#!/usr/bin/env bash
set -euo pipefail

# Builds libzerodb_ffi.so for Android (arm64-v8a & armeabi-v7a) into android/app/src/main/jniLibs.
# Prerequisites:
#   1. rustup target add aarch64-linux-android armv7-linux-androideabi
#   2. cargo install cargo-ndk
#   3. Android NDK installed (via Android Studio SDK Manager -> NDK Side by Side)

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JNI_LIBS_DIR="$ROOT_DIR/android/app/src/main/jniLibs"

if ! command -v cargo-ndk >/dev/null 2>&1; then
  echo "Error: cargo-ndk not found. Install with: cargo install cargo-ndk" >&2
  exit 1
fi

mkdir -p "$JNI_LIBS_DIR"

echo "==> Building zerodb-ffi for Android (arm64-v8a, armeabi-v7a)..."
cargo ndk \
  -t arm64-v8a \
  -t armeabi-v7a \
  -o "$JNI_LIBS_DIR" \
  build --release -p zerodb-ffi

echo "==> Done! Shared libraries placed in: $JNI_LIBS_DIR"
find "$JNI_LIBS_DIR" -name "*.so" -ls
