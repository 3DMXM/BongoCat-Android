<div align="center">
  <img src="../app/src/main/assets/logo.png" alt="BongoCat" width="180">
  <h1>BongoCat-Android</h1>
  <p>Kotlin (Jetpack Compose Material 3) × C/C++ NDK × OpenGL ES 3.0 — 纯净安卓手机端 BongoCat</p>
</div>

<p align="center">
  <a href="../README.md">English</a> •
  <a href="README.zh-CN.md"><strong>简体中文</strong></a>
</p>

## ✨ 核心特性

- **纯应用内零权限互动**：不申请悬浮窗、不申请无障碍权限，打开即可与猫咪低延迟拍爪互动。
- **三大模式完整支持**：
  - **标准模式（Standard）**：左右大拍桌触控区 + 常用按键条 + 画布点击与滑动指针跟随。
  - **键盘模式（Keyboard）**：多指同时按压的移动端精简虚拟键盘，按下即拍爪，抬起自动回弹。
  - **手柄模式（Gamepad）**：支持虚拟 D-Pad、可拖拽摇杆、`L1/L2/R1/R2` 肩键扳机与 `A/B/X/Y` 菱形按键。
- **快捷表情与动作栏**：一键触发表情、动作（同步播放模型内置 `.flac`/`.wav`/`.mp3` 音效）、特效与音频。
- **外部模型包导入**：通过系统文件选择器导入 `.zip` 模型包（支持 Live2D / Mver 模型包与自动防路径穿越安全校验）。
- **现代简约 Material 3 界面**：完整支持 **跟随系统 / 亮色 / 暗色** 主题切换及横竖屏自适应布局。
- **物理外设兼容**：连接蓝牙/USB 键盘或手柄时，自动同步映射按键与摇杆动作。

## 🛠️ 本地构建

### 环境要求
- JDK 17
- Android SDK（Platform 35、Build-Tools 35.0.1）
- Android NDK `27.2.12479018`
- Android CMake `3.22.1`
- 首次构建需联网以下载依赖（`yyjson`、`stb`、`miniaudio`）

### 构建命令
```powershell
# 运行 JVM 单元测试
.\gradlew.bat testDebugUnitTest

# 构建 Debug APK（arm64-v8a / armeabi-v7a / x86_64）
.\gradlew.bat assembleDebug

# 运行 Lint 检查
.\gradlew.bat lintDebug
```

生成的安装包位于 `app/build/outputs/apk/debug/app-debug.apk`。

### 🎭 启用完整 Live2D Cubism SDK（可选）

默认仓库未包含闭源授权的 Cubism SDK，构建时会自动启用高性能 **OpenGL ES 3.0 GPU 拍爪合成渲染器**，保证所有内置模型拍爪、切换按键、特效和音效开箱可用。

若需启用完整 Live2D 骨骼动画，请将官方授权的 **Cubism SDK for Native（Android 版）** 放入仓库根目录 `vendor/CubismSdkForNative/`，确保以下路径存在：
- `vendor/CubismSdkForNative/Core/include/Live2DCubismCore.h`
- `vendor/CubismSdkForNative/Core/lib/android/<ABI>/libLive2DCubismCore.a`
- `vendor/CubismSdkForNative/Framework/`

然后直接重新执行 `.\gradlew.bat assembleDebug`，CMake 会自动开启 `BONGO_CAT_HAS_CUBISM=1` 编译完整 Live2D 渲染。

## 📜 开源协议

- 应用程序与原生 C/C++ 运行时源码遵循 [AGPL-3.0-only](../LICENSE)。
- 内置猫咪模型素材（`app/src/main/assets/models/{standard,keyboard,gamepad}`）遵循 [MIT 协议](../app/src/main/assets/LICENSE-MIT)。
