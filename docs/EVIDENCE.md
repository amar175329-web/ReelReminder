# EVIDENCE LOG (append only): issue, command, date, environment, real output summary, label

## Step 0 — Existing Project Protection & Freshness (2026-11-28)
- **Command:** `gh auth status && gh repo list --limit 10 && gh release list -R amar175329-web/ReelReminder && git tag -f pre-v6 HEAD && git checkout -B v6/work && gitleaks version`
- **Date:** 2026-11-28
- **Environment:** Linux (local machine matching v3.0.0 build host), JDK 17, `/root/android-sdk` (`android-34`, `android-35`, `android-36`, `android-37.0`), local `/root/.android/debug.keystore` (Nov 22, 2618 bytes), `gitleaks 8.30.1`.
- **Output summary:** `gh` authenticated as `amar175329-web`; repo `amar175329-web/ReelReminder` clean at `21e3e81`; tag `pre-v6` and branch `v6/work` pushed to `origin`. Official freshness URLs verified HTTP 200 (`developers.facebook.com/documentation/instagram-platform/oembed`, `developer.android.com/google/play/requirements/target-sdk`, `github.com/gitleaks/gitleaks`).
- **Label:** REAL

## Issue 1 — Exact Reel Opening (ReelOpener, ShortcodeParser, MediaIdCodec, PlayerScreen, Debug Selector)
- **Command:** `cd /root/work/reelreminder && ./gradlew lintDebug testDebugUnitTest assembleDebug`
- **Date:** 2026-11-28
- **Environment:** Linux local build host, AGP 8.7.3, Kotlin 2.0.21, `compileSdk = 36` (with `android.suppressUnsupportedCompileSdk=36` in `gradle.properties`), `targetSdk = 36`, `minSdk = 26`, local debug keystore `/root/.android/debug.keystore`.
- **Output summary:** `BUILD SUCCESSFUL in 1m 23s`. `lintDebug` passed with 0 errors (fixed 22 pre-existing `MissingTranslation` entries in `values-hi/strings.xml`). `testDebugUnitTest` passed 100% (`ShortcodeParserTest`, `MediaIdCodecTest`, `ReelOpenerTest`, `UrlExtractorTest`, `NextTriggerCalculatorTest`). `assembleDebug` succeeded locally.
- **Label:** REAL (code, lint, unit tests, local debug build) | NOT RUN (device checks A3, A4 in `docs/DEVICE_CHECKLIST.md` — pending Milestone A gate)

## Issue 2 — Notification Tap Opens Exact Reel (PlayerActivity + Isolated PendingIntent)
- **Command:** `cd /root/work/reelreminder && ./gradlew lintDebug testDebugUnitTest assembleDebug`
- **Date:** 2026-11-28
- **Environment:** Linux local build host, AGP 8.7.3, `compileSdk = 36`, `targetSdk = 36`, local `/root/.android/debug.keystore`.
- **Output summary:** `BUILD SUCCESSFUL in 4m 2s`. `lintDebug` passed with 0 errors. `testDebugUnitTest` passed 100% including `NotificationIntentSpecTest` (proving 3 reels generate distinct `requestCode` and `reelreminder://reel/<id>` data URIs). `assembleDebug` succeeded locally. `NotificationPendingIntentTest` (`androidTest`) written; execution `NOT RUN` (no emulator/device attached).
- **Label:** REAL (code, lint, unit tests, local debug build) | NOT RUN (instrumented `NotificationPendingIntentTest` and device check A5 — pending Milestone A gate)

## Issue 3 — Missing Link Guard ("Not saved: this reel has no link") + Debug Helper
- **Command:** `cd /root/work/reelreminder && ./gradlew lintDebug testDebugUnitTest assembleDebug`
- **Date:** 2026-11-28
- **Environment:** Linux local build host, AGP 8.7.3, `compileSdk = 36`, `targetSdk = 36`, local `/root/.android/debug.keystore`.
- **Output summary:** `BUILD SUCCESSFUL in 2m 13s`. `lintDebug` 0 errors. `testDebugUnitTest` passed 100% including `ReelOpenerTest.missingOrInvalidLinkReturnsMissingLinkWithZeroLauncherCalls` (0 launcher calls for empty/blank/non-shortcode URLs). Added Settings > Debug > "Create reel without link" helper.
- **Label:** REAL (code, lint, unit tests, local debug build) | NOT RUN (device check A6 — pending Milestone A gate)

