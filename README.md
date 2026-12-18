# Céu — weather for Android

**Céu** (Portuguese for "sky") is a native Android weather app written in Kotlin with Jetpack Compose and Material 3. It shows forecasts for multiple locations behind a living, animated sky, and lets you switch between data sources: a free multi-model **blended forecast**, Portugal's official **IPMA** forecast, and **Windy** (with your own API key).

The UI is in European Portuguese by default, with English available in Settings, and uses metric units by default. All visual assets are original: hand-drawn vector condition icons, the system Roboto font and Material Symbols. No third-party logos, icon sets or fonts are bundled.

- Package: `pt.ceu.app` · Version 0.1.0
- Android 8.0 (API 26) or newer · targets API 35

## Features

### Main screen
- **One page per location**, swiped horizontally, with page dots in the top bar.
- **Animated sky background** that follows the current condition and time of day: clear day, starry night, clouds, rain (three depth layers with streaks, wind lean and ground mist), thunderstorm, snow and fog. It stays still when the system "Remove animations" setting is on.
- **Collapsing header**: the large temperature shrinks into a compact line pinned at the top as you scroll.
- **Hourly forecast** for the next 24 hours, with a "Now" marker and sunrise/sunset markers.
- **10-day forecast** with temperature range bars. **Tap any day** to open its hour-by-hour forecast, together with precipitation, max wind and gusts, sunrise/sunset, max UV and (for the blended forecast) how well the models agree.
- **Detail cards**: UV index, sun, wind (with compass), precipitation, feels-like, humidity and dew point, visibility and pressure. A card is hidden when the active source does not provide its data.
- **Top bar**: page dots, a source picker chip (for example "Open-Meteo Combinado", "IPMA", "Windy GFS"), map and locations.

### Locations
- Search for places worldwide (Open-Meteo Geocoding).
- Add your current location (approximate location only).
- Cards that preview each place's sky and temperature.
- Reorder by dragging, with accessible "Move up/down" alternatives; swipe to delete with "Undo".

### Model comparison
- Compare temperature, precipitation or wind over 48 hours or 10 days, as a line or bar chart.
- Highlights the point where the forecasts diverge most and says whether they agree.
- The lines differ by dash pattern as well as colour.

### Map
- The current temperature of each saved location, shown on an OpenStreetMap base map.

### Settings
- Default source.
- Windy API key, stored encrypted on the device and checked with a real request.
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

### Open-Meteo "Combinado" (default, free, no key)
Instead of relying on a single numerical model, Céu requests six global and regional models in **one free request** and blends them into one forecast:

| Model | Provider | Weight (first 48 h → later) | Range |
|---|---|---|---|
| ECMWF IFS 0.25° | ECMWF | 1.5 → 1.5 | 10 days |
| ICON (D2/EU/global) | DWD | 1.3 → 1.0 | ~7 days |
| UKMO | Met Office | 1.2 → 1.2 | ~7 days |
| ARPEGE/AROME | Météo-France | 1.3 → 0.9 | ~4 days |
| GFS | NOAA | 1.0 → 1.0 | 10 days |
| GEM | ECCC (Canada) | 0.8 → 0.8 | 10 days |

How the blend works (`domain/util/ForecastBlender.kt`):
- **Continuous values** (temperature, feels-like, wind, gusts, pressure, humidity, cloud cover, UV) are weighted averages. A model contributes only while it has data for that hour or day.
- **Wind direction** is a vector mean, weighted by wind speed.
- **Precipitation probability** is the weighted share of models that predict precipitation. When models provide their own probability, the two are averaged.
- **Condition**: a weighted majority first decides whether it is wet or dry, then the strongest condition within that group wins.
- **Model agreement**: the spread between the warmest and coldest model is shown in each day's detail sheet, for example "Good (1° difference) · 6 models".

### IPMA (free, no key, Portugal only)
- The official forecast from the Portuguese Institute for Sea and Atmosphere.
- Uses the nearest of IPMA's 35 forecast points (district capitals and islands) within 60 km. Outside that range the app suggests switching to Open-Meteo.
- Hourly data for about 3 days, then 3-hourly; daily forecast for 10 days.
- Provides precipitation probability but not amounts.

### Windy Point Forecast API (optional, your own key)
- Models: GFS, ICON, ICON-EU and AROME. AROME covers France and its surroundings only.
- Windy appears in the source picker only after a key is configured.
- The free *Trial* key returns **intentionally scrambled data**; it is only useful for testing the integration. Real data requires a paid Windy plan.

## Getting started

### Requirements
- Android Studio Ladybug (2024.2) or newer.
- JDK 17. The one bundled with Android Studio works.
- Android SDK 35.

### Build and run
1. Clone the repository and open it in Android Studio (**File → Open**).
2. Copy `local.properties.example` to `local.properties`. Android Studio fills in `sdk.dir`. `local.properties` is git-ignored.
3. Optional: add a Windy key (see below).
4. Let Gradle sync, then run the **app** configuration.

From the command line (the Gradle Wrapper is included; `JAVA_HOME` must point to a JDK 17):

```bash
./gradlew assembleDebug              # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest          # unit tests
./gradlew connectedDebugAndroidTest  # UI tests, needs a device or emulator
```

