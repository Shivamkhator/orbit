# Orbit

**Your Dynamic Island comes to Android.**

Orbit brings a responsive, privacy-first **Dynamic Island** (**Orbital Path**) experience to Android 14+, anchored cleanly around your front camera cutout with real-time events, media & call controls, quick shortcuts, and home-screen widgets.

---

## Download

- **[Download Orbit.apk](https://github.com/Shivamkhator/orbit/raw/main/release/Orbit.apk)** (Android 14+, 3.12 MB)

### Quick Install on Phone
1. Download and open `Orbit.apk` on your Android device.
2. Allow **"Install unknown apps"** when prompted.
3. Complete the guided onboarding steps inside Orbit:
   - **Orbital Path (Accessibility Service)** — Required to anchor the Dynamic Island cleanly above the status bar and support system actions like Screenshot and Lock Screen.
   - **Overlay Window** — Allows Orbital Path to float smoothly over apps and the lock screen.
   - **Notification Access** — Reads active media, calls, navigation, timers, and messages locally.
   - **Background Sync** — Keeps Orbital Path running reliably without OEM battery pauses.
4. If Android shows *"Restricted setting"* when enabling **Accessibility** or **Notification access**, open **Settings → Apps → Orbit → `⋮` → Allow restricted settings**, then return to Orbit.

---

## Key Features

- **Orbital Path:** Dark floating capsule with camera-cutout avoidance, **Night Sky** idle mode that fades to opacity `0` after 5 seconds when the default slot is topmost (keeping activity indicator dots visible), and left/right swipe event cycling.
- **Unified Gestures:**
  - **Single Tap:** Expands Calls, Charging/Battery, Maps, Timers/Stopwatch, Screen Recording/Cast, and Ringer/Volume; toggles **Play / Pause** on Media and **On / Off** on Flashlight (with a 1.5s toggle cooldown); copies **OTP codes** in one tap (with 1.5s auto-dismiss); and wakes the invisible default pill for 5 seconds.
  - **Double Tap:** Expands Shortcuts (Idle), Media, and Flashlight, with subtle negative feedback on items that have no double-tap action.
  - **Hold:** Opens mobile Settings on the default slot, Battery settings on Charging, or the active source app.
  - **Swipe to Dismiss (Expanded):** Bottom-to-up in Portrait, Left/Right in Landscape.
- **Real-Time Events:** Calls (with pickup-only call timer and in-call Speaker/Mute controls), Media playback (Coral Rose + Baby Pink wave, app-specific icons, and stacked `MM / SS` duration), Navigation, Timers, Deliveries, Charging, Flashlight, scored **OTP** detection across SMS/email/banking apps, and high-priority Volume/Ringer alerts.
- **Shortcuts (Apps & System):** Pin up to 4 favorite apps or system quick actions (QR Scanner, Screenshot, Lock Screen, Auto Brightness, Dark Mode, Mobile Data, Wi-Fi, Bluetooth, Flashlight, Sound Mode, DND, Hotspot) inside Orbital Path and Stack.
- **Home-Screen Widgets:**
  - **Goal Widget (`4×2`, vertically resizable):** Pitch-black goal list with quick-add, completion toggle, delete with 7-second **Undo** and 5-second **Redo**, and Orbital Path expand button.
  - **Memories Widget:** Minimal photo frame widget with instant image selection.
  - **Stack Widget (`1×1`):** Compact launcher icon that opens a swipeable card stack with your selected **Shortcuts** first followed by up to 4 phone widgets (`AppWidgetHost`) via an alphabetical app-grouped picker.
  - **Pomodoro Widget (`2×2`):** 25-minute Focus and 5-minute Break timer with rotating hourglass, scholar's cap / coffee cup phase icons, and live red/green Orbital Path sync.
  - **Dots Widget (`2×2`):** `10×10` (100 dots) progress grid supporting **Daily**, **Weekly**, **Monthly**, and **Yearly** timelines.
- **Customizable Companion UI:** Light and Dark app themes (while Orbital Path remains pure OLED dark), Config (position & camera cutout), Size, Visibility rules (Auto-close, Hide in fullscreen, Hide while charging, Low battery alerts, Auto-hide on low battery, and per-app hide list), Settings lock (double-tap/hold Settings tab icon), and full JSON backup/restore (`orbit_settings.json`).

---

## Core Principles

- **100% On-Device & Privacy-First:** Runs locally with **zero `INTERNET` permission** — your notifications, media, goals, and shortcuts never leave your device.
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
