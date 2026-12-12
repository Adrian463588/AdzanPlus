# Architecture — AdzanNotif v2 (Android, Desktop & KMP Shared)

## 1. Architectural Strategy
AdzanNotif v2 uses **Kotlin Multiplatform (KMP)** and **Clean Architecture** so astronomical and Islamic prayer calculations run locally on every platform with zero duplication and zero mandatory network access.

```text
+-------------------------------------------------------------------------+
|               Presentation & Platform Hosts                             |
|  :app (Android)                      :desktop (Windows -> macOS -> Linux)|
|  Compose + Glance + Hilt + Room      Compose Desktop + Tray + Widgets   |
|  AlarmManager + Media3               OS Notifiers + Audio + Power Hooks |
+-----------------------------------+-------------------------------------+
                                    |
                                    v
+-------------------------------------------------------------------------+
|               :shared (KMP Domain & Shared Contracts)                   |
|  SharedLocationInfo, OfflineCityCatalog, SharedUserSettings,            |
|  SharedAllAlarmSettings, PrayerScheduleCalculator, AstronomyCalculator, |
|  DiscreteEventPlanner, SharedRoute, Snapshots                           |
+-------------------+---------------------------------+-------------------+
                    |                                 |
                    v                                 v
+----------------------------------+  +-----------------------------------+
| :core-prayer (Pure KMP)          |  | :core-astronomy (Pure KMP)        |
| SolarCoordinates, PrayerTimes,   |  | SunMath, MoonMath, StarMath,      |
| CalculationMethod, Qibla, Dhuha  |  | HijriCalendar, PhotoPhasePolicy,  |
| (Zero android.* / UI imports)    |  | 500 stars + 40 constellations     |
+----------------------------------+  +-----------------------------------+
```

> Note on `docsPRD/AdzanNotif_Desktop_Sprint3_Harness`: That external starter scaffold used Tauri/Rust/SolidJS without astronomy, Qibla, or Linux parity. For AdzanNotif v2 Desktop, we chose Compose Multiplatform Desktop (`:desktop` + `:shared`) so 100% of `:core-prayer` and `:core-astronomy` runs natively with identical prayer, Qibla, Sun, Moon, Star Map, and Hijri results across Android, Windows, macOS, and Ubuntu.

## 2. Desktop Module Boundaries (`:desktop`)
- `data/`: `DesktopAppPreferences`, `WidgetGeometry`, `BoundsSanitizer`, `MissedAlertRecord`, `DiagnosticEntry`, and atomic JSON persistence via `DesktopPreferencesStore`.
- `application/`: `DesktopAppController` (UDF `StateFlow<DesktopUiState>`), `DiscreteAlertScheduler` (single next-wake timer without idle background polling).
- `platform/`:
  - Contracts & Factory: `DesktopPlatformPort.kt` (`DesktopNotifier`, `DesktopAudioPlayer`, `DesktopAutostart`, `DesktopSystemEventMonitor`, `DesktopPlatformFactory`), `DesktopTrayHost`, `JvmAudioPlayer` (JavaSound + JLayer MP3).
  - Windows: `WindowsPlatformAdapters.kt` (`WindowsToastNotifier` WinRT toast + Start Menu AUMID shortcut + tray fallback, `WindowsSystemEventMonitor` JNA Win32 `WM_POWERBROADCAST` & `WM_TIMECHANGE` listener, `WindowsAutostart` HKCU Run registry).
  - macOS: `desktop/src/main/kotlin/.../platform/macos/` (`MacOsNotifier`, `MacOsAudioPlayer`, `MacOsAutostart`, `MacOsSystemEventMonitor`, `MacOsLocationProvider`, `MacOsWindowIntegrator`, `MacOsHelperBridge`) + `desktop/src/main/macos/AdzanMacHelper.swift` (native `UNUserNotificationCenter` actions, `NSStatusItem` Menu Bar Extra, `NSWorkspace.didWakeNotification` / clock / timezone observers, `CLLocationManager`, `NSOpenPanel`), `app_icon.icns`, template Menu Bar icon, and `.dmg` / `.app` packaging.
  - Ubuntu Linux: `desktop/src/main/kotlin/.../platform/linux/` (`LinuxNotifier`, `LinuxAudioPlayer`, `LinuxAutostart`, `LinuxAppIndicatorBridge`, `LinuxSystemEventMonitor`, `LinuxLocationProvider`), `.deb` and `.AppImage` targets.
- `ui/`: `DesktopMainShell`, `TodayScreen`, `MonthlyScheduleScreen`, `QiblaScreen`, `ObservatoryScreen`, `StarMapScreen`, `HijriCalendarScreen`, `SettingsScreen`, `OfflineLocationDialog`, and `FloatingDesktopWidgetsHost` (`PrayerWidgetCard`, `MoonWidgetCard`, `SunWidgetCard`).

