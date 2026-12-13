# Framed Open Camera

An open-source Android camera coach and film-lab app inspired by Framed (`shootframed.com`), built with **Kotlin**, **Jetpack Compose**, **AndroidX CameraX**, and **ML Kit Object Detection**.

## Features

### 1. Live Viewfinder & CameraX Controls
- Full-screen CameraX viewfinder with **3:4**, **4:5**, **1:1**, and **9:16** aspect ratios.
- Tap-to-focus & metering (`FocusMeteringAction`).
- Auto Exposure (EV) slider and **Camera2Interop** manual **ISO** & **Shutter Speed** controls.
- Real-time **Spirit Level** HUD powered by `SensorManager` (accelerometer + magnetometer).

### 2. On-Device AI Framing Coach
- **ML Kit Object Detection** (`STREAM_MODE`) running on the CameraX `ImageAnalysis` pipeline.
- **Auto-Frame**: Detects the primary subject and computes an optimal Rule-of-Thirds target frame.
- **Draw Frame**: Touch-and-drag directly on the viewfinder to define a custom target frame.
- **Live Guidance HUD**: Real-time cues (`Move Left`, `Move Right`, `Tilt Up/Down`, `Step Back`, `Move Closer`, `Level Horizon`) with an emerald-green ready shutter when aligned.
- **Pose Overlays**: Vector posing guides (*Portrait*, *Waist-Up*, *Full Body*, *Thirds Grid*).

### 3. Post-Shot Film Lab & Borders
- Non-destructive film stock presets (*Natural*, *Portra 400*, *Cinestill 800T*, *Ilford HP5 B&W*, *Fuji Pro 400H*, *Kodachrome 64*).
- Fine-grained controls for **Exposure**, **Contrast**, **Film Grain**, **Halation**, and **Vignette**.
- Export borders: **None**, **Gallery White**, **Paper**, **Black**, **Negative** (35mm rebate), and **Specs** (auto-prints focal length, aperture, shutter speed, ISO from EXIF + optional date stamp).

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

## Building & Testing

```bash
./gradlew testDebugUnitTest assembleDebug
```

- **Min SDK**: 26 (Android 8.0)
- **Target / Compile SDK**: 35
- **CI**: Automated unit tests and debug APK builds via `.github/workflows/android-ci.yml`.

## License

Licensed under the **GNU General Public License v3.0 (GPL-3.0)**. See [LICENSE](LICENSE) for details.
