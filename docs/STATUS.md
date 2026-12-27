# STATUS

## ReelReminder v6.4.1-rc1 Status — Universal Repeat Scheduler Bugfix Pass (2026-12-27)
- **Known-good rollback tags:** `pre-v6` at `21e3e81` and `reminder-zero-backup` at `d156360` (`v6.3-rc2`, **REAL**).
- **Active branch:** `feat/universal-repeat-scheduler` (branched from `v6/work` at `d156360`; `main` untouched; `v6/work` untouched; Vercel production untouched; published as pre-release `v6.4.1-rc1`).
- **Bugfix Pass (`v6.4.1-rc1`, `versionCode = 10`, REAL):**
  - Reproduced 7 failing cases first in `ScheduleBugAuditTest`, then added 5 more tests for `ScheduleStateLogic` (`12/12` passing now).
  - Fixed critical weekday-leak bug: new reminders no longer pre-select today's weekday for non-weekly `CUSTOM` rules (`SECONDS`/`MINUTES`/`HOURS`/`DAYS`/compound); switching away from `WEEKLY`/`WEEKS` clears stale weekdays (`customWeekdayFilterEnabled` gate).
  - Fixed blank compound interval fields (`""` now parses as `0` instead of `-1`), stale `timesOfDay`/`ordinalWeekdays` leaks when switching modes, quick-chip timezone (`timezoneId` instead of device zone), `AFTER_COUNT` preview `firedCount` on unchanged series, and `advancedExpanded`/`customTab` defaults when editing existing reminders.
  - Fixed `RecurrenceCalculator.previousOccurrence()` (`DAYS` weekday filter, `RESTART_WINDOW` weekday filter & `endDate`, and `AFTER_COUNT > 100` truncation), `ScheduleValidator` (`specificDates` interval bypass + clearer `NO_OCCURRENCE` message), `SchedulePreviewGenerator` (compound weekday filter + cleaner `DAYS` wording), and `ReelLifecycleLogic.onToggleDone()` (elapsed/sub-minute `from = now`).
  - Fixed `CustomRepeatCard` (`compoundExpanded` sync, `Specific dates` override hint, `"Any day"` active indicator), `AddReelSheet` (loading spinner while editing loads), `ReelReminderApp` (`repeatOnLifecycle(STARTED)` for sub-minute ticker), and `AppViewModel` (pass `lastOccurrenceAt` to `scheduler.schedule`).
- **Verification (`v6.4.1-rc1`, `versionCode = 10`, `versionName = "6.4.1"`, REAL):**
  - `testDebugUnitTest`: **37 suites, 167/167 tests passed** (`0` failures, `0` errors, `0` skipped; includes `ScheduleBugAuditTest` 12 tests).
  - `lintRelease`: **0 errors** (46 warnings; **0 issues** in all target files).
  - `gitleaks dir -v .`: **0 leaks** (79.45 MB scanned).
  - Signed `app-release.apk`: **`2,886,712` bytes**, SHA-256 `281eea03ffb8fe52733acbff235c007dd3bdf6b1883923e043ff45ebfa09bfbc` (same RSA-4096 key — updates in place over `v6.2-rc2`–`v6.4.0-rc1`).
