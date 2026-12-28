# `passive-liveness-kit` — Build & Implementation Progress

## Phase Checklist

### Phase 0: Specification & Repository Setup
- [x] Create `SPEC.md` locking architectural contract
- [x] Create `PROGRESS.md` for phase and signature tracking
- [x] Initialize Gradle multi-module setup (`settings.gradle.kts`, root `build.gradle.kts`, `gradle.properties`, `.gitignore`, Gradle wrapper, `jitpack.yml` with `jdk: openjdk17`)
- [x] Configure `:liveness-core` (`org.jetbrains.kotlin.jvm`, JVM 17 toolchain, JUnit 5, `maven-publish` `"release"` publication)
- [x] Configure `:liveness-android` (`com.android.library`, `minSdk = 30`, `compileSdk = 35`, `api(project(":liveness-core"))`)

### Phase 1: Core Models & Contracts (`:liveness-core` `.model`)
- [x] Implement input models & configuration (`LivenessConfig`, `CalibrationLevel`, `GrayscaleFrame`, `FaceBox`, `OpticsData`) with `@JvmOverloads` and zero `android.*` imports
- [x] Implement output/status models (`OpticsStatus`, `LivenessMode`, `SpoofFlag`, `OpticsCheckResult`, `DHashCheckResult`, `FrameCheckResult`, `SessionSummary`) in `com.passiveliveness.core.model`
- [x] Enforce Java interoperability (`@JvmOverloads`, clean types, no Kotlin-only inline/value classes in public signatures) and unit tests (`ModelsTest`) across all Phase 1 models

### Phase 2: Core Algorithms (`:liveness-core` `.algorithm`)
- [x] Implement `DHashCalculator` (9x8 area-averaged downscale, unsigned `toInt() and 0xFF` horizontal comparison, 64-bit `Long` hash, Hamming distance)
- [x] Implement `TemporalHashAnalyzer` (`STATIC_IMAGE_FROZEN`, `INTRA_SESSION_LOOP` >= 3 frames, `CROSS_DAY_REPLAY`, static freeze guard for still students)
- [x] Implement `ScaleParadoxAnalyzer` (pinhole camera equation, `OpticsStatus.UNSUPPORTED` fallback when `opticsData == null` or `calibrationLevel == UNCALIBRATED`, `OpticsStatus.INVALID_DATA` for invalid/non-positive inputs)
- [x] Add unit tests covering all algorithms and edge cases (`DHashCalculatorTest`, `TemporalHashAnalyzerTest`, `ScaleParadoxAnalyzerTest`)

### Phase 3: Session Engine (`:liveness-core` `.engine`)
- [x] Implement `PassiveLivenessEngine` (frame check orchestration, face presence ratio & consecutive misses tracking, dynamic weights between `FULL_OPTICS_AND_HASH` and `HASH_ONLY_FALLBACK`, 0–100 score + `SessionSummary`)
- [x] Add unit tests for long-duration low-frequency sessions, replay detections, fallback weighting, and Java-interop consumption (`PassiveLivenessEngineTest`, `JavaInteropTest`)

### Phase 4: Android Thin Adapter (`:liveness-android`)
- [x] Implement `Bitmap` and CameraX `ImageProxy` (Y-plane) converters to `GrayscaleFrame` in `com.passiveliveness.android` (`FrameConverters`)
- [x] Implement `OpticsData` extraction via `CameraCharacteristics` + `Camera2Interop` (`FocusDistanceTracker`, `CameraOpticsExtractor`)
- [x] Implement thin Android facade delegating to `:liveness-core` (`AndroidLivenessAdapter`)
- [x] Add tests validating frame/Y-plane conversion and optics metadata extraction (`AndroidAdapterUnitTest`)

### Phase 5: Publishing & Verification
- [x] Configure `maven-publish` for `:liveness-core` and `:liveness-android` and verify `jitpack.yml` (`jdk: openjdk17`)
- [x] Verify offline/zero-permission/zero-ML constraints, <50 KB artifact footprint target, R8/ProGuard consumer rules, `README.md`, and passing `./gradlew clean check publishToMavenLocal`

---

## Implemented Files & Public Signatures

