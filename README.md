# Céu — weather for Android

**Céu** (Portuguese for "sky") is a native Android weather app written in Kotlin with Jetpack Compose and Material 3. It shows forecasts for multiple locations behind a living, animated sky. It shows **IPMA's official forecast** (Instituto Português do Mar e da Atmosfera), for places in Portugal (mainland, Madeira and the Azores). Places IPMA does not cover get Open-Meteo's forecast. A small note under the highs and lows says which one is shown.

The UI is in European Portuguese by default, with English available in Settings, and uses metric units by default. All visual assets are original: hand-drawn vector condition icons, the system Roboto font and Material Symbols. No third-party logos, icon sets or fonts are bundled.

- Package: `pt.ceu.app` · Version 0.3.7
- Android 8.0 (API 26) or newer · targets API 35

## Features

### Main screen
- **One page per location**, swiped horizontally, with page dots in the top bar.
- **Animated sky background** that follows the current condition and time of day: clear day, starry night, clouds, rain (three depth layers with streaks, wind lean and ground mist), thunderstorm, snow and fog. It stays still when the system "Remove animations" setting is on.
- **Collapsing header**: the large temperature shrinks into a compact line pinned at the top as you scroll.
- **Hourly forecast** for the next 24 hours, with a "Now" marker and sunrise/sunset markers.
- **10-day forecast** with temperature range bars. **Tap any day** to open its hour-by-hour forecast, together with precipitation, max wind and gusts, sunrise/sunset, and max UV.
- **Detail cards**: UV index, sun, wind (with compass), precipitation, feels-like, humidity and dew point, visibility and pressure. A card is hidden when its data is missing (IPMA gives no pressure, visibility, gusts or rain amounts, so those cards do not appear).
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

### IPMA (open data, no key)
The forecast comes only from IPMA (`data/remote/ipma/Ipma.kt`):
- **Locations:** 423, one in every municipality plus islands and beaches (`public-data/forecast/locations.json`). The app uses the nearest one, up to 25 km away; farther than that the place is outside Portugal and Open-Meteo is used (see below). Póvoa de Varzim and Vila do Conde have their own.
- **Forecast** (`public-data/forecast/aggregate/{id}.json`): hourly for about 3 days, every 3 hours up to day 6, and daily for 10 days. Temperature, sky, chance of precipitation, precipitation intensity, humidity, wind, feels-like (UTCI), daily min/max and UV.
- **Icons follow IPMA's weather type and intensity.** Types that already say it ("chuva fraca", "aguaceiros fortes") are used as given; the generic rain types (rain, showers, spells of rain) take IPMA's intensity: weak = light rain, moderate = rain, strong = heavy rain. Drizzle, fog, snow, hail and thunder have their own icons.
- **Chance of rain:** hourly rows carry it every 3 hours, for the 3 hours ending then; the hours in between take that value.
- Sunrise and sunset are calculated on the device.

### Outside Portugal: Open-Meteo (free, no key)
For places with no IPMA location within 25 km, the app asks Open-Meteo for its **best match** forecast (`data/remote/openmeteo/`). Open-Meteo picks the best models for that spot: the national weather services' high-resolution models where they exist (for example Météo-France AROME, DWD ICON-D2, UK Met Office), then ECMWF and GFS. Icons come from the hourly weather code, whose rain intensity follows the hour's amount (light, moderate, heavy). There is no calibration or blending. An IPMA outage inside Portugal is shown as an error, not replaced.

### Daily summary (`domain/util/DaySummary.kt`)
A day's icon and chance of rain describe the waking hours, **07:00 to midnight**, not the whole 24 hours:
- The day shows rain if it rains for at least 2 of those hours. The icon is then the **most frequent** kind of rain (light rain, rain, heavy rain, thunder…), not the strongest.
- Otherwise the icon is the most frequent sky.
- The chance is the highest chance in those hours.
- 3-hourly rows count for three hours. Days without hourly data (from about day 7) keep IPMA's own daily value.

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
│   ├── remote/        IPMA forecast, Open-Meteo forecast (outside Portugal) and Geocoding, GitHub releases (Retrofit + kotlinx.serialization)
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
  - mapping a real IPMA response (Póvoa de Varzim) and the icon for each weather type;
  - choosing IPMA in Portugal and Open-Meteo elsewhere, and mapping Open-Meteo;
  - the daily summary;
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
| [IPMA](https://www.ipma.pt/) | Forecast | Open data; credit IPMA |
| [Open-Meteo](https://open-meteo.com/) | Forecast outside Portugal and place search | CC BY 4.0; free for non-commercial use, commercial use needs a plan |
| [OpenStreetMap](https://www.openstreetmap.org/copyright) | Base map | ODbL; follow the tile usage policy |

Attributions are shown in the app under **Settings → Data and attribution** and in the map footer. Before any public release, check each service's current terms. In particular, use a tile provider with its own plan rather than the public OpenStreetMap servers.

## Known limitations

- Cards are translucent but do not blur the background. Real blur would need a library such as Haze; the effect is centralised in `GlassCard`.
- IPMA's forecast is per municipality, so it is less detailed between locations, and it has no rain amounts, pressure, visibility or gusts.
- Rain alerts depend on the background refresh, which Android may delay.

## License

No license has been chosen yet, so all rights are reserved by default.
