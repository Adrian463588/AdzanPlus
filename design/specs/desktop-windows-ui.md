# Desktop UI/UX Specification — AdzanNotif v2 (Windows-First)

## 1. Design Principles & Copy Standard (Humanizer Audited)
- **Calm, utilitarian clarity**: Show the next prayer and countdown first, then today's times. No marketing banners, no fake metrics, no stacked card-in-card clutter.
- **Natural copy**: Short, direct English and Indonesian labels without filler phrasing:
  - Navigation: `Today`, `Schedule`, `Qibla`, `Observatory`, `Hijri Calendar`, `Settings` (ID: `Hari Ini`, `Jadwal`, `Kiblat`, `Observatorium`, `Kalender Hijriah`, `Pengaturan`).
  - Tray menu: `Open AdzanNotif`, `Prayer Widget`, `Moon Widget`, `Sun Widget`, `Stop Adhan`, `Pause Alerts`, `Test Notification`, `Quit`.
  - Pre-Adhan toast: `"10 minutes until Maghrib"` / `"Maghrib is at 17:41 WIB in Yogyakarta."`
  - Adhan toast: `"Maghrib time — 17:41 WIB"` / `"Yogyakarta • Playing Adhan Makkah"` with actions `Stop Adhan` and `Snooze 10 min`.
  - Empty / Setup prompt: `"Choose a city or enter coordinates"` / `"Prayer times and sky charts are calculated offline on your device."`

## 2. Explicit UI States
- **Loading**: Centered progress indicator with muted label (`"Calculating today's times…"`).
- **Unavailable / Location Required**: Clear recovery card with two direct actions: `Choose City` (opens offline city search) and `Enter Coordinates`.
- **Error**: Inline message explaining what failed (e.g., invalid timezone ID, missing custom audio file) with direct retry or reset action.
- **Ready**: Populated timetable, live ticking countdown (only while window/widget is visible), and interactive observatory views.
- **Adhan Playing**: Persistent non-blocking playback bar at top of main window and inside floating widgets with `Stop Adhan` and `Snooze 10 min`.

## 3. Accessibility & Desktop Ergonomics
- Contrast ratio `>= 4.5:1` for body text and `>= 3:1` for large numerals and icons (verified across Light `#F6F9F7`, Dark `#0F1513`, and Observatory `#050A14`).
- Full keyboard navigation: `Ctrl+1..6` switches navigation rail destinations, `Ctrl+,` opens Settings, `Space` stops active Adhan playback, `Esc` closes dialogs/popovers.
- Minimum interactive control target height `36px` (desktop pointer) / `44px` for primary touch/click buttons, with visible `2dp` focus indicators.
- Multi-monitor widget bounds clamping: saved widget coordinates are checked against current screen bounds on startup and restored inside visible monitor space if a display is disconnected.
