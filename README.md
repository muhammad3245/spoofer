<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="SpooferPro Logo" width="112" height="112" />
  <h1>SpooferPro</h1>
  <p>
    <strong>Worldwide Android GPS, Sidewalk, Elevation &amp; Real-Time Transit Simulation Engine</strong>
  </p>
  <p>
    <em>An actively maintained, realism-focused fork of <a href="https://github.com/r69shabh/spoofer">r69shabh/spoofer</a> built with Kotlin, Jetpack Compose, Hilt, and Material 3.</em>
  </p>

  <p>
    <a href="https://github.com/muhammad3245/spoofer/releases"><img src="https://img.shields.io/badge/Download-Latest_APK-16A34A?style=for-the-badge&logo=android&logoColor=white" alt="Download Latest APK" /></a>
    <img src="https://img.shields.io/badge/Android-8.0%2B_(API_26--35)-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/Kotlin-100%25-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
    <img src="https://img.shields.io/badge/License-MIT-F59E0B?style=for-the-badge" alt="MIT License" />
  </p>
</div>

---

## Table of Contents

- [About This Fork](#about-this-fork)
- [What Changed From Original `Spoofer`](#what-changed-from-original-spoofer)
- [Worldwide Compatibility](#worldwide-compatibility)
- [Key Features](#key-features)
- [Security & Anti-Leak Protection](#security--anti-leak-protection)
- [Installation & Setup](#installation--setup)
- [Downloading APK Releases](#downloading-apk-releases)
- [Building From Source](#building-from-source)
- [Contributing & License](#contributing--license)

---

## About This Fork

**SpooferPro** (`com.spooferpro`) is forked from [`r69shabh/spoofer`](https://github.com/r69shabh/spoofer). While the upstream repository introduced the core static teleport, joystick, and OSRM route loop (`v0.1.0-alpha`), **SpooferPro** evolves the app into a realistic, zero-leak worldwide movement simulator—adding real-time public transit playback, station stairs and terrain elevation, natural acceleration/braking/red-light physics, sidewalk alignment, automated multi-stop routines, multi-hour Doze protection, and an OS-level security audit.

---

## What Changed From Original `Spoofer`

| Area | Original `r69shabh/spoofer` | SpooferPro Fork (`v1.7.0`) |
| :--- | :--- | :--- |
| **App Identity & UI** | `Spoofer` debug branding | Rebranded **`SpooferPro`** (`com.spooferpro`) with custom launcher artwork, OSMDroid + Google Maps switcher, and Material 3 polish |
| **Geocoding & Search** | Limited single-source search | Multi-provider global autocomplete (**ArcGIS World**, **Catenary Cypress**, **Photon**, **Nominatim OSM**, **Android Geocoder**) + pasted URL/`geo:` coordinate parser |
| **Walking Realism** | Walked down center of street geometry | **Dual-side Sidewalk Offset** (`Left / Center / Right`, `0–6m`), Bézier corner rounding (`PolylineSmoother`), and crosswalk pauses |
| **Altitude & Stairs** | Hardcoded static altitude (`0.0m` / `350m`) | **Open-Meteo Global Elevation** along routes + **station stair/escalator climbs & descents** (`Subway ±8m`, `Rail ±4.8m`, `Tram/Terminal`) and hill slope pacing |
| **Public Transit** | Not supported | **Full Real-Time Transit Mode** (Google Maps Live, Google Directions API, Catenary Edelweiss GTFS-RT, Transitous GTFS-RT) + nearby stop departures & live moving vehicles (`Board Now` / `Spoof Now`) |
| **Schedule Realism** | Immediate jump or fixed speed only | **`Wait for Schedule`** (holds at terminal/station with 30s GTFS-RT delay polling) + **`Start Early (Adapt)`** (`Start Bus` button + automatic missed-connection re-routing) |
| **Driving & Traffic Physics** | Instant speed transitions & turns | **Smooth acceleration & look-ahead braking**, turn-angle corner slowdowns (`≥35° / ≥72°`), and **red-light intersection pauses** (`7.5s–14s`) |
| **GPS Accuracy & Leaks** | Constant `1.0f` accuracy; potential relay leaks on load/resume | **Zero-leak hardening** (`SpoofLocationSource` + immediate mock push on route loading) & toggleable **Realistic Variable Accuracy** (`3–7m` outdoors, `10–21m` indoor hold, `32–56m` underground) |
| **Long Holds (3+ Hours)** | Could throttle in Android Doze | Built-in **`PARTIAL_WAKE_LOCK`** + one-tap **Battery Exemption**, persistent **`Keep Spoofing?`** notification, & **`Next Destination (From Here)`** chaining |
| **Automation & Tools** | Manual single-trip only | **Multi-Stop Daily Routines** (Walk / Bike / Drive / Transit + `15s–3h` hold presets & daily alarms), **GPX Import/Export**, **Quick Settings Tile**, & **Security Audit** |

---

## Worldwide Compatibility

SpooferPro is built to work **in any city or region worldwide**—nothing is locked to one city or country:

- **Global Geocoding:** Searches street addresses, businesses, landmarks, postal codes, and pasted Google/Apple/OSM/Catenary links in any country via ArcGIS World Geocoding, Photon, Nominatim, Catenary, and Android's native geocoder.
- **Global Routing:** Uses OpenStreetMap foot, bike, and car routers worldwide (`routing.openstreetmap.de` and `router.project-osrm.org`).
- **Global Public Transit:** Combines Google Maps Live Transit, Catenary Edelweiss GTFS-RT, and Transitous GTFS-RT (`api.transitous.org`) to pull real bus, tram, subway, commuter rail, and ferry routes across North America, Europe, UK, Asia, and Oceania.
- **Global Elevation:** Fetches global DEM terrain elevation profiles via Open-Meteo (`api.open-meteo.com/v1/elevation`) for any latitude/longitude.
- **City-Agnostic Startup:** Centers automatically on your live GPS anywhere on Earth (or your most recent session from History) rather than forcing a hardcoded city default.

---

## Key Features

### Transit Simulation (`Wait for Schedule` & `Start Early`)
- **Wait at Origin (`Hold Until Leave`) & `Arrive By HH:MM`:** Hold statically inside your origin until leave time (never walk to the bus stop too early), or pick an **Arrive By** target time and let SpooferPro find the exact connection.
- **Wait for Schedule:** Walks to your stop, enters the station, holds at the platform with a live countdown until scheduled departure, polls live GTFS-RT updates every ~30s for delays, and rides real inter-stop dwell times.
- **Start Early (Adapt):** Holds at the stop displaying **`Waiting for Bus / Train`** until you tap **`Start Bus`** (from the Map card, Transit panel, or lock-screen notification), then re-anchors timestamps to when you boarded and automatically checks downstream connections for re-routing.
- **1-Tap Home / Work Shortcuts & Teleport Velocity Guard:** Pin **Home** and **School / Work** for 1-tap transit from anywhere, plus automatic velocity sanity warnings before instant cross-town static teleports.
- **Update Auto-Resume, Provider Watchdog & Low-Battery Guard:** Auto-resumes after future APK updates (`MY_PACKAGE_REPLACED`), checks mock provider health every 10s, and alerts at `≤10%` battery.
- **Launch Auto-Updater:** Checks GitHub Releases automatically on every launch, downloads newer release APKs, and prompts the 1-tap system installer (`PackageReplacedReceiver` resumes your active spoof afterward).
- **Nearby Departures & Live Vehicles:** Browse stops within `700m`, tap **`Spoof Now`** on future departures, or inspect moving live vehicles and tap **`Board Now`**.

### Realistic Movement, Elevation & Stairs
- **Sidewalk & Corner Smoothing:** Shifts walking polylines onto the left or right sidewalk (`3.8m` default) and rounds sharp vertex corners smoothly.
- **Smooth Speed & Red Lights:** Accelerates out of stops, slows down smoothly into tight turns (`≥35°` and `≥72°`), and pauses realistically at crosswalks and major traffic signals.
- **Stairs & Hill Climbs:** Simulates walking down/up stairs at underground Metro, elevated Rail, Ferry, and Terminal Bus stops, plus speed and `Location.altitude` changes on steep outdoor inclines.

### Chaining, Routines & Utilities
- **Arrival Hold & Chaining:** Reaching any destination holds statically (`WakeLock` protected) with a **`Keep Spoofing?`** lock-screen notification and **`Next Destination (From Here)`** card—plus direct chaining from any `Static` hold via the **`From`** crosshair (`⌖`).
- **Multi-Stop Routines & Scheduler:** Chain `Walk`, `Bike`, `Drive`, or `Transit` segments with multi-hour stop holds (`15s | 5m | 30m | 1h | 3h`) and optional daily `AlarmManager` auto-start schedules.
- **GPX & System Shortcuts:** Import/export `.gpx` tracks, toggle spoofing from the **Quick Settings Tile**, or steer freely with the floating overlay **Joystick**.

---

## Security & Anti-Leak Protection

Open **Settings → Security & Spoof Health** for a real-time pass/fail audit showing whether your phone is **SECURED** or needs fixes:

- Checks **Mock Location App** selection in Developer Options (`OPSTR_MOCK_LOCATION`)
- Checks **Precise Location Permission** (`ACCESS_FINE_LOCATION`)
- Checks **Unrestricted Battery Exemption** (critical for 3+ hour screen-off holds)
- Detects **Background Wi-Fi & Bluetooth Scanning** leak risks with 1-tap shortcuts to Location Services
- Verifies **GPS Drift + Realistic Variable Accuracy** & **Exact Alarms** for scheduled routines
- Includes **Miscellaneous & Diagnostics** tools (`Developer Options`, `Location Scanners`, `Reset Mock Providers`)

---

## Downloading APK Releases

Pre-built APKs and release notes for each update are published on the [**Releases page**](https://github.com/muhammad3245/spoofer/releases) and documented in [**CHANGELOG.md**](CHANGELOG.md).

- Every tagged release (`v*`) automatically builds, lints, unit-tests, and attaches **`SpooferPro-vX.Y.Z.apk`** via GitHub Actions ([`.github/workflows/release.yml`](.github/workflows/release.yml)).

---

## Changelog

### `v1.7.0`
- **14 Curated Themes & iOS Liquid Glass Mode:** Flagship Cupertino iOS Liquid Glass mode (grouped inset cards, translucent frosted bars/docks, spring-animated iOS `UISwitch` toggles, segmented pill controls, tabular numerals) alongside Light/Dark/System appearance controls and 13 additional curated palettes.
- **Compact Post-Spoofing Decision Dock:** Replaced the oversized arrival overlay with a sleek, thumb-friendly bottom floating dock (`Keep`, `Reverse`, `Walk Home` / `Work`, `Stop`, and an expandable `Next…` destination drawer).
- **Expanded Quality-of-Life Settings:** Added toggles for Compact Post-Spoof HUD, Auto-Collapse Sheet on Start, Haptics, Keep Screen On, Confirm Stop Spoofing, Privacy Coordinate Masking, Map Follow Mode, Reduced Motion, Auto-Hold on Arrival, MPH/km/h Units, and Live Diagnostics Overlay.
- **Indoor "Venue Wander" Mode:** Organic `5–25m` waypoint drifting every `90–210s` with realistic `5–15m` indoor GPS accuracy scatter so long static holds stay natural.
- **Lock-Screen Notification Quick Controls:** Live progress bar, ETA/distance/dwell countdown subtext, and quick actions (`Pause/Resume`, `Start Bus/Train`, `Reverse`, and `Stop`).
- **2-Part Auto-Scheduled Day Trips:** Launch a `Go → Dwell → Return Home` trip with configurable outgoing/return transport modes, indoor dwell hold, and a 5-minute heads-up alert before auto-returning.
- **Impossible-Jump / Cooldown Guard:** Flags teleports `> 2000m` from an active spoof location with estimated travel cooldown and 1-tap `Simulate Travel` / `Teleport Anyway` / `Cancel` options.
- **Adaptive Road Speed & Highway Pacing:** Quintic S-curve acceleration/braking ramps and faster express/highway cruise scaling on long straight driving segments.
- **JSON Backup & Restore + Launcher Shortcuts:** Export/import Favorites, Home/Work pins, Routines, and preferences as JSON, plus dynamic `Spoof Home` and `Spoof Work` Android launcher shortcuts.
- **Stability & Bug Fixes:** Fixed coroutine cancellation error messages (`CancellationException` rethrows and request sequence tokens), `ACTION_START_CUSTOM_POLYLINE` foreground startup ordering, Main-thread map location dispatch, API 33+ notification permission checks, XXE GPX hardening, `NaN` distance/elevation guards, and `Locale.US` numeric formatting.

---

## Installation & Setup

1. Download the latest **`SpooferPro-vX.Y.Z.apk`** from [**Releases**](https://github.com/muhammad3245/spoofer/releases) and install it.
2. Enable **Developer Options** on Android (*Settings → About phone → tap Build number 7 times*).
3. Open **Settings → Developer Options → Select mock location app → SpooferPro**.
4. Open **SpooferPro → Settings → Security & Spoof Health**:
   - Tap **Fix** on **Battery Exemption** (sets *Unrestricted* for multi-hour holds).
   - Tap **Fix** on **Background Wi-Fi / Bluetooth Scanning** to disable background Play Services scanning.

---

## Building From Source

### Prerequisites
- JDK 21 (Eclipse Temurin / Adoptium recommended)
- Android SDK (`compileSdk = 35`, `minSdk = 26`)

### Commands
```bash
git clone https://github.com/muhammad3245/spoofer.git
cd spoofer

# Run formatting checks, unit tests, and build the APK
./gradlew ktlintCheck testDebugUnitTest assembleDebug
```

Generated APK path:
```text
app/build/outputs/apk/debug/app-debug.apk
```

---

## Contributing & License

Pull requests and issues are welcome—see [**CONTRIBUTING.md**](CONTRIBUTING.md) for guidelines.

- **Upstream Author:** [@r69shabh](https://github.com/r69shabh/spoofer)
- **Fork Maintainer:** [@muhammad3245](https://github.com/muhammad3245)
- **License:** [MIT License](LICENSE)
