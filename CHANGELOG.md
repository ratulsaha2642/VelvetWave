# Changelog

All notable changes to **VelvetWave** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and release tags follow Semantic Versioning (`vMAJOR.MINOR.PATCH`).

## [Unreleased]

## [1.0.1] — Performance & In-App Update Verification (`versionCode = 2`)

### Improved
- Smoother theme transitions and playback UI by bypassing root dynamic-color animations on Android 12+, deferring Now Playing backdrop color reads into `drawBehind`, and isolating play/pause morph recompositions.
- Reduced allocations and frame overhead in lyrics karaoke spans, equalizer response curve rendering, alphabet fast-scroller styles, playlist collage cover lookup, library detail summaries, and descending library sorts.
- Single-pass dashboard stat computation in `IntelligentHomeEngine` and negative caching for failed artwork decodes in the home screen widget.
- Kept Coil album artwork memory cache warm across quick app switches (clearing at `TRIM_MEMORY_BACKGROUND` / low memory instead of `TRIM_MEMORY_UI_HIDDEN`).
- Manual **Check for updates** taps now send a conditional `If-None-Match` refresh immediately so newly published releases appear without waiting for the 15-minute cache window.
- Bumped version to `1.0.1` (`versionCode = 2`) to verify end-to-end automated GitHub Release publishing and in-app update detection.

## [1.0.0] — Initial Release Baseline (`versionCode = 1`)

### Added
- Native Android offline-first music player (`minSdk 24`, `targetSdk 36`, `compileSdk 36.1`) with Kotlin, Jetpack Compose (Material 3), and AndroidX Media3/ExoPlayer.
- Local audio scanning (`MediaStore`), folder/file picker integration, and `ACTION_VIEW` / `ACTION_SEND` audio playback intent handling (`IncomingAudioIntentParser`).
- Intelligent Home, full Library browsing (songs, albums, artists, playlists, smart playlists, genres, folders), alphabet fast-scroller, and search.
- Multi-band equalizer with 13 built-in presets, custom presets, bass boost, spatializer, preamp, ReplayGain support, crossfade, and audio output device monitoring.
- Synced `.lrc` lyrics import/export, tap-to-seek, and shareable PNG lyric cards via `FileProvider`.
- Playlist import/export (`M3U`/`M3U8`, `PLS`, `XSPF`, JSON / `.velvetmix.json`) and full local library backup/restore.
- Adaptive home-screen widgets (`VelvetWave Player` and `VelvetWave Mini Bar`).
- English and Bangla (`বাংলা`) localization.
- MIT License (`LICENSE`) added for open-source distribution and linked from `README.md`.
- Optional, user-initiated in-app update checker in **Settings → About & Support** (`AppUpdateChecker`, `AppUpdateSection`) that checks GitHub Releases over HTTPS, compares semantic versions, previews release notes & SHA-256 checksum links, and opens verified `https://github.com/` signed APK downloads in the browser (no `REQUEST_INSTALL_PACKAGES`).
- Public repository documentation: `README.md`, `CONTRIBUTING.md`, `SECURITY.md`, `CODE_OF_CONDUCT.md`, `CHANGELOG.md`, and `BUILDING.md`.
- GitHub community & maintenance configuration: structured issue templates (`.github/ISSUE_TEMPLATE/`), pull request template (`.github/pull_request_template.md`), and Dependabot (`.github/dependabot.yml`).

### Changed
- Enabled R8 code minification and resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`) in `release` builds with keep rules in `app/proguard-rules.pro` for stack traces, `kotlinx.serialization` models/routes, and Room database classes — reducing release APK size from **19 MB → 6.8 MB** (~64% smaller).
- Split `NowPlayingSheet.kt` (2,098 lines) into focused modules (`NowPlayingStagePane.kt`, `NowPlayingLyricsPane.kt`, `NowPlayingQueuePane.kt`, and a trimmed `NowPlayingSheet.kt`) with no behavior changes.
- Expanded `.gitignore` to exclude temporary artifacts, IDE settings, signing metadata, and unused AI Studio design prompt exports (`public/assets/aistudio/`).
- Replaced monolithic `.github/workflows/android-build.yml` with the standardized 3-workflow GitHub Actions architecture (`ci.yml`, `release.yml`, `security.yml`) featuring 40-char commit SHA pinning, least-privilege permissions, parallel lint/test/build jobs, standardized artifact naming (`{app-name}-{version}-{build-variant}-{commit-sha}.{extension}`), PR dependency review, static security scanning, and automated release publishing.
- Updated app versioning to semantic `v1.0.0` (`versionName = "1.0.0"`, `versionCode = 1`).

### Performance & Stability
- Adaptive hardware profiling (`DevicePerformanceManager`) for low-RAM and older devices, including Eco Battery Mode.
- Low-memory bitmap decoding (`RGB_565` / bounded dimensions) for Coil artwork, album palette extraction (`maxTargetPx = 64`), and widget artwork with `OutOfMemoryError` guards.
- `ComponentCallbacks2.onTrimMemory` cache trimming, Room WAL journaling mode, `EXISTS` query optimization, skipping unchanged track rows on rescan, and pausing playback progress ticker loops when paused.
- Upgraded GitHub Actions steps to Node 24-compatible versions (`actions/checkout@v6`, `actions/setup-java@v5`, `gradle/actions/setup-gradle@v6`) with guarded Android SDK setup.
- Aligned `AudioIntentAndWidgetCompatTest` Robolectric SDK target to API `36`.
