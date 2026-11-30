# MNML Launcher

Minimalist, fast, Niagara-inspired native Android launcher built with **Kotlin** and **Jetpack Compose**.

## Features (v0.2.0)

- **Clean Niagara-style Home Screen** rendered directly over your existing system wallpaper
- **At a Glance Header**:
  - Minimalist clock (12h/24h)
  - Live weather via **Open-Meteo** (free, no API key; automatic location or manual city search)
  - Next ongoing or upcoming **Google Calendar** event via Android's `CalendarContract` (with per-calendar selection)
- **Favorites & Right-Edge A–Z Wave Scrubber**:
  - Continuous Gaussian wave animation with haptic feedback
  - Long-press any app to favorite, reorder, hide, inspect, or uninstall
- **Home Gestures**:
  - **Swipe up** → Instant app search
  - **Swipe down** → Expand notification shade
  - **Swipe right** → Batteries panel (Phase 2 Firebase-ready architecture)
  - **Long-press wallpaper** → MNML Settings
- **Icons & Icon Packs**:
  - Built-in **Nothing Monochrome (Auto B&W)** mode (uses Android 13+ adaptive monochrome icons and automatically converts unsupported apps to crisp monochrome)
  - Standard Android icon pack support (`appfilter.xml`) with optional auto B&W fallback for unthemed apps and circular icon toggle

## Building

```bash
gradle testDebugUnitTest assembleRelease
```

Requires JDK 17+ and Android SDK 35 (`compileSdk = 35`, `minSdk = 28`).
