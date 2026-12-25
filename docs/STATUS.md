# STATUS

## Audit & Gap Fixes (2026-12-25)
- **Branches verified:**
  - `main` (`184965b`): PR #1 (`site/fix-v6.1`) **merged**. Production live at `https://reelreminder.vercel.app/` (HTTP 200, strict CSP verified).
  - `v6/work` (`455e3c5`, tag `v6.1`): Android integration branch (`versionCode = 4`, `versionName = "6.1"`, `compileSdk = 36`, `targetSdk = 36`). Rollback tag `pre-v6` at `21e3e81`.
  - Issues **35–45** were not run by anyone; added as `TODO` in `docs/ISSUES.md`.
- **Open gap PRs targeting `v6/work` only (no UI composables touched):**
  - **G3** (`gap/3-tests-coverage`, PR #2): JaCoCo `0.8.11`, JVM SQLite `RoomMigrationTest` (v1→v2→v3, 100%), `BackupCodecTest`, `LogicCoverageTest`, `TrampolinePendingIntentTest`. **49/49 tests pass**, logic coverage **89.6% line / 79.8% branch**.
  - **G6** (`gap/6-security-scans`, PR #3): `.gitignore` hardened (`.vercel`, `*.jks`, `*keystore*`, `.env*`, keys), 0 tracked sensitive files, `gitleaks git -v` (19 commits) & `gitleaks dir -v .` (12.21 MB) = **0 leaks**, 104 transitive `releaseRuntimeClasspath` deps via OSV.dev = **0 vulns** (`org.json:json:20240303` test-only MODERATE `GHSA-ghc9-756g-vrcv` noted).
  - **G2** (`gap/2-ci-workflow`, PR #4): `.github/workflows/ci.yml` — both `push` and `pull_request` GitHub Actions runs **passed green**. Branch protection proposed (`main` and `v6/work` currently unprotected HTTP 404); waiting for owner OK.
  - **G5** (`gap/5-manifest-webview-audit`, PR #5): `allowBackup="false"`, backup/data-extraction excluded, `network_security_config.xml` added, `EmbedWebViewPolicy` + tests (`PlayerScreen.kt` snippet documented for post-UI merge).
  - **G4** (`gap/4-release-build`, PR #6): R8 `isMinifyEnabled = true` + `isShrinkResources = true` + ProGuard rules. Unsigned release APK = **2,361,441 bytes** (~2.3 MB) vs debug **18,989,279 bytes** (**-87.6%**). Not published.
  - **G7** (`gap/7-local-crash-log`, PR #7): Local sanitized `CrashLogStore` + `CrashLogActivity` + `CrashLogStoreTest` (41/41 tests pass; `SettingsDialog.kt` hook documented).
  - **G10** (`gap/10-docs-site-lighthouse`): `README.md`, `ISSUES.md` (incl. 35–45), `STATUS.md`, `site/` synced from `main` + Contact & Support link added to `site/privacy.html`.
- **Previously verified GitHub Release `v6.1`:** `app-debug.apk` (`18,523,192` bytes, debug-signed) + `SHA256SUMS.txt`.
- **NOT RUN:** Physical phone checks (`adb devices` = 0); `connectedDebugAndroidTest` (no emulator); cold start timing; Vercel Preview Lighthouse (previews require Vercel login — no bypass secret created).

## Next Step
- Review and merge gap PRs #2–#7 (and G10/G8/G9 docs PRs) into `v6/work`, then confirm `KEY OK` after backing up your G1 release keystore offline.
