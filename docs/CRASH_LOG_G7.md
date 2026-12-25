# Local Crash Log (G7)

**Date:** 2026-12-25  
**Branch:** `gap/7-local-crash-log` (base `v6/work` `455e3c5`)

## What Was Added
- `CrashLogStore.kt`: idempotent global `UncaughtExceptionHandler` installed in `ReelReminderApplication.onCreate()`. Writes only the **last** crash to app-private `filesDir/last_crash.log` (overwrites older crash; max 16 KB). Captures ISO timestamp, app version, Android version/SDK, device manufacturer/model, thread name, and stack trace. Redacts URLs (`https://`, `http://`, `instagram://`, `reelreminder://`, `www.`) and `note`/`url`/`link`/`extra_text` fields. Zero remote telemetry.
- `CrashLogActivity.kt`: standalone non-composable screen (`exported="false"`) displaying the crash log with **Copy**, **Clear**, and **Close** buttons.
- `CrashLogStoreTest.kt`: verifies metadata, URL/note redaction, save/load/overwrite/clear, and truncation.

## Deferred Hook in `SettingsDialog.kt` (UI Composable Locked)
Because `SettingsDialog.kt` is locked while the parallel UI branch is active, add this button under Debug once the UI branch merges:
```kotlin
OutlinedButton(
    onClick = {
        context.startActivity(Intent(context, CrashLogActivity::class.java))
    },
    modifier = Modifier.fillMaxWidth()
) {
    Text("View last crash log")
}
```

## Privacy Impact
No behavior change requiring a `privacy.html` update: data stays strictly local in app-private storage, contains no links or notes, and sends zero remote telemetry.
