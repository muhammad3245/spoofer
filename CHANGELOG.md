# Changelog

All notable releases and enhancements in **SpooferPro** (forked from [`r69shabh/spoofer`](https://github.com/r69shabh/spoofer)).

---

## [v1.5.1] — Launch Auto-Updater (GitHub Releases)
### Added
- **Automatic Update Check & Download on Every Launch (`AppUpdateManager` + `MainActivity`):** Checks `github.com/muhammad3245/spoofer` Releases on startup, downloads newer `.apk` releases automatically with live progress, and launches the Android update installer (with `FileProvider` + `REQUEST_INSTALL_PACKAGES`).
- **Auto-Update Toggle & Manual Check (`SettingsScreen`):** Added **Auto-Update on Every Launch** switch and **Check for Updates Now** button under **Miscellaneous & Diagnostics**.

---

## [v1.5.0] — Smart Hold-Until-Leave, Arrive-By Planner, Home/Work Pins, Watchdog & Auto-Resume
### Added
- **Wait at Origin Until Leave Time (`Hold Until Leave`):** Stays parked inside your starting building/origin until the exact leave time before starting the walk leg to your bus stop/station (with a **`Leave Origin & Walk Now`** shortcut).
- **Arrive-By Smart Planner (`Arrive By HH:MM`):** Time-picker planner in the Transit tab that fetches trips arriving right on or before your chosen target arrival time.
- **1-Tap Home & Work Pinning:** Pin locations as **Home** or **School / Work** right from the Static card for 1-tap **`Transit Home`** / **`Transit Work`** quick chips from any spoofed spot.
- **Teleport Velocity Guard:** Warns before long (`>500m`) instant static teleports with realistic drive/walk estimates and 1-tap **Switch to Transit** / **Use Route** safety options.
- **Human Walking Pace Waves & Turn Arcs:** Natural sinusoidal walking pace modulation (`0.86x–1.14x`), organic brief breaks on long walks, and speed-scaled turn-arc heading easing.
- **Update Auto-Resume (`PackageReplacedReceiver`):** Persists active spoof state and automatically restores spoofing immediately after future APK updates (`ACTION_MY_PACKAGE_REPLACED`).
- **Mock Provider Keep-Alive Watchdog & Low-Battery Guard:** Checks mock provider health every 10s (`ensureMockModeActive()`) and posts an urgent alert notification at `≤10%` battery when unplugged.

---

## [v1.4.4] — Worldwide Global Readiness & Open-Source Fork Polish
### Added & Changed
- **Worldwide city-agnostic initialization:** Removed regional default fallback coordinates (`51.0447, -114.0719`) from `MapViewModel` and `MapContainer`, and replaced regional UI examples with neutral global labels (`Home -> Station -> Office`).
- **Smart Startup Centering:** Centers automatically on your live location anywhere worldwide, falls back to your own last saved session from History, or opens on a neutral global map view until you search.
- **GitHub Fork Documentation & Automated Releases:** Added a redesigned `README.md`, structured `CHANGELOG.md`, and `.github/workflows/release.yml` to automatically run checks, build, and attach signed/debug release APKs on `v*` tags.

---

## [v1.4.3] — Traffic Physics, Transit Routines, Interactive Boarding & Security Audit
### Added
- **Smooth Braking, Corner Slowdowns & Red Lights (`SpeedSimulationUseCase`):** Natural startup acceleration, look-ahead braking into turns and stops, turn-angle speed scaling (`≥35°` / `≥72°`), and realistic red-light holds (`7.5s–14s`) on major driving/cycling intersections.
- **Realistic Variable GPS Accuracy (`MockLocationService`):** Toggleable accuracy profile (`2.8–6.8m` outdoors, `9.5–21m` indoor static holds, `32–56m` underground subway tunnels).
- **Interactive Boarding & Connection Adaptation (`Start Bus`):** In **Start Early (Adapt)** mode, reaching a transit stop holds at `"Waiting for Bus / Train"` until you tap **`Start Bus`** (on the Map card, Transit sheet, or lock-screen notification), then re-anchors your schedule and updates remaining transfers via live GTFS/Google routing.
- **Multi-Stop Transit Routines:** Routines now support `Transit (Wait for Schedule)` legs alongside `Walk / Bike / Drive`, plus quick multi-hour hold presets (`15s | 5m | 30m | 1h | 3h`).
- **Security & Spoof Health Audit (`SettingsScreen`):** Live `SECURED` / `NOT SECURED` diagnostic card checking Developer Options mock selection, Precise Location permission, Battery Optimization exemption, Background Wi-Fi & Bluetooth Scanning leak risk, GPS drift/accuracy realism, and Exact Alarm permissions—with 1-tap **Fix** buttons and a **Miscellaneous & Diagnostics** section.

---

## [v1.4.2] — Schedule-Synced Transit, Stair Climbing & Terrain Elevation
### Added
- **Wait for Schedule vs. Start Early (Adapt):** Holds at stops/terminals until scheduled departure time with live countdowns and periodic 30s GTFS-RT delay polling (`Wait for Schedule`), or lets you switch live to `Start Early (Adapt)`.
- **Station Stairs & Terrain Elevation (`ElevationRepository`):** Simulates underground Subway (`±8m`), Rail (`±4.8m`), Tram (`±2.8m`), Ferry (`±3m`), and Terminal Bus (`±3.5m`) stair/escalator level changes plus Open-Meteo DEM terrain slopes (`≥ ±8%` grade climb/descent slowdowns) reported via `Location.altitude`.

---

## [v1.4.1] — Long Multi-Hour Static Hold Hardening
### Added
- **`PARTIAL_WAKE_LOCK` (`SpooferPro:MockWakeLock`):** Prevents Android Doze from throttling location ticks during 3+ hour static holds, safely released on stop/destroy.
- **In-App Battery Optimization Exemption:** One-tap `Allow` shortcut under **GPS Settings → Long Hold Battery Exemption**.

---

## [v1.4.0] — Zero-Leak Location Hardening
### Fixed
- Eliminated brief real-location leaks when switching destinations or resuming routes by suppressing real GPS relay (`SpoofLocationSource`) and injecting immediate initial mock fixes on `Directions`, `Transit`, `GPX`, and `FusedLocationProviderClient` initialization.

---

## [v1.3.0] — Routines, Live Vehicles, Quick Settings & GPX
### Added
- **Multi-Stop Daily Routines & Scheduled Commutes** (`AlarmManager` + `ScheduledSpoofReceiver`).
- **Intersection Crosswalk / Traffic Pauses** (`2–5s` yields at major turns).
- **Live Catenary / Transitous Vehicle Overlay & `Board Now` / `Spoof Now`** on upcoming departures.
- **Quick Settings Tile** (`SpoofQuickSettingsTileService`) & Lock-screen `VISIBILITY_PUBLIC` controls.
- **GPX Route Import / Export** (`GpxRouteManager`).
- **Dual-Side Sidewalk Alignment** (`Left / Center / Right`, adjustable `0–6m` offset).

---

## [v1.2.0] — SpooferPro Rebrand, Worldwide Transit & Sidewalk Realism
### Added
- Rebranded to **SpooferPro** (`com.spooferpro`) with custom launcher artwork.
- Multi-provider worldwide geocoding (**ArcGIS World**, **Catenary Cypress**, **Photon**, **Nominatim OSM**, **Android Geocoder**).
- Real-Time **Transit Simulation Mode** (Google Maps Live, Google Directions API, Catenary Edelweiss GTFS-RT, Transitous GTFS-RT).
- Sidewalk path offset + Bézier corner rounding (`PolylineSmoother`).
- Persistent **"Keep Spoofing?"** arrival hold + **"Next Destination (From Here)"** route chaining.
