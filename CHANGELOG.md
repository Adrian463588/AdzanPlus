# Changelog

All notable changes to AdzanPlus / AdzanNotif are documented in this file.

Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/).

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
