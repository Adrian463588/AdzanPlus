<p align="center">
  <img src="./docs/banner.jpg" alt="AdzanPlus — Prayer Times, Adhan Alarms, Qibla Compass, and Celestial Astronomy" width="100%" />
</p>

<h1 align="center">AdzanPlus &amp; AdzanNotif Desktop</h1>

<p align="center">
  <strong>Islamic prayer times, Adhan alarms, Qibla compass, celestial observatory, and interactive OSM/GPS location discovery for Windows Desktop, Android, and Kotlin Multiplatform.</strong>
</p>

<p align="center">
  <a href="https://github.com/Adrian463588/AdzanPlus/releases/tag/v2.3.2"><img src="https://img.shields.io/badge/Release-v2.3.2-006C4C?style=for-the-badge&logo=github&logoColor=white" alt="Latest Release v2.3.2" /></a>
  <a href="https://github.com/Adrian463588/AdzanPlus/releases/latest"><img src="https://img.shields.io/badge/Windows-10%20%2F%2011%20(x64)-0078D4?style=for-the-badge&logo=windows&logoColor=white" alt="Supported Platform: Windows 10/11 64-bit" /></a>
  <a href="https://developer.android.com/"><img src="https://img.shields.io/badge/Android-API%2024%E2%80%9335-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android API 24-35" /></a>
  <a href="https://kotlinlang.org/"><img src="https://img.shields.io/badge/Kotlin-2.1%2B%20KMP-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.1+ Multiplatform" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-E5A93C?style=for-the-badge" alt="MIT License" /></a>
</p>

---

## Table of Contents

