<p align="center">
  <img src="./docs/banner.jpg" alt="AdzanPlus and AdzanNotif multi-platform prayer times, Adhan alerts, Qibla compass, and Celestial Observatory banner" width="100%" />
</p>

<h1 align="center">AdzanPlus &amp; AdzanNotif</h1>

<p align="center">
  <strong>On-device Islamic prayer times, punctual Adhan alerts, Qibla compass, interactive OSM/MapKit &amp; GPS location picking, home/desktop widgets, and a full Celestial Astronomy Observatory for iOS, Ubuntu Linux, macOS, Windows, and Android.</strong>
</p>

<p align="center">
  <a href="https://github.com/Adrian463588/AdzanPlus/releases/tag/v2.4.0"><img src="https://img.shields.io/badge/Release-v2.4.0-006C4C?style=for-the-badge&logo=github&logoColor=white" alt="Latest Release v2.4.0" /></a>
  <a href="#downloads--installers"><img src="https://img.shields.io/badge/iOS-16.0%2B%20SwiftUI-111D30?style=for-the-badge&logo=apple&logoColor=white" alt="iOS 16.0+ SwiftUI and WidgetKit" /></a>
  <a href="#downloads--installers"><img src="https://img.shields.io/badge/Ubuntu-22.04%20%2F%2024.04%20LTS-E95420?style=for-the-badge&logo=ubuntu&logoColor=white" alt="Ubuntu 22.04 and 24.04 LTS" /></a>
  <a href="#downloads--installers"><img src="https://img.shields.io/badge/macOS-13%2B%20Universal-333333?style=for-the-badge&logo=macos&logoColor=white" alt="macOS 13 Ventura and newer" /></a>
  <a href="#downloads--installers"><img src="https://img.shields.io/badge/Windows-10%20%2F%2011%20x64-0078D4?style=for-the-badge&logo=windows&logoColor=white" alt="Windows 10 and 11 64-bit" /></a>
  <a href="#downloads--installers"><img src="https://img.shields.io/badge/Android-API%2024%E2%80%9335-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android API 24-35" /></a>
  <a href="#verification--build-status"><img src="https://img.shields.io/badge/Checks-KMP%20%2B%20SwiftPM%20%2B%20WSL%20Passing-2E7D32?style=for-the-badge" alt="Verification passing for KMP, SwiftPM, Windows, and Ubuntu WSL" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-E5A93C?style=for-the-badge" alt="MIT License" /></a>
</p>

---

## Table of Contents

