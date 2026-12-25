# Hindi Localization Plan — ReelReminder (G9, Plan Only)

**Date:** 2026-12-25  
**Branch:** `gap/9-hindi-plan` (base `v6/work` `455e3c5`)  
**Scope:** Audit & plan only. No translations applied and no UI composables modified (waits until parallel UI branch issues 35–45 merges).

## 1. Current State of `values-hi/strings.xml` (**REAL**)
- `app/src/main/res/values-hi/strings.xml` **already exists** (`8,567` bytes).
- Key parity check: **97 keys in `values/strings.xml`**, **97 keys in `values-hi/strings.xml`**, **0 missing**, **0 extra**.
- **3 outdated Hindi translations** (semantic drift from older v3 copy):
  1. `share_no_link` — EN: `"Only Instagram links (reels, posts, tv) are supported."` vs HI: `"शेयर किए गए टेक्स्ट में कोई लिंक नहीं मिला"` (says "no link found" instead of "only Instagram links").
  2. `link_error_invalid` — EN: `"Only Instagram links work here"` vs HI: `"http या https लिंक डालें"` (outdated generic http/https wording).
  3. `share_hint` — EN: `"Tip: Share → “Share to…” → ReelReminder"` vs HI: `"सुझाव: रील सीधे Instagram से शेयर करें।"` (outdated; also EN `share_hint` still contains `→`, used only in legacy `HomeScreen.kt`).

## 2. Hardcoded English UI String Inventory (**91 candidate literals across 11 files**)

These user-visible strings bypass `strings.xml` and stay English even when the phone language is Hindi:

| File | Approx. Count | Examples |
|---|---|---|
| `ui/schedule/AddReelSheet.kt` | 27 | `Category`, `Repeat`, `Repeat every`, `Quick picks`, `Ends`, `Stop after`, `Instagram reel link`, `Pick date`, `Pick time`, `Remove`, `Cancel`, `OK`, `Pick at least one day`, `Pick a future date and time for a one-time reminder.` |
| `ui/settings/SettingsDialog.kt` | 13 | `Settings • Debug`, `Theme`, `Tap action`, `Open method (ADR-3)`, `Create reel without link`, `Data & Privacy`, `Export JSON`, `Import JSON`, `Delete all my data`, `Last shared (diagnostics)`, `No share received yet.` |
| `ui/home/TodayView.kt` | 11 | `Coming up`, `Reels scheduled for tomorrow and later, nearest first.`, `Nothing scheduled after today.`, `Instagram reel link ready to save`, `Open stats`, `Mark watched`, `Play reel`, `Dismiss`, `Settings`, streak plural |
| `ui/ReelReminderApp.kt` | 9 | `Delete all my data?`, confirmation body, `Delete all`, `Reel deleted`, `Undo`, `All local data deleted`, `Not saved: this reel has no link`, `Could not open reel`, `Created debug reel without link` |
| `ui/stats/StatsSheet.kt` | 9 | `Your Stats`, `Current streak`, `Watched today`, `Last 7 days`, `By collection`, `Close`, count/streak formats |
| `util/ReelOpener.kt` | 8 | `TapAction` & `OpenMethod` enum labels/descriptions |
| `ui/components/Poster.kt` | 5 | `Preview here`, `Edit`, `Delete`, `Play reel`, `Reel options` |
| `ui/player/PlayerScreen.kt` | 4 | `Open in Instagram`, `Browser`, `Back`, `Not saved: this reel has no link` |
| `ui/vault/VaultView.kt` | 2 | `Back to Vault`, `watched today` stats format |
| `OpenReelTrampolineActivity.kt` | 2 | `Not saved: this reel has no link`, `Could not open reel` |
| `MainActivity.kt` | 1 | `Only Instagram reel links work` |

*(Plus `NotificationContentFormatter.format` in `notifications/NotificationHelper.kt`: `"Time for your reel"`, `"Tap to open in Instagram"`, and `TodayGrouping.formatComingUpLabel`: `"Tomorrow"` — these also need `Context` string resolution.)*

## 3. Merge Conflict Risk Analysis
- **HIGH conflict risk right now:** Translating now requires extracting ~91 hardcoded literals into `values/strings.xml` + editing 11 Kotlin UI files (`AddReelSheet.kt`, `TodayView.kt`, `VaultView.kt`, `SettingsDialog.kt`, `StatsSheet.kt`, `ReelReminderApp.kt`, `Poster.kt`, `PlayerScreen.kt`) — the **exact files** currently being changed on the parallel UI branch (issues 35–45).
- **Recommended timing:** Wait until Issues **35–45** (incl. multi-platform copy #38, collection screen #39, `"Remind me"` #36, health check #35, debug hiding #44) merge into `v6/work`.

## 4. Post-Merge Execution Plan
1. Fix the 3 outdated `values-hi/strings.xml` strings + remove `→` from legacy `share_hint`.
2. Extract all hardcoded Compose/Activity/Notification literals into `values/strings.xml` (using `<plurals>` for `day/days`, `reel/reels`, `time/times`!).
3. Add Hindi translations to `values-hi/strings.xml` (natural simple Hindi matching `AGENTS.md` tone; keep brand names `ReelReminder` and `Instagram`).
4. Replace enum `.label` strings with `@StringRes` IDs where user-facing.
5. Verify with `./gradlew lintDebug` (catches `MissingTranslation` / `ExtraTranslation` / format mismatch) and owner device check in Hindi locale (`Settings > System > Languages > हिन्दी`), checking truncation & RTL-safety (`paddingStart`/`paddingEnd`).
