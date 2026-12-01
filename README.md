# MNML Launcher

A minimalist, pure black-and-white Android launcher built with **Kotlin** and **Jetpack Compose** — designed for one-handed speed, calm aesthetics, and zero clutter.

[![Latest Release](https://img.shields.io/github/v/release/BoBoTM-ArchBTW/MNML-Launcher?style=flat-square&color=white&labelColor=111111)](https://github.com/BoBoTM-ArchBTW/MNML-Launcher/releases/latest)
![Android 9+](https://img.shields.io/badge/Android-9.0%2B%20(API%2028)-white?style=flat-square&labelColor=111111)

---

## Features

### Home Screen & Navigation
- **One-Handed A–Z Wave Scrubber** — slide along either the left or right screen edge with a smooth Gaussian wave, inward pull-away from your thumb, optional auto-hide on Home, and tactile micro-vibration on every letter.
- **Smart Auto-Fit Favorites & Display Modes** — pin up to 8 daily apps with searchable picker, drag-and-drop reordering, compact hitboxes, and 3 home layouts: **Icons + Text**, airy **Text Only**, or a bold **2×4 Icons-Only** grid.
- **Right-Side Quick Settings Circles** — bottom-aligned monochrome Quick Settings circles right within thumb reach (Flashlight, Do Not Disturb, Silent/Vibrate, Auto-Rotate, Volume slider, Wi-Fi panel, Hotspot, Bluetooth, Battery Saver) — customizable and reorderable up to 5 tiles.
- **At a Glance Header** — long-press the clock for a live-preview editor (Minimal, Bold, Stacked, Mono styles, size, alignment), live **Open-Meteo** weather with a **12-hour / 5-day forecast popup**, and upcoming **Calendar** events.
- **Vinyl Media Player** — appears automatically above favorites when audio is playing, complete with a spinning vinyl album art disc and swipe-to-dismiss.
- **Instant Search & In-App Search** — swipe up to search installed apps, or jump straight into customizable in-app search targets (YouTube, Spotify, Maps, etc.) with drag-and-drop ordering.
- **Essential Gestures** — swipe down for notifications, double-tap empty space to lock the screen (via Accessibility), and long-press empty space for Settings.

### Three Focused Spaces
- **Widgets Space (Swipe Right)** — 4-column Android widget grid with live widget previews, searchable picker, and drag-to-resize editing.
- **Home (Center)** — clock, weather, calendar, media player, favorites, and Quick Settings circles.
- **Notes & Checklist (Swipe Left)** — fast, offline-first local checklist (inline editing & drag-and-drop) and multi-card notes.

### Customization & Extras
- **7 Minimalist Fonts** — System, Inter, Space Grotesk, Outfit, DM Sans, JetBrains Mono, and Doto (Dot Matrix), with full diacritics support.
- **Wallpapers** — 20 curated built-in minimalist wallpapers plus custom photo import from your gallery, applicable to Home, Lock screen, or both.
- **Icons & Icon Packs** — built-in monochrome mode, standard Android icon pack support (`appfilter.xml`), and circular mask toggle.
- **Interactive Onboarding** — concise first-run guide with live wallpaper, font, clock, and app layout customization.
- **Dual-Channel OTA Updates** — built-in GitHub Releases updater with **Stable / Beta** channel switch and bilingual release notes (**EN / CS**).

---

## Download

Grab the latest signed APK from [**GitHub Releases**](https://github.com/BoBoTM-ArchBTW/MNML-Launcher/releases/latest). Future updates install directly inside **Settings → System & Updates**.

## Building from Source

Requires **JDK 17+** and **Android SDK 35** (`compileSdk = 35`, `minSdk = 28`):

```bash
gradle testDebugUnitTest assembleRelease
```
