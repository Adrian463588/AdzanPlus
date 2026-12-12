# Changelog

All notable changes to AdzanPlus / AdzanNotif are documented in this file.

## [2.3.0] - 2026-12-12

### Added
- **AdzanNotif Desktop for Windows (`:desktop`)**: Compose Multiplatform Windows application reusing `:core-prayer`, `:core-astronomy`, and `:shared`, packaged as a standalone `.exe`, WiX `.msi`, and NSIS setup bundle (`AdzanNotif Desktop-2.3.0-setup.exe`).
- **Interactive OpenStreetMap Location & GPS Picker**:
  - `LocationPickerDialog` (`desktop/ui/LocationPickerDialog.kt`) with Light and Dark (`invert + 180° hue-rotate`) map rendering, pan, scroll/button zoom (`z = 3..18`), click-to-drop pin, and draggable marker.
  - `NominatimGeocoder` and `SlippyMapMath` (`desktop/data/LocationGeocodingService.kt`) with `450 ms` search debounce, throttled requests (`>= 1,100 ms`), `User-Agent` identification, neighborhood/sub-district granularity (for example, `Terban, Gondokusuman, Kota Yogyakarta`), and offline timezone inference (`OfflineTimezoneResolver`).
  - `OsmTileRepository` (`desktop/data/OsmTileRepository.kt`) with memory LRU and local disk PNG caching plus offline graticule fallback.
  - `WindowsLocationProvider` (`desktop/platform/WindowsPlatformAdapters.kt`) using WinRT `Windows.Devices.Geolocation.Geolocator` (`Use My Location`) with permission-denied guidance, `ms-settings:privacy-location` launcher, timeout, and unavailable states.
  - Full real-time sync on location confirmation via `DesktopAppController.saveMapLocation(...)`: recalculates daily/30-day schedules, Qibla, and Observatory data, reconciles Windows notifications, and updates Main Dashboard, System Tray, and Floating Widgets.
- **Desktop Menu & Verification Harness**: Added native top `MenuBar` (`File`, `Navigate`, `Widgets`, `Alerts`) in `Main.kt`, plus `--verify-live`, `--verify-location-online`, and `--render-screenshots=` automation checks in `DesktopVerificationRunner.kt`.
- **Documentation**: Added verified Windows Desktop screenshots under `docs/screenshots/desktop/` and updated `README.md` with desktop features and Windows build/packaging commands.

### Fixed
- **Windows Double-Click Launch & Single-Instance Restore**: Configured `skiko.renderApi=SOFTWARE` on Windows to prevent hybrid-GPU Direct3D startup stalls, moved Start Menu shortcut AUMID registration onto a background daemon thread, installed `%APPDATA%\AdzanNotif\startup_error.log` diagnostics, and added `windowFocusRequestNonce` + AWT `toFront()`/`requestFocus()` with IPC `"OK\n"` ACK so double-clicking `AdzanNotif Desktop.exe` restores minimized or tray-hidden windows reliably.
- **Multi-Resolution Application Icon & HTTPS TLS in `jpackage`**: Added 6-resolution `app_icon.ico` (`16×16` to `256×256`) and PNG variants wired into the `.exe`, taskbar, tray, and NSIS installer; added `java.net.http` and `jdk.crypto.ec` modules to `nativeDistributions.modules`.
- **Widget & Header Label Overflow**: Truncated long sub-district labels gracefully in the utility header chip and floating Prayer widget header bar.

## [2.2.1] - 2026-10-08

### Added
- Offline city picker directly from Home on location errors.
- Solar-elevation Dhuha calculation (`+4.5°`) with decoupled Fajr/Dhuha pre-reminders.
- Hardware button quick-dismissal for active adhan alarms and R8 release hardening (`versionCode 5`).
