# Playnite Companion

An Android app (Kotlin, Jetpack Compose, Material 3) that browses and controls a Playnite game library from a phone on the same local network. The companion bridge is a Playnite plugin called **Playnite Companion Bridge** (the internal source folder remains `C:\Users\knour\Documents\MiniServer\mini_server` for compatibility).

## Download the bridge installer

The bridge installer is published on GitHub Releases.

- **Windows one-click installer:** [PlayniteCompanionBridge-Setup.exe](https://github.com/YamanKoudmani/PlayniteCompanion/releases/latest/download/PlayniteCompanionBridge-Setup.exe)
- **Playnite extension package:** [PlayniteCompanionBridge.pext](https://github.com/YamanKoudmani/PlayniteCompanion/releases/latest/download/PlayniteCompanionBridge.pext)
- **All releases:** [github.com/YamanKoudmani/PlayniteCompanion/releases](https://github.com/YamanKoudmani/PlayniteCompanion/releases)

The Windows installer embeds the bridge payload. Run it on the PC that has Playnite installed; it installs the bridge, stops Playnite during setup, cleans up the old development override when possible, and restarts Playnite automatically.

## What the app does

- Guided, swipeable first-run setup wizard with four visual pages: welcome, a clear PC bridge installation page with numbered steps and a one-click installer name, automatic PC discovery with manual fallback, and pairing. Primary action buttons are large branded gradient buttons. The PC bridge page includes clickable **Download Playnite** and **Open GitHub bridge page** links plus a copyable repository address, and an annotated screenshot of Playnite's top bar showing the phone button to tap for the pairing code.
- LAN auto-discovery of the PC via UDP broadcast, with manual address entry as a fallback.
- Easy pairing: enter the current 6-digit code shown in Playnite and the app stores a persistent access token.
- Library browsing as an adaptive cover grid or detailed list, with search and filters for source, platform, genre, tag, installed state, played state (Played and Unplayed), and favorites, plus clearly labeled sorting by name, highest playtime, recently played, or source.
- Rich game detail screen with description, genres, tags, developers, publishers, release date, critic/community/user scores, store links, playtime, installed state, install directory, and game ID.
- Remote action from the detail screen: Play on PC. It is enabled only when Playnite reports the game as installed; uninstalled games show a short hint to install the game in Playnite or the game launcher first. Remote install was intentionally removed from the app.
- Wake-on-LAN: the PC MAC address is saved during pairing. If the PC is asleep, the Play action and the offline error screen can wake it, wait for the bridge, and continue.
- Automatic recovery: failed library refreshes retry silently with exponential backoff until the bridge answers again.
- Per-server offline snapshots: each bridge address keeps its own cached library.
- Library statistics screen with totals, installed/played percentages, average playtime, source breakdown, and most-played games.
- Persistent offline cover cache: cover images are stored in a 1 GB Coil disk cache that ignores HTTP expiry, and the bridge serves lightweight resized covers (360px grid, 720px detail) so browsed images keep working when the PC is off.
- Playtime freshness: the bridge supplements Playnite's `Playtime` with Steam's local `localconfig.vdf` minutes where Playnite's database is stale, and merges Steam `LastPlayed` timestamps into `LastActivity` for the Recently played sort.
- Settings screen with connection status, health test, pairing info, PC MAC address, re-pair/change server, and disconnect.
- Favorites, view mode, server details, token, MAC address, and onboarding state persist locally.
- All UI text lives in Android string resources and layouts constrain content width on tablets and landscape screens.

The app identity is `dev.knour.playnitecompanion` (application ID and package). Installing it is a fresh app identity compared with the earlier `com.example` build.

### Brand and visual identity

The custom mark is an open white **C** ring around a rounded play prism with a warm amber pairing spark, set on an indigo-to-teal gradient squircle. It is used for the adaptive app icon and monochrome launcher icon, the onboarding welcome page, the library top bar, the Settings About card, and inside the large branded Play on PC button. The wizard primary buttons use a large 68dp indigo-blue-teal gradient action style. The Material 3 theme uses the same brand palette by default (`dynamicColor` is opt-in). The Playnite plugin's top-bar phone button uses a custom white modern smartphone with three signal waves icon matching the Playnite Companion Bridge mark, and the onboarding instructions include an annotated screenshot of that button in Playnite's top bar.

## Requirements

- JDK 17
- Android SDK with compileSdk 36 (minSdk 26, targetSdk 35)
- Gradle wrapper 8.13 (bundled), Android Gradle Plugin 8.13.1, Kotlin 2.2.21
- Playnite on Windows with the **Playnite Companion Bridge** plugin loaded

## Build and test

From the project root on Windows:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:compileDebugAndroidTestKotlin
.\gradlew.bat :app:lintDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The JVM suite has 116 tests covering the data layer, per-server cache, URL handling, Ktor API client behavior, auth headers, pairing, health, detail parsing, discovery parsing, Wake-on-LAN packets, filtering, sorting, statistics, and playtime formatting. There are 16 instrumented Compose UI tests under `app/src/androidTest`; they compile and can be run on a connected device or emulator with `./gradlew :app:connectedDebugAndroidTest`.

A GitHub Actions workflow at `.github/workflows/android.yml` runs unit tests, lint, and the debug build on pushes and pull requests once the repository is hosted on GitHub.

## First run

1. Make sure the phone and PC are on the same Wi-Fi network.
2. Start Playnite on the PC. The Playnite Companion Bridge starts with it on TCP port 9999 and listens for discovery on UDP port 9998. Allow Playnite through Windows Firewall on private networks for both ports.
3. Install the new APK and open it. The setup wizard opens because this is a new app identity. Swipe through the four pages or use the large bottom action button: welcome, install the PC bridge, find your PC, then pair.
4. If the bridge is not installed yet, the second page explains it in three numbered steps. On the PC, download and run [PlayniteCompanionBridge-Setup.exe](https://github.com/YamanKoudmani/PlayniteCompanion/releases/latest/download/PlayniteCompanionBridge-Setup.exe). It installs the bridge into Playnite, cleans up the old development override when possible, and restarts Playnite automatically. Then tap **Find my PC**.
5. Tap **Scan network** to find the PC automatically, or enter its address manually (default `http://192.168.1.222:9999`).
6. Read the pairing code shown in the Playnite notification ("Playnite Companion Bridge pairing code: ...") or in Playnite under Settings / Extensions / Playnite Companion Bridge. Enter it and tap **Pair & connect**.
7. The library loads. Later, use **Settings** to test the connection, pair a new device or change servers, or disconnect.

Pairing codes change every time Playnite starts. Already paired phones keep their saved token. To pair a new phone, click the phone icon in Playnite's top bar, check the notification, or open Playnite Companion Bridge settings.

### Wake-on-LAN

Wake-on-LAN requires the PC BIOS and network adapter to allow wake-on-LAN and the PC to stay connected to power/network while asleep. The app saves the primary Ethernet MAC address returned during pairing. If the PC is unreachable and a MAC is saved, detail actions and the library error screen offer to wake it and then retry automatically. A wired connection is strongly recommended.

### Offline use

The app keeps one JSON snapshot per server address under `filesDir/games-cache/`. Switching back to a previously used server shows its saved snapshot immediately while refreshing. Legacy single-file cache entries from earlier builds are accepted as a fallback.

## Server contract (Playnite Companion Bridge v2.0)

Base URL: `http://<pc>:9999`. All endpoints except `/health`, `/pair`, and UDP discovery require `Authorization: Bearer <token>`. The cover endpoint also accepts `?token=<token>` so image loaders can fetch covers.

### `GET /health` (public)

```json
{"Status":"ok","Name":"MY-PC","Version":"2.0","Port":9999,"AuthRequired":true,"Pairing":true,"ApiVersion":2}
```

Used instead of downloading the full library for connection tests and Wake-on-LAN polling.

### `POST /pair` (public)

Request body `{"Code":"123456","DeviceName":"My Phone"}` using the current pairing code. Returns `{"Token":"...","ServerName":"MY-PC","MacAddress":"AA:BB:CC:DD:EE:FF"}`. An invalid code returns HTTP 400 with an error message.

### `GET /info` (auth)

Returns `{"Name","Version","Port","MacAddress"}` for the paired server.

### `GET /games` (auth)

Returns an array of library summaries. Each entry includes `Id`, `Name`, `Source`, `Platforms`, `Playtime` (effective seconds, merging Playnite's value with Steam local playtime when larger), `LastActivity` (epoch milliseconds, merging Steam `LastPlayed` when available), `InstallDirectory`, `IsInstalled` (authoritative Playnite install state), `Genres`, and `Tags`. `Source.Name` is resolved by the bridge from Playnite's library plugin when Playnite's own `Game.Source` is blank, so values show store names such as Steam, Epic, GOG, EA app, Battle.net, and Steam Family Sharing. Platform and genre lists are serialized as explicit DTOs without reference artifacts.

### `GET /games/{id}` (auth)

Returns rich details: `Id`, `Name`, `Description` (HTML tags stripped to plain text), `Source`, `Platforms`, `Playtime` (effective seconds), `LastActivity` (epoch milliseconds), `InstallDirectory`, `IsInstalled`, `Genres`, `Tags`, `Developers`, `Publishers`, `ReleaseDate {Year,Month,Day}`, `CriticScore`, `CommunityScore`, `UserScore`, and `Links [{Name,Url}]`.

### `GET /game-cover/{id}` (auth; supports `?token=`)

Supports an optional `w` query parameter (`64`–`1400` pixels). When supplied, the bridge serves a cached, proportionally resized JPEG (for example `w=360` for grid/list covers and `w=720` for detail covers), falling back to the original on resize failure. Without `w`, returns the best available image with the correct `Content-Type` based on the file extension (`image/jpeg`, `image/png`, `image/webp`, `image/x-icon`, etc.). Resolution order: `CoverImage` database path, `BackgroundImage`, largest non-icon image in the game's `library\files\<id>` folder, `Icon`, then for Steam games with a numeric store ID a cached Steam CDN cover download. Missing images return 404; the app shows a letter placeholder for those.

### `POST /launch/{id}` (auth)

Ask Playnite to start the game. Returns `{"Success":true|false,"Message":"..."}`. Launch depends on the game's Playnite play controller being available. There is no install endpoint; remote install is intentionally outside this app.

### `GET /search?q=` (auth)

Returns up to 200 `{Id, Name}` matches by name (available for future use; the app currently filters locally).

### UDP discovery (public)

Broadcast the UTF-8 payload `PLAYNITE_COMPANION_DISCOVER` to UDP port 9998. The bridge replies to the sender with:

```json
{"Service":"playnite-companion","Name":"MY-PC","Port":9999,"Version":"2.0","ApiVersion":2}
```

The Android client sends to both 255.255.255.255 and each interface's IPv4 broadcast address, waits up to 2.5 seconds, dedupes, and lists discovered PCs.

## Bridge source and deployment

- Source: `C:\Users\knour\Documents\MiniServer\mini_server` (internal folder name kept; manifest name is **Playnite Companion Bridge**, version 2.0)
- One-click Windows installer: [PlayniteCompanionBridge-Setup.exe](https://github.com/YamanKoudmani/PlayniteCompanion/releases/latest/download/PlayniteCompanionBridge-Setup.exe) from the [latest release](https://github.com/YamanKoudmani/PlayniteCompanion/releases/latest) (local copy in `dist\PlayniteCompanionBridge-Setup.exe`, source in `installer\PlayniteCompanionBridgeInstaller.cs`). It embeds the bridge payload, detects an already-running bridge, stops Playnite, installs the extension into `%APPDATA%\Playnite\Extensions\PlayniteCompanionBridge`, removes our old development-extension override from Playnite config when possible, and starts Playnite again. `--force --silent` are supported for unattended verification.
- Standard Playnite package: `dist\PlayniteCompanionBridge.pext` (zip with `extension.yaml` at the root) for installing from Playnite's extension UI.
- Installed copy on this PC: `%APPDATA%\Playnite\Extensions\PlayniteCompanionBridge`. The installer was run and Playnite restarted; health checks passed and Playnite loaded the plugin as **Playnite Companion Bridge** version 2.0.
- Main plugin: `mini_server.cs` (C# Playnite GenericPlugin using EmbedIO 3.5.2, .NET Framework 4.6.2)
- Settings view: `mini_serverSettings.cs` and `mini_serverSettingsView.xaml` show the current pairing code, instructions, and API address.
- Playnite loads the output directly from `bin\Debug` via the development extension entry in Playnite's `config.json`.
- Previous plugin files are backed up in `mini_server\backup_v1\`.
- Build with Visual Studio Build Tools MSBuild (`/p:Configuration=Debug`). If Playnite is running, `bin\Debug\mini_server.dll` is locked: compile succeeds into `obj\Debug`, then close Playnite, copy `obj\Debug\mini_server.dll` to `bin\Debug\mini_server.dll`, and start Playnite again. The lead already performed this deployment for the current build.
- The persistent access token is stored in the plugin user data folder as `companion_token.txt`. The 6-digit pairing code is regenerated each Playnite start and shown in a Playnite notification and the Playnite Companion Bridge settings view.

## Data notes from the live library

- Playnite reports `Playtime` in seconds. The app exposes `playtimeHours` by dividing by 3600. Playnite's own database was stale for 35 installed games (for example Dome Keeper and Baldur's Gate 3 showed 0), so the bridge now takes the maximum of Playnite's value and Steam's local `localconfig.vdf` playtime (converted from minutes) for Steam and Steam Family Sharing titles. Live checks then showed Dome Keeper at 3.45 h, Baldur's Gate 3 at 4.25 h, Space Marine 2 at 4.43 h, ARK: Survival Ascended at 7.42 h, and SMITE at about 2,113 h. Non-Steam stores keep Playnite's value.
- Steam `LastPlayed` timestamps are merged into `LastActivity` so the Recently played sort works for Steam games even when Playnite has no last-activity value.
- The app prefers Playnite's authoritative `IsInstalled` flag from `/games` and `/games/{id}`, falling back to a non-blank `InstallDirectory` only for older payloads or cached data.
- Playnite's `Game.Source` was blank for 1,652 of 1,658 live games. The bridge now derives the store from `Game.PluginId` mapped to the running Playnite library plugins. Live counts became Steam 761, Epic 605, GOG 228, Steam Family Sharing 31, EA app 28, and Battle.net 6.
- Platform lists were previously shared by JSON.NET and could serialize as `$circref` objects. The bridge now emits explicit DTO lists, so platform names load correctly for all 1,388 games that have platforms.
- Genres are populated for about 1,589 games. Playnite tags are currently empty in this library, so the Tag filter chip hides itself automatically.
- Covers: 1,615 of 1,659 games now return an image (1,612 JPEG and 3 icon responses). The remaining 44 are Epic entries with no cover, background, icon, or local image files in Playnite; the app shows the built-in initial-letter placeholder for them.

## Architecture

The app uses a single-activity Compose setup with manual dependency injection through `AppContainer`.

| Path | Responsibility |
|---|---|
| `MainActivity.kt` | Hosts `PlayniteApp` inside `PlayniteCompanionTheme` |
| `PlayniteApplication.kt`, `AppContainer.kt` | Owns the HTTP client, per-server cache, directories, and repositories |
| `data/model/Game.kt`, `GameDetail.kt` | Serializable library/detail models and display helpers |
| `data/model/ServerModels.kt` | Health, pairing, info, action, discovery models |
| `data/ServerUrl.kt` | Normalizes user-entered server addresses |
| `data/remote/PlayniteApi.kt` | Ktor client with bearer auth, health, pair, detail, launch, and cover token URLs |
| `data/discovery/ServerDiscovery.kt` | UDP broadcast discovery |
| `data/wol/WakeOnLan.kt` | MAC normalization, magic packet creation, broadcast send |
| `data/cache/GamesCache.kt` | Per-server atomic JSON snapshots with legacy fallback |
| `data/GameRepository.kt` | Combines remote fetches, details, pairing, actions, health with cache fallback |
| `data/settings/` | DataStore-backed server, token, MAC, onboarding, view mode, and favorites |
| `domain/LibraryFilters.kt` | Pure filtering by search, source, platform, genre, tag, installed, played/unplayed, favorites plus sorting by name, highest playtime, recently played, or source |
| `domain/LibraryStats.kt` | Pure aggregate statistics |
| `ui/LibraryUiState.kt`, `LibraryViewModel.kt` | Unidirectional state, onboarding/pairing state, detail loading, action states, auto-retry, Wake-on-LAN flow |
| `ui/PlayniteApp.kt` | Navigation between setup, library, detail, statistics, and settings |
| `ui/setup/SetupScreen.kt` | Swipeable four-page onboarding wizard with numbered one-click bridge install instructions, discovery, and pairing |
| `ui/components/BrandComponents.kt` | Brand logo composable and large gradient action button |
| `res/drawable/ic_logo_mark.xml`, `ic_launcher_foreground.xml`, `ic_launcher_background.xml` | Custom vector brand mark and adaptive launcher icon |
| `installer/`, `dist/` | One-click Playnite Companion Bridge setup executable and `.pext` package |
| `ui/settings/SettingsScreen.kt` | Connection status, health test, pairing info, change server, disconnect |
| `ui/library/` | Library screen, search, filters, Wake PC error recovery, grid/list layouts |
| `ui/detail/GameDetailScreen.kt` | Rich detail view with gated Play on PC action |
| `ui/stats/StatsScreen.kt` | Library statistics and most-played breakdown |
| `res/values/strings*.xml` | All UI strings and plurals across screens |
| `src/test/`, `src/androidTest/` | 116 JVM unit tests and 16 instrumented Compose UI tests |
| `.github/workflows/android.yml` | CI for unit tests, lint, and debug build |

### State flow

1. `LibraryViewModel` observes `SettingsRepository.settings` and `FavoritesRepository.favorites`.
2. With onboarding incomplete, the app shows SetupScreen. Discovery and pairing call the bridge and save server URL, token, MAC address, server name, and the completed flag.
3. Once paired, the cached snapshot for that server URL appears immediately if available, and a fresh authenticated fetch starts.
4. A successful fetch replaces the list, updates that server's cache, and clears the offline/error state. A failed fetch keeps current games and shows an error banner or cached fallback, then schedules silent retries with exponential backoff (3s up to 30s).
5. Detail navigation calls `GET /games/{id}` and shows the richer metadata. Play on PC warms the PC with Wake-on-LAN if needed, waits for `/health`, then retries the launch request once.
6. Filter, search, sort, favorites, played-only, and view-mode changes recompute the visible list and stats locally.

## Status against the requested follow-ups

Implemented in this pass:

1. Guided swipeable first-run setup wizard with clear numbered one-click bridge install instructions, discovery, manual address, and pairing.
2. Wake-on-LAN from the phone plus a gated Play on PC action. Remote install was removed from the app and bridge.
3. Package and application ID renamed to `dev.knour.playnitecompanion` (version 2.0, fresh app identity).
4. UDP broadcast auto-discovery with manual fallback.
5. Enriched game details from `/games/{id}` with description, genres, tags, companies, release date, scores, and links.
6. Fixed empty source data by deriving store names from Playnite library plugins.
7. Expanded Steam-style filtering: Played and Unplayed, genre, tag, installed, favorites, source, platform, and search, with a clearly labeled Sort control including Highest playtime and Recently played.
8. Token authentication with a per-launch pairing code and in-app pairing flow.
9. Automatic retry with exponential backoff and clear auth/network error messages; remote actions recover via Wake-on-LAN.
10. Added `/health` and switched connection tests and wake polling to it.
11. Per-server offline snapshots replace the single shared snapshot.
12. Fixed cover `Content-Type` detection by extension.
13. Fixed missing covers with multi-source image fallbacks, folder scanning, and Steam CDN caching; 44 Epic games with no local image still use the app placeholder.

Still open or worth noting:

- The new v2 APK has not yet been installed and exercised on the phone. The bridge API was smoke-tested live; the Android side passed compilation, unit tests, lint, and APK packaging.
- Wake-on-LAN only works when enabled in the PC BIOS and network adapter and on a network path that forwards broadcast magic packets (wired Ethernet is recommended).
- Remote install is intentionally not part of the app. Install games through Playnite or the game's store client, then refresh the library.
- The 44 Epic games with no local art could only be fixed by fetching art from an external source using game titles, which was not done without explicit approval. They show a letter placeholder.
- Wake-on-LAN wakes the hardware but cannot bypass the Windows sign-in screen. If the PC sleeps while signed in, the session and Playnite keep running and the bridge can answer at the lock screen, but the user still has to unlock Windows to see and play a launched game. If the PC was shut down or signed out, Playnite only starts after login. Options are disabling lock-on-wake while keeping the session alive, or configuring automatic sign-in plus Playnite auto-start (with its security tradeoffs).
- Translations beyond English, release signing, a tested release build, and running the instrumented tests on a device/CI remain.
- `targetSdk` remains 35 and lint reports dependency-update suggestions and unused legacy string resources.

## Implementation notes

- The app version is now 2.0 (versionCode 2).
- Dependencies: Navigation Compose, Lifecycle ViewModel/Runtime Compose, DataStore Preferences, Material Icons Core, Ktor Client/CIO/ContentNegotiation/Mock, Coil 2.7.0, kotlinx-serialization, kotlinx-coroutines-test.
- Default server address remains `http://192.168.1.222:9999`, now only used as the setup-screen starting value until discovery or manual entry.
- History: commits include the initial scaffold, the v1 feature batch, and the statistics/cache/strings/UI-test/CI batch. The v2 batch is the current change set.