### Root Build & Configuration Files
- `settings.gradle.kts` — Root name `passive-liveness-kit`, Foojay toolchain resolver (`0.9.0`), `google()` / `mavenCentral()` repositories, includes `:liveness-core` and `:liveness-android`.
- `build.gradle.kts` — Root plugin declarations (`apply false`): `org.jetbrains.kotlin.jvm` (`2.0.21`), `org.jetbrains.kotlin.android` (`2.0.21`), `com.android.library` (`8.7.3`).
- `gradle.properties` — JVM args, AndroidX, Kotlin official code style, `GROUP=com.github.passiveliveness`, `VERSION_NAME=0.1.0`.
- `jitpack.yml` — Configured with `jdk: openjdk17`.
- `.gitignore` — Standard Android/Kotlin/Gradle ignores (preserving `gradle/wrapper/gradle-wrapper.jar`).
- `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties` — Gradle `8.11.1` wrapper.
- `liveness-core/build.gradle.kts` — Pure Kotlin JVM library (`org.jetbrains.kotlin.jvm`, `java-library`, `maven-publish`), `jvmToolchain(17)`, JUnit 5, `MavenPublication("release")` with `artifactId = "liveness-core"`, stdlib-only `runtimeClasspath`.
- `liveness-android/build.gradle.kts` — Android library adapter (`com.android.library`, `org.jetbrains.kotlin.android`, `maven-publish`), `namespace = "com.passiveliveness.android"`, `compileSdk = 35`, `minSdk = 30`, Java/Kotlin 17, `api(project(":liveness-core"))`, `androidx.camera:camera-core:1.4.0`, `androidx.camera:camera-camera2:1.4.0`, `junit:junit:4.13.2`, `MavenPublication("release")` with `artifactId = "liveness-android"`.
- `liveness-android/src/main/AndroidManifest.xml` — Minimal `<manifest />` with zero `<uses-permission>`, `<service>`, or `<activity>` tags.
- `liveness-android/consumer-rules.pro` — Keeps public/protected API classes, enums, and Kotlin metadata in `com.passiveliveness.core.**` and `com.passiveliveness.android.**` safe under R8/ProGuard minification.
- `README.md` — Problem statement, highlights, JitPack installation coordinates for `:liveness-core` and `:liveness-android`, Kotlin & Java usage examples, and Honest Limitations & Threat Model.

### `:liveness-core` Production Sources (`com.passiveliveness.core.model`)
- `liveness-core/src/main/kotlin/com/passiveliveness/core/model/LivenessConfig.kt`
  - `data class LivenessConfig @JvmOverloads constructor(...)`:
    - `minValidFaceHeightCm: Float = 11.0f`
    - `maxValidFaceHeightCm: Float = 35.0f`
    - `staticHammingThreshold: Int = 1`
    - `maxConsecutiveStaticFrames: Int = 4`
    - `loopHammingThreshold: Int = 4`
    - `minLoopSequenceLength: Int = 3`
    - `crossDayHammingThreshold: Int = 4`
    - `minCrossDayMatchesToFlag: Int = 3`
    - `maxConsecutiveFaceMisses: Int = 4`
    - `minFacePresenceRatio: Float = 0.70f`
    - `minPassScore: Int = 65`
    - `minOpticsSpoofFramesToFlag: Int = 2`
- `liveness-core/src/main/kotlin/com/passiveliveness/core/model/FrameInputs.kt`
  - `enum class CalibrationLevel` (`CALIBRATED`, `APPROXIMATE`, `UNCALIBRATED`, `UNKNOWN`)
  - `class GrayscaleFrame @JvmOverloads constructor(val pixels: ByteArray, val width: Int, val height: Int, val timestampMs: Long = System.currentTimeMillis())`
  - `data class FaceBox @JvmOverloads constructor(val heightRatio: Float, val confidence: Float = 1.0f)`
  - `data class OpticsData @JvmOverloads constructor(val focusDistanceDiopters: Float, val focalLengthMm: Float, val sensorAxisMm: Float, val calibrationLevel: CalibrationLevel = CalibrationLevel.UNKNOWN)`
