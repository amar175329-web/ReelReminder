# Docs, Site & Lighthouse Report (G10)

**Date:** 2026-12-25  
**Branch:** `gap/10-docs-site-lighthouse` (base `v6/work` `455e3c5`)

## Lighthouse Mobile (Median of 3) — Gate: `70 / 90 / 90 / 90`

| Target | Performance | Accessibility | Best Practices | SEO | Label |
|---|---|---|---|---|---|
| Vercel Preview (`*.vercel.app` branch preview) | NOT RUN | NOT RUN | NOT RUN | NOT RUN | Behind Vercel login (no bypass secret created) |
| Live `https://reelreminder.vercel.app/` (before meta/robots fix) | **100** (99, 100, 100) | **100** (100, 100, 100) | **100** (100, 100, 100) | **83** (83, 83, 83) | REAL — FAIL SEO gate (`meta-description` missing + `robots.txt` CSP fetch) |
| Local `site/` (before meta/robots fix) | **100** (100, 100, 100) | **100** (100, 100, 100) | **100** (100, 100, 100) | **91** (91, 91, 91) | REAL — PASS |
| Local `site/` (after meta/robots fix) | **100** (100, 100, 100) | **100** (100, 100, 100) | **100** (100, 100, 100) | **100** (100, 100, 100) | REAL — PASS |

### Fixes applied on `gap/10-docs-site-lighthouse`
- Synced `site/index.html`, `site/privacy.html`, `site/vercel.json` from `origin/main` (PR #1).
- Added Contact & Support section on `site/privacy.html` pointing to GitHub Issues (no invented email).
- Added `<meta name="description">` to `site/index.html` and `site/privacy.html`, plus `site/robots.txt`.
- Re-verification of live URL waits until merged/promoted to `main` after owner says `"PROD OK"`.

### Exact command to run Lighthouse on any public URL
```bash
CHROME_PATH=/usr/bin/google-chrome npx --yes lighthouse https://reelreminder.vercel.app/ \
  --only-categories=performance,accessibility,best-practices,seo \
  --chrome-flags="--headless=new --no-sandbox --disable-dev-shm-usage" \
  --output=json --output-path=./lighthouse-mobile.json
```
