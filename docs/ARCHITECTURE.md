# VelvetWave Architecture

This document summarizes how **VelvetWave** (`com.aistudio.velvetwave`, namespace `com.example`) is organized, how state and playback flow through the app, and how adaptiveness and performance are engineered.

---

## Module & Package Layout

All production Kotlin sources live under `app/src/main/java/com/example/`:

| Package | Responsibility |
| :--- | :--- |
| `MainActivity.kt` / `VelvetWaveApp.kt` | Edge-to-edge host activity, adaptive navigation chrome (`VelvetWaveNavChromeScaffold`), supporting queue pane, Coil cache config & `onTrimMemory` handling |
| `data/` | Room database (`WAL` mode), DAOs, entities, DataStore `PreferencesRepository` (including `ECO_OPT_IN_MIGRATED_V1`), models, and `MusicRepository` |
| `domain/` | `AudioCodecCatalog`, `DeviceMusicScanner`, `DevicePerformanceManager`, `AlbumPaletteExtractor`, `MetadataExtractor`, `PlaylistCodec`, `IncomingAudioIntentParser`, `MediaStoreLibraryObserver`, `BoundedStreamReader`, `RecommendationEngine` |
| `home/` | `IntelligentHomeEngine` (single-pass dashboard stats & mixes), `HomeModels`, `FileAvailabilityChecker` |
| `library/` | `LibraryModels` (sorting, filtering, unified search with unfiltered/blank-query short-circuits) |
| `lyrics/` | `EmbeddedLyricsExtractor`, `LocalLyricsRepository`, `LyricsCacheStore`, `LyricsDiscoveryEngine`, `LyricsMatcher`, `LyricsModels`, `LyricsParser`, `LyricsProviders` (allowlisted HTTPS), `LyricsSyncEngine` |
| `player/` | `PlaybackService` (Media3 `MediaSessionService`), `PlaybackController`, `MediaNotificationManager`, `AudioEffectsManager`, `ParametricEqResampler`, `CrossfadeEngine`, `ReplayGainEngine` / `ReplayGainScanner`, `AudioDeviceMonitor`, `DeviceProfileMatcher`, `HapticEngine`, `VelvetMediaBrowseTree` |
| `settings/` | `SettingsModels`, `StorageAndDiagnosticsManager`, `CrashSafetyGuard`, `AppUpdateChecker` (HTTPS manifest + ETag refresh + SHA-256 verification) |
| `social/` | `LyricCardRenderer` (PNG export shared via non-exported `FileProvider` from `cacheDir/shared/`) |
| `ui/` | `VelvetWaveViewModel` plus Compose subpackages: `components/` (mini player, artwork, badges, controls), `home/`, `library/`, `screens/` (Discover, Library, Settings, modular Now Playing panes, Equalizer, Stats & Tools, Lyric Card Studio, Lyrics Search), `settings/`, and `theme/` (M3 Expressive theme, tokens, typography) |
| `widget/` | `VelvetPlayerWidgetProvider` (full adaptive player widget and compact mini bar widget) |

---

## State & Playback Flow

- **UI state:** `VelvetWaveViewModel` exposes `StateFlow` streams consumed via `collectAsStateWithLifecycle()`. Route-specific streams such as `sortedTracks` are collected inside each route rather than at the activity root to limit recomposition blast radius.
- **Playback ticks:** `PlaybackController` exposes playback position via a dedicated progress flow (`StateFlow<PlaybackProgress>`) and throttles ticker updates when `NowPlayingSheet` is collapsed (`maxOf(positionTickerIntervalMs, 400L)` when A-B loop is inactive) or paused.
- **Now Playing modularity:** `NowPlayingSheet.kt` coordinates three focused panes — `NowPlayingStagePane.kt`, `NowPlayingLyricsPane.kt`, and `NowPlayingQueuePane.kt` — and caches its vertical backdrop gradient `Brush` inside `drawBehind`.

---

## Adaptive Layout Strategy

