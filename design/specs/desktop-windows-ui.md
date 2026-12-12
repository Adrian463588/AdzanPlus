# Desktop UI/UX Specification — AdzanNotif v2 (Windows-First)

## 1. Design Principles & Copy Standard (Humanizer Audited)
- **Calm, utilitarian clarity**: Show the next prayer and countdown first, then today's times. No marketing banners, no fake metrics, no stacked card-in-card clutter.
- **Natural copy**: Short, direct English and Indonesian labels without filler phrasing:
  - Navigation: `Today`, `Schedule`, `Qibla`, `Observatory`, `Hijri Calendar`, `Settings` (ID: `Hari Ini`, `Jadwal`, `Kiblat`, `Observatorium`, `Kalender Hijriah`, `Pengaturan`).
  - Tray menu: `Open AdzanNotif`, `Prayer Widget`, `Moon Widget`, `Sun Widget`, `Stop Adhan`, `Pause Alerts`, `Test Notification`, `Quit`.
  - Pre-Adhan toast: `"10 minutes until Maghrib"` / `"Maghrib is at 17:41 WIB in Yogyakarta."`
  - Adhan toast: `"Maghrib time — 17:41 WIB"` / `"Yogyakarta • Playing Adhan Makkah"` with actions `Stop Adhan` and `Snooze 10 min`.
  - Empty / Setup prompt: `"Choose a location"` / `"Pick your neighborhood on the map, use Windows location, or choose an offline city."`

## 2. Explicit UI States
- **Loading**: Centered progress indicator with muted label (`"Calculating today's times…"`).
- **Unavailable / Location Required**: Clear recovery card with direct actions: `Choose Location` (opens online-first map & offline picker) and `Settings`.
- **Error**: Inline message explaining what failed (e.g., invalid timezone ID, missing custom audio file, GPS access turned off in Windows Settings) with direct retry, Windows Location Settings shortcut, or reset action.
- **Ready**: Populated timetable, live ticking countdown (only while window/widget is visible), and interactive observatory views.
- **Adhan Playing**: Persistent non-blocking playback bar at top of main window and inside floating widgets with `Stop Adhan` and `Snooze 10 min`.

## 2A. Interactive Location & Map Picker (Online-First + Offline Fallback)
- **Header & Modes**: `Choose Location` with segmented switcher (`Map & GPS` default, `Offline Cities`, `Manual`). Shows subtle connection pill (`Online Map` vs `Offline`).
- **Search & Windows GPS Row**: Debounced search input (`"Search neighborhood, district, or city (e.g. Terban, Yogyakarta)"`) with inline spinner and `Use My Location` button powered by Windows Location Services (`Geolocator`).
- **Interactive Map Canvas**: OpenStreetMap slippy tiles with Light and Dark (`invert + hue-rotate 180°` ColorMatrix) modes matching the active app theme, local disk tile cache, scroll-wheel & `+`/`-` zoom, drag-to-pan, click-to-drop pin, draggable pin, center-on-pin button, zoom badge, and OSM attribution. When offline and a tile is uncached, falls back cleanly to a coordinate grid with nearby catalog cities.
- **GPS & Network States**:
  - `Detecting GPS`: button spinner + status `"Checking Windows location…"`.
  - `Permission Denied`: inline banner explaining how to enable *Windows Settings > Privacy & security > Location* with a quick `Open Location Settings` action.
  - `GPS Timeout / Unavailable`: concise error message with `Retry` and fallback to search/manual entry.
  - `Offline / Rate-Limited`: non-blocking banner showing cached tiles + quick jump to `Offline Cities` (98 cities) or `Manual` coordinates.
- **Footer Confirm Bar**: Live resolved place name down to sub-district/city (e.g. `Terban, Gondokusuman, Yogyakarta`), latitude/longitude, resolved IANA timezone (`Asia/Jakarta`), source tag (`Map pin`, `GPS ±111 m`), and `Cancel` / `Use This Location` buttons. Confirming recalculates prayer times, Qibla, and Observatory data, reconciles Windows notifications, and updates Main Dashboard, Widgets, and Tray menu immediately.

## 3. Accessibility & Desktop Ergonomics
- Contrast ratio `>= 4.5:1` for body text and `>= 3:1` for large numerals and icons (verified across Light `#F6F9F7`, Dark `#0F1513`, and Observatory `#050A14`).
- Full keyboard navigation: `Ctrl+1..6` switches navigation rail destinations, `Ctrl+,` opens Settings, `Space` stops active Adhan playback, `Esc` closes dialogs/popovers.
- Minimum interactive control target height `36px` (desktop pointer) / `44px` for primary touch/click buttons, with visible `2dp` focus indicators.
- Multi-monitor widget bounds clamping: saved widget coordinates are checked against current screen bounds on startup and restored inside visible monitor space if a display is disconnected.
