# Céu — weather for Android

**Céu** (Portuguese for "sky") is a native Android weather app written in Kotlin with Jetpack Compose and Material 3. It shows forecasts for multiple locations behind a living, animated sky. It shows **one forecast**: a free multi-model blend tuned for precision, which only says it will rain when the models clearly agree.

The UI is in European Portuguese by default, with English available in Settings, and uses metric units by default. All visual assets are original: hand-drawn vector condition icons, the system Roboto font and Material Symbols. No third-party logos, icon sets or fonts are bundled.

- Package: `pt.ceu.app` · Version 0.3.4
- Android 8.0 (API 26) or newer · targets API 35

## Features

### Main screen
- **One page per location**, swiped horizontally, with page dots in the top bar.
- **Animated sky background** that follows the current condition and time of day: clear day, starry night, clouds, rain (three depth layers with streaks, wind lean and ground mist), thunderstorm, snow and fog. It stays still when the system "Remove animations" setting is on.
- **Collapsing header**: the large temperature shrinks into a compact line pinned at the top as you scroll.
- **Hourly forecast** for the next 24 hours, with a "Now" marker and sunrise/sunset markers.
- **10-day forecast** with temperature range bars. **Tap any day** to open its hour-by-hour forecast, together with precipitation, max wind and gusts, sunrise/sunset, max UV and (for the blended forecast) how well the models agree.
- **Detail cards**: UV index, sun, wind (with compass), precipitation, feels-like, humidity and dew point, visibility and pressure. A card is hidden when its data is missing.
- **Top bar**: page dots, a **+** button to add a place and a menu (⋮) with manage places, map and settings. Swipe sideways to switch between places.

### Locations
- Search for places worldwide (Open-Meteo Geocoding).
- Add your current location (approximate location only).
- Cards that preview each place's sky and temperature.
- Reorder by dragging, with accessible "Move up/down" alternatives; swipe to delete with "Undo".

### Map
- The current temperature of each saved location, shown on an OpenStreetMap base map.

### Settings
- Units: °C/°F and km/h, m/s or knots.
- Language: Portuguese (default) or English.
- Theme.
- Rain alerts.
- Updates: checks this repository's latest GitHub release and downloads and installs it.
- Data attribution.

### Home screen widget
- A Glance widget with the current temperature and condition for your first location.

### Offline and background
- The last forecast is cached per location and source, with an "Updated X min ago" label.
- A background refresh runs every 2 hours with WorkManager, only when a network is available. It also updates the widget and sends rain alerts.

## Data sources

### One blended forecast (Open-Meteo, free, no key)
Instead of relying on a single numerical model, Céu requests five global and regional models in **one free request** and blends them into one forecast. High-resolution regional models lead in the first 48 hours; ECMWF at 9 km leads after that.

| Model | Provider | Weight (first 48 h → later) | Range |
|---|---|---|---|
| AROME → ARPEGE | Météo-France | 2.0 → 0.8 | AROME ~2 days (covers northern Portugal), then ARPEGE |
| ECMWF IFS 9 km | ECMWF | 1.5 → 2.0 | 10 days |
| ICON (D2/EU/global) | DWD | 1.3 → 1.0 | ~7 days |
| UKMO | Met Office | 1.0 → 1.2 | ~7 days |
| GFS | NOAA | 0.6 → 0.8 | 10 days |

How the blend works (`domain/util/ForecastBlender.kt`):
- **Continuous values** (temperature, feels-like, wind, gusts, pressure, humidity, cloud cover, UV) are weighted averages. A model contributes only while it has data for that hour or day.
- **Wind direction** is a vector mean, weighted by wind speed.
- **Model agreement**: the spread between the warmest and coldest model is shown in each day's detail sheet.

### Rain: calibrated against observations (`domain/util/RainCalibration.kt`)
Rain does **not** come from the blend above. It comes from six global models with equal weight: ECMWF IFS 9 km, ICON, UKMO, GFS, GEM and JMA. GEM and JMA are fetched only for rain.