## Issue 4 — Share Capture, Diagnostics ("Last shared"), and Clipboard Dedup
- **Command:** `cd /root/work/reelreminder && ./gradlew lintDebug testDebugUnitTest assembleDebug`
- **Date:** 2026-11-28
- **Environment:** Linux local build host, AGP 8.7.3, `compileSdk = 36`, `targetSdk = 36`, local `/root/.android/debug.keystore`.
- **Output summary:** `BUILD SUCCESSFUL in 1m 41s`. `lintDebug` 0 errors. `testDebugUnitTest` passed 100% including `ShareCaptureParserTest`. Added `ShareDiagnosticsStore` + `Settings > Debug > Last shared` panel (MIME, extra keys, canonical link, shortcode, stream extra flag) and clipboard dedup check.
- **Label:** REAL (code, lint, unit tests, local debug build) | NOT RUN (device checks A7, A8 — pending Milestone A gate)

## Milestone A Gate — Pre-release v6-mA APK Artifact
- **Command:** `sha256sum app/build/outputs/apk/debug/app-debug.apk && stat -c "bytes=%s" app/build/outputs/apk/debug/app-debug.apk`
- **Date:** 2026-11-28
- **Environment:** Local build host with original `/root/.android/debug.keystore` (same signing key as `v3.0.0`).
- **Output summary:** `app-debug.apk` = `18973084` bytes, SHA-256 = `f730e89a12491f5fbd6d713ef3b239ce60511e34431d065103efafa3cfd2a10e`.
- **Label:** REAL

## Milestones B–D (Issues 5–24) — Full v6.0 Build, Lint, Unit Tests & Secret Scan
- **Commands:**
  1. `cd /root/work/reelreminder && gitleaks git -v && gitleaks dir -v .`
  2. `cd /root/work/reelreminder && ./gradlew lintDebug testDebugUnitTest assembleDebug`
  3. `sha256sum app/build/outputs/apk/debug/app-debug.apk && stat -c "bytes=%s" app/build/outputs/apk/debug/app-debug.apk`
- **Date:** 2026-11-28
- **Environment:** Linux local build host (same machine & `/root/.android/debug.keystore` as `v3.0.0`), JDK 17, AGP 8.7.3, `compileSdk = 36`, `targetSdk = 36`, `versionCode = 2`, `versionName = "6.0"`.
- **Output summary:**
  - `gitleaks git -v`: 11 commits scanned, 0 leaks found.
  - `gitleaks dir -v .`: 13.66 MB scanned, 0 leaks found.
  - `./gradlew lintDebug testDebugUnitTest assembleDebug`: `BUILD SUCCESSFUL in 7m 15s`. `lintDebug` 0 errors; all unit tests passed (`ShortcodeParserTest`, `MediaIdCodecTest`, `ReelOpenerTest`, `NotificationIntentSpecTest`, `ShareCaptureParserTest`, `NextTriggerCalculatorTest`, `StreakCalculatorTest`, `TodayGroupingTest`, `UrlExtractorTest`); `assembleDebug` produced `app-debug.apk` (`18320688` bytes, SHA-256 `513ce5d41219b84cb76e7addbbc3f3cbe5ea60042f34051c04ae3e2a113e10ab`).
  - `adb devices -l`: 0 physical devices / emulators connected (`NOT RUN` for device checks A1–D3).
  - Vercel deploy: `NOT RUN` (requires interactive `vercel login`).
  - GitHub Actions CI workflow push: `NOT RUN` (`gh` token lacks `workflow` OAuth scope; local build + release used per owner instruction).
- **Label:** REAL (code, lint, unit tests, gitleaks, local v6.0 APK build) | NOT RUN (physical device tests A1–D3, Vercel deploy, Lighthouse, CI workflow)

## Milestone A Owner Device Feedback (2026-11-29)
- **Source:** Physical device test reported by owner.
- **Result:** REAL — in-app player showed the exact Reel ID (`DgP7wyit_IC` matched the notification URL) and the exact reel opened. No per-method table given -> recorded as PARTIAL, Debug selector kept.
- **Requested change:** Tapping a notification and Play buttons must open Instagram DIRECTLY (Issues 25–27), followed by `v6-mA2` pre-release gate.
- **Label:** REAL (exact reel confirmed) | PARTIAL (per-method table not yet filled)

