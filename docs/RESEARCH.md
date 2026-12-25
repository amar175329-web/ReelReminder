# RESEARCH — Competitor & User-Need Log (Phase C)

**Rules:** Only facts supported by sources checked on the recorded date. No invented quotes or numbers. Local-only constraints (`ADR-2`): no accounts, no backend/server, no paid services, no new permissions, no analytics, no scraping.

## Round 1 — Landscape, "Black Hole" Complaint, and Android Bookmark-Reminder Apps (2026-12-25)

**Sources checked:**
1. Raindrop.io / Readwise Reader / Matter comparison: `fabric.so`, `luckynote.io`, `tuckii.app`, `contextbolt.com`, `medium.com` (search 2026-12-25).
2. Reddit discussions (`r/ios`, `r/androidapps`, `r/ProductivityApps`) on read-later / save-reels apps (search 2026-12-25).
3. Google Play Store listings & summaries: **RemindLink**, **Raindrop.io**, **Sheo** (`google.com`, `sheo.in`, `linkalia.org`, `saveditapp.com`, search 2026-12-25).
4. Self-hosted discussions (`r/selfhosted`): **Karakeep** (formerly Hoarder) & **Linkwarden** (`xcloud.host`, `reddit.com`, search 2026-12-25).

| User Need | Sources (Independent Count) | Evidence Summary | We Have It? | Local-Only Fit |
|---|---|---|---|---|
| Active reminders so saved links don't become a "digital black hole" | 4 (Reddit, RemindLink, Raindrop gap, Karakeep/hoard threads) | Users forget saved articles/videos because Raindrop/Matter/bookmarks lack scheduled push reminders; people fall back to Todoist/TickTick. | **Yes** (core focus; Issue 35 adds Health Check) | Yes |
| Save link WITHOUT mandatory reminder ("passive bookmark" option) | 2 (RemindLink, Sheo) | Apps let users save a link immediately with or without attaching a reminder. | **Partial** (being added in Issue 36) | Yes |
| Fast Android Share-Sheet saving across platforms (YT, IG, X, etc.) | 3 (RemindLink, Raindrop, Sheo) | Users share from YouTube, TikTok, Instagram, and Chrome into one place. | **Partial** (IG only; Issue 38 expands) | Yes |
| Auto metadata (title / thumbnail) on save | 3 (RemindLink, Raindrop, Sheo) | Pulls clean titles/thumbnails automatically on supported URLs; users complain when social redirects break previews. | **Partial** (Issue 37 uses official oEmbed + fallback) | Yes |
| Duplicate URL detection / warning | 2 (Karakeep `reddit.com`, clipboard check) | Prevents saving the exact same link multiple times in the inbox. | **Partial** (clipboard checks shortcode; manual/share save doesn't warn yet) | Yes — small |
| Search across saved links / notes / collections | 3 (Raindrop, Karakeep, Readwise Reader) | Quick retrieval of saved items when needed. | **No** | Yes — small |
| Export / Import backup without lock-in | 2 (RemindLink, Sheo) | Free JSON/HTML export so users aren't locked in; Android local DB focus. | **Partial** (`BackupCodec` omits `coverUri`/`firedCount`/`watchLogs` and duplicates on re-import) | Yes — small |
| Home-screen widget showing upcoming reminders | 1 (RemindLink Play listing) | Users appreciate seeing upcoming saved links without opening the app. | **No** | Medium (needs AppWidget) |
| Direct notification actions (Open / Snooze / Done) | 2 (RemindLink, Android complaint threads) | Opening or snoozing directly from the notification shade is praised. | **Yes** (`Snooze 10 min`, `Done`, direct open) | Yes |
| Offline full-page / video archiving | 3 (Linkwarden, Raindrop Pro, RemindLink complaint) | Users worry creators delete reels/links; bookmark apps only store URLs. | **No** (no video scraping/downloading allowed) | No (TOS / storage risk) |
| Spaced repetition / daily review digest | 2 (Readwise Reader, Reddit daily block advice) | Surfacing backlog items in a daily review block instead of sporadic alerts. | **No** | Medium |
| Multi-tag filtering + nested collections | 2 (Raindrop, Readwise Reader) | Organizing large libraries with tags and folders. | **Partial** (single collection only; no rename/delete UI yet) | Yes |
| Unwanted / unreliable notifications after OS kills app | 3 (Reddit OS aggression, buggy toggles) | OS kills background tasks or notifications fire when toggled off. | **Partial** (Issue 35 health check + Issue 36 toggle) | Yes |
| Zero-account, offline-first SQLite, ad-free | 2 (Sheo, privacy-focused users) | Users praise fast, ad-free local SQLite saving with no forced login. | **Yes** (`ADR-2`) | Yes |

*(Rounds 2–5 will explore: Round 2 = notification fatigue & snooze/resurface patterns; Round 3 = share-sheet speed & quick-capture UX; Round 4 = organization/search/archive/"watched history" UX; Round 5 = Android reliability, widgets, backup/portability & browser bookmark interop.)*

## Round 2 — Notification Fatigue, Snooze & "Check-off vs Archive" (2026-12-25)

**Sources checked:**
1. Reddit (`r/ProductivityApps`, `r/androidapps`, `r/ios`, `r/ADHD`) on notification fatigue, daily digests, and smart snooze UX (search 2026-12-25).
2. Play Store summaries for **Smarter Bookmarks**, **Raindrop.io**, **TickTick**, **Todoist** (`google.com`, `tuckii.app`, `saveditapp.com`, `knowman.io`, search 2026-12-25).

| User Need | Sources (Count) | Evidence Summary | We Have It? | Local-Only Fit |
|---|---|---|---|---|
| Intent choice at save time ("When?" / "No reminder") | 2 (Reddit UX threads, RemindLink) | Forced tiny decision at save time works better than blind reminders; reduces fatigue. | **Yes** (Issue 36 `"Remind me"` switch + quick chips) | Yes |
| Distinct "Watched" state vs delete | 2 (Smarter Bookmarks, Play Store complaints) | Users want watched links preserved for reference rather than disappearing on check-off. | **Yes** (done toggle keeps item in Vault) | Yes |
| Smarter / flexible snooze (beyond fixed 10 min) | 1 (Reddit notification UX) | Rigid times fail; users ask for contextual snooze (e.g. evening / tomorrow). | **Partial** (only `Snooze 10 min`) | Yes — small |

## Round 3 — Instant Share-Sheet Capture & Backup Portability (2026-12-25)

**Sources checked:**
1. Reddit (`r/androidapps`, `r/productivityapps`) on instant share-sheet saving + **Instapaper** / **Raindrop.io** / **Readwise Reader** / **Tuckii** / **Luckynote** (search 2026-12-25).
2. Reddit (`r/chrome`, `r/degoogle`, `r/firefox`, `r/browserextensions`) on Netscape HTML vs JSON bookmark export/import & merge duplicates (`rewind4.com`, `reddit.com`, search 2026-12-25).

| User Need | Sources (Count) | Evidence Summary | We Have It? | Local-Only Fit |
|---|---|---|---|---|
| Standard Netscape HTML bookmark export (browser-portable) | 2 (`rewind4.com`, Reddit portability threads) | `.html` Netscape format imports into Chrome/Firefox/Edge with zero lock-in. | **No** (JSON only) | Yes — small |
| Duplicate-safe backup import (skip already-saved canonical URLs) | 3 (Reddit bookmark import chaos, Karakeep, Watch Later threads) | Re-importing backups blindly creates mass duplicates. | **No** (`AppViewModel.importBackupJson` inserts `id = 0L` unconditionally) | Yes — small |
| Fast share-sheet toast + optional category shortcut | 2 (Instapaper, Raindrop) | Users want low-friction saving from Android share sheet. | **Partial** (opens pre-filled Add sheet) | Yes |

## Round 4 — Search, Sorting, Duplicate Detection & Dead-Link Awareness (2026-12-25)

**Sources checked:**
1. Raindrop.io & Pocket shutdown mobile UX reviews (`beemind.app`, `forbes.com`, `ilinkvault.com`, `google.com`, search 2026-12-25).
2. Reddit (`r/androidapps`, `r/youtube`, `r/datahoarder`) on Watch Later playlist duplicate & cleanup pain (search 2026-12-25).

| User Need | Sources (Count) | Evidence Summary | We Have It? | Local-Only Fit |
|---|---|---|---|---|
| Instant local metadata search (title/note/description/platform) | 4 (Raindrop free tier, Karakeep, Smarter Bookmarks, Reddit) | Users need quick keyword search over saved links/notes without paying Pro subscriptions. | **No** | Yes — small |
| Duplicate URL warning on save (not just clipboard) | 3 (Karakeep, Reddit Watch Later, Play Store complaints) | Sharing/pasting a link already saved should warn instead of silently duplicating. | **Partial** (clipboard only) | Yes — small |
| Local filtering (All / Active / Saved-only / Done) inside collection | 2 (Smarter Bookmarks, Raindrop) | Quickly separating passive bookmarks from active reminders and watched items. | **No** | Yes — small |
| Dead/broken link check (HTTP status check) | 2 (Reddit Watch Later, bookmark extensions) | Detects deleted/404 links over time. | **No** | Medium (needs user-triggered check; careful with social anti-bot) |
| Bulk multi-select (delete / move) | 2 (Reddit Watch Later, Raindrop mobile) | Users dislike deleting items one by one. | **No** | Medium |

*(Rounds 1–4 complete; Round 5 below.)*

## Round 5 — Widgets, Pocket Shutdown Migration, Portability & Filter UX (2026-12-25)

**Sources checked (search 2026-12-25):**
1. Reddit (`r/androidapps`, `r/ProductivityApps`, `r/selfhosted`) — read-it-later / bookmark reminder widget complaints, Pocket shutdown migration pain, and duplicate link cleanup (`reddit.com`).
2. Raindrop.io export docs & Pocket alternative roundups (`raindrop.io`, `supasidebar.com`, `sheo.in`, `contextbolt.com`, `mindly-ai.com`, `applinki.com`, `theodorehq.com`).
3. Android video/reels save-later threads on search, platform filters, multi-paste, and local-first apps (`reddit.com`).

| User Need | Sources (Independent Count) | Evidence Summary | We Have It? | Local-Only Fit |
|---|---|---|---|---|
| Local keyword search + status/platform filter chips | 4 (Raindrop free tier, Karakeep, Smarter Bookmarks, Reddit save-later threads) | Finding a saved video months later fails without search across title/note/description + filters by platform or status (`All / Active / Saved only / Done`). | **No** | **Yes — small (Selected #1)** |
| Duplicate link detection on save & duplicate-safe import | 3 (Karakeep, Reddit Watch Later, Raindrop Pro paywall gap) | Users accidentally save the same video twice or get mass duplicates on backup re-import; Raindrop locks duplicate cleanup behind Pro. | **Partial** (clipboard only) | **Yes — small (Selected #2)** |
| Portable Netscape HTML bookmark export | 3 (Raindrop export docs, Pocket shutdown threads, Reddit portability) | Netscape `.html` preserves folder collections and imports into Chrome, Firefox, Edge, Raindrop, Karakeep, and others with zero lock-in. | **No** (JSON only) | **Yes — small (Selected #3)** |
| Glanceable home-screen widget ("rolling to-do") | 2 (RemindLink listing, Reddit widget complaints) | Users want upcoming saved links visible on the home screen; complain widgets look outdated or fail to refresh. | **No** | Medium (Glance/AppWidget — deferred for owner OK / next milestone) |
| Multi-paste bulk URL import | 1 (Reddit save-later threads) | Migrating long Watch Later lists via bulk paste. | **No** | Small-medium (deferred behind top 3) |
| AI auto-tagging / cloud sync / offline video download | 3+ (mymind, Readwise, Seal/YTDLnis) | Users ask for auto-tags, cross-device sync, or downloading reels. | **No** | **No / Excluded** (violates ADR-2 local-only or no-scraping rule) |

## Merged, Deduplicated Ranking (User Value vs Effort — Local-Only)

| Rank | Feature | Sources | Effort | Decision |
|---|---|---|---|---|
| 1 | **Vault & Collection local search + status/platform filter chips** | 4 | Small | **Build in Phase C** |
| 2 | **Duplicate canonical URL warning in Add/Edit sheet + duplicate-safe JSON import** | 3 | Small | **Build in Phase C** |
| 3 | **Netscape HTML bookmark export (folders = collections) in Settings > Data & Privacy** | 3 | Small | **Build in Phase C** |
| 4 | Home-screen upcoming reminders widget (AppWidget / Glance) | 2 | Medium | Deferred (candidate after owner reviews v6.2) |
| 5 | Contextual snooze choices (e.g. +1h / Evening / Tomorrow) | 1 | Small | Deferred |
| 6 | Multi-paste bulk URL import | 1 | Small-Med | Deferred |
| — | Accounts / cloud sync / AI backend / video scraping | 3+ | High | **Excluded** (ADR-2 local-only; STOP rule; no scraping) |
