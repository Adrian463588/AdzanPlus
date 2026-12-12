# Ubuntu Desktop UI/UX Specification — AdzanNotif v2

## 1. Art Direction & Copy Standard (Humanizer Audited)
- **Visual Identity**: Preserves Modern Islamic Elegance (`#006C4C` Deep Emerald / `#7A5900` Warm Gold in Light; `#88D6B7` Sage / `#FAC248` Gold on `#0F1513` in Dark) and transitions seamlessly into the Night Sky Observatory palette (`#050A14` / `#0B1525` / `#111D30` / `#FAC248` / `#FF9A3C` / `#FFB347` / `#5B8FD4`).
- **Ubuntu Desktop Ergonomics**:
  - Top native-style desktop menu strip (`Prayer`, `Observatory`, `Widgets`, `Audio`, `Help`) with clear keyboard shortcuts (`Ctrl+1..6`, `Ctrl+,`, `Ctrl+W`, `Ctrl+Q`, `Space`, `Esc`).
  - Expanded left navigation rail (`236px`, collapsing cleanly to `76px` on narrow windows `<1020px`) displaying active location, calculation method, and live alert state at the bottom.
  - Top utility bar (`56px`) with active location chip, quick widget toggles (`Prayer`, `Moon`, `Sun`), `Mute` toggle, `Theme` (`System` / `Light` / `Dark`), `EN / ID` language toggle, and live city clock.
- **Natural Copy (Zero AI-isms, Zero Marketing Clutter)**:
  - Menu & Navigation: `Today`, `Schedule`, `Qibla`, `Observatory`, `Hijri Calendar`, `Settings` (ID: `Hari Ini`, `Jadwal`, `Kiblat`, `Observatorium`, `Kalender Hijriah`, `Pengaturan`).
  - Ubuntu Top-Bar AppIndicator Menu:
    - Status header: `Yogyakarta • Maghrib 17:51 (-00:26)`
    - `Today's Schedule` submenu (`Subuh 03:51`, `Terbit 05:15`, `Dhuha 05:38`, `Dzuhur 11:34`, `Ashar 14:58`, `Maghrib 17:51`, `Isya 19:08`)
    - `Open Main Dashboard` / `Open Astronomy Observatory`
    - `Desktop Widgets` submenu (`Prayer Widget`, `Compact Mode`, `Moon Widget`, `Sun Widget`)
    - `Mute Audio` / `Stop Active Adhan`
    - `Send Test Notification` / `Preview Adhan`
    - `Settings` / `Quit AdzanNotif`
  - Pre-Adhan D-Bus Notification (Normal urgency): `"10 minutes until Fajr (Subuh)"` / `"Subuh is at 03:51 WIB in Yogyakarta."`
  - Exact Adhan D-Bus Notification (Critical urgency): `"Maghrib time — 17:51 WIB"` / `"Yogyakarta • Playing Adhan Makkah"` with interactive actions `Stop Adhan`, `Snooze 10 min`, `Dismiss`.
  - Empty / Recovery copy: `"Choose a city or enter coordinates"` / `"Prayer times, Qibla bearing, and sky charts run offline on your machine."`

## 2. Explicit UI States
- **Loading**: Centered indicator with calm copy (`"Calculating today's schedule…"`).
- **Location Required (Empty)**: Clear recovery card with `Browse 96 Offline Cities` and `Open Settings`.
- **Error**: Direct explanation (e.g., invalid timezone ID, missing custom audio file, D-Bus daemon unavailable) with actionable retry/reset control.
- **Ready**: Populated timetable, live ticking countdown while visible, interactive Observatory (24h Sun arc, Canvas Moon, 500-star Zoom/Pan Polar Star Map, Dual Hijri Calendar with prayer/moon/golden-hour markers).
- **Adhan Playing**: Persistent non-blocking action bar in main window and floating Prayer widget with `Snooze 10m` and `Stop`.

## 3. Accessibility & X11/Wayland Widget Behavior
- Contrast ratio `>= 4.5:1` for body text and `>= 3:1` for large numerals/icons across Light, Dark, and Night Sky Observatory surfaces.
- Interactive targets `>= 36px` (toolbar/menu controls) and `>= 44px` (primary buttons), visible `:focus-visible` outlines, full Tab traversal.
- Floating widgets (`Prayer`, `Moon`, `Sun`) include right-click context menus (`Compact / Detailed`, `Always on Top`, `Opacity 100% / 85% / 70%`, `Lock Position`, `Hide`) and handle Wayland compositor positioning restrictions gracefully without errors.

## 4. Online-First Interactive Map, Ubuntu GPS (GeoClue2) & Offline Fallback
- **Interactive Map Picker (Slippy OSM + Local Cache)**:
  - Pan, zoom (`z=3..18`), click to place pin, drag pin anywhere on the map, zoom `+`/`-`/reset controls, and clear `© OpenStreetMap` attribution.
  - Debounced forward search (`NominatimGeocoder`) down to sub-district/neighborhood granularity (for example `"Terban, Yogyakarta"`), jumping the pin directly to selected coordinates.
  - Automatic reverse geocoding when the pin moves or GPS locks, formatting concise area labels such as `"Terban, Gondokusuman, Yogyakarta"`.
- **Ubuntu Native GPS (`org.freedesktop.GeoClue2` & Portal `org.freedesktop.portal.Location`)**:
  - Button `"Use My Location"` (ID: `"Gunakan Lokasi Saya"`) shows spinner `"Locating..."` / `"Mendeteksi GPS..."` during lookup.
  - Permission denied banner guides directly to `Settings -> Privacy -> Location Services` with `"Open Location Settings"` launching `gnome-control-center location` (no OS-mismatched Windows copy).
  - Timeout and unavailable daemon banners surface calm retry actions alongside direct map/offline city alternatives.
- **Seamless Offline Fallback & Real-Time Sync**:
  - When offline, shows `"Map search is offline. Cached tiles, 98 offline cities, and manual coordinates remain ready."` and switches cleanly to the 98-city offline catalog or manual `lat/lon/elevation/timezone` entry.
  - Confirming any location updates Today Dashboard (clickable location chip), 30-day Schedule, Qibla bearing, Astronomy Observatory, desktop widgets, AppIndicator tray header/submenu, and reschedules FreeDesktop D-Bus alerts.
