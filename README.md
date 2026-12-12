# یادی خوا (Yadi Khwa)

Native Android Zikr remembrance app built with **Kotlin**, **Jetpack Compose (Material 3)**, **Room**, **DataStore**, and **WorkManager**, featuring a warm **Beige & Copper** aesthetic and full support for **Kurdish Sorani (`ckb`, RTL)**, **Arabic (`ar`, RTL)**, and **English (`en`, LTR)**.

---

## Download APK

Download the ready-to-install Android APK (`Android 8.0+`, API 26+) directly from the [Latest Release](https://github.com/TynCode-44/yadi-khwa/releases/latest) page.

---

## Features

- **Phone Unlock & App Launch Triggers:** Reminds you with a Zikr upon unlocking your phone or opening/switching apps, with a configurable **Every N App Openings** frequency (`1`, `2`, `3`, `5`, `10`) and **Specific / Sequential / Random** playback modes.
- **31 Built-In Studio-Recorded Azkar + Custom Azkar:** Authentic studio voice clips packaged offline in `app/src/main/res/raw/` (`zikr_01_ckb.mp3`, `zikr_02_ar.mp3`–`zikr_31_ar.mp3`), Short & Long sections, **Special ★** favorites, and custom user-added Azkar with Arabic TTS / chime fallback.
- **5 Floating Banner Styles & Ultra-Short Durations:** Choose **Full Top**, **Top-Right Card**, **Top-Left Card**, **Compact Pill**, or **Dark Copper**, with `0.3s–4.0s` duration control and **Both / Banner Only / Sound Only** output modes.
- **First-Launch Step-by-Step Permission Wizard:** Guides first-time users through Display Over Other Apps, Usage Access, Notifications, Unrestricted Battery, and direct **Honor / Huawei App Launch** & OEM background shortcuts.
- **Classroom-Safe Audio Controls:** Independent Zikr volume, silent-mode suppression (off by default so only the banner shows in classrooms/mosques), and automatic muting during phone calls or active media playback.
- **Rolling Statistics & App Exclusions:** Tracks counts for **Today**, **7 Days**, **30 Days**, and **All Time**, plus per-app exclusions (e.g., Camera, Phone, Calculator).

---

## Building & Testing

Open the project folder in **Android Studio**, or run from a terminal with JDK 17 + Android SDK configured:

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build R8-minified release App Bundle
./gradlew bundleRelease
```

---

## Architecture Highlights

- **No `AccessibilityService`:** Foreground app launches are detected via `UsageStatsManager.queryEvents()` (`ACTIVITY_RESUMED`) strictly while the screen is awake and unlocked.
- **Scoped Queries (`QUERY_ALL_PACKAGES`-free):** Uses `<queries>` for `CATEGORY_LAUNCHER` apps only.
- **`specialUse` Foreground Service:** Declared with `FOREGROUND_SERVICE_SPECIAL_USE` and `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`, paired with a silent ongoing notification featuring an explicit **Pause / Resume** button.
- **Zero Sleeping Battery Drain:** `ACTION_SCREEN_OFF` cancels active polling and unlock-watch coroutines immediately with zero `WakeLock`s anywhere in the codebase.
- **Lightweight Pure-View Overlay:** `BannerOverlayView` uses pure Android `View` primitives with immediate `FLAG_NOT_TOUCHABLE` pass-through on dismiss and zero Compose view hierarchy inside `WindowManager`.
