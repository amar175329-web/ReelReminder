# ReelReminder logo pack (new logo, made by the owner with GPT, processed here)
| File | Use |
|---|---|
| logo_new.png (1024, transparent rounded corners) | In-app header logo (42dp, 12dp corners), website, favicon, README, Play listing icon. Replaces assets/logo.png everywhere |
| android/ic_launcher_background.png | Adaptive icon background layer (teal gradient) |
| android/ic_launcher_foreground.png | Adaptive icon foreground layer (white symbol, kept inside the safe zone) |
| android/ic_launcher_monochrome.png | Themed-icon `<monochrome>` layer (Android 13+) |
| android/ic_stat_reel_96.png | Notification small icon source (white on transparent). Convert to a vector or per-density drawable named ic_stat_reel |
Wire up: res/mipmap-anydpi-v26/ic_launcher.xml with <background>, <foreground>, <monochrome>; resize layers to 432x432 (xxxhdpi) and other densities. Header uses logo_new.png. Remove the old logo files.
Check: launcher icon, notification small icon (must be white shape), header, site favicon.