- `liveness-core/src/main/kotlin/com/passiveliveness/core/model/LivenessResults.kt`
  - `enum class OpticsStatus` (`VALID_HUMAN_SCALE`, `TOO_SMALL_LIKELY_SCREEN`, `TOO_LARGE_ANOMALY`, `UNSUPPORTED`, `INVALID_DATA`)
  - `enum class LivenessMode` (`FULL_OPTICS_AND_HASH`, `HASH_ONLY_FALLBACK`)
  - `enum class SpoofFlag` (`SCREEN_SCALE_PARADOX`, `STATIC_IMAGE_FROZEN`, `INTRA_SESSION_LOOP`, `CROSS_DAY_REPLAY`, `NO_FACE_DETECTED`, `CONSECUTIVE_MISS_LIMIT_EXCEEDED`, `LOW_FACE_PRESENCE`)
  - `data class OpticsCheckResult(val status: OpticsStatus, val estimatedFaceHeightCm: Float?, val focusDistanceMeters: Float?)`
  - `data class DHashCheckResult(val frameHash: Long, val minDistanceToPrevious: Int?, val isStaticFlagged: Boolean, val isLoopDetected: Boolean, val isCrossDayReplayDetected: Boolean)`
  - `data class FrameCheckResult(val frameIndex: Int, val timestampMs: Long, val faceDetected: Boolean, val opticsResult: OpticsCheckResult, val hashResult: DHashCheckResult, val flags: Set<SpoofFlag>, val modeUsed: LivenessMode)`
  - `data class SessionSummary(val totalFrames: Int, val framesWithFace: Int, val facePresenceRatio: Float, val livenessScore: Int, val isPassed: Boolean, val modeUsed: LivenessMode, val triggeredFlags: Set<SpoofFlag>, val opticsSpoofFrameCount: Int, val opticsValidFrameCount: Int, val sessionHashes: LongArray)` (content-based `equals`/`hashCode`)

### `:liveness-core` Production Sources (`com.passiveliveness.core.algorithm`)
- `liveness-core/src/main/kotlin/com/passiveliveness/core/algorithm/DHashCalculator.kt`
  - `object DHashCalculator`:
    - `@JvmStatic fun compute(frame: GrayscaleFrame): Long`
    - `@JvmStatic fun hammingDistance(hashA: Long, hashB: Long): Int`
- `liveness-core/src/main/kotlin/com/passiveliveness/core/algorithm/TemporalHashAnalyzer.kt`
  - `class TemporalHashAnalyzer @JvmOverloads constructor(private val config: LivenessConfig = LivenessConfig())`:
    - `@JvmOverloads fun reset(historicalHashes: LongArray = LongArray(0))`
    - `fun analyze(frameHash: Long): DHashCheckResult`
    - `fun exportSessionHashes(): LongArray`
- `liveness-core/src/main/kotlin/com/passiveliveness/core/algorithm/ScaleParadoxAnalyzer.kt`
  - `class ScaleParadoxAnalyzer @JvmOverloads constructor(private val config: LivenessConfig = LivenessConfig())`:
    - `fun analyze(faceBox: FaceBox?, opticsData: OpticsData?): OpticsCheckResult`

### `:liveness-core` Production Sources (`com.passiveliveness.core.engine`)
- `liveness-core/src/main/kotlin/com/passiveliveness/core/engine/PassiveLivenessEngine.kt`
  - `class PassiveLivenessEngine @JvmOverloads constructor(private val config: LivenessConfig = LivenessConfig())`:
    - `@Synchronized @JvmOverloads fun startSession(historicalHashes: LongArray = LongArray(0))`
    - `@Synchronized @JvmOverloads fun processFrame(frame: GrayscaleFrame, faceBox: FaceBox?, opticsData: OpticsData? = null): FrameCheckResult`
    - `@Synchronized fun finishSession(): SessionSummary`
    - `@Synchronized fun reset()`

### `:liveness-android` Production Sources (`com.passiveliveness.android`)
- `liveness-android/src/main/kotlin/com/passiveliveness/android/FrameConverters.kt`
  - `object FrameConverters`:
    - `@JvmStatic @JvmOverloads fun fromBitmap(bitmap: Bitmap, timestampMs: Long = System.currentTimeMillis()): GrayscaleFrame`
    - `@JvmStatic @JvmOverloads fun fromYPlane(yBuffer: ByteBuffer, width: Int, height: Int, rowStride: Int, pixelStride: Int, timestampMs: Long = System.currentTimeMillis()): GrayscaleFrame`
    - `@JvmStatic @JvmOverloads fun fromImageProxy(imageProxy: ImageProxy, timestampMs: Long = System.currentTimeMillis()): GrayscaleFrame`