- [Overview](#overview)
- [Downloads & Installers](#downloads--installers)
- [Multi-Platform Feature Parity Matrix](#multi-platform-feature-parity-matrix)
- [Visual Showcase](#visual-showcase)
- [Core Capabilities](#core-capabilities)
- [Architecture & Documentation Hub](#architecture--documentation-hub)
- [Verification & Build Status](#verification--build-status)
- [Privacy & Security](#privacy--security)
- [Author & License](#author--license)

---

## Overview

**AdzanPlus** computes prayer schedules, Qibla bearings, Umm al-Qura Hijri dates, and real-time Sun/Moon/Star ephemerides directly on your device with zero reliance on external prayer-time APIs or cloud accounts.

Pure astronomical calculation engines live in shared Kotlin Multiplatform cores (`:core-prayer` and `:core-astronomy`) powering **Android**, **Windows**, **Ubuntu Linux**, and **macOS**, paired with a mathematical-parity pure-Foundation SwiftPM core (`AdzanNotifDomain`) powering **iOS & iPadOS**. Both **English** and **Indonesian** interfaces alongside Light, Dark, and Night Sky Observatory themes ship out of the box.

---

## Downloads & Installers

Latest verified installers are published under **[GitHub Releases (`v2.4.0`)](https://github.com/Adrian463588/AdzanPlus/releases/tag/v2.4.0)**. Full release history and SHA-256 verification checksums are tracked in **[CHANGELOG.md](CHANGELOG.md)**.

| Platform | Artifact / Distribution | Type & Size | Direct Download (`v2.4.0`) |
|---|---|---|---|
| **Windows (10 / 11 x64)** | `AdzanNotif-Desktop-2.4.0-setup.exe` | **Recommended** NSIS Installer (`95.42 MB`) | [Download Setup (.exe)](https://github.com/Adrian463588/AdzanPlus/releases/download/v2.4.0/AdzanNotif-Desktop-2.4.0-setup.exe) |
| **Windows (10 / 11 x64)** | `AdzanNotif-Desktop-2.4.0-win64-portable.zip` | Portable ZIP Bundle (`108.73 MB`) | [Download Portable (.zip)](https://github.com/Adrian463588/AdzanPlus/releases/download/v2.4.0/AdzanNotif-Desktop-2.4.0-win64-portable.zip) |
| **Windows (10 / 11 x64)** | `AdzanNotif-Desktop-2.4.0.msi` | Windows Installer (`110.09 MB`) | [Download MSI (.msi)](https://github.com/Adrian463588/AdzanPlus/releases/download/v2.4.0/AdzanNotif-Desktop-2.4.0.msi) |
| **Ubuntu / Linux (x64)** | `adzanotif-desktop_2.4.0_amd64.deb` | **Recommended** Debian Package (`101.71 MB`) | [Download Debian (.deb)](https://github.com/Adrian463588/AdzanPlus/releases/download/v2.4.0/adzanotif-desktop_2.4.0_amd64.deb) |
| **Ubuntu / Linux (x64)** | `adzanotif-desktop-2.4.0-x86_64.AppImage` | Portable AppImage (`110.73 MB`) | [Download AppImage](https://github.com/Adrian463588/AdzanPlus/releases/download/v2.4.0/adzanotif-desktop-2.4.0-x86_64.AppImage) |
| **Android (7.0 – 15)** | `AdzanPlus-2.4.0-android-release.apk` | Release APK, debug-signed (`17.89 MB`) | [Download APK (.apk)](https://github.com/Adrian463588/AdzanPlus/releases/download/v2.4.0/AdzanPlus-2.4.0-android-release.apk) |
| **macOS (13 Ventura+)** | Build `.app` / `.dmg` on macOS | Source Build (`./scripts/verify-macos.sh --package`) | [macOS Build Guide](#macos-13-ventura--apple-silicon--intel) |
| **iOS & iPadOS (16.0+)** | Xcode Project (`iosApp/AdzanNotif.xcodeproj`) | Source Build (`./scripts/verify-ios.sh`) | [iOS & iPadOS Setup](iosApp/README.md) |

### Platform Installation Instructions

#### Windows (10 / 11 64-bit)
1. **Installer (Recommended)**: Download `AdzanNotif-Desktop-2.4.0-setup.exe`, run the setup wizard, and launch **AdzanNotif Desktop** from the Start Menu or Desktop shortcut.
2. **Portable Bundle**: Extract `AdzanNotif-Desktop-2.4.0-win64-portable.zip`, keep `AdzanNotif Desktop.exe` alongside its sibling `app/` and `runtime/` directories, and run `AdzanNotif Desktop.exe`.
3. **Runtime & SmartScreen**: Compose Desktop bundles a self-contained Java 21 runtime and Skiko renderer, so neither external Java nor Microsoft Edge WebView2 installation is required. Because open-source builds are not EV-code-signed, Windows Defender SmartScreen may display *"Windows protected your PC"* — select **More info** -> **Run anyway** after verifying the SHA-256 hash:
   ```powershell
   Get-FileHash .\AdzanNotif-Desktop-2.4.0-setup.exe -Algorithm SHA256
   ```

#### Ubuntu / Linux (22.04 LTS / 24.04 LTS+ — Wayland & X11)
1. **Debian Package (`.deb`, Recommended)**:
   ```bash
   sudo apt update
   sudo apt install ./adzanotif-desktop_2.4.0_amd64.deb
   ```
   Installs dependencies (`libgtk-3-0`, `libayatana-appindicator3-1`, `libnotify-bin`, PulseAudio/PipeWire/ALSA tools, `python3-gi`) and desktop menu entries.
2. **Portable AppImage (`.AppImage`)**:
   ```bash
   chmod +x adzanotif-desktop-2.4.0-x86_64.AppImage
   ./adzanotif-desktop-2.4.0-x86_64.AppImage
   ```
   If FUSE is not available in your environment, pass `--appimage-extract-and-run`. Under Wayland compositors without explicit window positioning, floating widgets render via standard desktop windows without errors.

#### macOS (13 Ventura+ — Apple Silicon & Intel)
Prebuilt `.dmg` archives require a macOS host (`hdiutil` and `swiftc`). On macOS with JDK 21 and Xcode Command Line Tools:
1. Run `./scripts/verify-macos.sh --package` to compile `AdzanMacHelper.swift`, run tests, and build `.app` and `.dmg` packages under `desktop/build/compose/binaries/main/dmg/`.
2. Open the generated `.dmg` and drag **AdzanNotif Desktop.app** into **Applications**.
3. **Gatekeeper Notice**: For locally signed/unsigned `.app` bundles without Apple notarization, Control-click **AdzanNotif Desktop.app** -> **Open** on first launch, and allow **AdzanNotif** in **System Settings -> Notifications** and **Privacy & Security -> Location Services**.

#### iOS & iPadOS (iOS 16.0+ — iPhone & iPad)
No `.ipa` or TestFlight link is published yet because distribution requires an Apple Developer provisioning team. Build cleanly on macOS:
1. Open [iosApp/AdzanNotif.xcodeproj](iosApp/AdzanNotif.xcodeproj) in Xcode 15 or Xcode 16+.
2. Select your Apple Developer Team for **AdzanNotif** and **AdzanNotifWidgets**, keeping App Group `group.com.adzannotif.app` and **Time Sensitive Notifications** enabled.
3. Run on an iPhone or iPad Simulator (`Cmd+R`), or execute `./scripts/verify-ios.sh` (see [iosApp/README.md](iosApp/README.md) for capability and widget tips).

#### Android (API 24–35)
Download `AdzanPlus-2.4.0-android-release.apk`, allow installs from your browser/file manager if prompted, and verify permissions for exact alarms (`SCHEDULE_EXACT_ALARM` on Android 12+) and location in Settings if you want GPS lookup.

---

## Multi-Platform Feature Parity Matrix

| Capability | iOS / iPadOS (`iosApp/`) | Ubuntu Linux (`:desktop`) | macOS (`:desktop`) | Windows (`:desktop`) | Android (`:app`) |
|---|---|---|---|---|---|
| **100% Local Prayer Engine** | `AdzanNotifDomain` (SwiftPM parity `±1m`) | `:core-prayer` KMP | `:core-prayer` KMP | `:core-prayer` KMP | `:core-prayer` KMP |
| **Map & GPS Location** | `CLLocationManager` + `MapKit` search/pin + 98 offline cities | `GeoClue2` / Portal + OSM/Nominatim + disk cache + 98 cities | `CLLocationManager` + OSM/Nominatim + disk cache + 98 cities | WinRT `Geolocator` + OSM/Nominatim + disk cache + 98 cities | Fused Location GPS + 98 offline cities |
| **Native Adhan Notifications & Audio** | 64-slot `UNUserNotificationCenter`, `timeSensitive`, `<=28s` `.caf` clips + `AVAudioPlayer` | D-Bus `org.freedesktop.Notifications` + `pw-play`/`paplay`/JLayer | `UNUserNotificationCenter` (`timeSensitive`) + `afplay` / JLayer | WinRT Toast + AUMID + JLayer MP3/WAV | `AlarmManager` exact alarms + Media3 foreground service |
| **Home / Desktop Widgets** | WidgetKit Home (S/M/L) & Lock Screen + Moon/Sun (`Text(style: .timer)`) | Floating Prayer, Moon & Sun desktop cards | Floating Spaces-ready Prayer, Moon & Sun desktop cards | Always-on-top Prayer, Moon & Sun floating cards | Jetpack Glance `3x4` Prayer & Astronomy widgets |
| **System Tray / Menu Bar** | Contextual `.sheet`/Menu controls + iPad split sidebar | Top-bar `libayatana-appindicator3` + GTK menu | Monochrome `NSStatusItem` Menu Bar Extra + Screen MenuBar | System Tray menu + single-instance window restore | Quick audio banner + hardware dismiss |
| **Celestial Astronomy Observatory** | Dashboard, Sun Arc, Canvas Moon, 500-star Zoom/Pan Map, Umm al-Qura Calendar | Dashboard, Sun Arc, Canvas Moon, 500-star Zoom/Pan Map, Hijri Calendar | Dashboard, Sun Arc, Canvas Moon, 500-star Zoom/Pan Map, Hijri Calendar | Dashboard, Sun Arc, Canvas Moon, 500-star Zoom/Pan Map, Hijri Calendar | Dashboard, Sun Arc, Canvas Moon, 500-star Star Map, Hijri Calendar |

---

## Visual Showcase

### Windows Desktop (`v2.4.0` Runtime UI)

| Today Dashboard & Menu Bar (Light) | Interactive OSM Map & GPS Picker | 2D Polar Star Map & Constellations | Floating Prayer Widget |
|:---:|:---:|:---:|:---:|
| <img src="./docs/screenshots/desktop/windows_today_light.png" width="320" alt="Windows Desktop Light dashboard showing top menu bar, navigation rail, Maghrib countdown, Qibla compass, and Observatory summary" /> | <img src="./docs/screenshots/desktop/windows_map_picker_light.png" width="320" alt="Windows Interactive OpenStreetMap Picker centered on Terban, Gondokusuman, Yogyakarta" /> | <img src="./docs/screenshots/desktop/windows_observatory_starmap.png" width="320" alt="Windows 2D Polar Star Map displaying 500 bright stars and 40 constellations" /> | <img src="./docs/screenshots/desktop/windows_widget_prayer.png" width="210" alt="Windows floating always-on-top Prayer Schedule Widget" /> |
| *Top menu strip (`Prayer`, `Observatory`, `Widgets`, `Audio`), live timer, Qibla, and Sky card.* | *Slippy OSM zoom/pan (`z=3..18`), Nominatim neighborhood search, and WinRT GPS detection.* | *Zenith projection with 500 Hipparcos stars, 40 IAU constellations, and `±12h` sky slider.* | *Draggable floating card with compact toggle and opacity lock.* |

### Ubuntu Linux (`Xvfb` Headless Verification Captures & FigCraft Top-Bar Menu)

| Ubuntu Today Dashboard (`Xvfb`) | Ubuntu OSM & `GeoClue2` Map Picker (`Xvfb`) | Ubuntu 2D Star Map (`Xvfb`) | AppIndicator Top Bar (FigCraft Preview) |
|:---:|:---:|:---:|:---:|
| <img src="./docs/screenshots/ubuntu/ubuntu_today_light.png" width="320" alt="Ubuntu Desktop Light dashboard rendered in Xvfb with Ctrl shortcuts and Yogyakarta prayer times" /> | <img src="./docs/screenshots/ubuntu/ubuntu_map_picker_light.png" width="320" alt="Ubuntu OpenStreetMap picker showing Terban, Yogyakarta and Use My Location GPS button" /> | <img src="./docs/screenshots/ubuntu/ubuntu_observatory_starmap.png" width="320" alt="Ubuntu Sky Observatory 2D Polar Star Map with Moon and Sun positions" /> | <img src="./docs/screenshots/ubuntu/ubuntu_appindicator_menu.png" width="220" alt="FigCraft UI preview of Ubuntu top-bar AppIndicator countdown and menu actions" /> |
| *Rendered directly in WSL Ubuntu Xvfb during `./scripts/verify.sh`.* | *Live OSM tile load + `GeoClue2` / XDG Desktop Portal GPS integration.* | *Interactive zenith chart with live Alt/Az coordinates and star labels.* | *GNOME top-bar status countdown and D-Bus alert toggles.* |

### macOS Desktop (`Skiko --os=macos` UI Renders & FigCraft Menu Bar Preview)

| macOS Light UI & Unified Header | macOS Dark Theme (`#0F1513`) | Menu Bar Extra Popover (FigCraft Preview) |
|:---:|:---:|:---:|
| <img src="./docs/screenshots/macos/macos_today_light.png" width="360" alt="macOS Light theme render with unified sidebar, Cmd shortcuts, and Yogyakarta prayer card" /> | <img src="./docs/screenshots/macos/macos_today_dark.png" width="360" alt="macOS Dark theme render showing emerald surface contrast and Sky Observatory card" /> | <img src="./docs/screenshots/macos/macos_menubar_popover.png" width="230" alt="FigCraft UI preview of macOS monochrome NSStatusItem menu bar extra popover" /> |
| *Traffic-light safe sidebar, `⌘1..⌘6` shortcuts, and unified Screen MenuBar layout.* | *Dark theme parity with tabular countdowns and floating widget switches.* | *Template menu bar countdown (`Maghrib 17:47`) and quick widget controls.* |

### iOS & iPadOS (FigCraft Visual Design Previews)

| iPhone Today Dashboard | iPad `NavigationSplitView` | Celestial Observatory Dashboard | Home Screen WidgetKit Suite |
|:---:|:---:|:---:|:---:|
| <img src="./docs/screenshots/ios/ios_today_light.png" width="180" alt="FigCraft preview of iPhone Today dashboard with Terban Yogyakarta location chip and 8 daily prayer events" /> | <img src="./docs/screenshots/ios/ipad_splitview_light.png" width="340" alt="FigCraft preview of iPad NavigationSplitView layout showing sidebar and multi-column Today dashboard" /> | <img src="./docs/screenshots/ios/ios_observatory_dashboard.png" width="180" alt="FigCraft preview of iPhone Astronomy Observatory dashboard showing Golden Hour badge and 24-hour twilight bar" /> | <img src="./docs/screenshots/ios/ios_widgets_home.png" width="240" alt="FigCraft preview of iOS Home Screen Prayer, Moon Phase, and Solar Observatory widgets" /> |
| *Native SwiftUI `TabView`, location chip, and live `Text(style: .timer)` hero.* | *Adaptive iPad sidebar with active App Group queue count.* | *Night Sky `#050A14` palette with Sun, Moon, Star Map, and Hijri cards.* | *Small, Medium & Large Prayer widgets plus Moon & Sun Canvas widgets.* |

### Android (`:app` Device & Emulator Captures)

| Home & Dhuha | Monthly Schedule | Qibla Compass | Astronomy Dashboard | Star Map | Prayer Widget (`3×4`) |
|:---:|:---:|:---:|:---:|:---:|:---:|
| <img src="./docs/screenshots/home.png" width="145" alt="Android Home screen with Dhuha and next prayer countdown" /> | <img src="./docs/screenshots/schedule.png" width="145" alt="Android monthly offline prayer timetable" /> | <img src="./docs/screenshots/qibla.png" width="145" alt="Android live magnetometer Qibla compass" /> | <img src="./docs/screenshots/astronomy.png" width="145" alt="Android Celestial Observatory dashboard" /> | <img src="./docs/screenshots/star_map.png" width="145" alt="Android 2D Polar Star Map" /> | <img src="./docs/screenshots/widget-prayer-3x4.png" width="145" alt="Android Jetpack Glance 3x4 prayer widget" /> |

---

## Core Capabilities

- **Global Calculation Methods & Rules**: Kemenag RI (`+2m` *ihtiyat*), Muslim World League (MWL), Umm Al-Qura, Egyptian General Authority, Karachi, ISNA, MUIS, Tehran, Gulf/Kuwait/Qatar (on KMP desktop/Android), custom angles, Shafi/Hanafi Asr shadow factors, High-Latitude fallbacks, and per-prayer offsets.
- **Full Daily Timeline**: Imsak, Fajr (Subuh), Sunrise (Syuruq), Dhuha (`+4.5°`), Dhuhr, Asr, Maghrib, Isha, Islamic Midnight, and Tahajjud.
- **Celestial Observatory**: Solar altitude & Golden/Blue Hour/Twilight transitions (`PhotoPhasePolicy`), parabolic Sun arc, dual-ellipse Canvas Moon orb, Earth-Moon distance + Apogee/Perigee indicator, 30-day phase calendar, 500 Hipparcos bright stars (`mag <= 4.5`) + 40 IAU constellations with zoom/pan/24h simulation slider, and dual Umm al-Qura Hijri/Gregorian grid (`1356–1500 AH`).
- **Local-First Geo & Fallback**: Online map search down to sub-district/neighborhood granularity (for example, `Terban, Yogyakarta`) and OS GPS backed by cached map tiles, 98 embedded cities, manual coordinates, and offline timezone lookup.

---

## Architecture & Documentation Hub

| Document / Script | Scope |
|---|---|
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | Repository module map, iOS `AdzanNotifDomain` + WidgetKit architecture, audio compliance, and release gates |
| [`ARCHITECTURE.md`](ARCHITECTURE.md) | Detailed desktop platform layers (Windows, macOS, Ubuntu Linux), iOS summary, and scheduling/security invariants |
| [`iosApp/README.md`](iosApp/README.md) | Xcode prerequisites, App Group & Time Sensitive entitlements, Simulator run steps, and verification commands |
| [`PRD.md`](PRD.md) | Core product requirements across prayer math, astronomy, and multi-platform targets |
| [`DESIGN.md`](DESIGN.md) | Modern Islamic Elegance & Night Sky design tokens (`#006C4C`, `#88D6B7`, `#050A14`), adaptive breakpoints, and contrast rules |
| [`design/specs/ios-ui.md`](design/specs/ios-ui.md) | iOS & iPadOS UI/UX specification and bilingual EN/ID Humanizer copy matrix |
| [`design/specs/desktop-ubuntu-ui.md`](design/specs/desktop-ubuntu-ui.md) | Ubuntu Linux desktop UI/UX, AppIndicator, D-Bus, and `GeoClue2` specification |
| [`design/specs/desktop-macos-ui.md`](design/specs/desktop-macos-ui.md) | macOS Apple HIG unified sidebar, Screen MenuBar, `NSStatusItem`, and Spaces widget specification |
| [`design/specs/desktop-windows-ui.md`](design/specs/desktop-windows-ui.md) | Windows Desktop UI/UX, WinRT Toast, Tray, and Map Picker specification |
| [`ROADMAP.md`](ROADMAP.md) & [`CHANGELOG.md`](CHANGELOG.md) | Release milestones, version history, and SHA-256 verification checksums |
| [`scripts/verify.sh`](scripts/verify.sh) | Ubuntu Linux end-to-end verification, Xvfb screenshot render, live D-Bus/audio/map test, `.deb` & `.AppImage` packager |
| [`scripts/verify-macos.sh`](scripts/verify-macos.sh) | macOS Swift helper compilation (`AdzanMacHelper.swift`), unit tests, UI renders, live alert checks, and `.dmg` packager |
| [`scripts/verify-ios.sh`](scripts/verify-ios.sh) | iOS pure-Swift isolation audit, `.caf` <= 29s / star JSON validation, SwiftPM tests, optional SwiftLint, and `xcodebuild test` |

---

## Verification & Build Status

Latest checks executed on `v2.4.0`:

```powershell
# KMP Cores, Shared, Desktop, and Android Unit Tests + Windows & Android Release Packaging (Windows host)
.\gradlew.bat :core-prayer:jvmTest :core-astronomy:jvmTest :shared:jvmTest :desktop:test :app:testDebugUnitTest :desktop:createDistributable :desktop:packageMsi :desktop:packageNsis :desktop:packagePortableZip :app:assembleRelease --no-daemon

# Pure-Swift iOS Domain XCTest Suite (Swift 6.4.2 on Windows / Swift 5.9+ on macOS)
swift test --package-path iosApp/Packages/AdzanNotifDomain
```

```bash
# Ubuntu Linux End-to-End Verification & Packaging (verified in WSL Ubuntu 22.04)
./scripts/verify.sh

# macOS Verification & .dmg Packaging (run on macOS with Xcode CLI Tools + JDK 21)
./scripts/verify-macos.sh --package

# iOS Xcode Simulator Build & XCTest Suite (run on macOS with Xcode 15/16+)
./scripts/verify-ios.sh
```

> **Host Caveat**: Release binaries for **Windows**, **Ubuntu Linux** (via WSL 22.04), and **Android** were compiled, tested, and hashed directly in this release environment. **macOS (`.dmg`)** and **iOS (`.ipa` / Simulator UI tests)** require a macOS Xcode runner and therefore ship cleanly source-tested via SwiftPM (`AdzanNotifDomain`) and headless Skiko (`--os=macos`) renders pending macOS CI/device execution.

---

## Privacy & Security

- **On-Device Prayer & Sky Calculations**: Prayer schedules, Qibla bearings, star positions, and Hijri dates compute locally with zero calls to external prayer APIs or analytics trackers.
- **Minimal Network Scope**:
  - **Android (`:app`)**: `AndroidManifest.xml` declares no `INTERNET` permission.
  - **iOS (`iosApp/`)**: Uses Apple CoreLocation and MapKit interactively when searching neighborhoods; offline fallback relies on persisted App Group snapshots and 98 bundled cities.
  - **Desktop (`:desktop`)**: Outbound HTTPS connects strictly to `tile.openstreetmap.org` and `nominatim.openstreetmap.org` during map pan/search, with LRU disk caching offline.
- **OS Location Storage**: Confirmed coordinates and preferences remain local (`UserDefaults(suiteName: "group.com.adzannotif.app")` on iOS; `%APPDATA%\AdzanNotif\state.json` on Windows; `$XDG_CONFIG_HOME/adzannotif/config.json` on Linux; `~/Library/Application Support/AdzanNotif/config.json` on macOS).

---

## Author & License

Created and maintained by **Adrian Syah Abidin** ([@Adrian463588](https://github.com/Adrian463588)).

Licensed under the [MIT License](LICENSE).