The chance of rain is a logistic regression with three inputs: how many of the six models predict rain, their median amount, and how far ahead the forecast is. It was fitted on 13 months (Nov 2025 – Dec 2026) of day-0 to day-6 forecasts (Open-Meteo Previous Runs API) against METAR reports from Porto airport (LPPR), about 10 km from Póvoa de Varzim / Vila do Conde.
- **Hourly**: Brier skill 0.42 on months left out of the fit. When the app says 80–90 %, it rained ~85 % of the time.
- **Daily (07–22 h)**: Brier skill 0.55. Days marked as rainy were wet 88 % of the time, and 80 % of rainy days were caught.
- **Icon and percentage always agree**: the rain icon appears only from 60 % (as shown, rounded). Below that the icon is dry.
- **Intensity**, also checked against the airport's METARs (4,505 rainy hours: 70 % light, 18 % moderate, 8 % drizzle only, 3 % thunder, 1.6 % heavy). A rainy hour is **light rain** below a 2 mm/h median of the models, **rain** from 2 mm/h (over 40 % of those hours were moderate or heavy), and **heavy rain** from 5 mm/h (over half). A rainy day takes its most intense rainy hour. **Drizzle is not shown** by the calibrated forecast: at no forecast amount, and with no model weather code, was it more than 17 % of wet hours. **Thunder** needs at least half of the wet rain models to predict it.
- **Météo-France is excluded from rain.** On the Portuguese coast AROME returns almost always 0 mm (the edge of its domain): over the 13 months it caught only 6 % of the rainy hours. Its temperatures are fine, so it stays in the blend for those.

The calibration is site-specific (northern Portuguese coast). Elsewhere it is still sensible, because it is driven by model agreement, but it is not verified there.

### Optional: IPMA forecast (Settings › Forecast)
With **IPMA forecast** switched on, places in Portugal use the official forecast of IPMA (Instituto Português do Mar e da Atmosfera, open data, no key). IPMA covers 423 locations, every municipality, so the nearest one within 15 km is used. Its forecast is hourly for ~3 days, 3-hourly to day 6 and daily for 10 days.
- IPMA decides temperature, sky, the chance and kind of rain (with its own light/moderate/heavy intensity), humidity, wind and feels-like (UTCI), plus daily min/max and UV.
- What IPMA does not provide stays from the blend, so nothing is empty: pressure, visibility, hourly UV, gusts, rain amounts (kept only where IPMA also says it rains) and days 11+.
- Places outside Portugal, or an IPMA outage, fall back to the blend. The footer says which forecast is shown.
- Code: `data/remote/ipma/Ipma.kt` (`IpmaOverlay`).

### Daily summary (`domain/util/DaySummary.kt`)
A day's icon and chance of rain describe the waking hours, **07:00 to 22:59**, from the hourly forecast. Rain at 00:00–01:00 belongs to the night: it stays in the hourly forecast and in the day's total (mm), but does not make it a rainy day. The day's chance uses each model's total for those hours (see above).

## Getting started

### Requirements
- Android Studio Ladybug (2024.2) or newer.
- JDK 17. The one bundled with Android Studio works.
- Android SDK 35.

### Build and run
1. Clone the repository and open it in Android Studio (**File → Open**).
2. Copy `local.properties.example` to `local.properties`. Android Studio fills in `sdk.dir`. `local.properties` is git-ignored.
3. Let Gradle sync, then run the **app** configuration.

From the command line (the Gradle Wrapper is included; `JAVA_HOME` must point to a JDK 17):

```bash
./gradlew assembleDebug              # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest          # unit tests
./gradlew connectedDebugAndroidTest  # UI tests, needs a device or emulator
```

On Windows use `.\gradlew.bat`.

### Lite build for slow phones
`./gradlew assembleLite` builds an optimised APK (R8-shrunk, not debuggable, about 3.5 MB) in `app/build/outputs/apk/lite/`. It turns on **Lite mode** by default: the sky is drawn once instead of animated and colour fades are skipped. Lite mode is also switched on automatically on phones with less than 3 GB of RAM and can be toggled in Settings › Appearance. The lite APK has the same package and signing key as the normal one, so either can update the other.