- `liveness-android/src/main/kotlin/com/passiveliveness/android/FocusDistanceTracker.kt`
  - `class FocusDistanceTracker : CameraCaptureSession.CaptureCallback`:
    - `@Volatile var latestFocusDistanceDiopters: Float?` (private set)
    - `@Volatile var lastUpdatedTimestampMs: Long` (private set)
    - `fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult)`
    - `fun reset()`
    - `@JvmOverloads fun getLatestFocusDistance(maxAgeMs: Long = 5000L): Float?`
- `liveness-android/src/main/kotlin/com/passiveliveness/android/CameraOpticsExtractor.kt`
  - `object CameraOpticsExtractor`:
    - `@JvmStatic fun resolveSensorAxisMm(physicalWidthMm: Float, physicalHeightMm: Float, imageRotationDegrees: Int): Float`
    - `@JvmStatic fun mapCalibrationLevel(androidCalibration: Int?): CalibrationLevel`
    - `@JvmStatic fun extractOpticsData(characteristics: CameraCharacteristics, focusDistanceDiopters: Float?, imageRotationDegrees: Int): OpticsData`
    - `@JvmStatic @JvmOverloads fun extractOpticsData(characteristics: CameraCharacteristics, tracker: FocusDistanceTracker, imageRotationDegrees: Int, maxAgeMs: Long = 5000L): OpticsData`
    - `@JvmStatic fun isOpticsSupported(characteristics: CameraCharacteristics): Boolean`
- `liveness-android/src/main/kotlin/com/passiveliveness/android/AndroidLivenessAdapter.kt`
  - `class AndroidLivenessAdapter @JvmOverloads constructor(config: LivenessConfig = LivenessConfig())`:
    - `@JvmOverloads fun startSession(historicalHashes: LongArray = LongArray(0))`
    - `@JvmOverloads fun processBitmap(bitmap: Bitmap, faceBox: FaceBox?, opticsData: OpticsData? = null, timestampMs: Long = System.currentTimeMillis()): FrameCheckResult`
    - `@JvmOverloads fun processImageProxy(imageProxy: ImageProxy, faceBox: FaceBox?, opticsData: OpticsData? = null, timestampMs: Long = System.currentTimeMillis()): FrameCheckResult`
    - `fun finishSession(): SessionSummary`
    - `fun reset()`

### `:liveness-core` Test Sources
- `liveness-core/src/test/kotlin/com/passiveliveness/core/model/ModelsTest.kt` — 7 unit tests covering `LivenessConfig`, `GrayscaleFrame`, `FaceBox`, `OpticsData`, and `SessionSummary`.
- `liveness-core/src/test/kotlin/com/passiveliveness/core/algorithm/DHashCalculatorTest.kt` — 7 unit tests covering identical frames, signed-byte-crossing horizontal gradients, `+25` brightness shift invariance, `±3` sensor noise resilience on `640x480`, inverted scenes, edge dimensions (`9x8`, `137x99`, `1280x720`), and Hamming distance math.
- `liveness-core/src/test/kotlin/com/passiveliveness/core/algorithm/TemporalHashAnalyzerTest.kt` — 6 unit tests covering normal study session, focused still student tolerance, frozen photo static detection without loop false positive, looped dynamic video with noise, cross-day replay threshold, and `exportSessionHashes()`/`reset()`.
- `liveness-core/src/test/kotlin/com/passiveliveness/core/algorithm/ScaleParadoxAnalyzerTest.kt` — 6 unit tests covering real human scale (~1.82m / 19.39 cm), laptop screen spoof (~30 cm / 5.12 cm), phone screen spoof (~20 cm / 2.84 cm), giant anomaly (10m AF), null/uncalibrated `UNSUPPORTED`, and zero/NaN/negative/null-face `INVALID_DATA`.
- `liveness-core/src/test/kotlin/com/passiveliveness/core/engine/PassiveLivenessEngineTest.kt` — 8 unit tests covering 40-frame 30-min study session, single autofocus glitch tolerance, laptop screen spoof failure, fallback-mode intra-session loop attack, cross-day replay attack, uncalibrated/null optics fallback (`100` score), consecutive misses exceeded, and empty session.
- `liveness-core/src/test/java/com/passiveliveness/core/JavaInteropTest.java` — 1 pure Java JUnit 5 test verifying default `@JvmOverloads` constructors/methods and `DHashCalculator`/`PassiveLivenessEngine` consumption from Java.

