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
