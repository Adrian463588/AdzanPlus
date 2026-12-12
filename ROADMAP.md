# Roadmap — AdzanNotif v2 Desktop (Sprint 3)

## Delivery Sequence (Strict Sequential Gate)
1. **Phase 1 — Windows Desktop (First Priority)**
   - FigCraft UI/UX design tokens, screens, widgets, and visual export audit (`design/adzanotif-desktop.figcraft`).
   - Shared KMP domain expansion in `:shared` (`OfflineCityCatalog`, `PrayerScheduleCalculator`, `AstronomyCalculator`, `DiscreteEventPlanner`).
   - `:desktop` Compose Multiplatform shell with full menu/rail navigation, Humanizer-reviewed copy (EN/ID), Light/Dark/System themes, and Night Sky Observatory theme.
   - Full feature parity: Home + Schedule + Qibla + Observatory (Dashboard, Sun Detail, Moon Detail, 500-star Polar Star Map, Dual Hijri Calendar) + Settings.
   - Real Windows infrastructure: WinRT Toast notifications (pre-Adhan, exact Adhan, celestial alerts), local Adhan MP3 playback (`adhan_makkah`, `adhan_madinah`, `adhan_alaqsa`, `adhan_egypt`, `adhan_kuwait`, `adhan_fajr`, plus custom file picker), System Tray, 3 floating desktop widgets (Prayer, Moon, Sun) with multi-monitor bounds clamping and persistent geometry, Startup registration, and Win32 sleep/resume/time-change hooks.
   - Automated tests, lint/compile verification, live Windows Toast & audio & widget verification, and Windows packaged distributable (`createDistributable` + `packageMsi`).

2. **Phase 2 — macOS Desktop (Second Priority)**
   - `MacOsPlatformAdapter`: User notification bridge, `afplay`/JVM Adhan audio, `LaunchAgent` plist autostart, macOS menu bar & non-focus-stealing floating widget flags, `.dmg` packaging configuration.
   - Automated unit/contract tests for plist generation, notification escaping, and cross-OS parity.
   - Hardware validation gate documented for macOS runner/device.

3. **Phase 3 — Ubuntu Linux Desktop (Third Priority)**
   - `LinuxPlatformAdapter`: `notify-send` / D-Bus notifications, `paplay`/JVM Adhan audio, XDG autostart `.desktop` entry, `.deb` packaging configuration.
   - Unit tests and Ubuntu packaging configuration (`packageDeb`); live Linux GUI/D-Bus verification requires an Ubuntu desktop session with JDK and `libnotify-bin` installed.
