<p align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_velvetwave_mark.jpg" alt="VelvetWave Logo" width="120" style="border-radius: 24px;" />
</p>

<h1 align="center">VelvetWave</h1>

<p align="center">
  <strong>Offline-first Material 3 Expressive music player for Android</strong><br />
  Local lossless playback · Synced lyrics · Adaptive theming &amp; layouts · Multi-band equalizer · Home-screen widgets
</p>

<p align="center">
  <img alt="Version" src="https://img.shields.io/badge/Version-1.0.1%20(build%202)-7F52FF" />
  <img alt="Platform" src="https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024--36)-3DDC84?logo=android&logoColor=white" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white" />
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/UI-Jetpack%20Compose%20(M3%20Expressive)-4285F4?logo=jetpackcompose&logoColor=white" />
  <img alt="Tests" src="https://img.shields.io/badge/Tests-180%20passed%20(22%20suites)-2EA44F" />
  <img alt="License" src="https://img.shields.io/badge/License-MIT-blue.svg" />
</p>

---

## Overview

**VelvetWave** is a native Android local audio player built with Kotlin, Jetpack Compose (Material 3 Expressive), and Media3/ExoPlayer. It plays audio files stored directly on your device with no account, analytics, ads, or cloud audio streaming. Network traffic is strictly **HTTPS-only** (`usesCleartextTraffic="false"`) and limited to two optional features: checking GitHub Releases for app updates and fetching optional lyrics from allowlisted public providers (`lrclib.net`, `api.lyrics.ovh`).

VelvetWave adapts smoothly across phones, landscape viewports, foldables, and tablets, and tunes bitmap decoding, animations, and background ticker cadence for both flagship and lower-memory hardware. **Eco Battery Mode** is strictly opt-in.

> **Screenshots:** No device screenshots are bundled in this repository yet. You can run the app in Android Studio or download a built APK from [GitHub Actions](#github-actions-cicd--artifacts).

---

## Features

### Playback & Audio Engine
- **Local & lossless playback** powered by AndroidX Media3 / ExoPlayer with foreground `MediaSessionService` and lock-screen controls.
- **Broad codec catalog** (`FLAC`, `WAV`, `ALAC`, `AIFF`, `MP3`, `M4A`, `AAC`, `OGG`, `Opus`, `WMA`, `WV`, `APE`, `MKA`, `AMR`, `DSF`, `DFF`, and more) with quality-tier badges and live signal-path details.
- **Open With / Share integration** for `ACTION_VIEW` and `ACTION_SEND` audio intents (`content://` and `file://`), plus `APP_MUSIC` category registration.
- **Audio processing**: multi-band equalizer with 13 built-in presets plus custom presets, parametric EQ resampling, bass boost, spatializer, preamp, ReplayGain scanning/mode, crossfade, and audio output device monitoring.
- **Responsive Mini Player**: centered floating capsule with swipe-to-skip (with damping and alpha feedback), swipe-up to expand, unified title/artist crossfade, a 48dp accessible Play/Pause hit target, and a dedicated seek scrubber that snaps cleanly on seeks and track skips.
- **Home-screen widgets**: adaptive player widget (`VelvetWave Player`) and compact bar (`VelvetWave Mini Bar`) with album artwork, playback controls, and favorite toggle.

### Adaptive UI, Library & Lyrics
- **Adaptive layouts across screen sizes**:
  - Bottom bar on compact phones (with centered mini player capped at `560dp`).
  - Scrollable navigation rail on medium/expanded screens and landscape phones.
  - Responsive navigation sidebar + optional Up Next supporting queue pane on large/tablet screens.
  - Compact landscape Now Playing layout with side-by-side artwork/metadata and inline seek timestamps so controls stay visible on short viewports.
  - Edge-to-edge display-cutout handling without double insets.
- **Intelligent Home & Library**: browse by songs, albums, artists, playlists, smart playlists (Favorites, Most Played, Recently Added, Recently Played, Unheard & Forgotten, Top Rated, Lossless Archive), genres, and folders with alphabet fast-scrolling, multi-select batch actions, and unified search.
- **Device & folder scanning**: scan device audio via `MediaStore`, pick specific folders/files, and watch for library changes.
- **Playlist import/export**: supports `M3U`/`M3U8`, `PLS`, `XSPF`, and JSON playlists (including `.velvetmix.json` mixtape bundles and full local library backups).
- **Synced lyrics**: embedded lyrics extraction, local `.lrc` import/export, tap-to-seek karaoke view, optional online lookup (`lrclib.net` / `api.lyrics.ovh`), and shareable PNG lyric cards via `FileProvider`.
- **Theming, performance & localization**: Light, Dark, System, AMOLED, High Contrast, and Dynamic Color modes; album-adaptive accent palettes; opt-in **Eco Battery Mode**; and **English & Bangla (`বাংলা`)** strings.

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| Language | Kotlin `2.2.10` (Coroutines & Flow) |
| UI | Jetpack Compose (`BOM 2024.09.00`), Material 3 Expressive (`1.4.0-alpha15`), Navigation Compose `2.8.9` |
| Media Playback | AndroidX Media3 `1.5.1` (`exoplayer`, `session`, `common`) |
| Persistence | Room `2.7.0` (SQLite, WAL mode), DataStore Preferences `1.1.7` |
| Images & Palette | Coil Compose `2.7.0`, AndroidX Palette KTX `1.0.0` |
| Serialization | `kotlinx.serialization-json` `1.8.0` |
| Build System | Gradle `9.3.1`, AGP `9.1.1`, KSP `2.3.6`, JDK `21` (Temurin) |
| Testing | JUnit `4.13.2`, Robolectric `4.16.1`, Coroutines Test `1.10.2`, Compose UI Test |

---

## Supported Android Versions & Permissions

- **Minimum SDK:** API 24 (Android 7.0 Nougat)
- **Target SDK:** API 36 (Android 16)
- **Compile SDK:** API 36.1
- **Application ID:** `com.aistudio.velvetwave` (`namespace = "com.example"`)
- **Current Version:** `1.0.1` (`versionCode = 2`)

| Permission | Purpose |
| :--- | :--- |
| `INTERNET` | Optional HTTPS-only update checks (`github.com/.../releases/latest/download/version.json`) and optional online lyrics lookup (`lrclib.net`, `api.lyrics.ovh`) |
| `READ_MEDIA_AUDIO` | Scan local audio files on Android 13+ |
| `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`) | Scan local audio files on Android 7–12 |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Keep audio playing in the background |
| `WAKE_LOCK` | Prevent playback interruption when the screen turns off |
| `POST_NOTIFICATIONS` | Show media playback controls notification on Android 13+ |
| `VIBRATE` | Optional subtle haptic feedback on controls |

