# Changelog

All notable changes to AdzanPlus / AdzanNotif are documented in this file.

Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/).

## [2.4.0] - 2026-12-12

### Highlights
- **Native iOS & iPadOS App (`iosApp/`)**: Added a full SwiftUI and WidgetKit edition (`iOS 16.0+`) powered by a pure-Foundation SwiftPM engine (`AdzanNotifDomain`) with exact mathematical parity to `:core-prayer` and `:core-astronomy`, CoreLocation + MapKit sub-district picking, rolling 64-slot `UNUserNotificationCenter` scheduling, `<= 28s` Linear PCM `.caf` notification clips, Home Screen & Lock Screen widgets, and the full 500-star Celestial Observatory.
- **Ubuntu Linux Desktop Edition**: Added FreeDesktop D-Bus urgent notifications, Ayatana `AppIndicator3` top-bar integration, `GeoClue2` / XDG Portal GPS lookup, PipeWire/PulseAudio/ALSA audio playback, headless Xvfb verification (`scripts/verify.sh`), and verified `.deb` + `.AppImage` packages.
- **macOS Desktop Platform Integration**: Added `AdzanMacHelper.swift` (`UNUserNotificationCenter`, monochrome `NSStatusItem` Menu Bar Extra, `CLLocationManager`, `afplay`, `LaunchAgent` `--minimized`, wake/clock observers), unified screen MenuBar (`Cmd+1..6`), Spaces-compatible desktop widgets, and `scripts/verify-macos.sh`.
- **Unified `v2.4.0` Release**: Synchronized version `2.4.0` across Android (`versionCode 9`), Windows, Ubuntu Linux, macOS, and iOS Xcode targets, with SHA-256 verified release installers for Windows, Ubuntu, and Android.

