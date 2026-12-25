# Playnite Companion

An Android app (Kotlin, Jetpack Compose, Material 3) that browses a Playnite game library from a phone on the same local network. The companion bridge that serves the library runs on the Windows PC and is not part of this repository.

## What the app does

- Fetches the game library from the bridge at `/games` and cover art from `/game-cover/{id}`.
- Shows the library as an adaptive cover grid or a detailed list, with game counts, installed count, and total playtime.
- Search by name, filter by source, platform, installed state, and favorites, and sort by name, playtime, or source.
- Opens a game detail screen with cover, source, platform, installed state, install directory, playtime, and game ID.
- Marks favorites, persisted locally, and filters to favorites only.
- Picks a random game from the currently filtered list.
- Opens a Library statistics screen with totals, installed and played percentages, average playtime, a breakdown by source, and the most-played games.
- Keeps the last successfully fetched library on disk as an offline fallback and shows when cached data is being displayed.
- Lets you change the bridge address in Settings, test the connection with a game count, and reset to the default address.
- Remembers the server address, grid/list preference, and favorites across launches.
- Uses Android string resources throughout the UI and adapts content widths for tablets and landscape screens.

## Requirements

- JDK 17
- Android SDK with compileSdk 36 (minSdk 26, targetSdk 35)
- Gradle wrapper 8.13 (bundled), Android Gradle Plugin 8.13.1, Kotlin 2.2.21

## Build and test

From the project root on Windows:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:compileDebugAndroidTestKotlin
.\gradlew.bat :app:lintDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The unit suite currently has 71 JVM tests covering the data layer, server-scoped cache, URL handling, filtering, sorting, statistics, and playtime formatting. There are also 11 instrumented Compose UI tests for the library and statistics screens under `app/src/androidTest`; they compile with `compileDebugAndroidTestKotlin` and run on a connected device or emulator with `./gradlew :app:connectedDebugAndroidTest`.

A GitHub Actions workflow at `.github/workflows/android.yml` runs the unit tests, lint, and debug build on pushes and pull requests once the repository is hosted on GitHub.

## First run

1. Make sure the phone and PC are on the same Wi-Fi network.
2. Start the Playnite bridge on the PC. The app defaults to `http://192.168.1.222:9999`.
3. Open **Settings** from the library screen and enter your bridge address, for example `http://192.168.1.50:9999` or just `192.168.1.50:9999`. **Test connection** shows how many games it found. **Save** applies the address and refreshes the library.

The manifest allows cleartext HTTP traffic because the bridge is a local-network service.

## Server contract

The Android client expects the bridge to expose two endpoints.

### `GET /games`

Returns a JSON array in the Playnite library export shape, for example:

```json
[
  {
    "Id": "8985c04b-1a69-4763-975b-887dc8280664",
    "Name": "XCOM 2",
    "Source": { "Id": "65ef6ac7-ffcf-4de9-8d53-d3af5db4129e", "Name": "Epic" },
    "Platforms": [
      {
        "Id": "a7e7f43f-7a27-4b92-b8ba-efa56cd54001",
        "Name": "PC (Windows)",
        "SpecificationId": "pc_windows",
        "Icon": null,
        "Cover": null,
        "Background": null
      }
    ],
    "Playtime": 0,
    "InstallDirectory": null
  }
]
```

Fields other than `Id` and `Name` may be null or absent. Unknown fields are ignored. `Source.Name` may be null, in which case the app shows "Unknown". See `app/src/test/resources/games-example.json` for a full 1,218-game sample of the expected shape.

### `GET /game-cover/{id}`

Returns the cover image for the game with the matching `Id`. The app loads it with Coil and crops it into a 2:3 poster area. A missing or failed image shows a letter placeholder.

## Data notes

- Playnite reports `Playtime` in seconds. The app stores the raw value as `playtimeSeconds` and exposes `playtimeHours` by dividing by 3600. For example SMITE's `7599780` seconds displays as about `2,111 h`.
- `isInstalled` is derived from a non-blank `InstallDirectory`.
- `Platforms` is treated as a list of zero or more platforms and is joined for display.
- The offline cache stores the normalized server URL alongside the games. Switching to a different bridge never shows another server's cached library, while cache files written before this field existed are still accepted as a legacy fallback.
- Fetching, JSON parsing, and cache reads and writes run on `Dispatchers.IO`.
- The client was verified against a live bridge serving 1,658 games in this shape, including JPEG cover responses from `/game-cover/{id}`.

## Architecture

The app uses a single-activity Compose setup with manual dependency injection through `AppContainer`.

