# STATUS

## ReelReminder v6.1 Status (2026-11-30)
- **Known-good rollback tag:** `pre-v6` at `21e3e81` (**REAL**).
- **Branches pushed:** `v6/work` and `main` synced with `v6.1` (`versionCode = 4`, `versionName = "6.1"`, `compileSdk = 36`, `targetSdk = 36`).
- **Signing:** Local `/root/.android/debug.keystore` (same key as `v3.0.0`, `v6.0`, `v6-mA2`; preserves saved reels on update, ADR-7).
- **Verified REAL:**
  - Material pink/lavender grep: 0 matches.
  - `gitleaks git -v && gitleaks dir -v .`: 0 leaks found.
  - `./gradlew lintDebug testDebugUnitTest assembleDebug`: 0 lint errors, 100% unit tests pass.
  - Local debug APK (`v6.1`): `18,523,192` bytes, SHA-256 `a3a81f675645afc36dfae059380481779d2ad367df7be220e7dfcb7c13db5bc8`, published on GitHub Release `v6.1`.
  - New logo pack (`assets/logo_pack/`) wired to header, adaptive icon (`<background>`, `<foreground>`, `<monochrome>`), notification icon (`ic_stat_reel`), and `/site`.
- **NOT RUN:** Physical phone checks (`adb devices` = 0); Vercel deploy (`/site` ready, awaiting `vercel login`).

## Next Step
- Download & install `v6.1` APK directly over the existing app, and run `vercel login && cd /root/work/reelreminder/site && vercel --prod --yes` if you want `/site` live on Vercel.
