# Orbit

**Your Dynamic Island comes to Android.**

Orbit brings a responsive, privacy-first **Dynamic Island** (**Orbital Path**) experience to Android 14+, anchored cleanly around your front camera cutout with real-time events, media & call controls, quick shortcuts, and home-screen widgets.

---

## Download

- **[Download app-release.apk](release/app-release.apk)** (Android 14+, 2.82 MB)

### Quick Install on Phone
1. Download and open `app-release.apk` on your Android device.
2. Allow **"Install unknown apps"** when prompted.
3. Complete the guided onboarding steps inside Orbit:
   - **Orbital Path (Accessibility Service)** — Required to anchor the Dynamic Island cleanly above the status bar and support system actions like Screenshot and Lock Screen.
   - **Overlay Window** — Allows Orbital Path to float smoothly over apps and the lock screen.
   - **Notification Access** — Reads active media, calls, navigation, timers, and messages locally.
   - **Background Sync** — Keeps Orbital Path running reliably without OEM battery pauses.
4. If Android shows *"Restricted setting"* when enabling **Accessibility** or **Notification access**, open **Settings → Apps → Orbit → `⋮` → Allow restricted settings**, then return to Orbit.

---

## Key Features

- **Orbital Path (Dynamic Island):** Pure OLED dark floating capsule with camera-cutout avoidance, dual-island split support, and a Night Sky idle mode that auto-hides after 7 seconds to prevent OLED burn-in.
- **Unified Gestures:**
  - **Double Tap** expands any item (Night Sky, Calls, Battery, Maps, Media, Flashlight, Timers, Notifications).
  - **Single Tap** controls quick-toggle items directly (**Play / Pause** on Media, **Toggle** on Flashlight).
  - **Hold** opens the active app (Battery settings for Charging, Orbit for Night Sky, or the source app/notification).
  - **Swipe to Dismiss (Expanded):** Bottom-to-up in Portrait, Left/Right in Landscape.
- **Real-Time Events:** Calls (with pickup-only call timer and in-call Speaker/Mute controls), Media playback, Navigation, Timers, Deliveries, Charging, Screen/Voice Recording, Flashlight, and System alerts (Wi-Fi, Mobile Data, Bluetooth, Hotspot, Sound mode, DND, USB, etc.).
- **Shortcuts (Apps & System):** Pin up to 4 favorite apps or system quick actions (QR Scanner, Screenshot, Lock Screen, Auto Brightness, Dark Mode, Mobile Data, Wi-Fi, Bluetooth, Flashlight, Sound Mode, DND, Hotspot) inside Orbital Path.
- **Home-Screen Widgets:**
  - **Task Widget:** Pitch-black task list with quick-add, completion toggle, swipe/delete with 7-second **Undo** and 5-second **Redo**, and live preview.
  - **Images Widget:** Minimal photo frame widget with instant image selection.
- **Customizable Companion UI:** Light and Dark app themes (while Orbital Path remains pure OLED dark), Config (position & camera cutout), Size, and Visibility rules (Auto-close, Hide in fullscreen, Hide while charging, Low battery alerts, Auto-hide on low battery, and per-app hide list).

---

## Core Principles

- **100% On-Device & Privacy-First:** Runs locally with **zero `INTERNET` permission** — your notifications, media, tasks, and shortcuts never leave your device.
- **Modular Architecture:** Clean separation across `:core:model`, `:core:activity`, `:core:data`, `:core:events`, `:core:overlay`, `:core:designsystem`, and `:app`.
- **Hardware-Aware:** Supports `DisplayCutout` calibration, portrait/landscape profiles, and OEM battery-survival guidance.

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **DI:** Hilt
- **Concurrency:** Kotlin Coroutines & `StateFlow`
- **Persistence:** Jetpack DataStore Preferences
- **Build:** Gradle Kotlin DSL + Version Catalog (`gradle/libs.versions.toml`)
- **Minimum SDK:** Android 14 (API 34)

## License

Orbit is licensed under the [Apache License 2.0](LICENSE).
