# Building & Releasing VelvetWave via GitHub Actions

This guide explains how to connect **VelvetWave** from Google AI Studio to GitHub and automatically build downloadable Android APKs using GitHub Actions.

---

## Project Configuration Summary

| Setting | Value |
| :--- | :--- |
| Application Name | `VelvetWave` |
| Application ID | `com.aistudio.velvetwave` |
| Namespace | `com.example` |
| SDK Versions | `minSdk 24` · `targetSdk 36` · `compileSdk 36.1` |
| Version | `versionName = "1.0.1"` · `versionCode = 2` (in `app/build.gradle.kts`) |
| Build Variants | `debug`, `release` (no product flavors) |
| Toolchain | Gradle `9.3.1` · AGP `9.1.1` · Kotlin `2.2.10` · JDK `21` (Temurin) |
| Signing Alias (Release) | `upload` (configured via `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) |

---

## 1. Connect Google AI Studio to GitHub

Google AI Studio does **not** automatically push every edit to GitHub in the background. You connect and sync your project explicitly using either option below:

### Option A — AI Studio GitHub Panel (Recommended)
1. Click the **GitHub** button in AI Studio (or the inline GitHub button in chat).
2. Authorize your GitHub account and choose or create a repository (for example, `velvetwave-android`).
3. Push the project to the `main` branch.

### Option B — Export ZIP & Push Manually
1. Export the project from AI Studio as a ZIP and unzip it on your computer.
2. Open a terminal in the unzipped project root and run:
   ```bash
   git init
   git branch -M main
   git add .
   git commit -m "Initial VelvetWave project with automated APK workflow"
   git remote add origin https://github.com/<your-username>/<your-repo>.git
   git push -u origin main
   ```

> **Note:** Make sure `.github/workflows/ci.yml`, `.github/workflows/release.yml`, `.github/workflows/security.yml`, `.gitignore`, `gradlew`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`, and `.env.example` are all committed. Never commit `.env`, `*.jks`, `*.keystore`, or `key.properties`.

---

## 2. How to Push Changes

After editing VelvetWave in Google AI Studio:
1. Open the **GitHub** panel in AI Studio and push/sync your latest changes to `main` (or export the ZIP, copy changed files into your local clone, and push with `git push`).
2. Before pushing, verify you did **not** accidentally overwrite or delete `.github/workflows/` (`ci.yml`, `release.yml`, `security.yml`) or `.gitignore`.
3. Every push to `main` automatically triggers **CI** (`ci.yml`), **Security** (`security.yml`), and **Release** (`release.yml`). When `v<versionName>` does not already exist under **Releases**, `release.yml` automatically builds the signed APK and publishes the GitHub Release; otherwise it skips cleanly with a green checkmark.

---

## 3. How the Standardized Workflows Work

The workflows live under `.github/workflows/` and run on `ubuntu-latest` with JDK 21, SHA-pinned actions, least-privilege token permissions, and cached Gradle dependencies:

| Workflow | Trigger | Lint & Tests | Build Output | GitHub Release |
| :--- | :--- | :---: | :---: | :---: |
| **`ci.yml`** | Push / PR to `main` (docs-only ignored), `workflow_dispatch` | Yes (parallel) | Debug APK + unsigned Release check | No |
| **`release.yml`** | Push to `main` (auto-release when new version), Git tag `v*`, or `workflow_dispatch` | Yes | **Signed APK required** + `SHA256SUMS.txt` + `version.json` | **Yes** (draft/prerelease supported) |
| **`security.yml`** | Push / PR to `main`, weekly schedule (`Mon 06:00 UTC`), `workflow_dispatch` | Static audit & wrapper check | PR dependency review / Dependency Graph | No |

### Keeping AI Studio & GitHub Compatible
- Debug and release builds are kept completely separate.
- Release builds **never** modify `app/build.gradle.kts`. During CI verification (`ci.yml`), a temporary Gradle init script clears `release.signingConfig` during `finalizeDsl` to validate R8 minification and resource shrinking without a keystore.
- On `release.yml`, the workflow fails fast if signing secrets are missing, if the tag differs from `versionName` (unless overridden manually), or if the release tag already exists — preventing unsigned builds or overwritten history.
- When running unit tests/CI on Windows locally, use `gradle` or run `gradle wrapper` to generate `gradlew.bat`; GitHub Actions runs on Linux using `./gradlew`.

---

## 4. Download APK Artifacts

1. Open your repository on GitHub and click the **Actions** tab.
2. Select a completed **CI** or **Release** workflow run (green checkmark = success).
3. Scroll down to **Artifacts** at the bottom of the summary page (naming format `{app-name}-{version}-{build-variant}-{commit-sha}`):
   - **`VelvetWave-<version>-debug-<sha>`** — installable debug APK (14 days on PRs, 30 days on `main`).
   - **`VelvetWave-<version>-release-unsigned-<sha>`** — unsigned release APK for CI build validation only (14 days; cannot be installed directly until signed).
   - **`VelvetWave-<version>-release-<sha>`** — signed production release bundle containing the `apksigner`-verified APK, `SHA256SUMS.txt`, `version.json`, and `release-notes.md` (90 days).
4. Click an artifact to download the `.zip`, extract the `.apk`, or download it directly with `SHA256SUMS.txt` from the **Releases** page.

---

## 5. Configure Production Release Signing Secrets

Release signing is read from environment variables by `app/build.gradle.kts` (`keyAlias = "upload"`).

### Step 1: Generate an upload keystore (one-time)
Run this safely on your computer (keep the `.jks` file backed up **outside** the repository):
```bash
keytool -genkey -v \
  -keystore my-upload-key.jks \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -alias upload
```

### Step 2: Base64-encode the keystore
- **macOS / Linux:**
  ```bash
  base64 -w 0 my-upload-key.jks > keystore.b64   # Linux
  base64 -i my-upload-key.jks | tr -d '\n' > keystore.b64   # macOS
  ```
- **Windows (PowerShell):**
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks")) | Set-Content keystore.b64
  ```

### Step 3: Add GitHub Actions Secrets
In your GitHub repository, go to **Settings → Secrets and variables → Actions → New repository secret** and add:

| Secret Name | Value |
| :--- | :--- |
| `RELEASE_KEYSTORE_BASE64` | Contents of `keystore.b64` |
| `RELEASE_STORE_PASSWORD` | Keystore password chosen when creating `my-upload-key.jks` |
| `RELEASE_KEY_PASSWORD` | Key password for the `upload` alias |

Delete `keystore.b64` from your computer afterward and **never** commit `my-upload-key.jks` or paste passwords into code or chat.

---

## 6. Create a GitHub Release

Before your first automated release, enable **Read and write permissions** under **Settings → Actions → General → Workflow permissions** (otherwise the **Publish GitHub Release** step fails with HTTP 403 / `Resource not accessible by integration`).

1. Bump `versionCode` (integer) and `versionName` (string) in `app/build.gradle.kts` (and optionally add matching notes under `## [<versionName>]` in `CHANGELOG.md`).
2. Commit and push to `main`.
3. `release.yml` runs automatically on push to `main`, sees that `v<versionName>` does not exist yet, runs lint & unit tests, builds and verifies the **signed** release APK, creates tag `v<versionName>`, and publishes the GitHub Release with `SHA256SUMS.txt` and `version.json` attached.

You can also push a matching Git tag manually (`git tag v1.1.0 && git push origin v1.1.0`) or run the workflow manually from **Actions → Release → Run workflow** (with optional draft/pre-release flags).

---

## 7. Troubleshooting Common Build Failures

- **HTTP 403 / `Resource not accessible by integration` during `Publish GitHub Release`:** Go to **Settings → Actions → General → Workflow permissions**, select **Read and write permissions**, save, and re-run the workflow.
- **`Keystore file not found` / signing secret error:** Ensure all three secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_PASSWORD`) are set and the keystore alias is exactly `upload`.
- **`Decoded release keystore is empty`:** Re-encode `my-upload-key.jks` without line breaks or extra spaces and update `RELEASE_KEYSTORE_BASE64`.
- **Android SDK / `android-36.1` not found:** Open the failed step log; the workflow checks the runner's `ANDROID_HOME`/`ANDROID_SDK_ROOT`, accepts licenses, and falls back to `android-36` if `android-36.1` is unavailable via `sdkmanager`.
- **Unit test or lint failure:** Download the **`VelvetWave-<version>-test-report-<sha>`** or **`VelvetWave-<version>-lint-<sha>`** artifact from the failed **CI** run to inspect the exact report and stack trace.
- **Tag/version mismatch or duplicate release error:** Ensure your Git tag matches `v<versionName>` in `app/build.gradle.kts` and has not already been published under **Releases**.
- **Compilation or dependency error:** Expand the failing Gradle step in the Actions log (`--stacktrace` is enabled) to see the exact file, line number, or missing artifact.
- **Missing `google-services.json`:** Safe to ignore unless you enable Firebase features (`googleServices.missing.passthrough=true` is enabled in `gradle.properties`).
- **Out of sync workflows after AI Studio export:** Copy back `.github/workflows/ci.yml`, `.github/workflows/release.yml`, `.github/workflows/security.yml`, and `.gitignore` before committing.

---

## See Also

- [docs/README.md](docs/README.md) — Documentation index
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — Module map, adaptive layout breakpoints & performance architecture
- [README.md](README.md) — Project overview, features, tech stack & local setup
- [CONTRIBUTING.md](CONTRIBUTING.md) — Contribution workflow & coding guidelines
- [SECURITY.md](SECURITY.md) — Security posture & vulnerability reporting
- [CHANGELOG.md](CHANGELOG.md) — Version history & notable changes

