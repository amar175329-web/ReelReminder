# Accessibility Audit — ReelReminder v6.1 (G8, Audit Only)

**Standard:** WCAG 2.1 AA + Android 48×48dp touch-target guideline  
**Date:** 2026-12-25  
**Branch:** `gap/8-accessibility-audit` (base `v6/work` `455e3c5`)  
**Scope:** Static source audit only (no UI composables modified; fixes deferred until parallel UI branch merges).

## Summary
- **Contrast checks computed:** 27 color pairs — **13 FAIL**, 14 PASS (**REAL** sRGB formula).
- **Touch targets < 48dp:** 6 interactive controls identified (**REAL** code inspection).
- **Content descriptions / Semantics:** 5 gaps identified (**REAL** code inspection).
- **200% font scale & TalkBack:** **NOT RUN** on device/emulator (code risks listed below).

## 1. Color Contrast (WCAG 1.4.3 / 1.4.11)

| Element | Foreground | Background | Ratio | Required | Result |
|---|---|---|---|---|---|
| LightInk on LightB1 | `#082A29` | `#F7FCFC` | 14.77:1 | 4.5:1 | PASS |
| LightInk on LightB2 | `#082A29` | `#E4F4F2` | 13.48:1 | 4.5:1 | PASS |
| LightMute on LightB1 | `#58787A` | `#F7FCFC` | 4.63:1 | 4.5:1 | PASS |
| LightMute on LightB2 | `#58787A` | `#E4F4F2` | **4.23:1** | 4.5:1 | **FAIL** (Major) |
| LightMute on White | `#58787A` | `#FFFFFF` | 4.79:1 | 4.5:1 | PASS |
| LightMute on LightSurfaceContainer | `#58787A` | `#F1F8F7` | **4.45:1** | 4.5:1 | **FAIL** (Minor) |
| LightMute on LightChip over LightB2 | `#58787A` | `#D7E8E6` | **3.78:1** | 4.5:1 | **FAIL** (Major) |
| TealDark on White / White on TealDark | `#0A7F86` | `#FFFFFF` | 4.78:1 | 4.5:1 | PASS |
| White on TealPrimary (empty CTA, dialog Save/OK) | `#FFFFFF` | `#14B8A6` | **2.49:1** | 4.5:1 | **FAIL** (Critical) |
| White on RedDot / RedDot on White | `#FFFFFF` | `#FF3B30` | **3.55:1** | 4.5:1 | **FAIL** (Major) |
| TealPrimary icon/large streak text on White | `#14B8A6` | `#FFFFFF` | **2.49:1** | 3.0:1 | **FAIL** (Major) |
| Clipboard subtext on `#E6FFFA` | `#0D9488` | `#E6FFFA` | **3.57:1** | 4.5:1 | **FAIL** (Major) |
| DarkInk on DarkB1 | `#E8F8F6` | `#061615` | 16.93:1 | 4.5:1 | PASS |
| DarkMute on DarkB1 / DarkB2 / DarkSurfaceContainerHigh | `#86A9A7` | dark | 5.29–7.28:1 | 4.5:1 | PASS |
| TealPrimary on DarkB1 | `#14B8A6` | `#061615` | 7.44:1 | 4.5:1 | PASS |
| White on Morning (`#0891B2`) | `#FFFFFF` | `#0891B2` | **3.68:1** | 4.5:1 | **FAIL** (Major) |
| White on Motivation (`#0D9488`) | `#FFFFFF` | `#0D9488` | **3.74:1** | 4.5:1 | **FAIL** (Major) |
| White on Evening (`#2563EB`) | `#FFFFFF` | `#2563EB` | 5.17:1 | 4.5:1 | PASS |
| White on Study (`#059669`) | `#FFFFFF` | `#059669` | **3.77:1** | 4.5:1 | **FAIL** (Major) |
| White on GlassPill over Morning / Motivation / Study | `#FFFFFF` | 20% white blend | **2.81–2.86:1** | 4.5:1 | **FAIL** (Critical) |

