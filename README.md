<p align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_velvetwave_mark.jpg" alt="VelvetWave Logo" width="120" style="border-radius: 24px;" />
</p>

<h1 align="center">VelvetWave</h1>

<p align="center">
  <strong>Offline-first Material 3 dark music player for Android</strong><br />
  Local lossless playback · Real-time synced lyrics · Adaptive album theming · Multi-band equalizer · Home-screen widgets
</p>

<p align="center">
  <img alt="Platform" src="https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024--36)-3DDC84?logo=android&logoColor=white" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white" />
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/UI-Jetpack%20Compose%20(Material%203)-4285F4?logo=jetpackcompose&logoColor=white" />
  <img alt="Offline First" src="https://img.shields.io/badge/Network-On--Demand%20Update%20Check%20Only-0A0A0D" />
  <img alt="License" src="https://img.shields.io/badge/License-MIT-blue.svg" />
</p>

---

## Overview

**VelvetWave** is a native Android local audio player built with Kotlin, Jetpack Compose, and Media3/ExoPlayer. It plays audio files stored on your device without requiring an account, analytics, ads, or cloud audio streaming. Its `INTERNET` permission is used solely for optional, user-initiated update checks against GitHub Releases.

It is engineered to stay responsive across both modern flagship phones and older or low-RAM Android devices by adapting bitmap decoding, widget artwork sizing, animations, and background persistence intervals based on device hardware.

