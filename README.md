<p align="center">
  <img src="./docs/banner.jpg" alt="AdzanPlus — Offline-First Prayer Times & Celestial Astronomy" width="100%" />
</p>

<h1 align="center">AdzanPlus</h1>

<p align="center">
  <strong>Offline-first Islamic prayer times, adhan alarms, Qibla compass, and celestial astronomy suite for Android &amp; KMP.</strong>
</p>

<p align="center">
  <a href="https://kotlinlang.org/"><img src="https://img.shields.io/badge/Kotlin-2.1+-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.1+" /></a>
  <a href="https://developer.android.com/jetpack/compose"><img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose Material 3" /></a>
  <a href="https://developer.android.com/topic/architecture"><img src="https://img.shields.io/badge/Architecture-Clean%20%2B%20KMP-00C853?style=for-the-badge" alt="Clean Architecture + KMP" /></a>
  <a href="https://developer.android.com/"><img src="https://img.shields.io/badge/Android-API%2024%20to%2035-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android API 24-35" /></a>
  <a href="https://github.com/Adrian463588/AdzanPlus/releases"><img src="https://img.shields.io/badge/Release-v2.2.1-00C853?style=for-the-badge&logo=android&logoColor=white" alt="Release v2.2.1" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-yellow.svg?style=for-the-badge" alt="MIT License" /></a>
</p>

---

## Table of Contents