| Path | Responsibility |
|---|---|
| `MainActivity.kt` | Hosts `PlayniteApp` inside `PlayniteCompanionTheme` |
| `PlayniteApplication.kt`, `AppContainer.kt` | Owns the HTTP client, cache, and repositories |
| `data/model/Game.kt` | Serializable Playnite models plus display helpers |
| `data/ServerUrl.kt` | Normalizes user-entered server addresses |
| `data/remote/PlayniteApi.kt` | Ktor client, timeouts, status checks, cover URLs, friendly errors |
| `data/cache/GamesCache.kt` | Atomic JSON file cache of the last successful fetch |
| `data/GameRepository.kt` | Combines remote fetches with the cached fallback |
| `data/settings/` | DataStore-backed settings and favorites repositories |
| `domain/LibraryFilters.kt` | Pure filtering, sorting, option lists, playtime formatting |
| `domain/LibraryStats.kt` | Pure aggregate statistics |
| `ui/LibraryViewModel.kt`, `ui/LibraryUiState.kt` | Unidirectional state for all screens |
| `ui/PlayniteApp.kt` | Navigation between library, detail, settings, and statistics |
| `ui/library/` | Library screen, search, filters, banners, grid and list layouts |
| `ui/detail/GameDetailScreen.kt` | Game detail screen |
| `ui/settings/SettingsScreen.kt` | Server address settings and connection test |
| `ui/stats/StatsScreen.kt` | Library statistics and most-played breakdown |
| `res/values/strings.xml` | All user-facing UI strings and plurals |
| `ui/theme/` | Material 3 theme, typography, and colors |
| `src/test/`, `src/androidTest/` | JVM unit tests and instrumented Compose UI tests |
| `.github/workflows/android.yml` | CI for unit tests, lint, and debug build |

### State flow

1. `LibraryViewModel` observes `SettingsRepository.settings` and `FavoritesRepository.favorites`.
2. When the server address is available it immediately shows the cached library if one exists, marked as cached, and starts a fetch.
3. A successful fetch replaces the list, updates the cache, and clears the offline flag.
4. A failed fetch keeps any games already on screen and shows a dismissible error banner, or falls back to the cached library when nothing is loaded yet.
5. Filter, search, sort, favorites-only, and view-mode changes recompute the visible list and stats locally.
6. The statistics screen renders the same `LibraryStats` snapshot, and tapping a most-played game opens its detail screen.

## Status against the roadmap

Completed or substantially implemented:

- Foundation cleanup: obsolete Compose compiler option removed, deprecated `Divider` usage removed, stale mock assets deleted, reference export moved into test resources, project initialized as a git repository.
- Data accuracy: seconds-to-hours conversion, installed derivation, unknown source/platform fallbacks, model and full-fixture parsing tests.
- Reliability: timeouts, explicit HTTP status handling, friendly error mapping, loading/empty/error states, retry, pull-to-refresh, ViewModel state, applied custom theme.
- Library browsing: search, filters, sorting, grid/list toggle, stats header, offline banner, favorites, random picker, detail screen, statistics screen.
- Configuration and offline: settings screen with validation and connection test, DataStore persistence, server-scoped JSON offline cache, legacy cache compatibility.
- Polish and quality: all UI text in Android string resources with plurals, responsive max-width layouts for detail, settings, and statistics, 71 unit tests, 11 instrumented Compose UI tests, Android lint, and a GitHub Actions workflow.

Not yet done or deliberately deferred:

- Automatic server discovery (mDNS/NSD) so the app can find the bridge without manual address entry. This needs the bridge to advertise a service.
- Remote launch, wake-on-LAN, and server-side actions. These need new endpoints on the bridge.
- A shared token or other auth between phone and bridge, and tighter network security for cleartext traffic.
- Room for the offline cache. A single JSON file was chosen instead to avoid adding a code-generation plugin for one small cached list.
- Renaming the placeholder `com.example.playnitecompanion` package and application ID. This changes the installed app identity, so it needs a chosen name and a reinstall.
- Translations beyond the default English strings, release signing and a release build configuration, and executing the instrumented UI tests on a device or emulator as part of CI.

## Implementation choices worth knowing

- Dependencies were added for Navigation Compose, Lifecycle ViewModel Compose, Lifecycle Runtime Compose, DataStore Preferences, Material Icons Core, Ktor MockEngine, and kotlinx-coroutines-test.
- The cache lives at `filesDir/games-cache.json`, writes atomically via a temp file, and records the normalized server URL that produced it.
- The default server address remains `http://192.168.1.222:9999` for compatibility with the original setup and can be changed in Settings.
- `targetSdk` remains 35. Android lint suggests newer dependency versions and target SDK 36; those were left unchanged to keep this pass focused on application behavior.
