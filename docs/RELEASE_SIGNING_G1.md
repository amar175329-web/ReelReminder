# Release Signing Status (G1) — STOPPED AT STEP 3

**Date:** 2026-12-25  
**Branch:** `gap/1-release-signing` (base `v6/work` `455e3c5`)  
**Gate:** **STOP** — awaiting owner confirmation **`KEY OK`** before setting GitHub secrets (step 4) or adding the release workflow (step 5).

## Step 1 — Export / Import Backup Audit (REAL code + JVM test; phone SAF = NOT RUN)
- **What works:** `BackupCodec.kt` + `AppViewModel.kt` + `ReelReminderApp.kt` (`ActivityResultContracts.CreateDocument` / `OpenDocument` for `application/json`) round-trip `categories` and `reels` (including `repeatInterval`, `repeatUnit`, `endType`, `endDateIso`, `endAfterCount`, `done`, `paused`). Verified by `BackupCodecTest.kt` (3/3 pass in G3 PR #2).
- **Honest gaps found (fix before relying on full-fidelity restore):**
  - `coverUri` (user-picked cover image paths), `firedCount`, and `watchLogs` (streak history) are **not** included in backup JSON.
  - Importing the same JSON twice duplicates reels (`id = 0L` on insert).
  - Existing category IDs are kept as-is if `getCategory(cat.id) != null`, so colliding IDs won't remap names.
- **Phone round-trip test:** **NOT RUN** (owner runs Settings > Export JSON, then Import JSON on device).

## Step 2 — Release Keystore Generated Outside Repo (REAL)
- Location (OUTSIDE repo, never committed): `~/secure/` (`chmod 700`)
  - Keystore: `~/secure/reelreminder-release.jks` (`chmod 600`, RSA 4096-bit, JKS, valid until 2054-05-12)
  - Password file: `~/secure/reelreminder-release.pass` (`chmod 600`, random 32-byte urlsafe secret; **never printed**)
  - Alias: `reelreminder`
- **Public SHA-256 certificate fingerprint ONLY:**
  `BD:5A:FE:D8:57:7A:02:22:81:C9:B7:BA:87:3C:B8:DD:92:FA:07:F4:6D:57:1A:61:16:A5:46:46:55:A5:6E:44`

## Step 3 — OWNER ACTION REQUIRED (STOP)
1. Back up **both** `~/secure/reelreminder-release.jks` and `~/secure/reelreminder-release.pass` offline (e.g., encrypted USB / password manager). Losing them prevents future in-place APK updates forever.
2. In your currently installed old app, tap **Settings > Data & Privacy > Export JSON** and save the backup file (note: covers and streak history aren't in JSON yet).
3. Reply **`KEY OK`** to unlock steps 4–5 (`gh secret set` without echoing values + tag `v*` signed release workflow uploading APK + `SHA256SUMS.txt`).

## Step 6 — First-Install Warning
The old app is debug-signed (`~/.android/debug.keystore`). Installing the **first** release-signed APK will require **one uninstall** of the old app (which wipes on-device DB/covers), followed by installing the new APK and tapping **Import JSON**. Every subsequent update signed with this key will update in place.
