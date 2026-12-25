# ReelReminder

A local-only Android app that saves shared Instagram reel links and reminds you
about them with exact `AlarmManager` notifications. No backend, no accounts, and
no background network calls — data lives locally in a Room database and
app-private storage on the device.

## Version & SDK

- Package: `com.reelreminder.app`
- Version: `6.1` (`versionCode = 4`)
- `minSdk = 26` (Android 8.0), `targetSdk = 36`, `compileSdk = 36`
- Kotlin `2.0.21`, AGP `8.7.3`, Gradle `8.9`, Compose BOM `2024.10.01`, Room `2.6.1`, Coil `2.7.0`
- Signing: currently debug-signed (`app-debug.apk` on GitHub Release `v6.1`); release signing & R8 tracked in G1/G4.

## Build, Test & Checks

Requirements: JDK 17 and Android SDK with `platforms;android-36` and `build-tools;36.0.0`.
Set `sdk.dir=/path/to/android-sdk` in `local.properties` (gitignored) or export `ANDROID_SDK_ROOT` / `ANDROID_HOME`.

```bash
# Build, lint, and unit tests
./gradlew lintDebug testDebugUnitTest assembleDebug

# Coverage (after G3 PR #2 merges)
./gradlew jacocoTestReport

# Unsigned R8 release build (after G4 PR #6 merges)
./gradlew lintRelease assembleRelease

# Instrumented tests (requires connected device or emulator)
./gradlew connectedDebugAndroidTest

# Secret scans
gitleaks git -v && gitleaks dir -v .
```

Outputs:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Unsigned release APK (with R8 enabled in G4): `app/build/outputs/apk/release/app-release-unsigned.apk`
- Lint report: `app/build/reports/lint-results-debug.html`

### ARM64 build hosts

Google's Maven AAPT2 artifact is x86_64-only, so `gradle.properties` sets:

```properties
android.aapt2FromMavenOverride=../tools/aapt2/aapt2
```

`tools/aapt2/aapt2` uses the bundled aarch64 AAPT2 on Termux/ARM64 and delegates
to the Android SDK `build-tools` binary on x86_64.

## Project Structure

```
app/src/main/java/com/reelreminder/app/
  MainActivity.kt                 # LAUNCHER + ACTION_SEND share target, permissions, shortcuts
  OpenReelTrampolineActivity.kt   # NoDisplay trampoline: notification tap opens Instagram directly
  PlayerActivity.kt               # Dedicated in-app embed preview host
  ReelReminderApplication.kt      # App DB/repository init + notification channel (+ G7 crash log hook)
  alarm/
    AlarmScheduler.kt             # setExactAndAllowWhileIdle + immutable PendingIntents
    AlarmReceiver.kt              # Shows notification, reschedules recurring, marks ONCE fired
    BootReceiver.kt               # Restores alarms after reboot, update, clock/timezone change
    NotificationActionReceiver.kt # Snooze 10 min / Done actions
  data/
    AppDatabase.kt                # Room v3 (Reel, Category, WatchLog; MIGRATION_1_2, MIGRATION_2_3)
    Reel.kt, ReelDao.kt           # Reminder entity & DAO (repeatInterval/Unit, endType, coverUri)
    Category.kt, CategoryDao.kt   # Collections (Morning, Motivation, Evening, Study + custom)
    WatchLog.kt, WatchLogDao.kt   # Local watch history for streaks
    ReelRepository.kt             # Data access & collection CRUD
    Converters.kt                 # Room enum TypeConverters
  notifications/
    NotificationHelper.kt         # High-importance channel, clean copy formatter, trampoline PendingIntent
  ui/
    ReelReminderApp.kt            # Root navigation, radial glow background, sheets, snackbars, dialogs
    AppViewModel.kt               # Shared state, clipboard dedup, backup export/import, delete-all
    home/TodayView.kt             # Today carousel, Today's plan, Coming up, streak chip
    vault/VaultView.kt            # Collections list & staggered poster grid
    schedule/AddReelSheet.kt      # Add/Edit bottom sheet, date/time pickers, repeat/ends, Photo Picker
    schedule/ScheduleViewModel.kt # Form state, validation, live repeat summary
    player/PlayerScreen.kt        # Optional Instagram embed WebView + Open in Instagram/Browser
    settings/SettingsDialog.kt    # Theme, Tap action, Debug selector, Backup/Delete, Last shared
    stats/StatsSheet.kt           # Real streak, 7-day dots, per-collection counts
    components/                   # FloatingNav, Poster, GlassModifiers, PermissionBanner, StatusPill
    theme/                        # Light-default teal Material 3 color scheme & typography
  util/
    ReelOpener.kt                 # Single reel-open entry point (M1/M2/M3/in-app + TapAction)
    ShortcodeParser.kt            # Strict Instagram HTTPS reel/p/tv shortcode extraction
    MediaIdCodec.kt               # Base64url shortcode <-> numeric media ID codec
    UrlExtractor.kt               # URL extraction and validation helper
    NextTriggerCalculator.kt      # DST-safe java.time schedule engine + human summary
    StreakCalculator.kt           # Local-day streak calculator from WatchLog
    TodayGrouping.kt              # Carousel / Today's plan / Coming up grouping
    ShareDiagnostics.kt           # Last-shared MIME/extra-keys snapshot (no extra content)
    BackupCodec.kt                # JSON export/import codec
    CoverStorage.kt               # Photo Picker copy/delete inside app-private storage
    TimeUtils.kt                  # Time formatting and UTC date conversions
site/                             # Static website (Vercel Root Directory = site): landing, privacy, preview
docs/                             # STATUS, ISSUES, DECISIONS, EVIDENCE, DEVICE_CHECKLIST, FRESHNESS_CHECK
assets/logo_pack/                 # Master light logo + adaptive & monochrome notification icons
prototype/index.html              # Visual & behavioral prototype
tools/aapt2/                      # Multi-arch AAPT2 wrapper
```

## Privacy & Network

- No backend, no accounts, no analytics SDKs, no scraping, no unofficial Instagram endpoints.
- `INTERNET` is used only when opening the optional in-app Instagram embed preview.
- Public website: `https://reelreminder.vercel.app/` (hosted on Vercel from `site/`).
- Releases & APK downloads: `https://github.com/amar175329-web/ReelReminder/releases`.