Window adaptation uses `BoxWithConstraints` (available container dimensions rather than static screen constants):

| Mode / Viewport | Navigation Chrome | Mini Player & Content |
| :--- | :--- | :--- |
| Compact width | Bottom `NavigationBar` | Centered `MiniPlayerBar` (`maxWidth = 560dp`) above bottom bar; hidden on Settings |
| Medium / Expanded width (`RAIL`) | Scrollable `NavigationRail` | Floating `MiniPlayerBar` with `88dp` bottom clearance (`76dp` when `height < 480dp`) |
| Large (`SIDEBAR`) | `196dp` scrollable sidebar | Floating `MiniPlayerBar` + optional `264dp` Up Next supporting queue pane |
| Extra Large (`SIDEBAR`) | `228dp` scrollable sidebar | Floating `MiniPlayerBar` + optional `300dp` Up Next supporting queue pane |
| Short / Landscape (`height < 480dp`) | Scrollable rail/sidebar with compact spacing | `StagePlaybackPane` switches to side-by-side artwork + metadata row and inline seek timestamps (`height < 520dp` tightens sheet header) |

Edge-to-edge insets apply `WindowInsets.statusBars` on the root `Scaffold` and `WindowInsets.displayCutout` once on outer horizontal edges to prevent double padding.

---

## Performance & Eco Battery Mode

- **Hardware profiling (`DevicePerformanceManager`):** Tunes animation specs, bitmap budgets, and artwork sizes without falsely downgrading 2-core/4-core phones that have 4 GB+ RAM / 256 MB+ heap.
- **Zero-recomposition theme switches:** `VelvetWaveTheme`, `VelvetWaveArtworkOverlayTheme`, and `MiniPlayerBar` update accent scheme tokens directly instead of running per-frame `animateColorAsState` across the full app tree.
- **Coil & memory management:** Hardware bitmaps are enabled on Android 8+; memory cache stays warm across quick app switches and trims on background/low-memory signals.
- **Opt-in Eco Battery Mode:** Legacy `ecoHiFiMode = true` values are reset once via `ECO_OPT_IN_MIGRATED_V1` in `PreferencesRepository` until the user explicitly opts in under Settings.

---

## Network & Security Boundaries

- Cleartext HTTP is disabled globally (`usesCleartextTraffic="false"` and `res/xml/network_security_config.xml`).
- **App updates (`AppUpdateChecker`):** User-initiated HTTPS checks to `https://github.com/<owner>/<repo>/releases/latest/download/version.json` capped at 256 KB, opening validated `https://github.com/` links in the browser.
- **Optional online lyrics (`LyricsProviders`):** Restricted to `lrclib.net` and `api.lyrics.ovh` over HTTPS with host-allowlisted redirects and rate limiting.

---

## Test Suite Overview

All `22` local JVM & Robolectric test suites (`180` tests) live under `app/src/test/java/com/example/` and run without an emulator via:

```bash
./gradlew :app:testDebugUnitTest --no-configuration-cache
```

Key coverage areas include:
- **Playback, codecs & widgets:** `PlaybackServiceIntegrationTest`, `AudioCodecCatalogTest`, `AudiophileFeaturesTest`, `AudioIntentAndWidgetCompatTest`, `VelvetPlayerWidgetTest`
- **Adaptive UI, Home, Library & Mini Player:** `HomeAndMiniPlayerFixesTest` (compact/rail/landscape phone invariants), `IntelligentHomeTest`, `LibraryRedesignTest`, `LibraryAndQueueErgonomicsTest`, `Material3ExpressiveTest`
- **Lyrics, Settings, Updates & Safety:** `LyricsSystemTest`, `SettingsSystemTest`, `AppUpdateCheckerTest`, `SecurityHardeningTest`, `DeviceOptimizationTest`, `OptimizationSafetyTest`, `MissingFeaturesAndSafetyTest`, `NextPhaseFeaturesTest`, `VelvetWaveBugFixesTest`, `VelvetWaveDomainTest`