### `:liveness-android` Test Sources
- `liveness-android/src/test/kotlin/com/passiveliveness/android/AndroidAdapterUnitTest.kt` — 6 JUnit 4 unit tests covering `FrameConverters.fromYPlane` (tightly packed, row-padded, interleaved stride `2`, non-mutation of caller `ByteBuffer.position()`), `CameraOpticsExtractor.resolveSensorAxisMm` (`0`, `90`, `180`, `270`, `-90`), and `CameraOpticsExtractor.mapCalibrationLevel` (all Android constants + `null` + unknown).

---

## Last Build Status

- **Status:** `BUILD SUCCESSFUL` (`./gradlew clean check publishToMavenLocal` passed cleanly across both modules)
  - **`:liveness-core:test`:** 35/35 Kotlin & Java tests passed (`ModelsTest` 7, `DHashCalculatorTest` 7, `TemporalHashAnalyzerTest` 6, `ScaleParadoxAnalyzerTest` 6, `PassiveLivenessEngineTest` 8, `JavaInteropTest` 1); 0 skipped, 0 failures, 0 errors.
  - **`:liveness-android:testDebugUnitTest` & `:liveness-android:testReleaseUnitTest`:** 6/6 unit tests passed (`AndroidAdapterUnitTest`); 0 skipped, 0 failures, 0 errors.
  - **Android Lint (`:liveness-android:lintDebug`):** 0 errors, 2 informational `GradleDependency` warnings for CameraX `1.4.0`.
  - **Published Maven Local Artifacts (`~/.m2/repository/com/github/passiveliveness/`):**
    - `liveness-core-0.1.0.jar`: `39,682` bytes (~38.8 KB) + `liveness-core-0.1.0.pom` (`1,008` bytes)
    - `liveness-android-0.1.0.aar`: `13,187` bytes (~12.9 KB) + `liveness-android-0.1.0-sources.jar` (`5,783` bytes) + `liveness-android-0.1.0.pom` (`1,617` bytes)
  - **Release Manifest Check:** Only `<uses-sdk android:minSdkVersion="30" />` — zero permissions, zero services, zero `android.*` imports in `:liveness-core`.
- **Toolchain Versions:**
  - **Gradle Wrapper:** `8.11.1`
  - **Kotlin:** `2.0.21` (`org.jetbrains.kotlin.jvm`, `org.jetbrains.kotlin.android`)
  - **Android Gradle Plugin (AGP):** `8.7.3` (`com.android.library`)
  - **Target / Provisioned Toolchain JDK:** `17` (Temurin `17.0.21.1+2` provisioned locally via Foojay `0.9.0`; `openjdk17` on JitPack)
  - **JUnit:** `5.11.3` (`org.junit.jupiter:junit-jupiter:5.11.3` + `org.junit.platform:junit-platform-launcher`)
- **Last Checked:** 2026-12-28

---

## Known Notes / Decisions

- **2026-12-28:** Locked architectural contract in `SPEC.md`. `:liveness-core` must remain 100% pure Kotlin JVM (KMP-ready, primitive `ByteArray` pixels, zero `android.*` imports, strict Java interoperability). `:liveness-android` serves strictly as a thin adapter (`minSdk = 30`, `compileSdk = 35`) with zero permissions, services, alarms, network, or ML dependencies.
- **2026-12-28:** Initialized Gradle Wrapper `8.11.1` (8.9+ compatible with AGP `8.7.3`, Kotlin `2.0.21`, and JDK 17/21). Enabled `:liveness-android` in `settings.gradle.kts` (`compileSdk = 35`, `minSdk = 30`) with Android SDK Build-Tools `34.0.0` and Platform `35` installed locally.
- **2026-12-28:** Default `java` on local Windows `PATH` is JDK 25, which is unsupported by Gradle `8.11.1` / AGP `8.7.3` / Kotlin `2.0.21`. Added `org.gradle.toolchains.foojay-resolver-convention` (`0.9.0`) to `settings.gradle.kts` so `jvmToolchain(17)` auto-provisions OpenJDK 17 (`Temurin-17.0.21.1+2`) cleanly when JDK 17 is absent locally, and ran Gradle with `JAVA_HOME` pointing to JDK 21/17 without hardcoding any machine-local path in `gradle.properties`.
