# iOS & iPadOS UI/UX Specification — AdzanNotif

## 1. Art Direction & Apple HIG Alignment
- **Visual System**:
  - **Prayer Views (Light & Dark)**: Modern Islamic Elegance palette from `design/tokens.json` (`#006C4C` Deep Emerald / `#7A5900` Warm Gold on `#F6F9F7` in Light; `#88D6B7` Sage / `#FAC248` Gold on `#0F1513` in Dark). Uses Apple grouped inset surfaces, tabular numerals (`.monospacedDigit()`), and Dynamic Type.
  - **Astronomy Observatory (Always Night Sky)**: `#050A14` deep sky background, `#0B1525` mid-night, `#111D30` panel surface, `#F0F4FF` star white, `#FAC248` moon gold, `#FF9A3C` solar amber, `#FFB347` golden hour, `#5B8FD4` blue hour, `#7CA5E0` civil twilight, `#4E74A8` constellation lines, `#2A4A2A` horizon ring.
  - **Anti-Slop Gate**: No neon glows, no purple-on-dark gradients, no decorative uppercase eyebrow spam, no filler marketing copy, and no fake/hardcoded prayer or astronomy metrics.
- **Navigation Architecture**:
  - **iPhone (Compact Width)**: Bottom `TabView` with 5 clear destinations (`Today`, `Schedule`, `Qibla`, `Observatory`, `Settings`), paired with a compact header location chip (opens `LocationPickerSheet`) and a contextual top-right `Menu` (`Refresh GPS`, `Choose Location…`, `Test Notification & Audio`, `Appearance`, `Language`).
  - **iPad (Regular Width)**: `NavigationSplitView` sidebar (`Today`, `Schedule`, `Qibla`, `Observatory`, `Hijri Calendar`, `Settings`) with active location footer and multi-column detail cards.
- **Accessibility & Ergonomics**:
  - Contrast >= 4.5:1 for body text and >= 3:1 for large display timers across Light, Dark, and Night Sky `#050A14`.
  - Minimum interactive target `44x44 pt` across all buttons, tab items, toggles, and calendar cells.
  - Full VoiceOver labels/hints, Dynamic Type scaling, subtle `UIImpactFeedbackGenerator` haptics (including Qibla alignment), and `accessibilityReduceMotion` cross-fade fallbacks.

## 2. Humanizer-Audited Copy (English & Indonesian)
- **Navigation**: `Today`, `Schedule`, `Qibla`, `Observatory`, `Settings` (ID: `Hari Ini`, `Jadwal`, `Kiblat`, `Observatorium`, `Pengaturan`).
- **Hero & Countdown**: `"Next Prayer"` / `"Maghrib at 17:47 WIB"` / `"Pre-reminder at 17:37 • Adhan Makkah"` (ID: `"Sholat Berikutnya"` / `"Maghrib pukul 17:47 WIB"`).
- **Pre-Adhan Notification**: `"10 minutes until Fajr (Subuh)"` / `"Subuh is at 04:08 WIB in Terban, Yogyakarta."`
- **Exact Adhan Notification (`timeSensitive`)**: `"Maghrib — 17:47 WIB"` / `"Terban, Yogyakarta • Adhan Makkah"` with actions `Stop Adhan`, `Snooze 5 min`, `Open App`.
- **Celestial Notification**: `"Evening Golden Hour at 17:19"` / `"Terban, Yogyakarta • Sun altitude 6°"`.
- **Empty / Recovery States**:
  - Location missing: `"Choose your location"` / `"Use GPS, pick a neighborhood on the map, or browse 98 offline cities. Prayer and sky calculations run locally."`
  - GPS denied: `"Location access is turned off"` / `"Allow location access in Settings or select your neighborhood manually on the map."` + `Open Settings` / `Browse Offline Cities`.
  - Notification permission off: `"Notifications are turned off"` / `"Turn on notifications in iOS Settings so prayer reminders appear on time."`

## 3. UI States Matrix
- **Loading**: Inline progress indicator (`"Updating schedule…"`).
- **Empty / Location Required**: Direct recovery CTA (`Choose Location`) with offline catalog + MapKit search.
- **Error**: Actionable inline banner with `Retry` / `Open Settings` / `Offline Cities`.
- **Ready**: Real calculated 8-event daily schedule, live countdown (`Text(date, style: .timer)` / timeline), Qibla bearing, and Observatory canvas views.
- **Adhan Playing**: Persistent non-blocking banner at top of view with `Stop Adhan` and `Snooze 5 min`.

## 4. FigCraft Source & Exports
- Editable source: `design/adzanotif-ios.figcraft`
- Command script: `design/scripts/build_ios_ui.json`
- Exported QA renders: `design/exports/ios/*.png`