## Issues 25–27 — Milestone A2 (Direct Instagram Open + Clean Notification Text)
- **Command:** `cd /root/work/reelreminder && ./gradlew lintDebug testDebugUnitTest assembleDebug`
- **Date:** 2026-11-29
- **Environment:** Linux local build host (same `/root/.android/debug.keystore` as `v3.0.0` & `v6.0`), AGP 8.7.3, `compileSdk = 36`, `targetSdk = 36`, `versionCode = 3`, `versionName = "6.0-mA2"`.
- **Output summary:** `BUILD SUCCESSFUL in 5m 27s`. `lintDebug` 0 errors. `testDebugUnitTest` passed 100% including `NotificationIntentSpecTest` (unique `requestCode` & `reelreminder://open/<id>`), `ReelOpenerTest` (`openDirectExternal` & `openForPlay` with `TapAction.INSTAGRAM` / `TapAction.IN_APP_PREVIEW`), and `NotificationContentFormatterTest` (note/default title, collection body, never raw URL). Local debug APK: `18,337,160` bytes, SHA-256 `16737bdfccbdd839e93c8d25fd97baf5d98e8ddc79c86889ca1f28805071083c`. Logo untouched (deferred to Issue 33).
- **Label:** REAL (code, lint, unit tests, local debug APK) | NOT RUN (physical phone tests for Issues 25–27 — STOP at `v6-mA2` gate)

## Issues 28–34 — v6.1 Full Polish, Teal Theme, Real Stats, and New Logo Pack
- **Commands:**
  1. `grep -rnE "6650A4|625B71|7D5260|EADDFF|E8DEF8|FFD8E4|FEF7FF|F3EDF7|ECE6F0|E6E0E9" app/src/`
  2. `gitleaks git -v && gitleaks dir -v .`
  3. `./gradlew lintDebug testDebugUnitTest assembleDebug`
  4. `sha256sum app/build/outputs/apk/debug/app-debug.apk && stat -c "bytes=%s" app/build/outputs/apk/debug/app-debug.apk`
- **Date:** 2026-11-30
- **Environment:** Linux local build host (same `/root/.android/debug.keystore` as `v3.0.0`, `v6.0`, `v6-mA2`), AGP 8.7.3, `compileSdk = 36`, `targetSdk = 36`, `versionCode = 4`, `versionName = "6.1"`.
- **Output summary:**
  - Material pink/lavender grep: 0 matches.
  - `gitleaks`: 15 commits + 13.66 MB scanned, 0 leaks found.
  - `./gradlew lintDebug testDebugUnitTest assembleDebug`: `BUILD SUCCESSFUL in 6m 23s` (0 lint errors, 100% unit tests pass).
  - Local debug APK (`v6.1`): `18,523,192` bytes, SHA-256 `a3a81f675645afc36dfae059380481779d2ad367df7be220e7dfcb7c13db5bc8`.
  - New logo pack (`assets/logo_pack/`) wired to header (`app_logo.png`), adaptive icon (`<background>`, `<foreground>`, `<monochrome>` across all densities), monochrome notification icon (`ic_stat_reel.png`), and `site/logo.png`.
  - Issue 32 Instagram embed "View more" overlay: documented as `KNOWN GLITCH` (Meta-controlled `/embed/` HTML; direct Instagram opening is default).
- **Label:** REAL (code, grep, gitleaks, lint, unit tests, local v6.1 APK build, GitHub Release) | NOT RUN (physical phone screenshots, Vercel deploy)

## Universal Repeat Scheduler — v6.4.0 (`feat/universal-repeat-scheduler`)
- **Commands:**
  1. `./gradlew --no-daemon testDebugUnitTest lintRelease assembleRelease`
  2. `apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk`
  3. `tools/aapt2/aapt2 dump badging app/build/outputs/apk/release/app-release.apk`
  4. `gitleaks dir -v .`
  5. `sha256sum app/build/outputs/apk/release/app-release.apk && stat -c "bytes=%s" app/build/outputs/apk/release/app-release.apk`
