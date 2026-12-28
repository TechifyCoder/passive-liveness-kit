# `passive-liveness-kit` — Locked Architectural Specification

## 1. Overview

- **Project Name:** `passive-liveness-kit`
- **Goal:** Ultra-lightweight (<50 KB), 100% offline, zero-ML passive liveness and screen-replay detection library designed for long-duration (e.g., 30-minute) low-frequency (1 frame every 30–50s) camera sessions.

---

## 2. Strict Rules & Constraints

- **Forbidden Capabilities & Dependencies:**
  - NO internet permission
  - NO network calls
  - NO ML models
  - NO MediaPipe dependency
  - NO Android permissions
  - NO `ForegroundService`
  - NO `Alarm` logic
- **Java Interoperability:**
  - All public Kotlin classes and methods in `:liveness-core` MUST be Java-interoperable (`@JvmOverloads`, clean types, no Kotlin-only `inline` / `value` classes in public signatures).
- **Platform Purity & KMP Readiness:**
  - `:liveness-core` MUST contain ZERO `android.*` imports.
  - `:liveness-core` MUST stay Kotlin Multiplatform-ready (pure math + primitive `ByteArray` pixels).

---

## 3. Module Structure

### 3.1 `:liveness-core`
- **Plugin / Type:** 100% Pure Kotlin JVM library (`org.jetbrains.kotlin.jvm`).
- **Constraints:** ZERO `android.*` imports allowed. Must stay Kotlin Multiplatform-ready (pure math + primitive `ByteArray` pixels).
- **Base Package:** `com.passiveliveness.core`
- **Subpackages:**
  - `com.passiveliveness.core.model`
  - `com.passiveliveness.core.algorithm`
  - `com.passiveliveness.core.engine`

### 3.2 `:liveness-android`
- **Plugin / Type:** Thin Android library adapter (`com.android.library`, `minSdk = 30`, `compileSdk = 35`).
- **Dependency:** Depends on `:liveness-core` via `api(project(":liveness-core"))`.
- **Base Package:** `com.passiveliveness.android`
- **Responsibility:** Only converts Android `Bitmap` / CameraX `ImageProxy` (Y-plane) to `GrayscaleFrame`, extracts `OpticsData` using `CameraCharacteristics` + `Camera2Interop`, and provides a thin facade.

---

## 4. Core Algorithms

### 4.1 64-bit dHash (`DHashCalculator`)
- Downscales a grayscale `ByteArray` to `9x8`.
- Compares adjacent horizontal pixels using unsigned byte values (`toInt() and 0xFF`).
- Outputs a 64-bit `Long` hash and computes Hamming distance between hashes.

### 4.2 Temporal Hash Analysis (`TemporalHashAnalyzer`)
- Detects:
  - `STATIC_IMAGE_FROZEN`
  - `INTRA_SESSION_LOOP` (repeating sequence of >= 3 frames)
  - `CROSS_DAY_REPLAY` (against historical hashes passed by the host app)
- **False-Positive Protection:**
  - Must NOT falsely flag a still, focused student unless pixels are virtually frozen (Hamming distance `<=` static threshold for `N` consecutive frames).

### 4.3 Optics Scale Paradox (`ScaleParadoxAnalyzer`)
- Uses the pinhole camera equation with:
  - `LENS_FOCUS_DISTANCE` (in diopters -> `distanceMm = 1000.0 / diopters`)
  - `focalLengthMm`
  - `sensorAxisMm` (matching frame height axis)
  - `faceHeightRatio`
- Formula:
  ```text
  realFaceHeightCm = (faceHeightRatio * sensorAxisMm * (1000.0 / focusDistanceDiopters) / focalLengthMm) / 10.0
  ```
- **Fallback Behavior:**
  - If `opticsData == null` or `calibrationLevel == UNCALIBRATED` or any input `<= 0`, gracefully return `OpticsStatus.UNSUPPORTED` (fallback mode, zero spoof penalty).

### 4.4 Session Engine (`PassiveLivenessEngine`)
- Orchestrates frame checks across the session.
- Tracks face presence ratio and consecutive misses.
- Dynamically adjusts score weights between `FULL_OPTICS_AND_HASH` and `HASH_ONLY_FALLBACK` modes.
- Produces a `0-100` liveness score and a `SessionSummary`.

---

## 5. Publishing

- Published via **JitPack** using `maven-publish` and `jitpack.yml` (`jdk: openjdk17`).