### Added
- **iOS & iPadOS (`iosApp/`)**:
  - Created pure-Swift `AdzanNotifDomain` package (`Prayer/`, `Astronomy/`, `Location/`, `Scheduling/`, `Storage/`) with 98 embedded cities, Umm al-Qura Hijri conversion (1356–1500 AH), 500-star / 40-constellation catalog, `RollingNotificationPlanner` (enforcing iOS's 64-pending-notification limit), and `AppGroupSnapshotStore` (`group.com.adzannotif.app`).
  - Built adaptive iPhone `TabView` / iPad `NavigationSplitView` screens: Home, 30-day Schedule (+ `ShareLink`), Qibla Compass (`CLHeading` + alignment haptics), Settings (+ custom audio `UIDocumentPickerViewController` + Light/Dark/System themes), `LocationPickerSheet` (`CLLocationManager` + `CLGeocoder` + `MKLocalSearch`), and Observatory (Dashboard + 24h bar, Sun Arc Canvas, dual-ellipse Moon Canvas + 30d cycle, zoom/pan Polar Star Map + 24h slider, Dual Hijri Calendar).
  - Implemented `AdzanNotifWidgets` (`Prayer` Home Small/Medium/Large + Lock Screen Circular/Rectangular/Inline, `Moon` Small/Medium Canvas orb, `Sun` Small/Medium) using battery-free `Text(_:style:.timer)` countdowns.
  - Bundled 7 Linear PCM notification `.caf` clips (`<= 28.00s` @ `22050Hz`) alongside 6 full `.mp3` Adhan recordings and `BGAppRefreshTask` replenishment (`scripts/verify-ios.sh`).
- **Ubuntu Linux (`desktop/platform/linux/`)**:
  - Added `LinuxNotifier` (`gdbus` / `notify-send` with urgency levels and `Stop Adhan` / `Snooze 10 min` / `Dismiss` actions), `LinuxAppIndicatorBridge`, `LinuxLocationProvider` (`org.freedesktop.GeoClue2` + `org.freedesktop.portal.Location`), `LinuxAudioPlayer` (`pw-play`/`paplay`/`aplay` + `JvmAudioPlayer`), systemd sleep monitor, and XDG autostart.
  - Packaged `adzanotif-desktop_2.4.0_amd64.deb` and `adzanotif-desktop-2.4.0-x86_64.AppImage` validated in headless Xvfb + `dbus-run-session` (`scripts/verify.sh`).
- **macOS (`desktop/platform/macos/` & `desktop/src/main/macos/AdzanMacHelper.swift`)**:
  - Added `MacOsNotifier`, `MacOsAudioPlayer` (`afplay` + `NSOpenPanel`), `MacOsLocationProvider` (`CLLocationManager`), `MacOsAutostart` (`LaunchAgent`), `MacOsSystemEventMonitor`, `MacOsWindowIntegrator`, native Screen MenuBar (`apple.laf.useScreenMenuBar`), monochrome Menu Bar icons, `.icns` icon, and `scripts/verify-macos.sh`.
- **Windows / Shared (`:shared`, `:core-astronomy`, `:desktop`)**:
  - Extended `:core-astronomy` and `:shared` with cross-timezone civil `SunMath` / `MoonState` accuracy fixes, shared calculators, and multi-platform platform badges/shortcuts.

### Changed
- Bumped version manifests consistently to `2.4.0` (`desktop/build.gradle.kts`, `app/build.gradle.kts` `versionCode = 9`, `desktop/packaging/windows/installer.nsi`, `desktop/packaging/linux/adzanotif-desktop.desktop`, `LocationGeocodingService.USER_AGENT`, `scripts/verify.sh`, and `iosApp` `MARKETING_VERSION = 2.4.0`).

### Fixed
- Eliminated hardcoded `2.3.1`/`2.3.2` fallback versions inside `scripts/verify.sh` so `.deb` and `.AppImage` builds dynamically follow `packageVersion`.
- Fixed iOS `UIDocumentPickerViewController` `UTType` list and removed conflicting `INFOPLIST_KEY_CFBundleDisplayName` in `AdzanNotif.xcodeproj`.
- Resolved astronomy daylight-saving & civil timezone boundary edge cases in `AstronomyEngine.kt` and `MoonState.kt`.

### Documentation & Installers
- Upgraded root `README.md` with release badges, top multi-platform installer table, parity matrix, curated screenshots across `docs/screenshots/`, and verified documentation index.
- Added [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), updated [iosApp/README.md](iosApp/README.md) and [ARCHITECTURE.md](ARCHITECTURE.md), and logged verification/tooling updates in `SKILLS_LOCK.md`.

### Release Verification Checksums (SHA-256 — `v2.4.0`)
- `AdzanNotif-Desktop-2.4.0-setup.exe` (Windows NSIS Installer, 95.42 MB): `54E3FFADE26C086DC57048E655B44CB61B17C1192A46F61048E42783E2AB9216`
- `AdzanNotif-Desktop-2.4.0-win64-portable.zip` (Windows Portable ZIP, 108.73 MB): `49E42498FF54CC61C5A4A685B8E64FECB92233572C50B969C0BE4012B35A7DA9`
- `AdzanNotif-Desktop-2.4.0.msi` (Windows MSI Package, 110.09 MB): `54DC83931EEF7BF187C104CF21A3B6A427DBFEFBA31950A31CA15602FC0709A3`
- `adzanotif-desktop_2.4.0_amd64.deb` (Ubuntu/Debian `amd64`, 101.71 MB): `1BFE7C8C7E0C52D27F9B2E00616552F10ADE94849F444EB5C332694383B266E8`
- `adzanotif-desktop-2.4.0-x86_64.AppImage` (Linux x86_64 AppImage, 110.73 MB): `A856985D19244844EBC4BD985C9791B4ACBEA8D783EAD00B0D5BCE9D2541AE18`
- `AdzanPlus-2.4.0-android-release.apk` (Android APK, debug-key signed, 17.89 MB): `772973CDF5620605762A36D1E191514BB6AEDE4AF3057DC124CDD311BD7DD04E`

## [2.3.2] - 2026-12-12

### Fixed
- **Windows Start Menu Icon & Missing `.cfg` Launch Error**:
  - Updated `WindowsToastNotifier` and added `WindowsShortcutPolicy` (`desktop/platform/WindowsPlatformAdapters.kt`) so Windows Start Menu registration extracts `app_icon.ico`, sets explicit `WorkingDirectory` and `.ico` `IconLocation`, deletes duplicate legacy top-level `Programs\AdzanNotif Desktop.lnk` entries, preserves the NSIS-installed Start Menu shortcut (`Programs\AdzanNotif\AdzanNotif Desktop.lnk`) during Gradle/build-tree verification runs, and broadcasts `SHChangeNotify(SHCNE_ASSOCCHANGED)` so Windows refreshes shortcut icons immediately.
  - Updated NSIS installer (`desktop/packaging/windows/installer.nsi`) to close any background `AdzanNotif Desktop.exe` tray process before replacing `app/` and `runtime/`, guard `.onInit` against stale `InstallDir` registry paths inside `\build\compose\` or the repository root, install `AdzanNotif Desktop.ico` explicitly into `$INSTDIR`, bind Desktop/Start Menu shortcuts and `DisplayIcon` to `$INSTDIR\AdzanNotif Desktop.ico`, and notify Explorer via `SHChangeNotify`.

### Changed
- **Release & Version Alignment**: Synchronized version `2.3.2` across `app/build.gradle.kts` (`versionCode = 8`), `desktop/build.gradle.kts`, `desktop/packaging/windows/installer.nsi`, `LocationGeocodingService.USER_AGENT`, and `README.md`.

### Windows Release Verification Checksums (SHA-256)
- `AdzanNotif-Desktop-2.3.2-setup.exe`: `9DF9257AA5BF7DE721E16975B2FC7D3AB8BC6E67DCD134457054FF752A786618`
- `AdzanNotif-Desktop-2.3.2-win64-portable.zip`: `EB67B381FE1ABD720EC6792C931F530C3B918A31D2CA5BA62A403BAF4D792339`
- `AdzanNotif Desktop.exe` (launcher): `FCFB7E3F18D45EC4CBE479D2FFB9EFE0AC2B66A88086A17634A798837F259D1A`
- `AdzanNotif Desktop-2.3.2.msi`: `74B0896F674BA49F62F39C2D3EBC372A679CE97FDE74A04BC2B7B797F2F62F58`

## [2.3.1] - 2026-12-12

### Added
- **Portable Windows Bundle (`packagePortableZip`)**: Added Gradle `Zip` packaging task producing `AdzanNotif-Desktop-2.3.1-win64-portable.zip` with the complete self-contained `AdzanNotif Desktop.exe`, `app/`, and JRE 21 `runtime/` directories alongside the NSIS setup installer `AdzanNotif-Desktop-2.3.1-setup.exe`.
- **Cross-OS Desktop Location Parity**: Added `LinuxLocationProvider` (GeoClue2 / XDG Desktop Portal) in `LinuxPlatformAdapter.kt` and OS-aware location tags in `LocationPickerDialog.kt`.

### Changed
- **Release & Version Alignment**: Synchronized version `2.3.1` across `app/build.gradle.kts` (`versionCode = 7`), `desktop/build.gradle.kts`, `desktop/packaging/windows/installer.nsi`, and Nominatim `User-Agent` metadata.
- **Accurate Desktop Status Labels**: Updated sidebar and top menu strip labels (`DesktopMainShell.kt`) from `"Offline"` to `"Local Engine"` / `"Mesin Lokal"` to accurately reflect online-first OSM map/GPS support paired with local astronomical computation.
- **URL-Safe Installer Naming**: Standardized the NSIS installer output filename to `AdzanNotif-Desktop-2.3.1-setup.exe` for clean GitHub Release download URLs.

### Documentation
- **Project-Manager-Grade `README.md`**: Added prominent **Download for Windows** table comparing Recommended NSIS Installer vs. Portable ZIP bundle, Windows 10/11 system requirements, SmartScreen guidance, SHA-256 verification steps, repository doc index (`PRD.md`, `ARCHITECTURE.md`, `DESIGN.md`, `ROADMAP.md`), and refreshed Windows desktop menu & map screenshots in `docs/screenshots/desktop/`.

### Windows Release Verification Checksums (SHA-256)
- `AdzanNotif-Desktop-2.3.1-setup.exe`: `4F1E638879018AA3F8648972298B91514B76381BBA8EB8A21E2C983D1400DDB1`
- `AdzanNotif-Desktop-2.3.1-win64-portable.zip`: `EF1CE32606D696DBAC04A650A192AA0500CE95B1B783E8E7369045F4F4C941F6`
- `AdzanNotif Desktop.exe` (launcher): `FA0541768B68B38411BD0361D0F34643558D07ECECD072E6DF6AD31B39203A92`
- `AdzanNotif Desktop-2.3.1.msi`: `D5E6DAD89A26EF1BBC83E31AC3F8319FACB055AA76C869F5FDD5FE2B1B06772B`

## [2.3.0] - 2026-12-12

### Added
- **AdzanNotif Desktop for Windows (`:desktop`)**: Compose Multiplatform Windows application reusing `:core-prayer`, `:core-astronomy`, and `:shared`, packaged as a standalone `.exe`, WiX `.msi`, and NSIS setup bundle.
- **Interactive OpenStreetMap Location & GPS Picker**:
  - `LocationPickerDialog` (`desktop/ui/LocationPickerDialog.kt`) with Light and Dark (`invert + 180° hue-rotate`) map rendering, pan, scroll/button zoom (`z = 3..18`), click-to-drop pin, and draggable marker.
  - `NominatimGeocoder` and `SlippyMapMath` (`desktop/data/LocationGeocodingService.kt`) with `450 ms` search debounce, throttled requests (`>= 1,100 ms`), `User-Agent` identification, neighborhood/sub-district granularity (for example, `Terban, Gondokusuman, Kota Yogyakarta`), and offline timezone inference (`OfflineTimezoneResolver`).
  - `OsmTileRepository` (`desktop/data/OsmTileRepository.kt`) with memory LRU and local disk PNG caching plus offline graticule fallback.
  - `WindowsLocationProvider` (`desktop/platform/WindowsPlatformAdapters.kt`) using WinRT `Windows.Devices.Geolocation.Geolocator` (`Use My Location`) with permission-denied guidance, `ms-settings:privacy-location` launcher, timeout, and unavailable states.
  - Full real-time sync on location confirmation via `DesktopAppController.saveMapLocation(...)`: recalculates daily/30-day schedules, Qibla, and Observatory data, reconciles Windows notifications, and updates Main Dashboard, System Tray, and Floating Widgets.
- **Desktop Menu & Verification Harness**: Added native top `MenuBar` (`File`, `Navigate`, `Widgets`, `Alerts`) in `Main.kt`, plus `--verify-live`, `--verify-location-online`, and `--render-screenshots=` checks in `DesktopVerificationRunner.kt`.

### Fixed
- **Windows Double-Click Launch & Single-Instance Restore**: Configured `skiko.renderApi=SOFTWARE` on Windows to prevent hybrid-GPU Direct3D startup stalls, moved Start Menu shortcut AUMID registration onto a background daemon thread, installed `%APPDATA%\AdzanNotif\startup_error.log` diagnostics, and added `windowFocusRequestNonce` + AWT `toFront()`/`requestFocus()` with IPC `"OK\n"` ACK so double-clicking `AdzanNotif Desktop.exe` restores minimized or tray-hidden windows reliably.
- **Multi-Resolution Application Icon & HTTPS TLS in `jpackage`**: Added 6-resolution `app_icon.ico` (`16×16` to `256×256`) and PNG variants wired into the `.exe`, taskbar, tray, and NSIS installer; added `java.net.http` and `jdk.crypto.ec` modules to `nativeDistributions.modules`.
- **Widget & Header Label Overflow**: Truncated long sub-district labels gracefully in the utility header chip and floating Prayer widget header bar.

## [2.2.1] - 2026-10-08

### Added
- Offline city picker directly from Home on location errors.
- Solar-elevation Dhuha calculation (`+4.5°`) with decoupled Fajr/Dhuha pre-reminders.
- Hardware button quick-dismissal for active adhan alarms and R8 release hardening (`versionCode 5`).
