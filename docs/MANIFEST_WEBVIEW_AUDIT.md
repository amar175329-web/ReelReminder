# Manifest & WebView Security Audit (G5)

**Date:** 2026-12-25  
**Branch:** `gap/5-manifest-webview-audit` (base `v6/work` `455e3c5`)

## 1. AndroidManifest & Backup Audit

| Control | Before | After / Status | Label |
|---|---|---|---|
| `android:allowBackup` | `true` (contradicted `site/privacy.html` "stored exclusively on your device") | Set to **`false`** (owner note: if Google Drive cloud backup is preferred, revert & update `privacy.html` with owner OK) | REAL (fixed) |
| `res/xml/backup_rules.xml` | Included `database` | Excludes `database`, `sharedpref`, `file`, `external` | REAL (fixed) |
| `res/xml/data_extraction_rules.xml` | Included `database` for cloud-backup & device-transfer | Excludes `database`, `sharedpref`, `file`, `external` (both cloud-backup and device-transfer) | REAL (fixed) |
| `android:usesCleartextTraffic` | `false` | `false` (kept) | REAL |
| `android:networkSecurityConfig` | Missing | Added `@xml/network_security_config` (`cleartextTrafficPermitted="false"`, system CAs only) | REAL (fixed) |
| `MainActivity` `exported` | `true` (launcher + `ACTION_SEND` `text/plain`) | `true` (required) | REAL |
| `PlayerActivity` `exported` | `false` | `false` (OK) | REAL |
| `OpenReelTrampolineActivity` `exported` | `false` | `false` (OK) | REAL |
| `AlarmReceiver` `exported` | `false` | `false` (OK) | REAL |
| `NotificationActionReceiver` `exported` | `false` | `false` (OK) | REAL |
| `BootReceiver` `exported` | `true` (`BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`) | `true` (required protected system broadcasts) | REAL |
| `PendingIntent` flags | All 4 sites (`NotificationHelper` ×2, `AlarmScheduler` ×2) use `FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE` | Verified immutable | REAL |

## 2. WebView Audit (`PlayerScreen.kt` — NOT edited directly per UI composable lock)

| Control | Current in `PlayerScreen.kt` | Finding |
|---|---|---|
| JavaScript | `settings.javaScriptEnabled = true` (embed only) | OK (dedicated embed view) |
| JS Bridge (`addJavascriptInterface`) | Not used | OK |
| File / Content access | `allowFileAccess = false`, `allowContentAccess = false` | OK |
| Host allowlist | `shouldOverrideUrlLoading` checks HTTPS + `instagram.com`, `www.instagram.com`, `.cdninstagram.com`, `.fbcdn.net` | OK |
| `mixedContentMode` | **Not explicitly set** (default varies) | **GAP** — needs `MIXED_CONTENT_NEVER_ALLOW` |
| `allowFileAccessFromFileURLs` / `allowUniversalAccessFromFileURLs` | **Not explicitly set** | **GAP** — set both `false` |
| `safeBrowsingEnabled` | **Not explicitly set** | **GAP** — set `true` |
| Multi-window / JS popup | **Not explicitly set** | **GAP** — `setSupportMultipleWindows(false)`, `javaScriptCanOpenWindowsAutomatically = false` |
| Initial `loadUrl` check | Built from `ShortcodeParser` only | Defense-in-depth helper `EmbedWebViewPolicy.isAllowedInitialEmbedUrl` added |

### Ready-to-apply patch for `PlayerScreen.kt` (after UI branch merges)
```kotlin
WebView(ctx).apply {
    EmbedWebViewPolicy.applyHardenedSettings(settings)
    isVerticalScrollBarEnabled = false
    isHorizontalScrollBarEnabled = false
    webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?
        ): Boolean {
            return !EmbedWebViewPolicy.isAllowedNavigationUrl(request?.url?.toString())
        }
    }
    if (EmbedWebViewPolicy.isAllowedInitialEmbedUrl(embedUrl)) {
        loadUrl(embedUrl)
    }
}
```
Also note: `EmbedWebViewPolicyTest` covers all allowlist/denylist rules on JVM.
