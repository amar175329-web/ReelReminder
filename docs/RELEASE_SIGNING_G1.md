# Release Signing Status (G1) — KEY OK CONFIRMED

**Date:** 2026-12-25  
**Branch:** `v6/work` (merged from `gap/1-release-signing`)  
**Gate:** **KEY OK** received from owner (keystore backed up offline and v6.1 JSON exported).

## Step 1 — Export / Import Backup Audit
- **What works:** `BackupCodec.kt` + `AppViewModel.kt` + `ReelReminderApp.kt` round-trip `categories` and `reels` (including `repeatInterval`, `repeatUnit`, `endType`, `endDateIso`, `endAfterCount`, `done`, `paused`, plus v6.2 fields `firedCount`, `createdAt`, `remindEnabled`, and oEmbed metadata).
- **Phase C duplicate-safe import:** `DuplicateDetector.filterNonDuplicates` prevents duplicating URL-bearing reels when re-importing JSON.
- **v6.1 -> v6.2 compatibility test:** Verified on JVM by `BackupCodecTest.importsV61ExportJsonFormatIntoV62WithSafeDefaults` (omitted v6.2 fields default safely, tracking params stripped, empty-link reel preserved, explicit `null` `endAfterCount` preserved as `null`, re-import deduped).
- **Known gaps (still not in JSON backup):** `coverUri` (user-picked cover image paths) and `watchLogs` (streak history).
- **Phone round-trip test:** Owner exported JSON from v6.1; import into v6.2-rc2 pending phone install.

## Step 2 — Release Keystore Outside Repo
- Location (OUTSIDE repo, never committed): `~/secure/` (`chmod 700`)
  - Keystore: `~/secure/reelreminder-release.jks` (`chmod 600`, RSA 4096-bit, JKS, valid until 2054-05-12)
  - Password file: `~/secure/reelreminder-release.pass` (`chmod 600`; **never printed**)
  - Alias: `reelreminder`
- **Public SHA-256 certificate fingerprint ONLY:**
  `BD:5A:FE:D8:57:7A:02:22:81:C9:B7:BA:87:3C:B8:DD:92:FA:07:F4:6D:57:1A:61:16:A5:46:46:55:A5:6E:44`

## Steps 4 & 5 — Signing Config, Secrets & Release Workflow
- `app/build.gradle.kts` reads `RELEASE_KEYSTORE_PATH`, `RELEASE_STORE_PASSWORD_FILE` (preferred locally) or `RELEASE_STORE_PASSWORD` (CI), `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD_FILE` / `RELEASE_KEY_PASSWORD`. Unsigned PR CI builds continue to work when env vars are absent.
- GitHub Actions secrets configured via stdin without echoing values: `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`.
- `.github/workflows/release.yml` handles tag `v*` signed builds and uploads `app-release.apk` + `SHA256SUMS.txt` (skips overwriting if a release for that tag already exists).

## Step 6 — First-Install Warning
The old app (`v6.1` / `v6.2-rc1`) is debug-signed. Installing the **first** release-signed APK (`v6.2-rc2`) requires **one uninstall** of the old app (which wipes on-device DB/covers), followed by installing `v6.2-rc2` and tapping **Settings > Data & Privacy > Import JSON**. Every subsequent update signed with this release key will update in place.
