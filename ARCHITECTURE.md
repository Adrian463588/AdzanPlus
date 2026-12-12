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
  - macOS: `MacOsAndLinuxAdapters.kt` (`MacOsNotifier` via `osascript` + menu bar fallback, `MacOsAudioPlayer` via `afplay` + JVM audio fallback, `MacOsAutostart` `LaunchAgents` plist, `.dmg` packaging target).
  - Ubuntu Linux: `MacOsAndLinuxAdapters.kt` (`LinuxNotifier` via `notify-send` + tray fallback, `LinuxAudioPlayer` via JVM MP3/WAV + `paplay` fallback, `LinuxAutostart` XDG `.desktop`, `.deb` packaging target).
- `ui/`: `DesktopMainShell`, `TodayScreen`, `MonthlyScheduleScreen`, `QiblaScreen`, `ObservatoryScreen`, `StarMapScreen`, `HijriCalendarScreen`, `SettingsScreen`, `OfflineLocationDialog`, and `FloatingDesktopWidgetsHost` (`PrayerWidgetCard`, `MoonWidgetCard`, `SunWidgetCard`).

## 3. Time, Scheduling & Security Invariants
- All scheduled events store UTC epoch milliseconds, IANA `TimeZone` IDs, and deterministic idempotency keys (`date_kind_target_profileRevision`).
- Duplicate delivery is suppressed across overlapping reconciliations.
- After sleep or clock jumps, stale Adhan audio is suppressed when the event age exceeds the configured grace window (default 15 minutes), while logging a `MISSED` entry.
- Coordinates and local audio file paths are redacted from diagnostic logs.
- Zero external network calls or telemetry.
