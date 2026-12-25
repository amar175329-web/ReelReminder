# LOOP — ReelReminder Autonomous Build Log

**Branch:** `v6/work` | **Started:** 2026-12-25 | **Owner rule:** never push `main`, never deploy prod, never force push, never print secrets, no scraping.

## Step 0 — Baseline (2026-12-25) — REAL
- `v6/work` synced at `455e3c5` (`v6.1`, `versionCode = 4`, `versionName = "6.1"`).
- Free disk: **30G** (69% used). Available RAM: **5.0Gi** (swap full: 4.0Gi/4.0Gi — use `--no-daemon`, one heavy build at a time).
- Open PRs targeting `v6/work`: #2–#11 (G1–G10). PR #4 CI runs (`push` + `pull_request`): **GREEN**.
- **Signing mismatch caught:** published `v6.1` APK signer SHA-256 = `20794459e86c3b21783d42a051236cd0812c884177adfd6f745c2e4e5d51b03f` (`/root/.android/debug.keystore`, NOT accessible here). Local `~/.android/debug.keystore` SHA-256 = `5B:CB:6C:D6:A5:1B:D1:D8:48:58:62:88:85:1F:10:CE:2E:8C:C1:6E:4E:C0:F3:5F:52:3D:7C:1D:3D:19:69:95`. Pre-release APK will warn clearly about one-time uninstall + Export/Import JSON.
- Issues 35–45 at Step 0: 35–42, 44, 45 = `TODO`; 43 = `PARTIAL` (`bottom = 180.dp` present, unverified).
- **Owner decision (2026-12-25):** Supabase / signup / multi-user auth **removed from goal** (Supabase free plan 2-project limit). Stay 100% local-only (`ADR-2`). UI polish integrated into Phase A (#39–#45) & Phase B.

## Phase A — Requested Changes (Issues 35–45)
| # | Issue | Status | Commit | Notes |
|---|---|---|---|---|
| 35 | Reminders fire when closed + Reminder health check | IN PROGRESS | — | |
| 36 | "Remind me" switch (save without reminder) | TODO | — | |
| 37 | Auto thumbnail + 2–3 line description from official oEmbed only | TODO | — | YT/X/Pinterest verified; IG Meta guide + fallback |
| 38 | Multi-platform (YouTube, X, Pinterest, other https) | TODO | — | |
| 39 | Light collection screen with thumbnail cards + 3-line desc | TODO | — | |
| 40 | White snackbars, toasts, dialogs | TODO | — | |
| 41 | Sheet buttons not cut | TODO | — | |
| 42 | No purple category colours | TODO | — | `Category.kt:29` `#4338ca`/`#3730a3` |
| 43 | Today bottom padding | TODO | — | verify clearance above FloatingNav |
| 44 | Hide debug items | TODO | — | gate behind `BuildConfig.DEBUG` or hidden tap unlock |
| 45 | Self-audit incl. white text on `#14B8A6` contrast | TODO | — | `#14B8A6` = 2.49:1 FAIL -> `#0A7F86` = 4.78:1 PASS |

## Phase B — Bug Loop (max 10 rounds)
- Not started.

## Phase C — Research Loop (max 5 rounds)
- Not started.