> **Screenshots:** No device screenshots are bundled in this repository yet. You can run the app in Android Studio or download a built APK from [GitHub Actions](#downloading-apks-from-github-actions).

---

## Features

### Playback & Audio Engine
- **Local & lossless playback** powered by AndroidX Media3 / ExoPlayer with foreground `MediaSessionService` and lock-screen controls.
- **Format & codec catalog** covering standard and hi-res local formats (`FLAC`, `WAV`, `ALAC`, `AIFF`, `MP3`, `M4A`, `AAC`, `OGG`, `Opus`, `WMA`, `WV`, `APE`, `MKA`, `AMR`, `DSF`, `DFF`, and more) with quality-tier badges.
- **Open With / Share integration** for `ACTION_VIEW` and `ACTION_SEND` audio intents (`content://` and `file://`), plus `APP_MUSIC` category registration.
- **Audio processing**: multi-band equalizer with 13 built-in presets plus custom presets, bass boost, spatializer, preamp, ReplayGain metadata support, crossfade, and audio output device monitoring.
- **Home-screen widgets**: adaptive player widget (`VelvetWave Player`) and compact 4×1 bar (`VelvetWave Mini Bar`) with album artwork, playback controls, and favorite toggle.

### Library, Lyrics & Sharing
- **Intelligent Home & Library**: browse by songs, albums, artists, playlists, smart playlists (Favorites, Most Played, Recently Added, Recently Played, Unheard & Forgotten, Top Rated, Lossless Archive), genres, and folders with alphabet fast-scrolling and search.
- **Device & folder scanning**: scan device audio via `MediaStore`, pick specific folders/files, and watch for library updates.
- **Playlist import/export**: supports `M3U`/`M3U8`, `PLS`, `XSPF`, and JSON playlists (including `.velvetmix.json` mixtape bundles and full library backups).
- **Synced lyrics**: import/export `.lrc` lyrics (or plain lyrics), tap any line to seek, and generate shareable PNG lyric cards via `FileProvider`.
- **Personalization & localization**: dark Material 3 expressive design, album-adaptive color palettes (`Palette`), **Eco Battery Mode** for reduced animations/power usage, and **English & Bangla (`বাংলা`)** interface strings.

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| Language | Kotlin `2.2.10` (Coroutines & Flow) |
| UI | Jetpack Compose (`BOM 2024.09.00`), Material 3, Navigation Compose `2.8.9` |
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
- **Application ID:** `com.aistudio.velvetwave`

VelvetWave uses **no background network traffic** and only declares permissions required for local audio playback and optional update checks:

| Permission | Purpose |
| :--- | :--- |
| `INTERNET` | Optional, user-initiated update checks against `api.github.com` only |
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
│   │   ├── release.yml         # Tagged/manual signed release build, checksums & GitHub Release publish
│   │   └── security.yml        # PR dependency review, static security checks & scheduled dependency graph
│   ├── dependabot.yml          # Dependency & SHA-pinned action update automation
│   └── pull_request_template.md
├── app/
│   ├── proguard-rules.pro
│   ├── build.gradle.kts        # App module build, SDK & signing config
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/
│       │   │   ├── data/       # Room database, DAOs, DataStore, models, repository
│       │   │   ├── domain/     # Codec catalog, scanner, intent parser, playlist/LRC codec, perf manager
│       │   │   ├── home/       # Intelligent home engine & file availability checks
│       │   │   ├── library/    # Library models
│       │   │   ├── player/     # Media3 service, controller, EQ/effects, crossfade, ReplayGain, haptics
│       │   │   ├── settings/   # Settings models, storage & diagnostics
│       │   │   ├── social/     # Lyric card renderer & FileProvider sharing
│       │   │   ├── ui/         # Compose screens, sheets, components, ViewModel & M3 theme
│       │   │   ├── widget/     # Full & compact home-screen widget providers
│       │   │   ├── MainActivity.kt
│       │   │   └── VelvetWaveApp.kt
│       │   └── res/            # Drawables, bundled artwork, fonts, widget layouts, EN/BN strings, XML
│       ├── test/               # Local JVM & Robolectric unit tests
│       └── androidTest/        # Template instrumented test
├── gradle/
│   ├── libs.versions.toml      # Centralized dependency version catalog
│   └── wrapper/                # Gradle 9.3.1 wrapper JAR & properties
├── .env.example                # Optional commented placeholder (no secrets required)
├── .gitignore
├── BUILDING.md                 # Detailed CI/CD, signing & release guide
├── CHANGELOG.md                # Release & version history
├── CODE_OF_CONDUCT.md          # Community standards
├── CONTRIBUTING.md             # Contribution guidelines
├── SECURITY.md                 # Security policy & reporting instructions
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

# Run local JVM & Robolectric tests
./gradlew :app:testDebugUnitTest --no-configuration-cache

# Build debug APK
./gradlew :app:assembleDebug
```
Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`

For signed production builds, release signing secrets, and GitHub Release publishing, see **[BUILDING.md](BUILDING.md)**.

---

## GitHub Actions CI/CD & Artifacts

VelvetWave follows a standardized 3-workflow GitHub Actions architecture under `.github/workflows/` with full 40-character commit SHA pinning, least-privilege token permissions, concurrency controls, and Gradle caching:

| Workflow | Triggers | Purpose |
| :--- | :--- | :--- |
| **`ci.yml`** | Pull requests & pushes to `main` (ignoring docs-only edits), `workflow_dispatch` | Validates metadata/wrapper, then runs Android Lint (`:app:lintDebug`), unit/Robolectric tests (`:app:testDebugUnitTest`), debug APK build, and unsigned release build check in parallel with an aggregate `CI Status Gate`. |
| **`release.yml`** | Version tags (`v*`) & `workflow_dispatch` | Validates SemVer tag against `app/build.gradle.kts`, prevents duplicate releases, requires signing secrets, runs lint & tests, builds & `apksigner`-verifies the signed APK, generates `SHA256SUMS.txt` + `version.json` + release notes, and publishes the GitHub Release (supporting draft & prerelease). |
| **`security.yml`** | Pull requests & pushes to `main`, weekly schedule (`Mon 06:00 UTC`), `workflow_dispatch` | Runs PR dependency review (`high` severity gate), static security & workflow SHA-pinning hygiene checks, Gradle wrapper validation, and non-PR Dependency Graph submission. |

### Artifact Naming Convention
Artifacts and release binaries use `{app-name}-{version}-{build-variant}-{commit-sha}.{extension}`:
- **Debug APK (CI):** `VelvetWave-<version>-debug-<sha>.apk` (retained 14 days on PRs, 30 days on `main`).
- **Unsigned Release APK (CI validation):** `VelvetWave-<version>-release-unsigned-<sha>.apk` (retained 14 days).
- **Signed Release APK (Release):** `VelvetWave-<version>-release-<sha>.apk`, paired with `SHA256SUMS.txt` and `version.json` (retained 90 days in Actions and attached to the GitHub Release).
- **Lint & Test Reports (CI):** `VelvetWave-<version>-lint-<sha>` and `VelvetWave-<version>-test-report-<sha>` (retained 14 days).

### Required Secrets & Maintenance
- Configure `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, and `RELEASE_KEY_PASSWORD` (key alias `upload`) under **Settings → Secrets and variables → Actions** for `release.yml`. See **[BUILDING.md](BUILDING.md)** for setup steps.
- External actions are pinned to immutable 40-character commit SHAs with version comments so `.github/dependabot.yml` can propose monthly updates automatically.

---

## Documentation

- [BUILDING.md](BUILDING.md) — GitHub Actions APK builds, signing secrets, tagged releases & troubleshooting
- [CONTRIBUTING.md](CONTRIBUTING.md) — Development workflow, code conventions & pull requests
- [SECURITY.md](SECURITY.md) — Security posture & private vulnerability reporting
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) — Community participation standards
- [CHANGELOG.md](CHANGELOG.md) — Notable project changes by version

---

## License

This project is licensed under the **[MIT License](LICENSE)**.