- [Overview](#overview)
- [Download](#download)
- [Key Features](#key-features)
- [Screenshots](#screenshots)
- [Architecture](#architecture)
- [Getting Started (Build & Test)](#getting-started-build--test)
- [Privacy & Security](#privacy--security)
- [Author & License](#author--license)

---

## Overview

**AdzanPlus** computes daily Islamic prayer times, Qibla direction, Hijri dates, and Sun/Moon/Star celestial data directly on your device without calling external prayer APIs.

Because all astronomical math lives in pure Kotlin Multiplatform modules (`:core-prayer` and `:core-astronomy`), the app stays accurate and fast whether you are online, traveling, or completely offline. The interface supports **English** and **Indonesian**, adapts across phones, foldables, and tablets, and includes light and dark Material 3 themes.

---

## Download

- **Latest Release (`v2.2.1`, `versionCode 5`)**: [GitHub Releases](https://github.com/Adrian463588/AdzanPlus/releases)

What is included in `v2.2.1`:
- **Offline City Picker on Location Errors**: Pick a city from the built-in offline directory directly from the Home screen if GPS is unavailable or denied.
- **Dhuha Calculation & Independent Reminders**: Real solar-elevation Dhuha time (`+4.5°`) with decoupled Fajr and Dhuha pre-reminder schedules.
- **Quick Alarm Dismissal**: Double-press the hardware power button (or press volume keys) to stop active adhan audio and vibration.
- **On-Device Hardening**: Local integrity verification, encrypted vault helpers, and R8 minification.

---

## Key Features

### 1. Prayer Times & Exact Alarms
- **Multiple Calculation Methods**: Kemenag RI (default +2 min *ihtiyat*), Muslim World League (MWL), Umm Al-Qura (Makkah), Egyptian General Authority of Survey, University of Islamic Sciences Karachi, ISNA, and MUIS (Singapore).
- **Jurisprudence & High-Latitude Options**: Shafi'i/Maliki/Hanbali vs. Hanafi Asr shadow ratios, plus Middle of Night, 1/7th of Night, and Angle-Based high-latitude adjustments.
- **Full Daily Timeline**: Imsak, Fajr (Subuh), Sunrise (Syuruq), Dhuha, Dhuhr, Asr, Maghrib, Isha, Islamic Midnight, and Tahajjud (last third of the night), plus per-prayer minute calibration.
- **Flexible Per-Prayer Alerts**:
  - Choose between **Adhan Voice** (6 built-in recordings: Makkah, Madinah, Al-Aqsa, Egypt, Kuwait/Misyari, Fajr Special, or custom local audio), **Beep**, or **Notification Only** (silent).
  - Toggle vibration independently for each prayer.
  - Set optional **Pre-Adhan Heads-Up Reminders** (`5`, `10`, `15`, `20`, or `30` minutes before prayer).
- **Doze-Resistant Scheduling**: Uses `AlarmManager.setExactAndAllowWhileIdle()`, automatically reschedules across device reboots and timezone changes (`BootReceiver`, `TimeChangeReceiver`), and reconciles schedules daily with `WorkManager`.

### 2. Qibla Compass
- Computes the great-circle bearing and distance in kilometers to the Ka'bah (`21.4225° N, 39.8262° E`) from your saved or GPS coordinates.
- Applies low-pass smoothing to magnetometer and accelerometer readings for steady needle movement.
- Triggers subtle haptic feedback when your device aligns within `±2°` of the Qibla bearing.

### 3. Celestial Astronomy Suite (`:core-astronomy`)
- **Astronomy Dashboard**: Live solar phase badge, daily Sun & Moon summary cards, and a 24-hour twilight color band timeline.
- **Sun & Photography Planner**: Physical 24-hour solar elevation arc with **Golden Hour** (`-4°` to `+6°`) and **Blue Hour** (`-6°` to `-4°`) windows for morning and evening, plus civil, nautical, and astronomical twilight times.
- **Moon Tracker**: Canvas-rendered Moon phase graphic, illumination percentage, lunar age, rise/transit/set times, Earth-Moon distance (apogee/perigee status), and a 30-day interactive phase row.
- **2D Polar Star Map**: Zenith-centered sky chart with `500` Hipparcos bright stars (`mag ≤ 4.5`), `40` IAU constellations, Sun/Moon markers, pinch-to-zoom, pan, star tap inspection, and a `±12` hour sky-time simulation slider.
- **Hijri & Gregorian Dual Calendar**: Offline Umm al-Qura conversion with prayer alarm indicators, Moon phase icons, Golden Hour markers, and a day-detail sheet.
- **Celestial Alerts**: Optional exact notifications for Golden Hour, Blue Hour, Moonrise, Moonset, Full Moon, and New Moon.

### 4. Home Screen Widgets (Jetpack Glance)
- **Prayer Timetable Widget**: Shows a live countdown via `RemoteViews.Chronometer`, Hijri date, and an 8-row daily timetable (`Imsak` through `Isha`) in its `3×4` layout, plus a compact layout for smaller slots.
- **Astronomy Suite Widget**: Combines current solar phase, Golden/Blue Hour windows, Moon phase, illumination percentage, and Moonrise/Moonset times.
- **1-Tap Widget Pinning**: Pin either widget directly from **Settings → Home Screen Widgets**.

---

## Screenshots

### Prayer, Schedule, Qibla & Reminders

| Home & Dhuha | Monthly Schedule | Qibla Compass | Notifications & Reminders |
|:---:|:---:|:---:|:---:|
| <img src="./docs/screenshots/home.png" width="190" alt="Home screen showing next prayer countdown and Dhuha" /> | <img src="./docs/screenshots/schedule.png" width="190" alt="Monthly offline prayer schedule" /> | <img src="./docs/screenshots/qibla.png" width="190" alt="Qibla direction compass" /> | <img src="./docs/screenshots/settings_reminder.png" width="190" alt="Prayer alarm modes, vibration, and pre-adhan reminders" /> |

### Celestial Astronomy Suite

| Astronomy Dashboard | Sun & Twilight Detail | Moon & 30-Day Phases | 2D Polar Star Map | Hijri Dual Calendar |
|:---:|:---:|:---:|:---:|:---:|
| <img src="./docs/screenshots/astronomy.png" width="170" alt="Astronomy Dashboard" /> | <img src="./docs/screenshots/sun_detail.png" width="170" alt="Sun elevation arc and Golden/Blue Hour detail" /> | <img src="./docs/screenshots/moon_detail.png" width="170" alt="Moon phase illustration and 30-day cycle" /> | <img src="./docs/screenshots/star_map.png" width="170" alt="2D Polar Star Map with 500 stars and constellations" /> | <img src="./docs/screenshots/hijri_calendar.png" width="170" alt="Dual Hijri and Gregorian calendar" /> |

### Home Screen Widgets

| Prayer Timetable Widget (`3×4`) | Astronomy Suite Widget (`Sun & Moon`) |
|:---:|:---:|
| <img src="./docs/screenshots/widget-prayer-3x4.png" width="250" alt="Prayer timetable widget with live countdown" /> | <img src="./docs/screenshots/widget-astronomy.png" width="250" alt="Astronomy widget with solar and lunar data" /> |

---

## Architecture

AdzanPlus separates pure astronomical calculations from Android platform services using **Clean Architecture** and **Kotlin Multiplatform**:

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                             :app (Android)                              │
│  Jetpack Compose Material 3 UI  •  Jetpack Glance Widgets               │
│  Hilt DI  •  Room & DataStore   •  AlarmManager, WorkManager & Media3   │
└──────────────────────────┬──────────────────────────┬───────────────────┘
                           │                          │
                           ▼                          ▼
        ┌────────────────────────────────┐  ┌─────────────────────────────┐
        │   :core-prayer (KMP Shared)    │  │ :core-astronomy (KMP Shared)│
        │   Pure Kotlin Prayer & Qibla   │  │ Pure Kotlin Sun, Moon,      │
        │   Calculations (No android.*)  │  │ Star Map & Hijri Math       │
        └────────────────────────────────┘  └─────────────────────────────┘
```

| Module / Directory | Role |
|---|---|
| `core-prayer/` | Pure Kotlin Multiplatform prayer time engine (solar coordinates, calculation methods, Madhab, Dhuha, Sunnah times, Qibla bearing). |
| `core-astronomy/` | Pure Kotlin Multiplatform celestial engine (`SunMath`, `MoonMath`, `StarMath`, `HijriCalendar`, `PhotoPhasePolicy`, bundled star & constellation JSON). |
| `shared/` | Shared KMP state contracts and Compose Multiplatform shell (`PrayerUiSnapshot`, `CelestialUiSnapshot`, iOS platform bridge). |
| `app/` | Android app (Jetpack Compose Material 3 screens, ViewModels, Room cache, DataStore preferences, Media3 audio, AlarmManager, Glance widgets, security guards). |
| `desktop/` | Compose Multiplatform Desktop application for Windows, macOS, and Ubuntu Linux (native OS notifications, bundled Adhan MP3 playback, floating desktop widgets, System Tray, Observatory suite). |
| `iosApp/` | SwiftUI host entry point, entitlements, and widget extension scaffolding consuming `AdzanNotifShared`. |

---

## Getting Started (Build & Test)

### Prerequisites
- **Android Studio**: Ladybug (`2024.2.1`) or newer
- **JDK**: 17 or 21
- **Android SDK**: Min SDK `24` (Android 7.0), Compile/Target SDK `35` (Android 15)

### Clone & Open
```bash
git clone https://github.com/Adrian463588/AdzanPlus.git
cd AdzanPlus
```
Open the folder in Android Studio and let Gradle sync, or use the command line below.

### Useful Gradle Commands
```bash
# Run pure KMP prayer engine tests
./gradlew :core-prayer:jvmTest

# Run pure KMP astronomy engine tests
./gradlew :core-astronomy:jvmTest

# Run shared KMP contract tests
./gradlew :shared:jvmTest

# Run desktop tests (Windows / macOS / Linux adapters & controllers)
./gradlew :desktop:test

# Launch desktop app or run Windows live notification & screenshot verification
./gradlew :desktop:run
./gradlew :desktop:run --args="--verify-live"

# Build desktop distributions (run on target host OS)
./gradlew :desktop:createDistributable :desktop:packageMsi   # Windows
./gradlew :desktop:packageDmg                                # macOS
./gradlew :desktop:packageDeb                                # Ubuntu / Debian Linux

# Run Android app unit tests
./gradlew :app:testDebugUnitTest

# Run Android Lint
./gradlew :app:lintDebug

# Build Debug APK
./gradlew :app:assembleDebug

# Install Debug APK onto a connected device or emulator
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## Privacy & Security

- **Zero Mandatory Internet Permission**: `AndroidManifest.xml` requests no `INTERNET` permission. Prayer schedules, Qibla bearings, star maps, and Hijri dates are calculated locally on your device.
- **Hardware-Backed Vault & String Masking**: Includes Android Keystore AES-256-GCM encryption (`KeystoreHelper`, `SecureStorageManager`) and XOR string masking (`StringObfuscator`) for sensitive security indicators.
- **Offline Runtime Integrity Checks**: `AppSecurityVerifier` checks APK signature pinning, debugger/tracer attachment, root binaries, and local `/proc/net/tcp` instrumentation listeners without touching the network.
- **Release Optimization**: R8 minification, resource shrinking, disabled backup (`android:allowBackup="false"`), and cleartext traffic blocking (`android:usesCleartextTraffic="false"`).

---

## Author & License

Created and maintained by **Adrian Syah Abidin** ([@Adrian463588](https://github.com/Adrian463588)).

Licensed under the [MIT License](LICENSE).
