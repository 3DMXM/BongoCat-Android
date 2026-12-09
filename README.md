<div align="center">
  <img src="app/src/main/assets/logo.png" alt="BongoCat" width="180">
  <h1>BongoCat-Android</h1>
  <p>Kotlin (Jetpack Compose Material 3) × C/C++ NDK × OpenGL ES 3.0 — Mobile BongoCat Companion</p>
</div>

<p align="center">
  <a href="README.md"><strong>English</strong></a> •
  <a href="docs/README.zh-CN.md">简体中文</a>
</p>

## ✨ Features

- **Pure In-App Interactive Experience**: Tap or drag directly on BongoCat's canvas—no overlay or accessibility permissions required.
- **Three Built-in Modes**:
  - **Standard**: Dual paw tap pads + quick keyboard strip + touch pointer tracking.
  - **Keyboard**: Multi-touch compact virtual QWERTY keyboard with simultaneous chord tapping.
  - **Gamepad**: Dual shoulder/trigger buttons (`L1`/`L2`/`R1`/`R2`), D-Pad, draggable thumbstick, and `A/B/X/Y` diamond pad.
- **Quick Behavior Bar**: Trigger expressions, motions (with `.flac`/`.wav`/`.mp3` audio via `miniaudio`), effects, and sounds.
- **Custom Model Import**: Import Live2D / Mver model `.zip` archives directly from device storage with Zip-Slip protection and automatic Mver normalization.
- **Modern Material 3 UI**: Clean minimalist design supporting **System / Light / Dark** themes and portrait/landscape layouts.
- **External Hardware Support**: Physical Bluetooth/USB keyboards and gamepads automatically forward events to BongoCat.

## 🛠️ Build From Source

### Prerequisites
- JDK 17
- Android SDK (API 35, Build-Tools 35.0.1)
- Android NDK `27.2.12479018`
- Android SDK CMake `3.22.1`
- Network access on first configure (CMake fetches pinned `yyjson`, `stb`, and `miniaudio`).

### Build Commands
```bash
# Run JVM unit tests
./gradlew testDebugUnitTest

# Build debug APK (arm64-v8a, armeabi-v7a, x86_64)
./gradlew assembleDebug

# Run Android Lint
./gradlew lintDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### 🎭 Optional Live2D Cubism SDK for Native (Android)

Out of the box, BongoCat-Android uses a hardware-accelerated **OpenGL ES 3.0 GPU paw compositor** (`live2d_stub.c` + shader-based paw erasure and cached key/effect layers) so it compiles and runs immediately without proprietary dependencies.

To enable full Live2D skeletal animation, place a licensed **Cubism SDK for Native** (containing Android static libraries) at `vendor/CubismSdkForNative` so that:
- `vendor/CubismSdkForNative/Core/include/Live2DCubismCore.h`
- `vendor/CubismSdkForNative/Core/lib/android/<ABI>/libLive2DCubismCore.a`
- `vendor/CubismSdkForNative/Framework/`

exist, then rebuild with `./gradlew assembleDebug`. CMake will automatically detect it and define `BONGO_CAT_HAS_CUBISM=1`.

## 📜 License

- Application source code and native C/C++ runtime: [AGPL-3.0-only](LICENSE).
- Built-in model artwork (`app/src/main/assets/models/{standard,keyboard,gamepad}`): [MIT License](app/src/main/assets/LICENSE-MIT).
