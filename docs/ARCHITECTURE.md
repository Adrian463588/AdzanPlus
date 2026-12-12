# AdzanNotif System Architecture

AdzanNotif runs 100% locally across **Android** (`:app`), **Desktop Windows/macOS/Linux** (`:desktop`), and **iOS / iPadOS** (`iosApp/`) without external prayer-time APIs, cloud accounts, or remote push servers.

## 1. Repository Module Map

```text
core-prayer/       Pure KMP mathematical engine (Kemenag RI, MWL, Umm Al-Qura, Egyptian, Karachi, ISNA, MUIS, Custom, Qibla)
core-astronomy/    Pure KMP celestial engine (Sun, Moon, 500-star catalog, 40 constellations, Umm al-Qura Hijri, PhotoPhasePolicy)
shared/            KMP shared models, 98-city offline catalog, discrete event planner
app/               Android Jetpack Compose Material 3 app, AlarmManager, WorkManager, Glance widgets
desktop/           Compose Multiplatform Desktop app + Windows/macOS/Linux native helpers & packaging
iosApp/            Native SwiftUI & WidgetKit iOS/iPadOS 16.0+ app, pure-Swift AdzanNotifDomain SPM package, and Xcode project
```

## 2. iOS & iPadOS Architecture (`iosApp/`)

### Domain Layer (`iosApp/Packages/AdzanNotifDomain`)
- **Pure Foundation isolation**: Zero `UIKit`, `SwiftUI`, `WidgetKit`, `CoreLocation`, `MapKit`, `UserNotifications`, `AVFoundation`, or `BackgroundTasks` imports.
- **Prayer & Qibla (`Prayer/`)**: `PrayerModels.swift`, `AstronomicalMath.swift`, `QiblaCalculator.swift`, `PrayerScheduleCalculator` matching `:core-prayer` within ±1 minute across Kemenag RI, MWL, and global methods.
- **Astronomy (`Astronomy/`)**: `SunMath.swift`, `MoonMath.swift`, `PhotoPhasePolicy.swift`, `StarMath.swift`, `HijriCalendar.swift`, and `AstronomyEngine.swift`, plus bundled `star_catalog.json` (500 Hipparcos stars <= 4.5 mag) and `constellation_lines.json` (40 constellations).
- **Location & Offline Cache (`Location/`)**: `OfflineCityCatalog.swift` (98 Indonesian & global cities) and `OfflineTimezoneResolver.swift`.
- **Scheduling & App Group (`Scheduling/`, `Storage/`)**:
  - `DiscreteEventPlanner.swift` generates chronological Pre-Adhan reminders, exact Adhan triggers, and celestial alerts (Golden Hour, Blue Hour, Moonrise/Moonset, Full Moon, New Moon) with deterministic IDs.
  - `RollingNotificationPlanner.swift` caps scheduled requests strictly at `64` items (`UNUserNotificationCenter` limit), allocating priority slots across the upcoming multi-day window.
  - `AppGroupSnapshotStore.swift` shares `UserSettings`, `AlarmPreferences`, `PrayerSnapshot`, and Moon/Sun `CelestialSnapshot` JSON payloads via `UserDefaults(suiteName: "group.com.adzannotif.app")`.

### App & Extension Targets (`iosApp/AdzanNotif.xcodeproj`)
- **AdzanNotif (`com.adzannotif.app`)**:
  - `AdzanAppStore` (`ObservableObject` + `@MainActor`) coordinates Unidirectional Data Flow across `LocationService` (`CLLocationManager` + `CLGeocoder` + `MKLocalSearch`), `NotificationScheduler` (`UNUserNotificationCenter` actions: `Stop Adhan`, `Snooze 5 min`, `Open App`), `AdhanAudioService` (`AVAudioPlayer` + `UIDocumentPickerViewController`), and `BackgroundRefreshService` (`BGAppRefreshTask` `com.adzannotif.app.refresh` + `NSSystemTimeZoneDidChange`).
  - Adaptive navigation switches automatically between iPhone `TabView` (`Today`, `Schedule`, `Qibla`, `Observatory`, `Settings`) and iPad `NavigationSplitView`.
  - Observatory Canvas suite renders the 24-hour solar phase bar, parabolic Sun arc, dual-ellipse Canvas Moon orb, polar-projected 2D star chart with pinch-zoom/drag/time slider, and dual Gregorian/Hijri month grid.
- **AdzanNotifWidgets (`com.adzannotif.app.widgets`)**:
  - Reads snapshots from `group.com.adzannotif.app` (and recomputes directly via `AdzanNotifDomain` if the day rolled over or App Group storage is empty).
  - Uses `Text(targetDate, style: .timer)` for live battery-free countdowns across Home Screen (`systemSmall`, `systemMedium`, `systemLarge`) and Lock Screen (`accessoryCircular`, `accessoryRectangular`, `accessoryInline`) widgets.
- **Notification Audio Compliance**:
  - Local notification clips (`*_notif.caf` for Makkah, Madinah, Al-Aqsa, Egypt, Kuwait, Fajr + synthesized `chime_notif.caf`) are Mono 22,050 Hz Linear PCM `.caf` trimmed to 28.0s (`<= 29s`, within iOS's 30s `UNNotificationSound` cap). Full-length `.mp3` recordings remain bundled for foreground `AVAudioPlayer`.

## 3. Verification & Release Gates

| Target | Command | Scope |
|---|---|---|
| KMP shared cores | `./gradlew :core-prayer:jvmTest :core-astronomy:jvmTest :shared:jvmTest` | Pure Kotlin prayer, astronomy, city catalog, and planner unit tests |
| iOS Domain SPM | `swift test --package-path iosApp/Packages/AdzanNotifDomain` | Pure-Swift prayer parity (±1m), NOAA solar/lunar/Hijri accuracy, star projection, 64-notification rolling cap, App Group offline store |
| iOS App + Widgets (macOS) | `./scripts/verify-ios.sh` | Domain isolation lint, `.caf` <= 29s header audit, star catalog check, optional SwiftLint, and `xcodebuild test` across `AdzanNotif`, `AdzanNotifWidgets`, and `AdzanNotifTests` |
| Android | `./gradlew :app:lintDebug :app:assembleDebug` | Android Compose Material 3 app & Glance widgets |
| Desktop (macOS / Linux) | `./scripts/verify-macos.sh` / `./scripts/verify.sh` | Native helpers, tray/menu bar, audio/notification checks, `.dmg` / `.deb` / `.AppImage` |