*Recommended fixes (after UI branch merges):* switch primary filled buttons from `TealPrimary` (`#14B8A6`) to `TealDark` (`#0A7F86`); darken `LightMute` slightly (e.g., `#456264`, >= 5.5:1 on `#E4F4F2` and `#D7E8E6`); darken error text red (e.g., `#C62828` on white); add a darker bottom/pill scrim on category posters.

## 2. Touch Targets (Android 48×48dp / WCAG 2.5.5)

| File & Line | Control | Current Size | Fix After UI Merge |
|---|---|---|---|
| `ui/components/Poster.kt:196` | `...` overflow options menu button | **32×32dp** | Wrap hit box with `48×48dp` `minimumInteractiveComponentSize` |
| `ui/home/TodayView.kt:509` | Coming up Play button | **38×38dp** | Expand clickable target to `48×48dp` |
| `ui/home/TodayView.kt:615` | Timeline Check (Mark watched) | **38×38dp** | Expand clickable target to `48×48dp` |
| `ui/home/TodayView.kt:632` | Timeline Play button | **38×38dp** | Expand clickable target to `48×48dp` |
| `ui/schedule/AddReelSheet.kt:471` | Weekly weekday circle chips | **40×40dp** | Expand clickable target to `48×48dp` (or `44–48dp` row) |
| `ui/vault/VaultView.kt:452,472` | `CategoryDetailView` poster Play button (`playButtonSize = 46.dp`) | **46×46dp** | Bump to `48.dp` |

*(Non-interactive visual dots/thumbs excluded from target failure count, e.g., `StatsSheet.kt:98` 26dp day dots.)*

## 3. Content Descriptions & TalkBack Semantics (WCAG 1.1.1 / 4.1.2)

1. `ui/home/TodayView.kt:621` — Timeline Check icon always says `"Mark watched"` even when `reel.done == true` (should toggle `"Mark not watched"` / expose `Role.Checkbox` + `stateDescription`).
2. `ui/home/TodayView.kt:188` — Streak chip has `contentDescription = "Open stats"` only on the flame icon; merge descendants on the chip and announce `"0 day streak, open stats"` as one button.
3. `ui/stats/StatsSheet.kt:98` — Last 7 days indicator dots have **no** `contentDescription` / weekday label (invisible to TalkBack).
4. `ui/home/TodayView.kt:483` & `ui/components/Poster.kt:122` — User-picked cover images have `contentDescription = null` (acceptable as decorative if adjacent note is read; confirm during TalkBack pass).
5. `ui/home/TodayView.kt:615,632` & `ui/components/FloatingNav.kt:107` — Custom `Box.clickable` controls lack explicit `Role.Button` semantics.

## 4. 200% Font Scale & Reduced Motion (NOT RUN on device)
- **Code risks at 200% font scale:**
  - `TodayView.kt:552` fixed `width(62.dp)` for timeline time label (`"12:30 pm"` will wrap awkwardly at 200% scale).
  - `Poster.kt` fixed `aspectRatio(4f/5f)` / `3f/4f` with `maxLines = 4` may clip headlines/pills at 200% scale.
  - `FloatingNav.kt` single-line `Row` tabs (`Today` / `+` / `Vault`) may truncate labels at 200% scale.
  - `AddReelSheet.kt` Date/Time side-by-side `Row` may squeeze at narrow widths + 200% scale.
- **Reduced motion:** App uses minimal animation (no flashing/parallax), good baseline.
- **Device verification:** **NOT RUN** — enable *Font size 200%* and *TalkBack* on phone, walk through Today, Add/Edit sheet, Vault, Collection, Stats, Settings.

## Priority Remediation Order (after UI branch merges)
1. **Critical:** Replace `TealPrimary` (`#14B8A6`) button backgrounds with `TealDark` (`#0A7F86`); increase scrim behind `GlassPill` text on posters.
2. **Major:** Grow 32/38/40/46dp touch targets to `48×48dp`; darken `LightMute` & error red; add `Role.Button`/`Role.Checkbox` + state descriptions; label 7-day dots in Stats.
3. **Minor:** Replace fixed `62.dp` time column with `widthIn(min = 62.dp)`; re-test 200% font scale and TalkBack on device.