## 3. Time, Scheduling & Security Invariants
- All scheduled events store UTC epoch milliseconds, IANA `TimeZone` IDs, and deterministic idempotency keys (`date_kind_target_profileRevision`).
- Duplicate delivery is suppressed across overlapping reconciliations.
- After sleep or clock jumps, stale Adhan audio is suppressed when the event age exceeds the configured grace window (default 15 minutes), while logging a `MISSED` entry.
- Coordinates and local audio file paths are redacted from diagnostic logs.
- All prayer schedules, Qibla bearings, star projections, solar/lunar ephemerides, and Hijri dates run locally with zero external prayer APIs or telemetry.
- Desktop interactive map tiles and address geocoding scope outbound HTTPS strictly to `tile.openstreetmap.org` and `nominatim.openstreetmap.org` via `OsmTileRepository` and `NominatimGeocoder`; when offline, persisted coordinates, XDG/AppData disk-cached tiles, and the 98-city offline catalog keep all screens working.

## 4. Ubuntu Linux Platform Layer (`desktop/src/main/kotlin/.../platform/linux/`)
- **Notifications & Actions (`LinuxNotifier`)**: FreeDesktop D-Bus `org.freedesktop.Notifications` (`gdbus` + `notify-send` + tray fallback) with urgency levels (normal pre-Adhan/celestial, critical exact Adhan) and `Stop Adhan` / `Snooze 10 min` / `Dismiss` `ActionInvoked` handling.
- **Audio (`LinuxAudioPlayer`)**: Supports PulseAudio (`paplay`), PipeWire (`pw-play`), ALSA (`aplay`), and JavaSound (`JvmAudioPlayer`) with automatic MP3-to-WAV decoding and synthesized chime fallback when ALSA hardware lines are unavailable.
- **System Tray (`LinuxAppIndicatorBridge` / `LinuxAppIndicatorProcess`)**: Isolated child JVM hosting `libayatana-appindicator3` + GTK3 top-bar status label and menu so X11/Swing locks never collide with GTK main loop.
- **Location Services (`LinuxLocationProvider`)**: Queries `org.freedesktop.GeoClue2` D-Bus (and `org.freedesktop.portal.Location` fallback) via `python3-gi`, classifying `Success`, `PermissionDenied` (with `gnome-control-center location` launcher), `TimedOut`, and `Unavailable` states.
- **Resilience & XDG Persistence**: `LinuxSystemEventMonitor` watches systemd-logind `PrepareForSleep`, timezone shifts, and clock jumps; `LinuxAutostart` writes `~/.config/autostart/adzannotif.desktop` (`--minimized`); state and tile caches follow `$XDG_CONFIG_HOME/adzannotif/` and `$XDG_DATA_HOME/adzannotif/`.

## 5. macOS Platform Layer (`desktop/src/main/kotlin/.../platform/macos/` & `desktop/src/main/macos/AdzanMacHelper.swift`)
- **Notifications & Actions (`MacOsNotifier`)**: Uses `UNUserNotificationCenter` via `AdzanMacHelper` (`Stop Adhan` / `Snooze 5 min` / `Dismiss` actions, `timeSensitive` priority for Adhan alerts, authorization query & System Settings deep link), falling back to `osascript` banners and Menu Bar notifications outside a signed `.app` bundle.
- **Audio (`MacOsAudioPlayer`)**: Materializes bundled Adhan MP3s into `~/Library/Caches/AdzanNotif/` and plays MP3/M4A/WAV/AIFF via CoreAudio `afplay` (`-v` volume scaling), with `JvmAudioPlayer` fallback and native `NSOpenPanel` custom file selection.
- **Menu Bar Extra & Native Menus**: Uses `apple.laf.useScreenMenuBar` for native top macOS menus (`⌘1..⌘6`, `⌘,`, `⌘M`, `⌘W`, `⌘Q`), `MacOsWindowIntegrator` for traffic-light titlebar spacing and `CanJoinAllSpaces` floating widget levels, and `NSStatusItem` (`menubar_template@2x.png` / SF Symbol template icon) with live next-prayer countdown and quick controls.
- **Resilience & Standard Storage**: `MacOsSystemEventMonitor` subscribes to `NSWorkspace.didWakeNotification`, `NSSystemClockDidChange`, `NSSystemTimeZoneDidChange`, plus a 60s jump guard; `MacOsAutostart` writes `~/Library/LaunchAgents/com.adzannotif.desktop.plist` supporting `--minimized`; preferences reside in `~/Library/Application Support/AdzanNotif/config.json` with automatic migration from legacy `state.json`.

## 6. iOS & iPadOS Platform Layer (`iosApp/`)
- **Domain Module (`iosApp/Packages/AdzanNotifDomain`)**: Pure-Foundation SwiftPM library maintaining exact parity with `:core-prayer`, `:core-astronomy`, 98-city offline catalog, and deterministic event scheduling (`RollingNotificationPlanner` capping queued requests at 64 items). See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the full target and capability breakdown.
- **Native UI & Widgets (`iosApp/AdzanNotif` & `iosApp/AdzanNotifWidgets`)**: Adaptive SwiftUI `TabView` (iPhone) / `NavigationSplitView` (iPad) views paired with WidgetKit Home Screen & Lock Screen timelines sharing `group.com.adzannotif.app`, bundled `<= 29s` `.caf` notification clips, `AVAudioPlayer` playback, `BGAppRefreshTask`, and `CLLocationManager` + `MapKit` coordinate selection.
