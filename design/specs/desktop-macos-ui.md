# macOS Desktop UI/UX Specification — AdzanNotif v2

## 1. Art Direction, Apple HIG Alignment & Copy Standard (Humanizer Audited)
- **Visual Identity**: Pairs Modern Islamic Elegance (`#006C4C` Deep Emerald / `#7A5900` Warm Gold on `#F6F9F7` in Light; `#88D6B7` Sage / `#FAC248` Gold on `#0F1513` in Dark) with the Night Sky Observatory palette (`#050A14` / `#0B1525` / `#111D30` / `#FAC248` / `#FF9A3C` / `#FFB347` / `#5B8FD4`).
- **Idiomatic macOS Ergonomics (Apple HIG)**:
  - **Native macOS Application Menu Bar (`apple.laf.useScreenMenuBar`)**:
    - `AdzanNotif`: `About AdzanNotif`, `Settings…` (`⌘,`), `Hide to Menu Bar` (`⌘W`), `Quit AdzanNotif` (`⌘Q`)
    - `View`: `Today` (`⌘1`), `Schedule` (`⌘2`), `Qibla` (`⌘3`), `Observatory` (`⌘4`), `Hijri Calendar` (`⌘5`), `Settings` (`⌘6`), `Choose City or Coordinates…`, `Appearance` (`System` / `Light` / `Dark`), `Language` (`English` / `Bahasa Indonesia`)
    - `Observatory`: `Overview`, `Sun & Twilight Arc`, `Moon & 30-Day Cycle`, `2D Polar Star Map`, `Hijri Calendar`
    - `Widgets`: `Prayer Schedule Widget`, `Compact Prayer Mode`, `Moon Phase Widget`, `Solar Tracker Widget`, `Reset Widget Positions`
    - `Audio`: `Mute Adhan Audio`, `Stop Active Audio` (`Esc`), `Send Test Notification`, `Audio & Alert Settings…`
    - `Window`: `Minimize` (`⌘M`), `Close to Menu Bar` (`⌘W`), `Show Main Window`
  - **Unified macOS Sidebar & Traffic-Light Clearance**:
    - When `apple.awt.fullWindowContent` and `apple.awt.transparentTitleBar` are enabled on macOS, the `236px` left sidebar includes a `32px` top inset so the native macOS traffic lights (`Close`, `Minimize`, `Zoom`) sit cleanly above `AdzanNotif` with zero overlap, paired with a draggable window header (`WindowDraggableArea`).
    - Keyboard hints use macOS symbols (`⌘1`..`⌘6`, `⌘,`, `⌘W`, `⌘M`, `⌘Q`, `Esc`).
    - No redundant Windows-style menu strip inside the macOS window when the native macOS screen menu bar is active.
  - **macOS Menu Bar Extra (Top-Right `NSStatusItem`)**:
    - Monochrome template crescent/mosque glyph (`isTemplate = true`, automatically adapting to macOS Light/Dark menu bar and wallpaper vibrancy) plus live countdown title (e.g., `Maghrib 17:47 • -02:49`).
    - Structured menu:
      - Status summary (`Yogyakarta • Maghrib 17:47 (-02:49)`)
      - `Today's Schedule` submenu (`Imsak` through `Isya`)
      - `Open Main Window` / `Open Astronomy Observatory`
      - `Desktop Widgets` submenu (`Prayer Widget`, `Compact Mode`, `Moon Widget`, `Sun Widget`, `Reset Positions`)
      - `Mute Adhan Audio` / `Stop Active Adhan` / `Pause Alerts` / `Send Test Notification`
      - `Settings… (⌘,)` / `Quit AdzanNotif (⌘Q)`

## 2. Natural Copy (Zero AI-isms, Zero Promotional Clutter)
- **Navigation**: `Today`, `Schedule`, `Qibla`, `Observatory`, `Hijri Calendar`, `Settings` (ID: `Hari Ini`, `Jadwal`, `Kiblat`, `Observatorium`, `Kalender Hijriah`, `Pengaturan`).
- **Pre-Adhan macOS Notification**: `"10 minutes until Fajr (Subuh)"` / `"Subuh is at 04:08 WIB in Yogyakarta."`
- **Exact Adhan macOS Notification (`timeSensitive`)**: `"Maghrib time — 17:47 WIB"` / `"Yogyakarta • Adhan Makkah"` with interactive actions `Stop Adhan`, `Snooze 5 min`, `Dismiss`.
- **Celestial Notification**: `"Evening Golden Hour at 17:19"` / `"Yogyakarta • Sky event at 17:19"`.
- **Notification Permission & Focus Mode Guidance**:
  - Granted: `"Notifications allowed in macOS Notification Center"`
  - Not determined: `"Allow notifications so pre-Adhan reminders and Adhan banners appear on time."` + `Allow Notifications`
  - Denied / Restricted: `"Notifications are turned off in System Settings. Focus mode may also hold banners until dismissed."` + `Open System Settings`
- **Empty / Recovery Copy**: `"Choose a city or enter coordinates"` / `"Prayer times, Qibla bearing, and sky charts run offline on your Mac."`

## 3. Explicit UI States & Accessibility
- **States Covered**: `Loading` (`"Calculating today's schedule…"`), `Empty / Location Required` (`Browse 96 Offline Cities`, `Open Settings`), `Error` (redacted local message + retry/reset), `Ready` (live countdown only when visible, zero idle polling), and `Adhan Playing` (persistent non-blocking bar with `Snooze 5m` / `Stop`).
- **macOS Desktop Widgets & Spaces**:
  - Frameless, transparent rounded (`16px`) desktop cards (`Prayer` Compact/Detailed, `Moon`, `Sun`), configured to stay out of the Dock/`Cmd+Tab` switcher, float cleanly or pin to Desktop across Spaces, preserve coordinates across external display disconnect/reconnect via `BoundsSanitizer`, and provide right-click context actions (`Compact / Detailed`, `Float Above Windows`, `Opacity 100% / 85% / 70%`, `Lock Position`, `Hide Widget`).
- **Accessibility**: Contrast `>= 4.5:1` for body text and `>= 3:1` for large displays across Light, Dark, and Night Sky `#050A14`; minimum interactive targets `>= 36px` (toolbar/sidebar) and `>= 44px` (primary buttons); full keyboard navigation (`Tab` / `⌘1..6` / `⌘,` / `Esc`); respects `prefers-reduced-motion` / macOS Reduce Motion.
