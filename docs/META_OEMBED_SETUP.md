# Instagram / Meta Official oEmbed Setup Guide (Issue 37)

**No scraping and no unofficial endpoints are used in ReelReminder.**

## Current Behavior
- **YouTube (`youtube.com`, `youtu.be`):** Automatic thumbnail + title/author description via official public oEmbed (`https://www.youtube.com/oembed?url=...&format=json`, verified HTTP 200 on 2026-12-25).
- **X (`x.com`, `twitter.com`):** Automatic author + clean quote text via official public oEmbed (`https://publish.twitter.com/oembed?url=...&omit_script=true`). Note: X oEmbed does **not** return a thumbnail URL, so cards use the user's cover or gradient fallback.
- **Pinterest (`pinterest.com`, `pin.it`):** Automatic title/author (and thumbnail if provided) via official public oEmbed (`https://www.pinterest.com/oembed.json?url=...`, verified HTTP 200 on 2026-12-25).
- **Instagram (`instagram.com`):** Uses fallback (user-picked Photo Picker cover, else category gradient + saved note) until Meta oEmbed is enabled by the owner.

## Live Probe Note (2026-12-25 — REAL)
- Probed Meta's official Graph API endpoint: `GET https://graph.facebook.com/v25.0/instagram_oembed?url=...`
- Result: HTTP `400` (`OAuthException`, code `24`, subcode `2207045`: *"Media Not Found"* on test reel `DgP7wyit_IC`). Note: Meta rolled out tokenless access for public embeddable posts, though rate limits apply and deleted/private/embed-disabled reels return errors.

## What You Must Set Up If Using Token-Based Meta oEmbed
1. Create a Meta Developer account & app at `https://developers.facebook.com/` (type: Business/Consumer).
2. Add the **oEmbed** product and review Meta's **Instagram Platform Terms** (`https://developers.facebook.com/documentation/instagram-platform/oembed`) — confirm caching/persistence rules before storing thumbnails or captions permanently.
3. For higher rate limits, request **Meta oEmbed Read** permission via App Review and generate an **App Access Token** (`APP_ID|CLIENT_TOKEN`).
4. **Never embed the Meta App Access Token inside the Android APK** (anyone can decompile an APK). If you decide to use token-based oEmbed, host a tiny server proxy holding the token in env vars — note this requires your explicit approval because it introduces a backend/server (`ADR-2`).
5. Until then, ReelReminder safely falls back to Photo Picker covers and user notes with zero scraping.