- [Overview](#overview)
- [Download for Windows](#download-for-windows)
- [Windows Desktop Screenshots](#windows-desktop-screenshots)
- [Key Features](#key-features)
- [Android Screenshots](#android-screenshots)
- [Architecture & Project Docs](#architecture--project-docs)
- [Getting Started (Build & Test)](#getting-started-build--test)
- [Privacy & Security](#privacy--security)
- [Author & License](#author--license)

---

## Overview

**AdzanPlus** computes daily Islamic prayer times, Qibla bearings, Umm al-Qura Hijri dates, and Sun/Moon/Star ephemeris directly on your device without relying on external prayer-time APIs.

Its astronomical math lives in pure Kotlin Multiplatform modules (`:core-prayer` and `:core-astronomy`), shared cleanly between the **AdzanNotif Desktop** application (`:desktop`, targeting Windows 10/11 first) and the **Android** app (`:app`). Both Light and Dark themes plus **English** and **Indonesian** interfaces are built in.

---

## Download for Windows

Grab the latest verified Windows Desktop build from **[GitHub Releases (`v2.3.2`)](https://github.com/Adrian463588/AdzanPlus/releases/latest)** or view detailed release notes in **[CHANGELOG.md](CHANGELOG.md)**.

| Distribution | Package File | Best For | Direct Download (`v2.3.2`) |
|---|---|---|---|
| **Recommended — Windows Installer (NSIS)** | `AdzanNotif-Desktop-2.3.2-setup.exe` | Standard one-click setup with Start Menu & Desktop shortcuts, app icon, and Windows Apps uninstaller | [Download Installer](https://github.com/Adrian463588/AdzanPlus/releases/latest/download/AdzanNotif-Desktop-2.3.2-setup.exe) |
| **Portable — Standalone Bundle (ZIP)** | `AdzanNotif-Desktop-2.3.2-win64-portable.zip` | Zero-install testing or portable USB/folder use; extract and run `AdzanNotif Desktop.exe` directly | [Download Portable ZIP](https://github.com/Adrian463588/AdzanPlus/releases/latest/download/AdzanNotif-Desktop-2.3.2-win64-portable.zip) |
| **All Release Artifacts** | `.exe`, `.msi`, portable `.zip`, SHA-256 checksums | Inspecting verification hashes or choosing an alternative format | [View `v2.3.2` Release](https://github.com/Adrian463588/AdzanPlus/releases/tag/v2.3.2) |

> **System Requirements & Runtime Notes**
> - **OS**: Windows 10 or Windows 11 (64-bit / `x64`).
> - **Zero Extra Runtimes**: Self-contained Java 21 runtime and Skiko renderer are bundled inside the package — no separate Java or WebView2 installation is needed.
> - **SmartScreen Notice**: Open-source release builds are currently unsigned. If Windows Defender SmartScreen shows *"Windows protected your PC"*, click **More info** → **Run anyway**.
> - **Checksum Verification**: Verify downloads against the SHA-256 hashes published in the [GitHub Release notes](https://github.com/Adrian463588/AdzanPlus/releases/latest) via PowerShell: `Get-FileHash .\AdzanNotif-Desktop-2.3.2-setup.exe -Algorithm SHA256`.

### Quick Install Steps

1. **Installer (Recommended)**: Download `AdzanNotif-Desktop-2.3.2-setup.exe`, run the setup wizard, and launch **AdzanNotif Desktop** from the Start Menu or Desktop shortcut.
2. **Portable Bundle**: Download and extract `AdzanNotif-Desktop-2.3.2-win64-portable.zip`, keep `AdzanNotif Desktop.exe` together with its sibling `app/` and `runtime/` folders, and double-click `AdzanNotif Desktop.exe`.
3. **Optional Location Setup**: Click the location pill in the top header to search neighborhoods (e.g. `Terban, Yogyakarta`), drag the map pin, or click **Use My Location** (enable *Windows Settings → Privacy & security → Location* if prompted).

---

## Windows Desktop Screenshots

*Verified captures of AdzanNotif Desktop (`v2.3.2`) highlighting the top menu bar, keyboard-navigable left rail, prayer dashboard, interactive OpenStreetMap & Windows GPS picker, observatory, and floating desktop widget.*

| Today Dashboard & Navigation Menu (Light) | Today Dashboard & Navigation Menu (Dark) |
|:---:|:---:|
| <img src="./docs/screenshots/desktop/windows_today_light.png" width="440" alt="AdzanNotif Desktop Light theme showing top menu bar, navigation rail, Maghrib countdown, Qibla card, observatory card, and widget toggles" /> | <img src="./docs/screenshots/desktop/windows_today_dark.png" width="440" alt="AdzanNotif Desktop Dark theme showing navigation menu, timetable, and controls" /> |
| *Top menu strip (`Prayer`, `Observatory`, `Widgets`, `Audio`, `Help`), keyboard rail (`Ctrl+1..6`), live countdown, Qibla, Sky card, and widget switches.* | *Dark theme parity with `#0F1513` surfaces and `#88D6B7` emerald highlights.* |

| Interactive OSM Map & GPS Picker (Light) | Interactive OSM Map & GPS Picker (Dark) |
|:---:|:---:|
| <img src="./docs/screenshots/desktop/windows_map_picker_light.png" width="440" alt="Interactive OpenStreetMap Location Picker showing Terban, Gondokusuman, Yogyakarta pin, search input, Use My Location button, and zoom controls" /> | <img src="./docs/screenshots/desktop/windows_map_picker_dark.png" width="440" alt="Interactive OpenStreetMap Location Picker in Dark theme with hue-rotated OSM dark filter" /> |
| *Pan/zoom slippy OSM map, Nominatim neighborhood search, draggable pin, and Windows GPS detection.* | *Theme-matched Dark OSM rendering (`invert + 180° hue-rotate`) with local PNG disk cache and 98-city offline fallback.* |

| Sky Observatory & 24h Twilight Band | 2D Polar Star Map & Constellations |
|:---:|:---:|
| <img src="./docs/screenshots/desktop/windows_observatory_overview.png" width="440" alt="Windows Desktop Sky Observatory showing live solar phase, 24-hour twilight band, and Sun/Moon ephemeris" /> | <img src="./docs/screenshots/desktop/windows_observatory_starmap.png" width="440" alt="Windows Desktop 2D Polar Star Map displaying bright stars, 40 IAU constellations, and sky time controls" /> |
| *Live solar phase badge, Golden/Blue Hour bands, and Sun/Moon telemetry calculated locally.* | *500-star zenith projection, 40 IAU constellations, interactive pan/zoom, and `±12h` simulation slider.* |

| Desktop Qibla Bearing | Floating Prayer Schedule Widget |
|:---:|:---:|
| <img src="./docs/screenshots/desktop/windows_qibla.png" width="440" alt="Windows Desktop Qibla bearing compass relative to True North" /> | <img src="./docs/screenshots/desktop/windows_widget_prayer.png" width="240" alt="Floating always-on-top Windows desktop Prayer Schedule Widget" /> |
| *Great-circle Qibla bearing (`True North`) and distance to the Ka'bah.* | *Always-on-top draggable desktop widget with live countdown, opacity lock, and compact mode.* |

---

## Key Features

### 1. Prayer Times, Alerts & Desktop Scheduling
- **Calculation Methods**: Kemenag RI (default `+2 min` *ihtiyat*), Muslim World League (MWL), Umm Al-Qura (Makkah), Egyptian General Authority of Survey, Karachi, Tehran, ISNA, MUIS (Singapore), Gulf, Kuwait, Qatar, and custom twilight angles.
- **Jurisprudence & Adjustments**: Shafi'i/Maliki/Hanbali vs. Hanafi Asr shadow ratios, high-latitude fallback rules, and per-prayer minute offsets.
- **Full Daily Timeline**: Imsak, Fajr (Subuh), Sunrise (Syuruq), Dhuha (`+4.5°`), Dhuhr, Asr, Maghrib, Isha, Islamic Midnight, and Tahajjud.
- **Native Windows Alerts & Audio**: Pre-Adhan countdown reminders (`5–30 min`), exact Adhan alerts delivered via Windows WinRT Toast notifications (`WindowsToastNotifier`) with tray balloon fallback, bundled Adhan MP3 playback (`Makkah`, `Madinah`, `Al-Aqsa`, `Egypt`, `Kuwait`, `Fajr Special`) or local `.mp3`/`.wav`/`.ogg` files, plus power-resume and clock/timezone change reconciliation.

### 2. Online-First Location Discovery with Offline Fallback (Desktop)
- **Interactive Map Picker**: OpenStreetMap slippy tiles (`z = 3..18`) with cursor-anchored wheel zoom, drag-to-pan, click-to-drop pin, draggable pin, and local tile caching (`%APPDATA%\AdzanNotif\tile-cache\osm`).
- **Address Search & Reverse Geocoding**: Debounced Nominatim lookup and pin-drop reverse geocoding resolving down to sub-district/neighborhood granularity (e.g., `Terban, Gondokusuman, Kota Yogyakarta`), throttled politely with a `User-Agent` header.
- **Windows Location Services (GPS)**: Native WinRT `Windows.Devices.Geolocation.Geolocator` integration with clear permission-denied (`ms-settings:privacy-location`), timeout, and hardware-unavailable recovery.
- **Offline Directory & Manual Precision**: 98 embedded global & Indonesian cities (`OfflineCityCatalog`), offline regional timezone resolver (`OfflineTimezoneResolver`), and manual coordinate entry.

### 3. Celestial Astronomy Suite (`:core-astronomy`)
- **Astronomy Dashboard**: Live solar phase (`Night`, `Astronomical/Nautical/Civil Twilight`, `Blue Hour`, `Golden Hour`, `Day`), Sun/Moon summaries, and 24-hour twilight band.
- **Sun & Moon Detail Views**: 24-hour solar elevation arc, photographic Golden/Blue Hour windows, Canvas Moon phase graphic, illumination %, lunar age, rise/transit/set times, apogee/perigee distance, and 30-day phase cycle.
- **2D Polar Star Map & Hijri Dual Calendar**: 500 Hipparcos bright stars (`mag ≤ 4.5`), 40 constellations, Umm al-Qura Hijri conversion, and optional celestial event alerts.

### 4. Widgets & System Integration
- **Windows Desktop**: Native top `MenuBar`, keyboard shortcuts (`Ctrl+1..6`, `Ctrl+,`, `Ctrl+W`, `Ctrl+Q`, `Esc`), Windows System Tray host, single-instance foreground restoration, launch-at-login Registry toggle, and draggable **Prayer**, **Moon**, and **Sun** floating widgets.
- **Android**: Material 3 responsive screens, `AlarmManager.setExactAndAllowWhileIdle()`, `WorkManager`, hardware button alarm stop, and Jetpack Glance Home Screen widgets (`Prayer Timetable 3×4` + `Astronomy Suite`).

---

## Android Screenshots

| Home & Dhuha | Monthly Schedule | Qibla Compass | Notifications & Reminders |
|:---:|:---:|:---:|:---:|
| <img src="./docs/screenshots/home.png" width="180" alt="Android Home screen showing next prayer countdown and Dhuha" /> | <img src="./docs/screenshots/schedule.png" width="180" alt="Android monthly offline prayer schedule" /> | <img src="./docs/screenshots/qibla.png" width="180" alt="Android Qibla compass" /> | <img src="./docs/screenshots/settings_reminder.png" width="180" alt="Android alarm modes and pre-adhan reminders" /> |

| Astronomy Dashboard | Sun & Twilight | Moon & 30-Day Cycle | Polar Star Map | Hijri Calendar | Prayer Widget | Astronomy Widget |
|:---:|:---:|:---:|:---:|:---:|:---:|:---:|
| <img src="./docs/screenshots/astronomy.png" width="115" alt="Android Astronomy Dashboard" /> | <img src="./docs/screenshots/sun_detail.png" width="115" alt="Android Sun detail" /> | <img src="./docs/screenshots/moon_detail.png" width="115" alt="Android Moon phases" /> | <img src="./docs/screenshots/star_map.png" width="115" alt="Android Star Map" /> | <img src="./docs/screenshots/hijri_calendar.png" width="115" alt="Android Hijri Calendar" /> | <img src="./docs/screenshots/widget-prayer-3x4.png" width="115" alt="Android Prayer Glance Widget" /> | <img src="./docs/screenshots/widget-astronomy.png" width="115" alt="Android Astronomy Glance Widget" /> |

---

## Architecture & Project Docs

AdzanPlus follows **Clean Architecture** and **Kotlin Multiplatform** so pure domain engines stay decoupled from OS APIs:

```text
┌─────────────────────────────┐   ┌──────────────────────────────────────────┐
│        :app (Android)       │   │        :desktop (Compose Desktop)        │
│ Jetpack Compose + Glance    │   │ Windows MenuBar • WinRT Toast & GPS      │
│ Hilt • Room • AlarmManager  │   │ JLayer Audio • Tray • Floating Widgets   │
└──────────────┬──────────────┘   └────────────────────┬─────────────────────┘
               │                                       │
               ▼                                       ▼
        ┌──────────────────────┐              ┌──────────────────────┐
        │ :shared (KMP Domain) │◄────────────►│  :core-prayer (KMP)  │
        │ Schedules, City DB,  │              │  :core-astronomy     │
        │ Discrete Alert Plan  │              │  Pure Kotlin Math    │
        └──────────────────────┘              └──────────────────────┘
```

| Document / Directory | Description |
|---|---|
| [`PRD.md`](PRD.md) | Product requirements across Android, KMP astronomy, and desktop targets. |
| [`ARCHITECTURE.md`](ARCHITECTURE.md) | Layer boundaries, dependency flow, and background scheduling guarantees. |
| [`DESIGN.md`](DESIGN.md) | Material 3 palette tokens (`#006C4C` Light / `#88D6B7` Dark / Night Sky Observatory) and adaptive layout rules. |
| [`ROADMAP.md`](ROADMAP.md) | Sprint history and multi-platform desktop milestone tracking. |
| [`CHANGELOG.md`](CHANGELOG.md) | Versioned release history (`v2.3.2`, `v2.3.1`, `v2.3.0`, `v2.2.1`). |

---

## Getting Started (Build & Test)

### Prerequisites
- **JDK**: JDK 21 (required for Compose Multiplatform `jpackage` desktop bundles)
- **NSIS (`makensis.exe`)**: Optional on Windows for building the setup installer (`packageNsis` auto-detects `makensis.exe` or `MAKENSIS_PATH`)
- **Ubuntu Linux Dependencies (22.04 LTS / 24.04 LTS+)**: `openjdk-21-jdk`, `libayatana-appindicator3-1`, `libgtk-3-0`, `libnotify-bin`, `pulseaudio-utils` (or `pipewire-bin` / `alsa-utils`), `python3-gi`, `desktop-file-utils`, `dpkg-deb`, `fakeroot`, `binutils`, plus `xvfb`, `dbus-x11`, and `appimagetool` (with `libfuse2` / `libfuse2t64`) for headless CI and AppImage bundles
- **Android Studio / SDK**: Ladybug (`2024.2.1`)+ with Android SDK API `24–35` for `:app`

### Clone
```bash
git clone https://github.com/Adrian463588/AdzanPlus.git
cd AdzanPlus
```

### Build, Package & Verification Commands

```powershell
# Run all unit tests across KMP engines, Shared, Desktop, and Android
.\gradlew.bat :core-prayer:jvmTest :core-astronomy:jvmTest :shared:jvmTest :desktop:test :app:testDebugUnitTest --no-daemon

# Launch AdzanNotif Desktop in dev mode
.\gradlew.bat :desktop:run

# Run desktop verification harnesses (live WinRT toast/audio, live OSM/Nominatim/GPS, and screenshots)
.\gradlew.bat :desktop:run --args="--verify-live"
.\gradlew.bat :desktop:run --args="--verify-location-online"
.\gradlew.bat :desktop:run --args="--render-screenshots=desktop/build/verification/screenshots"

# Build Windows release packages (standalone image, MSI, NSIS setup .exe, and portable ZIP)
.\gradlew.bat :desktop:createDistributable :desktop:packageMsi :desktop:packageNsis :desktop:packagePortableZip
```

```bash
# Ubuntu end-to-end verification, Xvfb screenshot render, live D-Bus/audio/map check, .deb & .AppImage build
./scripts/verify.sh

# Individual Linux packaging tasks
./gradlew :desktop:packageDeb   # Outputs desktop/build/compose/linux-binaries/main/deb/adzanotif-desktop_2.3.2_amd64.deb

# Run generated AppImage (or add --appimage-extract-and-run if FUSE is unavailable)
./desktop/build/compose/linux-binaries/main/appimage/adzanotif-desktop-2.3.2-x86_64.AppImage

# Other desktop OS builds (run on respective host OS)
./gradlew :desktop:packageDmg   # macOS

# Android debug APK & lint
./gradlew :app:lintDebug :app:assembleDebug
```

---

## Privacy & Security

- **On-Device Prayer & Sky Calculations**: Prayer schedules, Qibla bearings, star positions, and Hijri dates are computed locally with zero calls to third-party prayer APIs.
- **Minimal Network Scope (Desktop Map Only)**: On Android, `AndroidManifest.xml` declares no `INTERNET` permission. On Desktop (`:desktop`), outbound HTTPS requests occur only to `tile.openstreetmap.org` and `nominatim.openstreetmap.org` when using the interactive map or searching neighborhoods (for example, `Terban, Yogyakarta`). No external prayer API or telemetry is contacted.
- **OS Location Permissions & Local Storage**: Windows (`Windows.Devices.Geolocation.Geolocator`) and Ubuntu (`org.freedesktop.GeoClue2` with XDG Desktop Portal `org.freedesktop.portal.Location` fallback via `python3-gi`) are queried only when clicking **Use My Location**. On Ubuntu, enable **Settings -> Privacy -> Location Services** if access is denied. Confirmed coordinates, settings, and cached map tiles stay locally under `$XDG_CONFIG_HOME/adzannotif/config.json` (`~/.config/adzannotif/`) and `$XDG_DATA_HOME/adzannotif/` (`~/.local/share/adzannotif/`) on Linux, or `%APPDATA%\AdzanNotif\state.json` on Windows.
- **Android Local Hardening**: Hardware-backed Keystore AES-256-GCM encryption, signature pinning / integrity verification (`AppSecurityVerifier`), R8 minification, and cleartext traffic disabled (`android:usesCleartextTraffic="false"`).

---

## Author & License

Created and maintained by **Adrian Syah Abidin** ([@Adrian463588](https://github.com/Adrian463588)).

Licensed under the [MIT License](LICENSE).