On Windows use `.\gradlew.bat`.

### Windy API key (optional)
The key is **never stored in the source code or the repository**. Provide it in one of two ways:

- **In the app (recommended):** **Locations → ⋮ → Settings → Windy key → Save and test** (in the app: *Localizações → ⋮ → Definições → Chave da Windy → Guardar e testar*). The key is kept on the device in `EncryptedSharedPreferences`.
- **For local development:** add `windy.api.key=YOUR_KEY` to `local.properties`. The key is injected into `BuildConfig` of your local build only. A key entered in the app takes precedence.

Create keys at <https://api.windy.com/keys> and choose **Point Forecast API**.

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
│   └── util/          Units, sunrise/sunset, condition rules, ForecastBlender, comparison, rain alerts
├── data/
│   ├── remote/        Open-Meteo, IPMA, Windy, Geocoding (Retrofit + kotlinx.serialization)
│   ├── local/         Room: saved locations and forecast cache
│   ├── prefs/         DataStore preferences and the encrypted key store
│   ├── repository/    Repository implementations
│   ├── location/      Approximate device location
│   ├── notifications/ Rain alerts
│   └── sync/          WorkManager periodic refresh
├── di/                Hilt modules
├── ui/                Compose screens and ViewModels (main, locations, compare, settings, map)
└── widget/            Glance widget
```

Design notes:
- **Single domain model.** Each source implements `WeatherProvider` and maps its response to `Forecast` in normalized units (°C, km/h, mm, hPa). A `null` field means the source does not provide it, and the UI hides that card.
- **Multi-model requests.** Open-Meteo returns each model's columns with a suffix (for example `temperature_2m_gfs_seamless`). The mapper splits them per model before blending.
- **Windy mapping.** It converts K → °C, m/s → km/h, m → mm and Pa → hPa using the response's own `units`. Wind comes from the u/v components, and "last 3 h" precipitation is spread over the real step between points. Windy has no weather-condition field, so the condition is derived from cloud cover, precipitation and its type, CAPE and humidity.
- **Errors.** No network, timeouts, a missing or invalid key, rate limits, server errors and locations outside coverage each show a clear message. Transient errors are retried with exponential backoff.

### Adding a source
1. Add an entry to `ForecastSource`, with its name and attribution.
2. Implement `WeatherProvider`, with its DTOs and a mapper to `Forecast`.
3. Register it in `di/DataModule.kt` with `@Binds @IntoMap @SourceKey(ForecastSource.NEW)`.

The UI needs no changes: the source picker, the comparison screen and Settings all read sources from `ProviderRegistry`.

## Tech stack

| Area | Library |
|---|---|
| UI | Jetpack Compose (BOM 2024.12), Material 3, Navigation Compose |
| DI | Hilt |
| Networking | Retrofit, OkHttp, kotlinx.serialization |
| Storage | Room, DataStore, EncryptedSharedPreferences |
| Background | WorkManager (Hilt worker) |
| Widget | Jetpack Glance |
| Map | osmdroid (OpenStreetMap) |
| Build | AGP 8.7, Kotlin 2.1, KSP, Gradle 8.11 |

## Tests

- **Unit tests** (`app/src/test`), run against sample JSON responses:
  - mapping for Open-Meteo (one model and several), Windy and IPMA;
  - the forecast blender;
  - unit conversions and sunrise/sunset;
  - mapping to the main-screen UI state;
  - model comparison, chart ticks and rain-alert rules.
- **UI test** (`app/src/androidTest`): `SourceSwitchTest` checks switching sources in the main-screen picker.

## Accessibility

- Every hour, day and card has a full TalkBack description, and section titles are marked as headings.
- Text uses `sp` and follows the system font scale.
- Chart lines differ by dash pattern, not only colour.
- Drag-to-reorder has button alternatives.
- Animations stop when the system's "Remove animations" setting is on.

## Data and attribution

| Source | Used for | Terms |
|---|---|---|
| [Open-Meteo](https://open-meteo.com/) | Blended forecast and place search | CC BY 4.0; free for non-commercial use, commercial use needs a plan |
| [IPMA](https://api.ipma.pt/) | Official forecast for Portugal | Open data; credit IPMA as the source |
| [Windy](https://api.windy.com/) | Point forecast (own key) | Windy API terms; attribution required |
| [OpenStreetMap](https://www.openstreetmap.org/copyright) | Base map | ODbL; follow the tile usage policy |

Attributions are shown in the app under **Settings → Data and attribution** and in the map footer. Before any public release, check each service's current terms. In particular, use a tile provider with its own plan rather than the public OpenStreetMap servers.

## Known limitations

- Cards are translucent but do not blur the background. Real blur would need a library such as Haze; the effect is centralised in `GlassCard`.
- Windy provides no UV index, visibility or precipitation probability, so those cards are hidden when Windy is the source. Its pressure is surface pressure, not reduced to sea level.
- IPMA covers Portugal only, at 35 fixed points, and gives no precipitation amounts.
- The blended forecast has no correction from real-time observations, so local effects (sea breeze, coastal fog) can be missed.
- Rain alerts depend on the background refresh, which Android may delay.

## License

No license has been chosen yet, so all rights are reserved by default.
