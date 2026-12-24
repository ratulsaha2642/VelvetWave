# Changelog

All notable changes to **VelvetWave** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and release tags follow Semantic Versioning (`vMAJOR.MINOR.PATCH`).

## [Unreleased]

### Added
- MIT License (`LICENSE`) added for open-source distribution and linked from `README.md`.
- Optional, user-initiated in-app update checker in **Settings → About & Support** (`AppUpdateChecker`, `AppUpdateSection`) that checks GitHub Releases over HTTPS, compares semantic versions, previews release notes & SHA-256 checksum links, and opens verified `https://github.com/` signed APK downloads in the browser (no `REQUEST_INSTALL_PACKAGES`).
- Public repository documentation: `README.md`, `CONTRIBUTING.md`, `SECURITY.md`, `CODE_OF_CONDUCT.md`, and `CHANGELOG.md`.
- GitHub community & maintenance configuration: structured issue templates (`.github/ISSUE_TEMPLATE/`), pull request template (`.github/pull_request_template.md`), and Dependabot (`.github/dependabot.yml`).

### Changed
- Enabled R8 code minification and resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`) in `release` builds with keep rules in `app/proguard-rules.pro` for stack traces, `kotlinx.serialization` models/routes, and Room database classes — reducing release APK size from **19 MB → 6.8 MB** (~64% smaller).
- Split `NowPlayingSheet.kt` (2,098 lines) into focused modules (`NowPlayingStagePane.kt`, `NowPlayingLyricsPane.kt`, `NowPlayingQueuePane.kt`, and a trimmed `NowPlayingSheet.kt`) with no behavior changes.
- Expanded `.gitignore` to exclude temporary artifacts, IDE settings, signing metadata, and unused AI Studio design prompt exports (`public/assets/aistudio/`).
- Updated `.github/workflows/android-build.yml` to validate the upload keystore (`upload` alias), build a clean signed `VelvetWave-v1.0.apk` (removed `.aab`), verify signatures with `apksigner`, publish `SHA256SUMS.txt` checksums on the Latest GitHub Release on pushes to `main`, and upgrade artifact actions to Node 24-native versions.
- Updated `.github/workflows/android-build.yml` unsigned release init script to clear `release.signingConfig` during AGP `finalizeDsl` so `:app:packageRelease` succeeds cleanly without a keystore during non-release CI runs.
- Version kept at `v1.0` (`versionCode = 1`).

## [1.0] — Initial Release Baseline (`versionCode = 1`)

### Added
- Native Android offline-first music player (`minSdk 24`, `targetSdk 36`, `compileSdk 36.1`) with Kotlin, Jetpack Compose (Material 3), and AndroidX Media3/ExoPlayer.
- Local audio scanning (`MediaStore`), folder/file picker integration, and `ACTION_VIEW` / `ACTION_SEND` audio playback intent handling (`IncomingAudioIntentParser`).
- Intelligent Home, full Library browsing (songs, albums, artists, playlists, smart playlists, genres, folders), alphabet fast-scroller, and search.
- Multi-band equalizer with 13 built-in presets, custom presets, bass boost, spatializer, preamp, ReplayGain support, crossfade, and audio output device monitoring.
- Synced `.lrc` lyrics import/export, tap-to-seek, and shareable PNG lyric cards via `FileProvider`.
- Playlist import/export (`M3U`/`M3U8`, `PLS`, `XSPF`, JSON / `.velvetmix.json`) and full local library backup/restore.
- Adaptive home-screen widgets (`VelvetWave Player` and `VelvetWave Mini Bar`).
- English and Bangla (`বাংলা`) localization.
- Automated GitHub Actions APK build and release workflow (`.github/workflows/android-build.yml`) and `BUILDING.md` guide.

### Performance & Stability
- Adaptive hardware profiling (`DevicePerformanceManager`) for low-RAM and older devices, including Eco Battery Mode.
- Low-memory bitmap decoding (`RGB_565` / bounded dimensions) for Coil artwork, album palette extraction (`maxTargetPx = 64`), and widget artwork with `OutOfMemoryError` guards.
- `ComponentCallbacks2.onTrimMemory` cache trimming, Room WAL journaling mode, `EXISTS` query optimization, skipping unchanged track rows on rescan, and pausing playback progress ticker loops when paused.
- Upgraded GitHub Actions steps to Node 24-compatible versions (`actions/checkout@v6`, `actions/setup-java@v5`, `gradle/actions/setup-gradle@v6`) with guarded Android SDK setup.
- Aligned `AudioIntentAndWidgetCompatTest` Robolectric SDK target to API `36`.
