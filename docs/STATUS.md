# STATUS

## ReelReminder v6.3-rc1 Status (2026-12-26)
- **Known-good rollback tag:** `pre-v6` at `21e3e81` (**REAL**).
- **Active branch:** `v6/work` (`main` untouched; Vercel production untouched).
- **Previous release-signed pre-release:** `v6.2-rc2` (`versionCode = 6`, SHA-256 `d86e8929fde385993dc8c02f841a5ffe6dcb8c405e326769958aafe08a40d955`).
- **Task 1 — Deleted collections & reels reappearing (`103a231`, REAL):**
  - Failing tests reproduced 4/4 root causes before fix (`DeletePersistenceBugTest`).
  - Removed `AppDatabase.onOpen()` default re-seeding; moved `onCreate()` seeding to synchronous SQL; upgraded Room v5 → v6 (`MIGRATION_5_6`) with `syncId`, `updatedAt`, and `deleted_items` tombstones; added `SyncMergeEngine` + v2 `BackupCodec` (v1 backwards-compatible); fixed `AppViewModel.categories` `initialValue = emptyList()`, removed hardcoded `1L` fallbacks, and fixed live selected category resolution in `VaultView`.
- **Task 2 — Private Google Drive `appDataFolder` cloud backup (`d9c2e84`, REAL):**
  - Owner-approved `ADR-9` added to `docs/DECISIONS.md`; official Google docs verified (`drive.appdata` is **Non-sensitive**).
  - Implemented `CloudBackupArchive` (bounded ZIP w/ covers + zip-slip protection), `DriveAppDataClient` / `RestDriveAppDataClient` (REST v3 `spaces=appDataFolder`), `CloudBackupManager` (empty-backup guard, last 5 versions, merge/replace restore preview, tombstone retention, delete cloud backup, token scrubbing), `CloudAuthHelper` (`AuthorizationClient`, in-memory token only, RFC 7009 revoke), `CloudBackupWorker` (WorkManager auto-backup), and `CloudBackupDialog`.
  - Updated privacy text in `SettingsDialog.kt` and `site/privacy.html` (not deployed).
  - **7/7 fake Drive client tests pass** (`CloudBackupManagerTest`).
  - **Waiting on owner:** Google Cloud OAuth setup (`docs/GOOGLE_CLOUD_BACKUP_SETUP.md`, package `com.reelreminder.app`, release SHA-1 `F6:8F:2B:1D:DD:48:06:08:9D:ED:65:1C:25:E0:12:14:C3:B0:70:8F`).
- **Task 3 — Audit & bug loop (stopped early after 2 clean rounds, REAL):**
  - Round 1 (`3e5e465`): 10 real fixes (cover deletion deferred on Cancel, orphan cover cleanup, expired reminder cleanup on boot/reschedule, notification `requestCode` parity, 48dp poster menu target, dark-mode contrast/pickers/duplicate banner, multi-platform strings, `CrashLogActivity` dark mode + insets).
  - Round 2 (`3caae3e`): 9 real fixes (`EmbedWebViewPolicy` & `OEmbedParser` hardening, `LinkParser` host lowercasing, duplicate-category remap fix, honest cloud-version load error, `AlarmReceiver` auto-backup enqueue, 48dp Vault targets, radio `selectableGroup` a11y, live greeting hour refresh).
  - Round 3 (`e4aba79`): 3 real fixes (`ShortcodeParser` path-only + userinfo rejection, `UrlExtractor` userinfo rejection, Drive filename timestamp fallback).
  - Rounds 4 & 5: 0 important flaws found.
  - **10x `--rerun-tasks` stability run:** `10/10` passed (`124/124` tests each = **`1,240`** executions, 0 flaky).
- **Verified Release Build (`v6.3-rc1`, `versionCode = 7`, `versionName = "6.3"`, REAL):**
  - `lintRelease` = **0 errors** (45 warnings); `gitleaks git` & `dir` = **0 leaks**.
  - `app-release.apk` = **`2,804,764` bytes**, SHA-256 `38441a14a6306eaad0680132c24616cb60d0dffd921691da1f9e66416b80595e`.
  - Signed with the **exact same RSA-4096 key as `v6.2-rc2`** (`BD:5A:FE:D8:57:7A:02:22:81:C9:B7:BA:87:3C:B8:DD:92:FA:07:F4:6D:57:1A:61:16:A5:46:46:55:A5:6E:44`) — updates **in place** over `v6.2-rc2`.
- **NOT RUN:** Physical phone checks (`adb devices` = 0); live Google Drive OAuth & backup round-trip (pending Cloud Console setup); Vercel deploy.

## Next Step
- Complete the 5-minute Google Cloud setup in `docs/GOOGLE_CLOUD_BACKUP_SETUP.md`, install `v6.3-rc1` in place over `v6.2-rc2`, run the E1–E8 phone checklist in `docs/DEVICE_CHECKLIST.md`, and reply `"CLOUD SETUP DONE"` + results.
