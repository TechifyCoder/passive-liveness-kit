# `passive-liveness-kit` — Build & Implementation Progress

## Phase Checklist

### Phase 0: Specification & Repository Setup
- [x] Create `SPEC.md` locking architectural contract
- [x] Create `PROGRESS.md` for phase and signature tracking
- [x] Initialize Gradle multi-module setup (`settings.gradle.kts`, root `build.gradle.kts`, `gradle.properties`, `.gitignore`, Gradle wrapper, `jitpack.yml` with `jdk: openjdk17`)
- [ ] Configure `:liveness-core` (`org.jetbrains.kotlin.jvm`) and `:liveness-android` (`com.android.library`, `minSdk = 30`, `compileSdk = 35`, `api(project(":liveness-core"))`)

### Phase 1: Core Models & Contracts (`:liveness-core` `.model`)
- [ ] Implement core data models and enums in `com.passiveliveness.core.model` (e.g., `GrayscaleFrame`, `OpticsData`, `OpticsStatus`, `SessionSummary`, and configuration/result types)
- [ ] Enforce Java interoperability (`@JvmOverloads`, clean types, no Kotlin-only inline/value classes in public signatures) and zero `android.*` imports

### Phase 2: Core Algorithms (`:liveness-core` `.algorithm`)
- [ ] Implement `DHashCalculator` (9x8 downscale, unsigned `toInt() and 0xFF` horizontal comparison, 64-bit `Long` hash, Hamming distance)
- [ ] Implement `TemporalHashAnalyzer` (`STATIC_IMAGE_FROZEN`, `INTRA_SESSION_LOOP` >= 3 frames, `CROSS_DAY_REPLAY`, static freeze guard for still students)
- [ ] Implement `ScaleParadoxAnalyzer` (pinhole camera equation, `OpticsStatus.UNSUPPORTED` fallback when `opticsData == null`, `calibrationLevel == UNCALIBRATED`, or any input `<= 0`)
- [ ] Add unit tests covering all algorithms and edge cases

### Phase 3: Session Engine (`:liveness-core` `.engine`)
- [ ] Implement `PassiveLivenessEngine` (frame check orchestration, face presence ratio & consecutive misses tracking, dynamic weights between `FULL_OPTICS_AND_HASH` and `HASH_ONLY_FALLBACK`, 0–100 score + `SessionSummary`)
- [ ] Add unit tests for long-duration low-frequency sessions, replay detections, fallback weighting, and Java-interop consumption

### Phase 4: Android Thin Adapter (`:liveness-android`)
- [ ] Implement `Bitmap` and CameraX `ImageProxy` (Y-plane) converters to `GrayscaleFrame` in `com.passiveliveness.android`
- [ ] Implement `OpticsData` extraction via `CameraCharacteristics` + `Camera2Interop`
- [ ] Implement thin Android facade delegating to `:liveness-core`
- [ ] Add tests validating frame/Y-plane conversion and optics metadata extraction

### Phase 5: Publishing & Verification
- [ ] Configure `maven-publish` for `:liveness-core` and `:liveness-android` and verify `jitpack.yml` (`jdk: openjdk17`)
- [ ] Verify offline/zero-permission/zero-ML constraints, <50 KB artifact footprint target, and passing Gradle build & test suite (`publishToMavenLocal`)

---

## Implemented Files & Public Signatures

### Root Build & Configuration Files (No Kotlin or module Gradle files yet)
- `settings.gradle.kts` — Root name `passive-liveness-kit`, `google()` / `mavenCentral()` repositories, includes `:liveness-core` (`:liveness-android` commented out until Phase 4).
- `build.gradle.kts` — Root plugin declarations (`apply false`): `org.jetbrains.kotlin.jvm` (`2.0.21`), `org.jetbrains.kotlin.android` (`2.0.21`), `com.android.library` (`8.7.3`).
- `gradle.properties` — JVM args, AndroidX, Kotlin official code style, `GROUP=com.github.passiveliveness`, `VERSION_NAME=0.1.0`.
- `jitpack.yml` — Configured with `jdk: openjdk17`.
- `.gitignore` — Standard Android/Kotlin/Gradle ignores (preserving `gradle/wrapper/gradle-wrapper.jar`).
- `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties` — Gradle `8.11.1` wrapper.
- `liveness-core/` — Empty placeholder directory so Gradle configures `:liveness-core` cleanly before Phase 1.

*(No Kotlin source files or public signatures implemented yet.)*

---

## Last Build Status

- **Status:** `BUILD SUCCESSFUL` (`./gradlew tasks` and `./gradlew projects` passed with 0 errors)
- **Toolchain Versions:**
  - **Gradle Wrapper:** `8.11.1`
  - **Kotlin:** `2.0.21` (`org.jetbrains.kotlin.jvm`, `org.jetbrains.kotlin.android`)
  - **Android Gradle Plugin (AGP):** `8.7.3` (`com.android.library`)
  - **Target JitPack JDK:** `openjdk17`
  - **Local Verification JDK:** `21.0.11` (`C:\Users\satish patel\.jdks\jbr-21.0.11` via `JAVA_HOME`)
- **Last Checked:** 2026-12-28

---

## Known Notes / Decisions

- **2026-12-28:** Locked architectural contract in `SPEC.md`. `:liveness-core` must remain 100% pure Kotlin JVM (KMP-ready, primitive `ByteArray` pixels, zero `android.*` imports, strict Java interoperability). `:liveness-android` serves strictly as a thin adapter (`minSdk = 30`, `compileSdk = 35`) with zero permissions, services, alarms, network, or ML dependencies.
- **2026-12-28:** Initialized Gradle Wrapper `8.11.1` (8.9+ compatible with AGP `8.7.3`, Kotlin `2.0.21`, and JDK 17/21). Added an empty `liveness-core/` directory because Gradle disallows `include(":liveness-core")` when the module directory does not exist on disk; `:liveness-android` remains commented out in `settings.gradle.kts` until Phase 4.
- **2026-12-28:** Default `java` on local Windows `PATH` is JDK 25, which is unsupported by Gradle `8.11.1` / AGP `8.7.3` / Kotlin `2.0.21`. Local Gradle verification was executed with `JAVA_HOME=C:\Users\satish patel\.jdks\jbr-21.0.11` (JDK 21), without hardcoding any machine-specific `org.gradle.java.home` into `gradle.properties`.
