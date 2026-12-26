# LOOP — ReelReminder Autonomous Build Log

**Branch:** `v6/work` | **Started:** 2026-12-25 | **Owner rule:** never push `main`, never deploy prod, never force push, never print secrets, no scraping.

## Step 0 — Baseline (2026-12-25) — REAL
- `v6/work` synced at `455e3c5` (`v6.1`, `versionCode = 4`, `versionName = "6.1"`).
- Free disk: **29G** (71% used). Available RAM: **4.8Gi** (swap full: 4.0Gi/4.0Gi — use `--no-daemon`, one heavy build at a time).
- Open PRs targeting `v6/work`: #2–#11 (G1–G10). PR #4 CI runs (`push` + `pull_request`): **GREEN**.
- **Signing mismatch caught:** published `v6.1` APK signer SHA-256 = `20794459e86c3b21783d42a051236cd0812c884177adfd6f745c2e4e5d51b03f` (`/root/.android/debug.keystore`, NOT accessible here). Local `~/.android/debug.keystore` SHA-256 = `5B:CB:6C:D6:A5:1B:D1:D8:48:58:62:88:85:1F:10:CE:2E:8C:C1:6E:4E:C0:F3:5F:52:3D:7C:1D:3D:19:69:95`. Pre-release APKs warn clearly about one-time uninstall + Export/Import JSON.
- Issues 35–45 at Step 0: 35–42, 44, 45 = `TODO`; 43 = `PARTIAL` (`bottom = 180.dp` present, unverified).
- **Owner decision (2026-12-25):** Supabase / signup / multi-user auth **removed from goal** (Supabase free plan 2-project limit). Stay 100% local-only (`ADR-2`). UI polish integrated into Phase A (#39–#45) & Phase B.

## Phase A — Requested Changes (Issues 35–45) — DONE (REAL)
| # | Issue | Status | Commit | Notes |
|---|---|---|---|---|
| 35 | Reminders fire when closed + Reminder health check | DONE | `fdd22f6` | Health check dialog, 10s AlarmManager test, evaluator tests |
| 36 | "Remind me" switch (save without reminder) | DONE | `6c9b835` | Room v4 (`remindEnabled`), disables alarm/repeat |
| 37 | Auto thumbnail + 2–3 line description from official oEmbed only | DONE | `796a290` + Phase A audit | Room v5 metadata cols; API 26-safe `readBoundedBytes` fix (`NewApi` lint caught `readNBytes`); IG Meta guide in `docs/META_OEMBED_SETUP.md` |
| 38 | Multi-platform (YouTube, X, Pinterest, other https) | DONE | `4be556d` | Strict HTTPS public host check + platform open |
| 39 | Light collection screen with thumbnail cards + 3-line desc | DONE | `eeee7fd` | Rename/delete collection UI + white glass cards |
| 40 | White snackbars, toasts, dialogs | DONE | `b17c14e` | White snackbars/dialogs, amber banner, no black Undo toast |
| 41 | Sheet buttons not cut | DONE | `e27bf3b` | Pinned Cancel + Save footer outside scroll container |
| 42 | No purple category colours | DONE | `5c0e015` | Replaced `#4338ca`/`#3730a3` with teal-blue + `CategoryColorsTest` |
| 43 | Today bottom padding | DONE | `100a414` | `LayoutMetrics` (`184dp` Today / `196dp` Vault vs `90dp` nav) + `LayoutMetricsTest` |
| 44 | Hide debug items | DONE | `62093e2` | Hidden behind 7-tap version unlock (`DebugVisibilityPolicyTest`) |
| 45 | Self-audit incl. white text on `#14B8A6` contrast | DONE | pending commit hash | `#14B8A6` (2.49:1 FAIL) -> `#0A7F86` (4.78:1 PASS) across buttons/nav/theme/categories/notification tint + `LightMute` `#456567` + `ContrastAuditTest` |

- **Phase A Gate (2026-12-25):** `lintDebug` = 0 errors (41 warnings); `testDebugUnitTest` = PASS; `assembleDebug` = PASS (`18,769,814` bytes, `v6.2-phaseA`, `versionCode = 5`, SHA-256 `9915cf427774fa0306dbe9a0a6092b3d03d139f87c9d61082489ecbd75b896f7`); `gitleaks dir -v .` = 0 leaks.

## Phase B — Bug Loop (max 10 rounds) — COMPLETE (Stopped early: 2 clean rounds)
- **Round 1 (`06814df`, 7 fixes, 71/71 tests, 0 lint errors):**
  1. `ScheduleViewModel.kt` — preserve `firedCount` and `meta*` fields on edit unless canonical URL changes (`ReelLifecycleLogicTest`).
  2. `ReelRepository.kt` + `NotificationActionReceiver.kt` + `AppViewModel.kt` — repeating reel `Done` logs `WatchLog` & advances next occurrence instead of dying; unchecking restores future alarm & clears today's `WatchLog` (`ReelLifecycleLogicTest`).
  3. `TodayGrouping.kt` — filter Today's plan & `"Watched today"` by real `WatchLog` dates instead of showing old done / unwatched fired-once reels forever (`TodayGroupingTest`).
  4. `NextTriggerCalculator.kt` — fast-forward ancient anchor dates cleanly & stop `nextAfter` from re-firing expired `ONCE` reminders 5s later (`NextTriggerCalculatorTest`).
  5. `NotificationActionReceiver.kt` — `ACTION_SNOOZE` now ignores `done` or `!remindEnabled` reels.
  6. `AppViewModel.kt` + `ShareDiagnostics.kt` — `deleteCategory` cancels alarms/notifications & deletes cover files; `deleteAllData` clears `ShareDiagnosticsStore`; dismissed Undo cleans up orphaned cover file.
  7. `CoverStorage.kt` — bounded 15 MB stream copy with partial-file cleanup (`CoverStorageBoundsTest`).
- **Round 2 (`c983250`, 10 fixes, 73/73 tests, 0 lint errors, 38 warnings):**
  1. `LinkParser.kt` — reject `rawUserInfo`, shorthand/hex/octal IPv4, CGNAT `100.64/10`, multicast (`LinkParserTest`).
  2. `BackupCodec.kt` — validate imported URLs/category names/hex colors + preserve `firedCount` & `createdAt` (`BackupValidationTest`).
  3. `PlayerActivity.kt` + `PlayerScreen.kt` — respect Dark mode & system bar icon colors; `mutableLongStateOf`.
  4. `TodayView.kt` — 48dp touch targets on streak chip, Coming-up Play, Timeline Check & Play.
  5. `TodayView.kt` — platform-aware `ClipboardBanner` & fallback titles; removed dead `CanvasBlobs`.
  6. `AddReelSheet.kt` — show `metaThumbnailUrl` on edit preview, disable blank Add category button, teal drag handle, crisp border & TimePicker button colors.
  7. `Poster.kt` — explicit white `DropdownMenu` container matching `VaultView`.
  8. `StatsSheet.kt` — dark-mode inactive 7-day dots (`DarkChip`) & accent `Close` button.
  9. `values/strings.xml` + `values-hi/strings.xml` — fix Hindi invalid-link copy (`HTTPS` only) & ellipsis typography.
  10. `ReminderHealthDialog.kt` — remove obsolete `SDK_INT >= O` check.
- **Round 3 (`3e80785`, 4–5 fixes, 73/73 tests, 0 lint errors):**
  1. `PlayerScreen.kt` — add `onRelease` calling `stopLoading()` + `destroy()` to fix WebView leak/background audio.
  2. `ReelReminderApp.kt` — replace `activePlayerReelId!!` with safe `let`.
  3. `AppViewModel.kt` — `togglePause` clears stale past `ONCE` trigger on resume and surfaces honest snackbar message.
  4. `VaultView.kt` + `ReminderHealthDialog.kt` + `AddReelSheet.kt` — dark-mode accent ink `#14B8A6` (`TealPrimary`) instead of low-contrast `#0A7F86` on dark dialogs/chips (`ContrastAuditTest`).
- **Round 4 (clean):** Audited `themes.xml`, `values-night/themes.xml`, `shortcuts.xml`, `BootReceiver.kt`, `AlarmReceiver.kt`, `NotificationHelper.kt`, `OpenReelTrampolineActivity.kt`, `MediaIdCodec.kt`, `UrlExtractor.kt` — 0 important bugs (minor notes: unused legacy `HomeScreen.kt`/`ScheduleScreen.kt`, system-dark launch-frame flash).
- **Round 5 (clean):** Audited `AppDatabase.kt`, DAOs, `Converters.kt`, `AndroidManifest.xml` — 0 important bugs.
- **10x `--rerun-tasks` stability run (2026-12-25 — REAL):** `10/10` runs passed (`73/73` tests each = `730` executions, `0` failures, `0` errors, `0` skipped, **0 flaky tests**).

## Phase C — Research Loop (5 rounds) — COMPLETE
- All 5 rounds + deduplicated ranking logged in `docs/RESEARCH.md` (strictly local-only, no accounts/backend/paid services/new permissions/analytics/scraping).
- Top 3 small local-only features implemented & tested:
  1. **C1 (`a6aab82`):** Vault & collection local keyword search + status (`All / Reminders / Saved only / Done`) and platform filter chips (`VaultFilterTest`).
  2. **C2 (`264bcb1`):** Duplicate canonical URL warning in Add/Edit sheet + duplicate-safe JSON backup import with category remapping (`DuplicateDetectorTest`).
  3. **C3 (`v6.2`, `versionCode = 6`):** Portable Netscape HTML bookmark export in Settings > Data & Privacy with strict HTML escaping & HTTPS filtering (`NetscapeBookmarkExporterTest`).
- **Final Gate (`v6.2-rc1`, 2026-12-25 — REAL):** `lintDebug` = 0 errors; `testDebugUnitTest` = PASS (see exact count below); `assembleDebug` = PASS (`18,654,276` bytes, SHA-256 `f1435562472530bbafd3b4aab5a2b9c7d0c6d7a5cf63aa020ef2e8cbcdacc398`); `gitleaks dir` & `gitleaks git` = 0 leaks.
- **Physical device checks:** `NOT RUN` (no phone connected).

---

## Session 2026-12-26 — Task 1, Task 2 (Cloud Backup), Task 3 (Audit Loop)

### Environment Snapshot (REAL)
- Synced on `v6/work` at `d35a79d` (clean working tree, 0 open PRs; `main` untouched).
- `v6.2-rc2` release-signed APK confirmed on GitHub Releases (`2,421,353` bytes, SHA-256 `d86e8929fde385993dc8c02f841a5ffe6dcb8c405e326769958aafe08a40d955`).
- Local release keystore verified at `~/secure/reelreminder-release.jks` (alias `reelreminder`).
  - Public SHA-1: `F6:8F:2B:1D:DD:48:06:08:9D:ED:65:1C:25:E0:12:14:C3:B0:70:8F`
  - Public SHA-256: `BD:5A:FE:D8:57:7A:02:22:81:C9:B7:BA:87:3C:B8:DD:92:FA:07:F4:6D:57:1A:61:16:A5:46:46:55:A5:6E:44`
- Toolchain: `/home/ubuntu/.cache/rr-tools/env.sh` (JDK 17, Android SDK 36). Disk free: 28G; RAM avail: 4.7Gi.

### Task 1 — Deleted Collections & Reels Reappearing Bug — FIXED (REAL, commit `103a231`)
- **Failing tests written BEFORE fix (`DeletePersistenceBugTest`):** 4/4 RED failures confirmed (`appDatabaseOnOpenDoesNotReseedDefaultCategories`, `appViewModelDoesNotFlashDeletedDefaultCategoriesFromInitialValue`, `appDatabaseOnCreateDoesNotRaceAsyncInsertAll`, `appDatabaseAndRepositoryTrackDeletedItemTombstones`).
- **Root causes fixed:**
  1. `AppDatabase.kt`: removed `onOpen()` re-seeding of `Category.DEFAULT_CATEGORIES` (deleted default vaults returned on every restart, reboot, alarm fire, or DB reopen).
  2. `AppDatabase.kt`: moved `onCreate()` default seeding to synchronous SQL `INSERT OR IGNORE` (`seedDefaultCategories(db)`) to remove async coroutine race.
  3. Room v5 → v6 (`MIGRATION_5_6`): added `syncId` + `updatedAt` columns to `categories` & `reels` and added `deleted_items` tombstone table (never re-seeds deleted categories on migration).
  4. `ReelRepository.kt`: records tombstones on `delete(reel)` and `deleteCategory(...)` (including reels deleted with the category); clears tombstone on explicit user Undo (`restoreReel`), explicit save (`saveReelByUser`), or explicit category create/rename.
  5. `SyncMergeEngine.kt` + `BackupCodec.kt` (v2, backwards-compatible with v1): blocks deleted collections (default or custom) and deleted reels (URL or no-URL) on import and cloud restore (merge & replace), remaps reels from deleted categories to a surviving collection, and propagates remote tombstones.
  6. `AppViewModel.kt`: `categories` `StateFlow` `initialValue = emptyList()` (stopped cold-start phantom default flash); replaced hardcoded `1L` fallbacks across `AppViewModel`, `ReelReminderApp`, and `ScheduleViewModel`.
  7. `VaultView.kt`: resolved `liveSelectedCategory` from live `categories` list so an externally deleted collection cannot stay open.
- **Verification (REAL):** `./gradlew --no-daemon testDebugUnitTest` → `BUILD SUCCESSFUL`, **105/105 tests passing** (0 failures, 0 errors, 0 skipped), including real SQLite file delete+reopen and `MIGRATION_1_6` tests.
- **Docs updated:** `ADR-9` added to `docs/DECISIONS.md`; Google Cloud setup guide written to `docs/GOOGLE_CLOUD_BACKUP_SETUP.md`; `site/privacy.html` updated (not deployed).

### Task 2 — Private Google Drive `appDataFolder` Cloud Backup — IMPLEMENTED & TESTED (REAL, commit `d9c2e84`)
- **Official docs verified (2026-12-26):** `drive.appdata` scope is **Non-sensitive** (no CASA assessment; Testing mode allows up to 100 test users; Brand verification only for public launch). Android Identity `AuthorizationClient` (`play-services-auth:22.0.0`) + REST v3 `spaces=appDataFolder` + WorkManager `2.10.0`.
- **Files added:**
  - `CloudBackupArchive.kt`: bounded ZIP archive with `backup.json` + `covers/` (anti zip-slip + 15 MB/cover, 10 MB JSON, 80 MB total, 200 covers max).
  - `DriveAppDataClient.kt`: testable interface + minimal HTTPS REST v3 client (`spaces=appDataFolder`, no redirects, no extra Google API client bloat).
  - `CloudBackupManager.kt`: orchestrator enforcing empty-backup protection, last-5 version pruning, cover packing/unpacking, merge/replace restore preview without mutation, tombstone retention, token scrubbing on errors, and delete-all-cloud-backups.
  - `CloudBackupPrefs.kt`, `CloudAuthHelper.kt` (in-memory token only, RFC 7009 revoke + `clearToken` on disconnect), `CloudBackupAndroidBridge.kt`, `CloudBackupWorker.kt` (debounced 15s WorkManager auto-backup on changes), `CloudBackupDialog.kt`.
- **Privacy text updated:** `SettingsDialog.kt` Data & Privacy section + `site/privacy.html` (not deployed).
- **Tests (`CloudBackupManagerTest`, 7 tests, fake Drive client):** covers upload+unpack, empty-backup protection, 5-version retention/pruning, merge & replace preview+apply without duplicates or resurrection, delete cloud backup leaving local intact, auth expiry + token redaction, zip-slip & corrupt archive rejection.
- **Verification (REAL):** `./gradlew --no-daemon testDebugUnitTest lintDebug` → `BUILD SUCCESSFUL`, **112/112 tests passing**, **0 lint errors** (45 warnings).
- **STOP (waiting on owner Google Cloud setup):** exact steps + package `com.reelreminder.app` + release SHA-1 `F6:8F:2B:1D:DD:48:06:08:9D:ED:65:1C:25:E0:12:14:C3:B0:70:8F` posted; live Drive round-trip = `NOT RUN` until owner finishes Cloud Console setup.

### Task 3 — Audit & Bug Loop (max 10 rounds; stop after 2 clean rounds)
- **Round 1 (`3e5e465`, 10 REAL flaws fixed, `117/117` tests, `0` lint errors / 45 warnings, `assembleDebug` PASS):**
  1. `AddReelSheet.kt:336-346` — data loss: tapping `Remove` deleted cover file before Save (now deferred to `ScheduleViewModel.save()`).
  2. `ScheduleViewModel.kt` — storage leak: tracks `originalCoverUri` + `sessionPickedCovers`; cleans replaced/abandoned covers after Save or Cancel.
  3. `BootReceiver.kt:42-50` & `AppViewModel.kt:381-390` — expired `ONCE` / ended repeat reminders marked `done = true` (`markFiredOnce`) when `next <= 0L`.
  4. `NotificationHelper.kt:65` — `requestCode` aligned with `AlarmScheduler.requestCode(reelId)`.
  5. `Poster.kt:200` — enlarged carousel 3-dot `Reel options` touch target to `48.dp`.
  6. `FloatingNav.kt:145`, `TodayView.kt:189,604`, `StatsSheet.kt:71` — dark-mode accent switched to `TealPrimary` (`#14B8A6`) instead of low-contrast `TealDark`.
  7. `Poster.kt:175,274` — hide time/countdown pills on `"Saved only"` reels and prefer `metaTitle` / platform label fallback.
  8. `AddReelSheet.kt:290,785-862` — duplicate banner uses theme `errorContainer`; Date/Time pickers respect Dark mode.
  9. `values/strings.xml`, `values-hi/strings.xml`, `ReelOpener.kt:13` — updated Instagram-only copy to multi-platform honest copy.
  10. `CrashLogActivity.kt` — added Dark mode support + `WindowInsetsCompat` system-bar padding.
  - Regression suite: `Task3Round1Test.kt` (5 tests).
- **Round 2 (`3caae3e`, 9 REAL flaws fixed, `121/121` tests, `0` lint errors / 45 warnings, `assembleDebug` PASS):**
  1. `EmbedWebViewPolicy.kt:23-47` — rejected `rawUserInfo` and trailing-dot host spoofing on both initial embed and navigation URL checks.
  2. `LinkParser.kt:143-155` — lowercased host in `stripTracking` so mixed-case URLs canonicalize identically for duplicate & tombstone matching.
  3. `OEmbedClient.kt:69-79` — hardened `sanitizeHttpsUrl` to reject `rawUserInfo`, localhost, and private IPs via `LinkParser.isSafePublicHost`.
  4. `SyncMergeEngine.kt:118-165` — mapped duplicate incoming categories directly to their resolved `local:` / `sync:` key (prevents orphaned reel remaps when normalized name is empty).
  5. `CloudBackupDialog.kt` + `ReelReminderApp.kt` — tracked `versionsLoadFailed` so Drive list errors show an honest error message instead of `"No cloud backup versions found yet."`.
  6. `AlarmReceiver.kt` — enqueues debounced `CloudBackupScheduler` after `ONCE` fired / repeating advance updates.
  7. `VaultView.kt:548,1060-1100` — enlarged Back pill and status/platform filter chips to `48.dp` accessible touch height.
  8. `SettingsDialog.kt` + `CloudBackupDialog.kt` — added `selectableGroup()`, `selectable(role = Role.RadioButton)`, `heightIn(min = 48.dp)` on radio option rows.
  9. `TodayView.kt:126` — refreshed greeting hour on `ON_RESUME` instead of freezing at process start.
  - Regression suite: `Task3Round2Test.kt` (4 tests).
- **Round 3 (`e4aba79`, 3 REAL flaws fixed, `124/124` tests, `0` lint errors / 45 warnings, `assembleDebug` PASS):**
  1. `ShortcodeParser.kt:18-38` — anchored regex strictly to `uri.rawPath` (`^/(?:reel|reels|p|tv)/([A-Za-z0-9_-]{5,})(?:/embed)?/?$`), stopping query-string spoofing & extra trailing paths, and rejected `rawUserInfo` + trailing dots.
  2. `UrlExtractor.kt:32-39` — rejected `rawUserInfo` and trailing dots in `isValidInstagramUrl`.
  3. `DriveAppDataClient.kt:183-196` — fell back to parsing backup timestamp from `reelreminder-backup-<ms>.zip` filename when Drive omits `createdTime`.
  - Regression suite: `Task3Round3Test.kt` (3 tests).
- **Round 4 (clean — 0 important flaws):** Audited `GlassModifiers.kt`, `StatusPill.kt`, `TimeText.kt`, `backup_rules.xml`, `data_extraction_rules.xml`, `shortcuts.xml`, `DebugVisibilityPolicy.kt` (minor note: unused legacy `HomeScreen.kt`/`ScheduleScreen.kt`).
- **Round 5 (clean — 0 important flaws):** Audited `Type.kt`, `DuplicateDetector.kt`, `CloudBackupWorker.kt`, `Converters.kt`, DAOs, `AndroidManifest.xml` — stopped early after 2 consecutive clean rounds.
- **10x `--rerun-tasks` stability run (2026-12-26 — REAL):** `10/10` passed (`124/124` tests each = **`1,240`** executions, `0` failures, `0` errors, `0` skipped, **0 flaky tests**).

### Release Gate — `v6.3-rc1` (`versionCode = 7`, `versionName = "6.3"`) — REAL
- `gitleaks git -v`: 53 commits scanned, **0 leaks found**.
- `gitleaks dir -v .`: 66.48 MB scanned, **0 leaks found**.
- `lintRelease assembleRelease`: `BUILD SUCCESSFUL in 7m 29s`, **0 lint errors** (45 warnings).
- `app-release.apk`: **`2,804,764` bytes** (~2.67 MiB), R8 minify + resource shrink enabled.
- APK SHA-256: `38441a14a6306eaad0680132c24616cb60d0dffd921691da1f9e66416b80595e`.
- Signature verified (`apksigner verify`): APK Signature Scheme v2 = `true`, RSA 4096-bit, cert SHA-256 = `BD:5A:FE:D8:57:7A:02:22:81:C9:B7:BA:87:3C:B8:DD:92:FA:07:F4:6D:57:1A:61:16:A5:46:46:55:A5:6E:44` (**exact match with `v6.2-rc2`** — updates in place over `v6.2-rc2` without uninstalling!), cert SHA-1 = `F6:8F:2B:1D:DD:48:06:08:9D:ED:65:1C:25:E0:12:14:C3:B0:70:8F`.
- **NOT RUN:** Physical phone install/smoke tests, live Google Drive OAuth & backup round-trip (waiting on owner's Google Cloud setup), Vercel deploy (not requested).

### Independent Verification & Audit Pass — `v6.3-rc2` (`versionCode = 8`, `versionName = "6.3.1"`)
- **Round 6 (8 REAL flaws fixed, `130/130` tests, `0` lint errors / 45 warnings):**
  1. `SyncMergeEngine.kt` — **data corruption/orphan fix:** in `REPLACE` mode or remote category tombstone `MERGE`, a surviving newer local reel whose `categoryId` belonged to a deleted category is now reassigned to a surviving fallback category (never orphaned/invisible).
  2. `ReelRepository.kt` + `ReelReminderApplication.kt` — **atomicity fix:** injected `TransactionRunner` wired to `database.withTransaction` so `deleteCategory` and `applyMergePlan` commit atomically.
  3. `CloudBackupAndroidBridge.kt` + `CloudBackupManager.kt` + `CloudBackupArchive.kt` — clean up newly extracted covers if `applyMergePlan` fails, report actual `coversRestored` count (not `unpacked.covers.size`), and buffer covers in `pack()` so a growing file can never write a truncated ZIP entry.
  4. `DriveAppDataClient.kt` — **official Drive v3 spec compliance:** switch uploads `> 5 MB` from `uploadType=multipart` to `uploadType=resumable` (validating `https://www.googleapis.com/upload/drive/v3/files` `Location` header).
  5. `DriveAppDataClient.kt` + `CloudBackupManager.kt` — parse Drive `403` `errors[0].reason` so `storageQuotaExceeded`, `userRateLimitExceeded`, and `accessNotConfigured` are NOT misclassified as auth-expired; propagate `transient` flag to WorkManager.
  6. `CloudAuthHelper.kt` + `DriveAppDataClient.kt` + `CloudBackupWorker.kt` + `ReelReminderApp.kt` — add `invalidateAndRefreshSilently()` + single `401` retry so expired (~1h) in-memory OAuth tokens refresh automatically.
  7. `CloudBackupManager.kt` + `DriveAppDataClient.kt` — scrub `ya29.` / `Bearer` tokens from `Result.failure(...)` returned by `listVersions()` / `deleteAllCloudBackups()`, and throw `IOException` cleanly if a Drive response omits `id`.
  8. `CrashLogStore.kt` + `AppViewModel.kt` + `CloudBackupDialog.kt` + `site/privacy.html` + `docs/GOOGLE_CLOUD_BACKUP_SETUP.md` — redact `ya29.` / `Bearer` tokens from crash logs, cancel pending `CloudBackupScheduler` work on `deleteAllData()`, stack `Disconnect` / `Delete cloud backup` buttons full-width, enforce `48.dp` version rows with `Role.Button`, and add Google's documented `appDataFolder` uninstall warning.
  - Regression suite: `Task3Round6Test.kt` (6 new tests). Fixed `Task3Round3Test.kt` named argument call site.
- **Round 7 (2 REAL a11y/copy flaws fixed, `130/130` tests, `0` lint errors / 45 warnings):**
  1. `FloatingNav.kt` — added `heightIn(min = 48.dp)` and `Role.Tab` on `NavTabButton` for accessible bottom-tab targets.
  2. `values-hi/strings.xml` — aligned `share_no_link` Hindi copy with English HTTPS-only validation message.
- **Round 8 (clean — 0 important flaws):** Audited every modified line of Round 6/7 (`uploadResumable`, `withTokenRefresh`, `invalidateAndRefreshSilently`, `transactionRunner`, `CloudBackupArchive`, `SyncMergeEngine` orphan guard).
- **Round 9 (clean — 0 important flaws):** Audited `Theme.kt`, `Color.kt`, `Converters.kt`, `DeletedItemDao.kt`, `WatchLogDao.kt`, `MediaIdCodec.kt`, `TimeUtils.kt`, `DebugVisibilityPolicy.kt`, `AndroidManifest.xml`, `backup_rules.xml`, `data_extraction_rules.xml`, `network_security_config.xml`, and `proguard-rules.pro`. Stopped early after 2 consecutive clean rounds.
- **Version bumped:** `versionCode = 8`, `versionName = "6.3.1"`.
- **10x `--rerun-tasks` stability run (2026-12-26 — REAL):** `10/10` passed (`130/130` tests each = **`1,300`** executions, `0` failures, `0` errors, `0` skipped, **0 flaky tests**).
- **Release Gate — `v6.3-rc2` (`versionCode = 8`, `versionName = "6.3.1"`) — REAL:**
  - `gitleaks dir -v .`: 76.19 MB scanned, **0 leaks found**.
  - `lintRelease assembleRelease`: `BUILD SUCCESSFUL in 9m 19s`, **0 lint errors** (45 warnings).
  - `app-release.apk`: **`2,804,764` bytes**, SHA-256 `cd958f810452fd418536d0e9b03bbdd764b47d34716641689daf540b3aaca19c`.
  - Signature verified (`apksigner verify`): APK Signature Scheme v2 = `true`, RSA 4096-bit, cert SHA-256 `bd5afed8577a022281c9b7ba873cb8dd92fa07f46d571a6116a5464655a56e44` (**exact same key as `v6.2-rc2` & `v6.3-rc1`** — updates in place without uninstalling!), cert SHA-1 `f68f2b1ddd4806089ded651c25e01214c3b0708f`.
- **NOT RUN:** Physical phone install/smoke tests; live Google Drive OAuth & backup round-trip (waiting on owner's Google Cloud setup); Vercel deploy.