- **Date:** 2026-12-27
- **Environment:** Linux build host, JDK 17 (`/home/ubuntu/.cache/rr-tools/jdk-17.0.21.1+2`), Android SDK (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`), release keystore `$HOME/secure/reelreminder-release.jks`, `gitleaks 8.30.1`.
- **Output summary:**
  - `testDebugUnitTest`: 36 suites, 155/155 tests passed, 0 failures, 0 errors, 0 skipped (XMLs dated 2026-12-26 15:28:26 UTC; Gradle UP-TO-DATE on final run). Includes `RecurrenceEngineTest` (22), `RoomMigrationTest` (4), `BackupCodecTest` (5), `NotificationContentFormatterTest` (5), `NextTriggerCalculatorTest` (8), `LogicCoverageTest` (6), `Task3Round1Test` (5).
  - `lintRelease`: 0 errors, 46 warnings, 0 issues in new/modified schedule, alarm, and notification files.
  - `assembleRelease`: `BUILD SUCCESSFUL in 13m 37s`.
  - Release APK: `2,886,712` bytes, SHA-256 `1a628626b87611f3ca42cabdedb93dc412f2602189c6faa158f260d6238cc1a3`.
  - `apksigner`: `Verifies` (APK Signature Scheme v2), RSA-4096, SHA-256 `bd5afed8577a022281c9b7ba873cb8dd92fa07f46d571a6116a5464655a56e44`, SHA-1 `f68f2b1ddd4806089ded651c25e01214c3b0708f` (matches `v6.2-rc2`, `v6.3-rc1`, `v6.3-rc2`).
  - `aapt2 dump badging`: `package: name='com.reelreminder.app' versionCode='9' versionName='6.4.0' minSdkVersion='26' targetSdkVersion='36'`.
  - `gitleaks dir -v .`: scanned 79.07 MB, `no leaks found`.
  - `adb`: not installed on build server (physical device tests `F1–F8` and `E1–E8` are `NOT RUN`).
- **Label:** REAL (code, unit tests, lintRelease, signed release APK, apksigner, aapt2, gitleaks) | NOT RUN (physical phone tests, instrumented `androidTest`, live Drive OAuth round-trip, GitHub Release publish, Vercel deploy)

## Universal Repeat Scheduler Bugfix Pass — v6.4.1-rc1 (`feat/universal-repeat-scheduler`)
- **Commands:**
  1. `./gradlew --no-daemon testDebugUnitTest --tests "com.reelreminder.app.schedule.ScheduleBugAuditTest"` (before fixes: 7/7 failed)
  2. `./gradlew --no-daemon testDebugUnitTest lintRelease assembleRelease`
  3. `apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk`
  4. `tools/aapt2/aapt2 dump badging app/build/outputs/apk/release/app-release.apk`
  5. `gitleaks dir -v .`
- **Date:** 2026-12-27
- **Output summary:**
  - `testDebugUnitTest`: 37 suites, 167/167 passed, 0 failures, 0 errors, 0 skipped (including `ScheduleBugAuditTest` 12/12).
  - `lintRelease`: 0 errors, 46 warnings, 0 issues across all target files.
  - `assembleRelease`: `BUILD SUCCESSFUL in 15m 41s`; `app-release.apk` = `2,886,712` bytes, SHA-256 `281eea03ffb8fe52733acbff235c007dd3bdf6b1883923e043ff45ebfa09bfbc`.
  - `apksigner`: APK Signature Scheme v2 `Verifies`, RSA-4096, SHA-256 `bd5afed8577a022281c9b7ba873cb8dd92fa07f46d571a6116a5464655a56e44`, SHA-1 `f68f2b1ddd4806089ded651c25e01214c3b0708f`.
  - `aapt2 dump badging`: `package: name='com.reelreminder.app' versionCode='10' versionName='6.4.1' minSdkVersion='26' targetSdkVersion='36'`.
  - `gitleaks dir -v .`: 79.45 MB scanned, `no leaks found`.
- **Label:** REAL (bug reproduction, fixes, unit tests, lintRelease, signed APK, gitleaks) | NOT RUN (physical phone tests, instrumented `androidTest`, live Drive OAuth round-trip, Vercel deploy)
