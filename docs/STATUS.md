# STATUS

## ReelReminder v6.3-rc2 Status (2026-12-26)
- **Known-good rollback tag:** `pre-v6` at `21e3e81` (**REAL**).
- **Active branch:** `v6/work` (`main` untouched; Vercel production untouched; 0 open PRs).
- **Previous release-signed pre-releases:** `v6.2-rc2` (`versionCode = 6`, SHA-256 `d86e8929fde385993dc8c02f841a5ffe6dcb8c405e326769958aafe08a40d955`) and `v6.3-rc1` (`versionCode = 7`, SHA-256 `38441a14a6306eaad0680132c24616cb60d0dffd921691da1f9e66416b80595e`).
- **Task 1 — Deleted collections & reels reappearing (`103a231`, REAL):**
  - Failing tests reproduced 4/4 root causes before fix (`DeletePersistenceBugTest`).
  - Removed `AppDatabase.onOpen()` default re-seeding; moved `onCreate()` seeding to synchronous SQL; upgraded Room v5 → v6 (`MIGRATION_5_6`) with `syncId`, `updatedAt`, and `deleted_items` tombstones; added `SyncMergeEngine` + v2 `BackupCodec` (v1 backwards-compatible); fixed `AppViewModel.categories` `initialValue = emptyList()`, removed hardcoded `1L` fallbacks, and fixed live selected category resolution in `VaultView`.
- **Task 2 — Private Google Drive `appDataFolder` cloud backup (`d9c2e84` + `v6.3-rc2` hardening, REAL):**
  - Owner-approved `ADR-9` in `docs/DECISIONS.md`; official Google docs verified (`drive.appdata` is **Non-sensitive**; `uploadType=resumable` for > 5 MB; uninstall deletes `appDataFolder`).
  - Implemented `CloudBackupArchive` (bounded ZIP w/ covers + zip-slip & mid-read growth protection), `DriveAppDataClient` / `RestDriveAppDataClient` (REST v3 `spaces=appDataFolder`, resumable upload > 5 MB, accurate HTTP `403` reason handling, single `401` silent token refresh retry), `CloudBackupManager` (empty-backup guard, last 5 versions, merge/replace restore preview, tombstone retention, real `coversRestored` count, delete cloud backup, token scrubbing on all returned errors), `CloudAuthHelper` (in-memory token only, `clearToken` + RFC 7009 revoke), `CloudBackupWorker` (WorkManager auto-backup), and `CloudBackupDialog` (full-width stacked Disconnect / Delete buttons, 48dp version rows, uninstall warning).
  - Updated privacy text in `SettingsDialog.kt`, `CloudBackupDialog.kt`, `docs/GOOGLE_CLOUD_BACKUP_SETUP.md`, and `site/privacy.html` (not deployed).
  - **Waiting on owner:** Google Cloud OAuth setup (`docs/GOOGLE_CLOUD_BACKUP_SETUP.md`, package `com.reelreminder.app`, release SHA-1 `F6:8F:2B:1D:DD:48:06:08:9D:ED:65:1C:25:E0:12:14:C3:B0:70:8F`).
- **Task 3 — Audit & bug loop (Rounds 1–9; stopped early after 2 clean rounds, REAL):**
  - Rounds 1–5 (`3e5e465`, `3caae3e`, `e4aba79`): 22 real fixes logged in `docs/LOOP.md`.
  - Round 6 (`v6.3-rc2`): 8 real fixes (`SyncMergeEngine` orphan-reel reassignment on `REPLACE`/remote category tombstone, `TransactionRunner`/`database.withTransaction` atomicity in `ReelRepository`, restore cover cleanup on error + real `coversRestored` count + growing-file ZIP guard, Drive resumable upload > 5 MB, Drive `403` error classification + `transient` propagation, `401` silent token refresh retry, scrubbed `Result.failure` errors + missing-`id` guard, `CrashLogStore` token redaction + cancel auto-backup on `deleteAllData` + UI/uninstall warning). Regression tests: `Task3Round6Test` (6 tests).
  - Round 7 (`v6.3-rc2`): 2 real fixes (`FloatingNav` 48dp `Role.Tab` targets, Hindi `share_no_link` copy).
  - Rounds 8 & 9: 0 important flaws found.
  - **10x `--rerun-tasks` stability run:** `10/10` passed (`130/130` tests each = **`1,300`** executions, 0 flaky).
- **Verified Release Build (`v6.3-rc2`, `versionCode = 8`, `versionName = "6.3.1"`, REAL):**
  - `lintRelease` = **0 errors** (45 warnings); `gitleaks dir` = **0 leaks** (76.19 MB scanned).
  - `app-release.apk` = **`2,804,764` bytes**, SHA-256 `cd958f810452fd418536d0e9b03bbdd764b47d34716641689daf540b3aaca19c`.
  - Signed with the **exact same RSA-4096 key as `v6.2-rc2` & `v6.3-rc1`** (`BD:5A:FE:D8:57:7A:02:22:81:C9:B7:BA:87:3C:B8:DD:92:FA:07:F4:6D:57:1A:61:16:A5:46:46:55:A5:6E:44`) — updates **in place** over `v6.2-rc2` or `v6.3-rc1`.
- **NOT RUN:** Physical phone checks; live Google Drive OAuth & backup round-trip (pending Cloud Console setup); Vercel deploy.

## Next Step
- Complete the 5-minute Google Cloud setup in `docs/GOOGLE_CLOUD_BACKUP_SETUP.md`, install `v6.3-rc2` in place over `v6.2-rc2` / `v6.3-rc1`, run the E1–E8 phone checklist in `docs/DEVICE_CHECKLIST.md`, and reply `"CLOUD SETUP DONE"` + results.
