# passive-liveness-kit

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

Ultra-lightweight, 100% offline, zero-ML passive liveness and screen-replay detection library for Kotlin and Java, engineered for long-duration, low-frequency camera sessions.

## Why This Exists

Traditional 2-second KYC / selfie liveness SDKs ask users to blink or turn their heads while running heavy neural networks at 30 FPS on the front camera. That approach breaks down for **long-duration (e.g., 30-minute), low-frequency (1 frame every 30–50 seconds)** study, assessment, or back-camera tripod sessions:

- Active challenges interrupt focused users.
- Continuous ML anti-spoofing models drain battery, heat devices, and bloat APK size.
- Long sessions are vulnerable to **screen replays** (holding up a laptop or phone), **frozen images**, **looped video clips**, and **cross-day session replays**.

`passive-liveness-kit` pairs **pinhole optics scale verification** (`ScaleParadoxAnalyzer`) with **64-bit area-averaged dHash temporal analysis** (`DHashCalculator` + `TemporalHashAnalyzer`) inside a stateful `PassiveLivenessEngine`—using zero ML models and zero network calls.

## Key Highlights

- **Zero ML Models:** Consumes normalized `faceHeightRatio` from whatever face detector your app already runs (ML Kit, MediaPipe, custom detector, etc.).
- **100% Offline & Zero Internet:** No network calls, no cloud endpoints, no `INTERNET` permission.
- **Zero Android Permissions:** No `<uses-permission>`, no `ForegroundService`, no `Alarm` logic. The host app owns camera and lifecycle.
- **Ultra-Lightweight Footprint (<50 KB):** Minimal stdlib-only `:liveness-core` JVM artifact and thin `:liveness-android` adapter.
- **Java & Kotlin Friendly:** `@JvmOverloads`, `@JvmStatic`, clean JVM signatures, and zero Kotlin-only `inline`/`value` classes in the public API.
- **KMP-Ready Core:** `:liveness-core` has zero `android.*` imports and operates purely on primitive `ByteArray` luminance pixels and math.

## Modules

| Module | Type | Responsibility |
| --- | --- | --- |
| `:liveness-core` | Pure Kotlin JVM (`jvmToolchain(17)`) | Config/models, `DHashCalculator`, `TemporalHashAnalyzer`, `ScaleParadoxAnalyzer`, `PassiveLivenessEngine` |
| `:liveness-android` | Thin Android Library (`minSdk = 30`, `compileSdk = 35`) | `Bitmap` / CameraX `ImageProxy` (Y-plane) converters, `FocusDistanceTracker` (`Camera2Interop`), `CameraOpticsExtractor`, `AndroidLivenessAdapter` |

## Installation (JitPack)

Add JitPack in your `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

### Android (`:liveness-android` — includes `:liveness-core` transitively)

```kotlin
dependencies {
    implementation("com.github.TechifyCoder.passive-liveness-kit:liveness-android:0.1.0")
}
```

### Pure Kotlin / JVM (`:liveness-core` only)

```kotlin
dependencies {
    implementation("com.github.TechifyCoder.passive-liveness-kit:liveness-core:0.1.0")
}
```

## Quick Usage

### Kotlin (Android + CameraX)

```kotlin
val adapter = AndroidLivenessAdapter()
adapter.startSession(previousDayHashes) // optional LongArray from prior session

// Inside your periodic frame sampler (e.g., every 30-50s):
// Attach `focusTracker` via Camera2Interop.Extender(builder).setSessionCaptureCallback(focusTracker)
val optics = CameraOpticsExtractor.extractOpticsData(
    characteristics = cameraCharacteristics,
    tracker = focusTracker,
    imageRotationDegrees = imageProxy.imageInfo.rotationDegrees,
)
val faceHeightRatio = (detectedFaceBoxHeightPx / uprightFrameHeightPx).coerceIn(0f, 1f)
val frameResult = adapter.processImageProxy(imageProxy, FaceBox(faceHeightRatio), optics)

// End of session:
val summary = adapter.finishSession()
if (!summary.isPassed) { /* inspect summary.livenessScore and summary.triggeredFlags */ }
```

### Java (`:liveness-core`)

```java
PassiveLivenessEngine engine = new PassiveLivenessEngine();
engine.startSession();

// Pass grayscale Y-plane bytes + normalized faceHeightRatio from your detector:
GrayscaleFrame frame = new GrayscaleFrame(yBytes, width, height);
FaceBox faceBox = new FaceBox(faceHeightRatio);
OpticsData optics = new OpticsData(focusDiopters, focalMm, sensorAxisMm, CalibrationLevel.CALIBRATED);

FrameCheckResult check = engine.processFrame(frame, faceBox, optics); // or processFrame(frame, faceBox)
SessionSummary summary = engine.finishSession();
boolean passed = summary.isPassed();
int score = summary.getLivenessScore();
```

## Honest Limitations & Threat Model

1. **Large Display Edge Case (e.g., 55-inch 4K TV at ~1.8m):**
   The pinhole camera equation estimates physical face height via:
   `realFaceHeightCm = (faceHeightRatio * sensorAxisMm * (1000.0 / focusDistanceDiopters) / focalLengthMm) / 10.0`.
   While laptop and phone screens at 20–40 cm produce 2–7 cm faces (`TOO_SMALL_LIKELY_SCREEN`), a life-size face rendered at 1:1 physical scale (~18–22 cm) on a 55-inch 4K TV at ~1.8m will satisfy single-frame human scale. In that scenario, defense relies on temporal replay detection (`STATIC_IMAGE_FROZEN`, `INTRA_SESSION_LOOP`, `CROSS_DAY_REPLAY`) rather than optical scale alone.
2. **`UNCALIBRATED` Hardware Fallback:**
   Many budget or fixed-focus cameras report `LENS_INFO_FOCUS_DISTANCE_CALIBRATION_UNCALIBRATED`, `0f` diopters, or missing lens metadata. `ScaleParadoxAnalyzer` treats these safely as `OpticsStatus.UNSUPPORTED` / `INVALID_DATA`, and `PassiveLivenessEngine` switches cleanly to `LivenessMode.HASH_ONLY_FALLBACK` with zero spoof penalty so genuine users on uncalibrated hardware are never blocked.
3. **Why Checks Should Run on Live 480p/720p RAM Frames:**
   Run `FrameConverters` and `DHashCalculator` on uncompressed 480p/720p CameraX `ImageProxy` Y-plane frames in RAM before any video encoding or downscaling. Even if your app archives low-resolution compressed video for storage, compressed artifacts and tiny resolutions can distort face bounding-box height ratios and introduce quantization differences across frames.

## License

This project is licensed under the MIT License — see the [LICENSE](LICENSE) file for details.
