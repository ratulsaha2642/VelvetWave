# Contributing to VelvetWave

Thank you for your interest in contributing to **VelvetWave**! This guide covers how to set up the project, follow existing architecture conventions, and submit clean pull requests.

---

## Ways to Contribute

- Report reproducible bugs using the **Bug Report** issue template.
- Suggest features or performance improvements using the **Feature Request** issue template.
- Improve documentation, accessibility, or translations (currently English in `app/src/main/res/values/strings.xml` and Bangla in `app/src/main/res/values-bn/strings.xml`).
- Submit bug fixes, performance optimizations, or unit/Robolectric tests.

---

## Local Setup

1. Fork this repository and clone your fork locally.
2. Open the project in Android Studio (or configure JDK 21 and Android SDK `36.1` with Build-Tools `36.0.0`).
3. Create a feature branch from `main`:
   ```bash
   git checkout -b feat/short-description
   ```
   Suggested branch prefixes: `feat/`, `fix/`, `perf/`, `docs/`, `test/`, `refactor/`, `ci/`.

> **Note:** Never commit keystores (`*.jks`, `*.keystore`), `.env`, `local.properties`, APKs, or personal credentials. See `.gitignore` and `SECURITY.md`.

---

## Development Guidelines

- **Language & UI:** Kotlin and Jetpack Compose with Material 3 Expressive (`MaterialTheme.colorScheme`). Avoid XML layouts except for home-screen widgets.
- **Architecture:** Follow the existing MVVM + Clean separation (`data/`, `domain/`, `home/`, `library/`, `lyrics/`, `player/`, `settings/`, `social/`, `ui/`, `widget/`). See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for details.
- **State & Async:** Use `ViewModel`, `MutableStateFlow` / `collectAsStateWithLifecycle`, and Kotlin Coroutines/Flow. Keep I/O and decoding off the main thread.
- **Performance:** VelvetWave prioritizes smooth performance on both flagship and low-RAM Android devices. Use `DevicePerformanceManager` for adaptive visual/memory budgets, avoid per-frame theme/root recompositions, keep Eco Battery Mode strictly opt-in, and minimize allocations in composables.
- **Adaptiveness & Insets:** Design with `BoxWithConstraints` for compact phones, landscape viewports (`height < 480dp`), foldables, and tablets. Apply `WindowInsets.displayCutout` once on outer edges and keep navigation rails vertically scrollable.
- **Dependencies:** Centralize versions in `gradle/libs.versions.toml` and comment out or remove unused dependencies.
- **Accessibility & Localization:** Provide `contentDescription` on interactive icons/images, keep minimum `48.dp` touch targets, and add user-facing strings to both `values/strings.xml` and `values-bn/strings.xml` when possible.
- **Build & Signing Safety:** Do not modify `signingConfigs` in `app/build.gradle.kts`, product flavors, or pinned SDK/AGP versions unless explicitly required.
- **Tests:** Keep unit/Robolectric tests passing (`22` suites, `180` tests) with `@Config(sdk = [36])` where Robolectric is used.

---

## Verification Before Opening a Pull Request

Run locally before pushing:

```bash
./gradlew :app:testDebugUnitTest --no-configuration-cache
./gradlew :app:assembleDebug
```

If you changed workflow files or build settings, confirm `.github/workflows/` (`ci.yml`, `release.yml`, `security.yml`) stay valid and that CI & Security checks pass in your pull request.

---

## Commit & Pull Request Conventions

Use concise, descriptive commit messages (Conventional Commits style recommended):

- `feat: add sleep timer fade-out option`
- `fix: guard widget artwork decode against OOM`
- `perf: reduce album palette extraction bitmap size`
- `docs: update build troubleshooting notes`

When opening a PR, complete the checklist in `.github/pull_request_template.md` and keep changes focused on a single topic.

---

## Community Standards & Docs

Please review and follow our [Code of Conduct](CODE_OF_CONDUCT.md) when participating in issues, discussions, and pull requests. For the full documentation index, see [docs/README.md](docs/README.md).
