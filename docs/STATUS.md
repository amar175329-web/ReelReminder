# STATUS

## Site fix branch `site/fix-v6.1` (2026-12-16)
- Branch `site/fix-v6.1` created from `main` (both at `455e3c5`, identical). Only `site/` and this file changed.
- `site/privacy.html`: effective date 2026-12-16; permission list rebuilt from the merged manifest of the published v6.1 APK (`aapt2 dump permissions`): INTERNET, POST_NOTIFICATIONS, SCHEDULE_EXACT_ALARM, RECEIVE_BOOT_COMPLETED, VIBRATE, com.reelreminder.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION — each with its purpose from app code. Data/network statements matched to code (no backend/analytics code found; only network use is the in-app Instagram embed WebView; covers are local files).
- `site/index.html`: title and heading now v6.1. Download button already pointed at release `v6.1` asset `app-debug.apk`; re-verified HTTP 200, size 18,523,192 bytes, SHA-256 `a3a81f675645afc36dfae059380481779d2ad367df7be220e7dfcb7c13db5bc8` — matches the page text, the GitHub asset digest, and the size/SHA recorded for v6.1 below.
- `site/vercel.json`: Content-Security-Policy added — strict CSP for the static pages (script-src 'none'), separate CSP for `preview.html` (inline script/style + Google Fonts allowed). Other security headers unchanged.
- Vercel project `reelreminder`: GitHub-linked to `amar175329-web/ReelReminder`, Root Directory `site`, framework preset none/Other. `main` is the Production branch, so only this branch was pushed; production changes only after explicit owner OK.
- **Preview verified REAL (2026-12-16):** branch preview deployment `reelreminder-2fmrfahrs-shehamar70-9192s-projects.vercel.app` (target preview, Ready). `vercel curl`: `/`, `/privacy.html`, `/preview.html`, `/logo.png` all HTTP 200; strict CSP on index/privacy/logo, separate preview CSP (inline script/style + Google Fonts) on `/preview.html`; title/heading now v6.1; privacy page dated 2026-12-16 with RECEIVE_BOOT_COMPLETED, VIBRATE and the internal permission listed. Playwright (390x844) on `/preview.html`: HTTP 200, 0 console errors, 0 page errors, no horizontal overflow, screenshot taken locally. Production was not promoted.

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
