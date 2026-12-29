# Céu — weather for Android

**Céu** (Portuguese for "sky") is a native Android weather app written in Kotlin with Jetpack Compose and Material 3. It is made to be **simple for older people**: big, clear text, few buttons and one sentence that says what the day will bring. It shows only **IPMA's official forecast** (Instituto Português do Mar e da Atmosfera), for places in Portugal (mainland, Madeira and the Azores), and IPMA's weather warnings. It is light enough for weak phones: a plain colour gradient behind the forecast, and a gently animated weather icon that can be turned off in Settings (off by default on phones with less than 3 GB of memory).

The UI is in European Portuguese by default, with English available in Settings, and uses metric units. All visual assets are original: hand-drawn vector condition icons, the system Roboto font and Material Symbols. No third-party logos, icon sets or fonts are bundled.

- Package: `pt.ceu.app` · Version 0.3.9
- Android 8.0 (API 26) or newer · targets API 35

## Features

### Main screen
- **One page per place**, swiped sideways, with page dots at the top.
- **The page colour follows the weather** of the place on screen (blue sky, grey clouds, dark night, rain, storm, snow, fog), fading to dark so the text stays easy to read.
- **Now**: the place, the temperature with its icon, the condition, the day's high and low, and one sentence for the next hours ("Chuva a partir das 13:00. Leve guarda-chuva.").
- **IPMA warnings** for the place's district as one small coloured triangle per colour (yellow, orange, red); a tap shows the period and IPMA's text.
- **Por hora**: the next 48 hours in a sideways strip, with the chance of rain and the wind (speed and an arrow for its direction).
- **Próximos dias**: up to 10 days in a sideways strip, with high, low, chance of rain and the day's strongest wind. **Tap a day** to see its hours.
- **Pull down** or tap "Atualizar agora" to refresh.

### Places
- "Locais" opens a panel over the main screen: tap a place to see it, "Remover" (with a confirmation) to take it off the list.
- "Adicionar uma terra" searches **IPMA's own list of 423 places**, the same as IPMA's app, without minding accents or capitals.
- "Usar onde estou" adds the current place (approximate location only).

### Settings
- Rain alerts.
- Language: Portuguese (default) or English.
- Zoom: makes everything in the app bigger or smaller (60% to 140%), so more or fewer hours and days fit across the screen, on top of the phone's own text size.
- Animations: the big weather icon moves gently (the hour and day icons are still); turn it off for a still, lighter app.
- Updates: checks this repository's latest GitHub release and downloads and installs it.
- About and data attribution.

### Home screen widget
- A Glance widget with the current temperature and condition for your first place.

### Offline and background
- The last forecast is cached per place, with an "Atualizado há X min" label.
- A background refresh runs every hour with WorkManager, only when a network is available. It also updates the widget and sends rain alerts.

## Data source: IPMA (open data, no key)

Everything comes from IPMA (`data/remote/ipma/Ipma.kt`):
- **Places:** 423, one in every municipality plus islands and beaches (`public-data/forecast/locations.json`). It is also the list the place search uses. The forecast uses the nearest one, up to 25 km away; farther than that the place is outside IPMA's coverage and the app says so.
- **Forecast** (`public-data/forecast/aggregate/{id}.json`): hourly for about 3 days, every 3 hours up to day 6, and daily for 10 days. Temperature, sky, chance of precipitation, precipitation intensity, humidity, wind, feels-like (UTCI), daily min/max and UV.
- **Warnings** (`open-data/forecast/warnings/warnings_www.json`): yellow, orange and red warnings for the place's warning area that have not ended yet. If they fail to load, the forecast still shows.
- **Icons follow IPMA's weather type and intensity.** Types that already say it ("chuva fraca", "aguaceiros fortes") are used as given; the generic rain types (rain, showers, spells of rain) take IPMA's intensity: weak = light rain, moderate = rain, strong = heavy rain. Drizzle, fog, snow, hail and thunder have their own icons.
- **Chance of rain:** hourly rows carry it every 3 hours, for the 3 hours ending then; the hours in between take that value.
- Sunrise and sunset are calculated on the device.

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

### Release build
`./gradlew assembleRelease` builds the APK that is published (`app/build/outputs/apk/release/`): shrunk and optimised by R8, not debuggable, and with Compose's start-up profiles, so it scrolls much more smoothly than the debug build. It is signed with the machine's debug key, so it installs over earlier APKs from the same machine.

### Publishing an update
The in-app updater reads the latest [GitHub release](https://github.com/pedrosilva817/Ceu/releases) and installs its `.apk` asset.

1. Bump `appVersionName` in `app/build.gradle.kts` (the version code is derived from it) and commit.
2. Run `.\scripts\release.ps1 -Notes "What changed"`. It tests, builds the release APK, pushes and creates the release `v<version>` with it (requires the GitHub CLI).

Without a PC: on GitHub, **Actions → Publicar versão → Run workflow** does the same from `main`. It needs the repository secret `SIGNING_KEYSTORE_BASE64` (the `debug.keystore` that signed the earlier APKs, in base64) and refuses to publish an APK signed with any other key.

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
│   └── util/          Units, sunrise/sunset, DaySummary, rain alerts
├── data/
│   ├── remote/        IPMA places, forecast and warnings, GitHub releases (Retrofit + kotlinx.serialization)
│   ├── local/         Room: saved locations and forecast cache
│   ├── prefs/         DataStore preferences and the language
│   ├── repository/    Repository implementations
│   ├── location/      Approximate device location
│   ├── notifications/ Rain alerts
│   └── sync/          WorkManager periodic refresh
├── di/                Hilt modules
├── ui/                Compose screens and ViewModels (main, places panel, settings)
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
| Build | AGP 8.7, Kotlin 2.1, KSP, Gradle 8.11 |

## Tests

- **Unit tests** (`app/src/test`), run against sample JSON responses:
  - mapping a real IPMA response (Póvoa de Varzim) and the icon for each weather type;
  - places outside IPMA's coverage, warnings and the place search;
  - the daily summary;
  - unit conversions and sunrise/sunset;
  - mapping to the main-screen UI state;
  - version comparison and rain-alert rules.
- **UI test** (`app/src/androidTest`): `MainScreenTest` checks the error message and retry button.

## Accessibility

- Every hour, day and card has a full TalkBack description, and section titles are marked as headings.
- Text uses `sp` and follows the system font scale.
- Buttons are large and named in words; removing a place asks first.

## Data and attribution

| Source | Used for | Terms |
|---|---|---|
| [IPMA](https://www.ipma.pt/) | Forecast, warnings and the list of places | Open data; credit IPMA |

The attribution is shown in the app under **Settings → Sobre o Céu**.

## Known limitations

- IPMA's forecast is per municipality, so it is less detailed between places. Places outside Portugal are not covered.
- Rain alerts depend on the background refresh, which Android may delay.

## License

No license has been chosen yet, so all rights are reserved by default.
