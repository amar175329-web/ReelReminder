# Release Build & R8 Report (G4)

**Date:** 2026-12-25  
**Branch:** `gap/4-release-build` (base `v6/work` `455e3c5`)  
**Published:** NO (unsigned build verification only; waits for G1 `"KEY OK"`).

## Configuration
- `isMinifyEnabled = true`
- `isShrinkResources = true`
- ProGuard rules (`app/proguard-rules.pro`): keeps `SourceFile`/`LineNumberTable`, Room (`AppDatabase`, `AppDatabase_Impl`, `Converters`, `@Entity` classes, `RoomDatabase` subclasses), serialized enums under `com.reelreminder.app.**`, Coil optional dependency `-dontwarn` rules, and WebView `@JavascriptInterface` / `WebViewClient` rules.

## Verification (REAL)
- Command: `./gradlew --no-daemon lintRelease assembleRelease`
- Result: `BUILD SUCCESSFUL in 5m 55s` (0 lint errors; R8 + resource shrinking clean).
- Artifacts:
  - `app-release-unsigned.apk`: **2,361,441 bytes** (~2.3 MB) — SHA-256 `ff19f35299bd5c598d8237fad44297555c8bed718f0ec946885d4545874401cd`
  - `app-debug.apk` (comparison): **18,989,279 bytes** (~18.1 MB)
  - Size reduction: **87.6%** (-16,627,838 bytes)
  - R8 mapping: `app/build/outputs/mapping/release/mapping.txt` (32 MB)

## NOT RUN
- Cold start timing and runtime smoke test on device: **NOT RUN** (no emulator/device attached). Exact command after signed install: `adb shell am start -W -n com.reelreminder.app/.MainActivity`.
- Release signing & publishing: deferred to G1 (awaiting `"KEY OK"`).
