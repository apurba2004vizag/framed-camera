<p align="center">
  <img src="docs/logo.jpg" alt="Framed Open Camera" width="110" />
</p>

# Framed Open Camera

[![Android CI](https://github.com/apurba2004vizag/framed-camera/actions/workflows/android-ci.yml/badge.svg)](https://github.com/apurba2004vizag/framed-camera/actions/workflows/android-ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/apurba2004vizag/framed-camera?label=Download%20APK&color=22c55e)](https://github.com/apurba2004vizag/framed-camera/releases/latest)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)

An open-source Android camera coach and film-lab app inspired by Framed (`shootframed.com`), built with **Kotlin**, **Jetpack Compose**, **AndroidX CameraX**, and **ML Kit Object Detection**.

---

## Download

| Channel | Link | Notes |
| :--- | :--- | :--- |
| **GitHub Releases (Recommended)** | **[Download Latest APK](https://github.com/apurba2004vizag/framed-camera/releases/latest/download/framed-camera-debug.apk)** | Direct `.apk` download (Android 8.0+ / API 26+) |
| **All Versions** | **[Browse All Releases](https://github.com/apurba2004vizag/framed-camera/releases)** | Release notes & version history |
| **Project Website** | **[framed-camera Pages](https://apurba2004vizag.github.io/framed-camera/)** | Landing page & quick install guide |
| **Nightly / CI Builds** | **[GitHub Actions](https://github.com/apurba2004vizag/framed-camera/actions)** | Latest `main` build artifact (`framed-camera-debug-apk`) |

---

## Features

### 1. Live Viewfinder & CameraX Controls
- Full-screen CameraX viewfinder with **3:4**, **4:5**, **1:1**, and **9:16** aspect ratios.
- Tap-to-focus & metering (`FocusMeteringAction`).
- Auto Exposure (EV) slider and **Camera2Interop** manual **ISO** & **Shutter Speed** controls.
- Real-time **Spirit Level** HUD powered by `SensorManager` (accelerometer + magnetometer).
- Device-supported CameraX **HDR** and **Night** extensions, selected automatically from scene analysis.
- **RAW/DNG + JPEG** capture on RAW-capable cameras, alongside the **RAW-TUNED** JPEG mode.
- Accurate 35mm-equivalent focal length in exported photo metadata and standardized shutter fractions.
- Pinch-to-zoom, flash controls, and a switchable **3×3 Rule-of-Thirds grid**.

### 2. On-Device AI Framing Coach
- **ML Kit Object Detection** (`STREAM_MODE`) running on the CameraX `ImageAnalysis` pipeline.
- **Auto-Frame**: Detects the primary subject and computes an optimal Rule-of-Thirds target frame.
- **Draw Frame**: Touch-and-drag directly on the viewfinder to define a custom target frame.
- **Live Guidance HUD**: Real-time cues (`Move Left`, `Move Right`, `Tilt Up/Down`, `Step Back`, `Move Closer`, `Level Horizon`) with an emerald-green ready shutter when aligned.
- **Pose Overlays**: Vector posing guides (*Portrait*, *Street*, *Couple*, *Waist-Up*, *Full Body*).

### 3. Post-Shot Film Lab & Borders
- Non-destructive film stock presets (*Natural*, *Portra 400*, *Cinestill 800T*, *Ilford HP5 B&W*, *Fuji Pro 400H*, *Kodachrome 64*).
- Fine-grained controls for **Exposure**, **Contrast**, **Film Grain**, **Halation**, and **Vignette**.
- Export borders: **None**, **Gallery White**, **Warm Paper**, **Matte Black**, **Negative** (35mm rebate), and **Specs** (EXIF text and date stamp can be toggled separately).
- Tap the last-photo thumbnail beside the shutter to reopen a capture in the Film Lab.

---

## Architecture (MVVM)

```text
app/src/main/java/com/framed/camera/
├── camera/   # CameraX lifecycle, Camera2Interop manual controls, aspect ratios, spirit level sensor
├── vision/   # ML Kit SubjectAnalyzer, FramingCoachEngine, PoseOverlayCatalog
├── editor/   # FilmProcessor, FilmPreset, FrameBorderRenderer, ExifMetadata, MediaStoreExporter
└── ui/       # Jetpack Compose screens (CameraScreen, FilmLabScreen, overlays, theme)
```

## Screenshots

| Live Viewfinder & AI Coach | Manual Controls | Film Lab & Specs Border |
| :---: | :---: | :---: |
| *Placeholder — add screenshot* | *Placeholder — add screenshot* | *Placeholder — add screenshot* |

## Building & Releasing

Install JDK 17, Android SDK 35, and Gradle 8.10.2. From the repository root, run:

```bash
gradle testDebugUnitTest assembleDebug
```

- **Min SDK**: 26 (Android 8.0)
- **Target / Compile SDK**: 35
- **CI**: Automated unit tests and debug APK builds via `.github/workflows/android-ci.yml`.
- **Releases**: Push a version tag (e.g. `git tag v0.1.0 && git push origin v0.1.0`) or run **Release APK** from the Actions tab with a `vMAJOR.MINOR.PATCH` tag. The workflow tests the app, builds a versioned debug APK, and attaches it to a GitHub Release.
- **Website**: GitHub Pages deploys the download page from `docs/` whenever it changes on `main`.

## Contributing

Contributions and bug reports are welcome. Before starting substantial work, open an issue to discuss the proposed change.

1. Fork the repository and branch from `main`; keep each pull request focused.
2. Follow the existing Kotlin, Jetpack Compose, and MVVM patterns. Keep camera, vision, editor, and UI responsibilities in their respective packages.
3. Add or update focused JVM tests under `app/src/test/java/com/framed/camera/` when behavior changes.
4. Run `gradle testDebugUnitTest assembleDebug` and include relevant device/API-level details for camera-specific changes.
5. Open a pull request describing the user-visible change, testing performed, and any hardware limitations. Avoid committing generated APKs, local configuration, or signing credentials.

## License

Licensed under the **GNU General Public License v3.0 (GPL-3.0)**. See [LICENSE](LICENSE) for details.
