#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
SDK_PATH="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-/workspace/work/android-tools/sdk}}"
BUILD_TOOLS="$SDK_PATH/build-tools/35.0.0"
BUILD_DIR="$PWD/build/android"
mkdir -p "$BUILD_DIR"
bash scripts/gradle.sh :android:assembleRelease
cp android/build/outputs/apk/release/android-release-unsigned.apk "$BUILD_DIR/ScreenRecorder-unsigned.apk"
if [[ -n "${SIGNING_KEYSTORE:-}" ]]; then
 "$BUILD_TOOLS/apksigner" sign --ks "$SIGNING_KEYSTORE" --ks-key-alias recorder --ks-pass env:SIGNING_PASSWORD --key-pass env:SIGNING_PASSWORD --out "$BUILD_DIR/ScreenRecorder.apk" "$BUILD_DIR/ScreenRecorder-unsigned.apk"
 "$BUILD_TOOLS/apksigner" verify --verbose --print-certs "$BUILD_DIR/ScreenRecorder.apk"
fi