- **Universal Repeat Scheduler baseline (`v6.4.0-rc1` at `a826cf6`, REAL):**
  - Added `app/src/main/java/com/reelreminder/app/schedule/` (`RecurrenceRule`, `RecurrenceCodec`, `RecurrenceCalculator`, `CalendarRuleEvaluator`, `ScheduleValidator`, `SchedulePreviewGenerator`, `PlatformCapabilityChecker`) and `app/src/main/java/com/reelreminder/app/ui/schedule/CustomRepeatCard.kt`.
  - Supports `SECONDS` to `DECADES` intervals, compound intervals (`Hrs`/`Min`/`Sec`), calendar rules (weekdays, monthly specific/ordinal/last-day patterns, month selection, leap-day & missing-day policies, specific dates, multiple times of day), time windows (including overnight windows & `ANCHOR`/`RESTART_WINDOW` modes), exclusions (dates, date ranges, weekdays), IANA timezone picker, `NEVER`/`ON_DATE`/`AFTER_COUNT` end conditions, missed-occurrence policies (`CATCH_UP_ONE`, `SKIP`, `CATCH_UP_ALL_SAFE` rolled up into 1 notification showing missed count), single-date skip on edit, live natural-language preview, and honest Android delivery capability banner.
  - Upgraded Room DB `version = 6` → `7` (`MIGRATION_6_7`: `recurrenceRuleJson`, `startAnchorAt`, `startZoneId`, `lastOccurrenceAt`, with `startAnchorAt` backfill from `nextTriggerAt`). Updated `BackupCodec` for round-trip export/import with backwards compatibility.
  - Wired `AlarmReceiver` (dedupe via `lastOccurrenceAt`, phase-anchored recurrence), `AlarmScheduler` (60s min background delay for sub-minute rules to avoid wake-up storms), `BootReceiver` (adds `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`, missed-occurrence roll-up count), and `ReelReminderApp` / `AppViewModel` (1s foreground ticker for active sub-minute rules).
  - Final-review fixes applied: (1) `CATCH_UP_ALL_SAFE` displays `"Missed N occurrences"` in `NotificationHelper`, (2) zero-length time windows rejected in `RecurrenceCodec`, (3) overnight time windows + excluded dates preserve next-day `00:00–endTime` portion in `RecurrenceCalculator`, (4) battery/background warnings rendered with light/dark contrast-safe colors in `CustomRepeatCard`.
- **Verification (`v6.4.0`, `versionCode = 9`, `versionName = "6.4.0"`, REAL):**
  - `testDebugUnitTest`: **36 suites, 155/155 tests passed** (`0` failures, `0` errors, `0` skipped; includes `RecurrenceEngineTest` 22 tests).
  - `lintRelease`: **0 errors** (46 warnings; **0 issues** in new/modified schedule, alarm, and notification files).
  - `gitleaks dir -v .`: **0 leaks** (79.07 MB scanned).
  - Signed `app-release.apk`: **`2,886,712` bytes**, SHA-256 `1a628626b87611f3ca42cabdedb93dc412f2602189c6faa158f260d6238cc1a3`.
  - Signed with the **exact same RSA-4096 key as `v6.2-rc2`, `v6.3-rc1`, and `v6.3-rc2`** (SHA-256 `bd5afed8577a022281c9b7ba873cb8dd92fa07f46d571a6116a5464655a56e44`, SHA-1 `f68f2b1ddd4806089ded651c25e01214c3b0708f`) — updates **in place**.
- **Previous baseline (`v6.3-rc2` at `d156360`, REAL):**
  - Task 1 delete persistence (`103a231`), Task 2 Google Drive `appDataFolder` backup (`d9c2e84` + `v6.3-rc2` hardening), Task 3 audit loop Rounds 1–9 (`10/10` stability runs).
  - **Waiting on owner:** Google Cloud OAuth setup (`docs/GOOGLE_CLOUD_BACKUP_SETUP.md`, package `com.reelreminder.app`, release SHA-1 `F6:8F:2B:1D:DD:48:06:08:9D:ED:65:1C:25:E0:12:14:C3:B0:70:8F`).
- **NOT RUN / Platform Limits:** Physical phone checks (`E1–E8`, `F1–F8`; `adb` not installed on build server); instrumented `androidTest` suite; exact sub-minute background delivery while app is closed (OS limitation — foreground-only exact ticker, best-effort >=60s background); live Google Drive OAuth round-trip; Vercel deploy.

## Next Step
- Install the locally built `v6.4.0` signed APK (`app/build/outputs/apk/release/app-release.apk`) in place over `v6.2-rc2`/`v6.3-rc1`/`v6.3-rc2` (do NOT uninstall), run the `F1–F8` checklist in `docs/DEVICE_CHECKLIST.md`, and confirm if you want `feat/universal-repeat-scheduler` committed, pushed, and published as a GitHub pre-release.