### Publishing an update
The in-app updater reads the latest [GitHub release](https://github.com/pedrosilva817/Ceu/releases) and installs its `.apk` asset.

1. Bump `appVersionName` in `app/build.gradle.kts` (the version code is derived from it) and commit.
2. Run `.\scripts\release.ps1 -Notes "What changed"`. It builds, tests, pushes and creates the release `v<version>` with the APK (requires the GitHub CLI).

Android only installs an update signed with the same key as the installed app. Release APKs are currently signed with the debug key of the machine that builds them.

## Permissions

| Permission | Why |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Fetch forecasts, and refresh in the background only when online |
| `ACCESS_COARSE_LOCATION` | Optional: "current location" (approximate only, asked at runtime) |
| `POST_NOTIFICATIONS` | Optional: rain alerts (Android 13+, asked at runtime) |
| `REQUEST_INSTALL_PACKAGES` | Optional: install a downloaded update (Android asks you to allow it once, and to confirm each install) |

The app has no accounts, analytics or ads. Forecast requests send only the coordinates of the places you add. Update checks only read public release data from GitHub.

## Architecture

MVVM with a simplified Clean Architecture, in a single `:app` module.

```
pt.ceu.app
├── domain/            Pure Kotlin: models, contracts and rules (no Android)
│   ├── model/         Forecast, CurrentConditions, HourlyForecast, DailyForecast, WeatherCondition…
│   ├── provider/      WeatherProvider (one per source) and ProviderRegistry
│   ├── repository/    Repository interfaces
│   └── util/          Units, sunrise/sunset, condition rules, ForecastBlender, DaySummary, rain alerts
├── data/
│   ├── remote/        Open-Meteo forecast and Geocoding, GitHub releases (Retrofit + kotlinx.serialization)
│   ├── local/         Room: saved locations and forecast cache
│   ├── prefs/         DataStore preferences and the language
│   ├── repository/    Repository implementations
│   ├── location/      Approximate device location
│   ├── notifications/ Rain alerts
│   └── sync/          WorkManager periodic refresh
├── di/                Hilt modules
├── ui/                Compose screens and ViewModels (main, locations, settings, map)
└── widget/            Glance widget
```

Design notes:
- **Single domain model.** The source implements `WeatherProvider` and maps its response to `Forecast` in normalized units (°C, km/h, mm, hPa). A `null` field means the data is missing, and the UI hides that card.
- **Multi-model requests.** Open-Meteo returns each model's columns with a suffix (for example `temperature_2m_gfs_seamless`). The mapper splits them per model before blending.
- **Errors.** No network, timeouts, rate limits and server errors each show a clear message. Transient errors are retried with exponential backoff.

## Tech stack

| Area | Library |
|---|---|
| UI | Jetpack Compose (BOM 2024.12), Material 3, Navigation Compose |
| DI | Hilt |
| Networking | Retrofit, OkHttp, kotlinx.serialization |
| Storage | Room, DataStore |
| Background | WorkManager (Hilt worker) |
| Widget | Jetpack Glance |
| Map | osmdroid (OpenStreetMap) |
| Build | AGP 8.7, Kotlin 2.1, KSP, Gradle 8.11 |

## Tests

- **Unit tests** (`app/src/test`), run against sample JSON responses:
  - mapping for Open-Meteo (one model and several);
  - the forecast blender and the daily summary;
  - unit conversions and sunrise/sunset;
  - mapping to the main-screen UI state;
  - version comparison and rain-alert rules.
- **UI test** (`app/src/androidTest`): `MainScreenTest` checks the error message and retry button.

## Accessibility

- Every hour, day and card has a full TalkBack description, and section titles are marked as headings.
- Text uses `sp` and follows the system font scale.
- Drag-to-reorder has button alternatives.
- Animations stop when the system's "Remove animations" setting is on.

## Data and attribution

| Source | Used for | Terms |
|---|---|---|
| [Open-Meteo](https://open-meteo.com/) | Blended forecast and place search | CC BY 4.0; free for non-commercial use, commercial use needs a plan |
| [OpenStreetMap](https://www.openstreetmap.org/copyright) | Base map | ODbL; follow the tile usage policy |

Attributions are shown in the app under **Settings → Data and attribution** and in the map footer. Before any public release, check each service's current terms. In particular, use a tile provider with its own plan rather than the public OpenStreetMap servers.

## Known limitations

- Cards are translucent but do not blur the background. Real blur would need a library such as Haze; the effect is centralised in `GlassCard`.
- No forecast is always right: showing rain only when models agree means fewer false alarms, but an isolated shower the models disagree on can still happen (the probability shows it).
- The blended forecast has no correction from real-time observations, so local effects (sea breeze, coastal fog) can be missed.
- Rain alerts depend on the background refresh, which Android may delay.

## License

No license has been chosen yet, so all rights are reserved by default.