---

## Project Structure

```text
.
├── .github/
│   ├── ISSUE_TEMPLATE/         # Bug report & feature request forms
│   ├── workflows/
│   │   ├── ci.yml              # PR & push validation, lint, unit tests, debug & unsigned release build
│   │   ├── release.yml         # Auto/tagged/manual signed release build, checksums & GitHub Release publish
│   │   └── security.yml        # PR dependency review, static security checks & scheduled dependency graph
│   ├── dependabot.yml          # Dependency & SHA-pinned action update automation
│   └── pull_request_template.md
├── docs/
│   ├── README.md               # Organized documentation index
│   └── ARCHITECTURE.md         # Package map, adaptive breakpoints, performance & test layout
├── app/
│   ├── proguard-rules.pro      # R8 keep rules for serialization, Room & stack traces
│   ├── build.gradle.kts        # App module build, SDK, version & signing config
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/
│       │   │   ├── data/       # Room database, DAOs, DataStore, models, repository
│       │   │   ├── domain/     # Codec catalog, scanner, intent parser, playlist codec, perf manager
│       │   │   ├── home/       # Intelligent home engine & file availability checks
│       │   │   ├── library/    # Library models, sorting, filtering & unified search
│       │   │   ├── lyrics/     # Embedded extractor, LRC parser/sync, cache & optional HTTPS providers
│       │   │   ├── player/     # Media3 service, controller, EQ/effects, crossfade, ReplayGain, haptics
│       │   │   ├── settings/   # Settings models, diagnostics, crash guard & update checker
│       │   │   ├── social/     # Lyric card renderer & FileProvider sharing
│       │   │   ├── ui/         # Compose screens, sheets, components, home/library/settings UI & M3 theme
│       │   │   ├── widget/     # Full & compact home-screen widget providers
│       │   │   ├── MainActivity.kt
│       │   │   └── VelvetWaveApp.kt
│       │   └── res/            # Drawables, bundled artwork, fonts, widget layouts, EN/BN strings, XML
│       ├── test/               # 22 local JVM & Robolectric test suites (180 tests)
│       └── androidTest/        # Template instrumented test
├── gradle/
│   ├── libs.versions.toml      # Centralized dependency version catalog
│   └── wrapper/                # Gradle 9.3.1 wrapper JAR & properties
├── .env.example                # Optional commented placeholder (no secrets required)
├── .gitignore
├── BUILDING.md                 # CI/CD, signing secrets, releases & troubleshooting
├── CHANGELOG.md                # Release & version history
├── CODE_OF_CONDUCT.md          # Community standards
├── CONTRIBUTING.md             # Contribution workflow & coding conventions
├── LICENSE                     # MIT License
├── SECURITY.md                 # Security posture & vulnerability reporting
├── build.gradle.kts            # Root Gradle plugin configuration
├── gradle.properties           # Gradle daemon & build flags
├── gradlew                     # Linux/macOS Gradle wrapper script
├── metadata.json               # Google AI Studio project metadata
└── settings.gradle.kts         # Module & repository configuration
```

