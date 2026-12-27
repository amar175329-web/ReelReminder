# DEVICE CHECKLIST (owner runs on the real phone; report OK / NOT OK + screenshot). The agent fills the expected result column from the build.
## Milestone A
| # | Step | Report |
|---|---|---|
| A1 | Install the APK. If "App not installed", STOP and tell the agent (signing mismatch, ADR-7). Do not uninstall without a backup | |
| A2 | In Instagram save 3 DIFFERENT reels via Share > "Share to..." > ReelReminder with notes A, B, C | |
| A3 | Settings > Debug > Open method = M1. Today: Play A, B, C. Does the SAME reel open each time? (Y/N x3). Repeat for M2, M3 and the in-app player (Reel ID shown matches?) | |
| A4 | Vault > collection > Play A, B, C: same reel each time? | |
| A5 | Schedule A, B, C for +2, +3, +4 minutes. Lock phone. Tap each notification: correct reel each time? (also after force-stopping the app) | |
| A6 | Debug > "Create reel without link" > Play: message "Not saved", Instagram does NOT open | |
| A7 | Debug > Last shared: screenshot (shows text and extra keys) | |
| A8 | In Instagram's own Send row, is ReelReminder listed? (expected NO) Is it under "Share to..."? | |
## Milestone B
| B1 | Screenshots on gesture and 3-button navigation: nothing under the clock or nav bar; last item scrolls above the nav | |
| B2 | Theme is light by default; background glow is soft and clearly behind the content | |
| B3 | Logo lighter in header and as launcher icon; notification icon is a clean white shape | |
| B4 | Add > Date > pick year 2030 > Cancel: value unchanged. Pick again > OK: applied. Never blank | |
| B5 | Date or time picker > Back: form is still there, same values, no white screen. Rotate: values kept | |
| B6 | Repeat > Custom > every 5 years: summary line correct; Weekly days; Monthly; Yearly; Ends options | |
| B7 | Reboot phone: reminders still fire. Update the app over the old one: saved reels still there | |
## Milestone C
| C1 | Choose a cover image: shows on carousel, plan row, Vault fan, collection grid; Remove falls back | |
| C2 | Edit a reel and Cancel; Edit and Save; Pause; Mark watched; Delete then Undo | |
| C3 | Rename a collection; delete one with "move reels"; delete one with reels; last one is protected | |
| C4 | Mark a reel watched: streak chip opens Stats; numbers are real (new install shows 0) | |
| C5 | Coming up shows only tomorrow or later, nearest first, with Tomorrow / date labels | |
## Milestone D
| D1 | Website URL opens; Download APK works; SHA-256 matches; privacy page opens | |
| D2 | Settings > Delete all my data works; Export then Import restores | |
| D3 | Notifications denied: banner appears and the app does not crash | |
## v6.3-rc2 (Delete Persistence, Private Drive Backup Hardening & Audit)
| # | Step | Report |
|---|---|---|
| E1 | Update in place over `v6.2-rc2` or `v6.3-rc1` (same release key — do NOT uninstall). Confirm existing reels/collections survive cleanly | |
| E2 | Delete a **default** collection (e.g., Morning) and a custom collection. Force-close app, reopen, and reboot phone — confirm both stay deleted | |
| E3 | Export JSON (or use an older v6.1/v6.2 JSON containing the deleted collection/reel) and Import JSON — confirm deleted collection/reel does NOT come back | |
| E4 | Delete a reel, tap Undo — confirm it returns with its alarm. Delete another reel and let Undo expire; restart app — confirm it stays deleted | |
| E5 | Edit a reel with a cover image → tap Remove → tap **Cancel** → reopen Edit — confirm original cover image is still intact | |
| E6 | Check Dark mode: bottom nav active tab, streak chip/stats dialog, Date/Time picker dialogs, duplicate warning banner, and Crash log screen are all readable with good contrast | |
| E7 | After Google Cloud setup (`docs/GOOGLE_CLOUD_BACKUP_SETUP.md`): Settings > Data & Privacy > Private cloud backup > Connect > Back up now > edit a reel & verify auto-backup > Restore preview (Merge & Replace) > verify deleted items stay deleted and covers restore > Delete cloud backup > Disconnect | |
| E8 | Confirm `Settings > Reminder health check > Test reminder in 10 seconds` fires after swiping the app away | |
## v6.4.0 (Universal Repeat Scheduler)
| # | Step | Report |
|---|---|---|
| F1 | Install `v6.4.0` (`versionCode = 9`) in place over `v6.2-rc2` / `v6.3-rc1` / `v6.3-rc2` (same key — do NOT uninstall). Verify existing reminders and collections migrate from DB v6 → v7 cleanly without losing data | |
| F2 | Create a compound interval reminder (e.g., `1 hr 30 min`) and a calendar reminder (ordinal weekday, e.g., 2nd Tuesday, or last day of month). Verify live summary text and upcoming occurrences preview match expectations | |
| F3 | Set a sub-minute rule (e.g., every 10 seconds). Verify honest capability banner appears, alerts fire accurately while the app stays open, and no wake-up flood happens when backgrounded | |
| F4 | Configure an overnight time window (`22:00` → `06:00`) + an excluded date and check the live preview covers next day `00:00–06:00` properly and skips the excluded day | |
| F5 | Toggle battery optimization / exact alarm permission off and reopen the scheduler sheet; confirm the capability banner displays light/dark contrast-safe warning bullets | |
| F6 | Edit an active recurring reminder and tap **Skip next occurrence only (keep series)**. Verify the next date moves forward and the rest of the series stays intact | |
| F7 | Set `If device was off` to `Deliver missed (max 5)`, trigger missed occurrences (or reboot past due time), and confirm 1 rolled-up notification shows `"Missed N occurrences"` instead of spamming multiple alerts | |
| F8 | Export JSON backup with a custom v6.4 recurrence rule, check timezone + exclusions survive, and re-import on a test run (or inspect JSON) | |