---

## Getting Started (Local Build)

### Prerequisites
- **JDK 21** (Temurin recommended)
- **Android Studio** (supporting AGP `9.1.1` / Gradle `9.3.1`) or Android SDK command-line tools with:
  - `platform-tools`
  - `platforms;android-36.1`
  - `build-tools;36.0.0`

### Run Tests & Build APKs
```bash
# Ensure Gradle wrapper is executable (Linux/macOS)
chmod +x ./gradlew

# Run local JVM & Robolectric tests (22 suites, 180 tests)
./gradlew :app:testDebugUnitTest --no-configuration-cache

# Build debug APK
./gradlew :app:assembleDebug
```
Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`

For signed production builds, release signing secrets, and GitHub Release publishing, see **[BUILDING.md](BUILDING.md)**.

---

## GitHub Actions CI/CD & Artifacts

VelvetWave uses a 3-workflow GitHub Actions setup under `.github/workflows/` with full 40-character commit SHA pinning, least-privilege permissions, concurrency controls, and Gradle caching (`gradle/actions/setup-gradle@v5.0.2`):

| Workflow | Triggers | Purpose |
| :--- | :--- | :--- |
| **`ci.yml`** | Pull requests & pushes to `main` (ignoring docs-only edits), `workflow_dispatch` | Validates metadata/wrapper, then runs Android Lint (`:app:lintDebug`), unit/Robolectric tests (`:app:testDebugUnitTest`), debug APK build, and unsigned release build check in parallel with an aggregate `CI Status Gate`. |
| **`release.yml`** | Pushes to `main` (auto-release when `v<versionName>` is new), version tags (`v*`), & `workflow_dispatch` | Validates SemVer tag against `app/build.gradle.kts`, prevents duplicate releases, requires signing secrets, runs lint & tests, builds & `apksigner`-verifies the signed APK, generates `SHA256SUMS.txt` + `version.json` + release notes, and publishes the GitHub Release (supporting draft & prerelease). |
| **`security.yml`** | Pull requests & pushes to `main`, weekly schedule (`Mon 06:00 UTC`), `workflow_dispatch` | Runs PR dependency review (`high` severity gate with non-blocking fallback warning if Dependency Graph is disabled), static security & workflow SHA-pinning hygiene checks, Gradle wrapper validation, and non-PR Dependency Graph submission. |

### Artifact Naming Convention
Artifacts and release binaries use `{app-name}-{version}-{build-variant}-{commit-sha}.{extension}`:
- **Debug APK (CI):** `VelvetWave-<version>-debug-<sha>.apk` (14 days on PRs, 30 days on `main`).
- **Unsigned Release APK (CI validation):** `VelvetWave-<version>-release-unsigned-<sha>.apk` (14 days).
- **Signed Release APK (Release):** `VelvetWave-<version>-release-<sha>.apk`, paired with `SHA256SUMS.txt` and `version.json` (90 days in Actions and attached to the GitHub Release).
- **Lint & Test Reports (CI):** `VelvetWave-<version>-lint-<sha>` and `VelvetWave-<version>-test-report-<sha>` (14 days).

### Required GitHub Repository Setup for Releases
1. Add `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, and `RELEASE_KEY_PASSWORD` (key alias `upload`) under **Settings → Secrets and variables → Actions**.
2. Enable **Read and write permissions** under **Settings → Actions → General → Workflow permissions** so `release.yml` can create tags and publish GitHub Releases without HTTP 403 errors.

See **[BUILDING.md](BUILDING.md)** for full step-by-step instructions.

---

## Documentation

Start at **[docs/README.md](docs/README.md)** for the full index, or jump straight to:
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — Module map, adaptive layouts, performance strategy & testing
- [BUILDING.md](BUILDING.md) — GitHub Actions APK builds, signing secrets, tagged releases & troubleshooting
- [CONTRIBUTING.md](CONTRIBUTING.md) — Development workflow, code conventions & pull requests
- [SECURITY.md](SECURITY.md) — Security posture, network boundaries & private vulnerability reporting
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) — Community participation standards
- [CHANGELOG.md](CHANGELOG.md) — Notable project changes by version

---

## License

This project is licensed under the **[MIT License](LICENSE)**.
