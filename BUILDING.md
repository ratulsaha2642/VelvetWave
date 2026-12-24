# Building & Releasing VelvetWave via GitHub Actions

This guide explains how to connect **VelvetWave** from Google AI Studio to GitHub and automatically build downloadable Android APKs using GitHub Actions.

---

## Project Configuration Summary

| Setting | Value |
| :--- | :--- |
| Application Name | `VelvetWave` |
| Application ID | `com.aistudio.velvetwave.vwrxkm` |
| Namespace | `com.example` |
| SDK Versions | `minSdk 24` · `targetSdk 36` · `compileSdk 36.1` |
| Version | `versionName = "1.0"` · `versionCode = 1` (in `app/build.gradle.kts`) |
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

> **Note:** Make sure `.github/workflows/android-build.yml`, `.gitignore`, `gradlew`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`, and `.env.example` are all committed. Never commit `.env`, `*.jks`, `*.keystore`, or `key.properties`.

---

## 2. How to Push Changes

After editing VelvetWave in Google AI Studio:
1. Open the **GitHub** panel in AI Studio and push/sync your latest changes to `main` (or export the ZIP, copy changed files into your local clone, and push with `git push`).
2. Before pushing, verify you did **not** accidentally overwrite or delete `.github/workflows/android-build.yml` or `.gitignore`.
3. Every push to `main` automatically triggers the **Android APK Build & Release** workflow in GitHub Actions.

---

## 3. How the Automated APK Workflow Works

The workflow lives at `.github/workflows/android-build.yml` and runs on `ubuntu-latest` with JDK 21 and cached Gradle dependencies:

| Trigger | Tests | Debug APK | Release APK | GitHub Release |
| :--- | :---: | :---: | :---: | :---: |
| Push to `main` | Yes | Yes | Yes (signed if secrets set, else unsigned) | **Latest** (if signed) / Pre-release (if unsigned) |
| Pull Request to `main` | Yes | Yes | Yes (unsigned for verification if secrets unavailable) | No |
| Push Git tag `v*` (e.g., `v1.0.0`) | Yes | No | **Signed required** | **Yes (production)** |
| Manual (`workflow_dispatch`) | Configurable | Configurable | Configurable | Configurable (requires signing secrets) |

### Keeping AI Studio & GitHub Compatible
- Debug and release builds are kept completely separate.
- Release builds **never** modify `app/build.gradle.kts`. When signing secrets are missing on non-release runs, the workflow uses a temporary Gradle init script to build an unsigned release APK for testing only.
- On tagged releases (`v*`) or manual release runs, the workflow fails fast if signing secrets are missing so unsigned or broken builds are never published.
- When running unit tests/CI on Windows locally, use `gradle` or run `gradle wrapper` to generate `gradlew.bat`; GitHub Actions runs on Linux using `./gradlew`.

---

## 4. Download APK Artifacts

1. Open your repository on GitHub and click the **Actions** tab.
2. Select the latest **Android APK Build & Release** run (green checkmark = success).
3. Scroll down to **Artifacts** at the bottom of the summary page:
   - **`velvetwave-debug-apk`** — installable debug APK (kept for 30 days).
   - **`velvetwave-release-apk`** — signed production release APK, verified with `apksigner` (kept for 90 days).
   - **`velvetwave-release-aab`** — signed Android App Bundle for Google Play, verified with `jarsigner` (kept for 90 days).
   - **`velvetwave-release-unsigned-apk`** — unsigned release APK for build testing when signing secrets are not set (kept for 30 days; cannot be installed directly until signed).
4. Click an artifact to download the `.zip`, extract the `.apk`/`.aab`, or download them directly with `SHA256SUMS.txt` from the **Releases** page.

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

1. Bump `versionCode` (integer) and `versionName` (string) in `app/build.gradle.kts`.
2. Commit and push to `main`.
3. Create and push a matching Git tag:
   ```bash
   git tag v1.1.0
   git push origin v1.1.0
   ```
4. GitHub Actions will run unit tests, build the **signed** release APK, verify it exists, and publish a GitHub Release under **Releases** with auto-generated release notes and the downloadable APK attached.

Alternatively, run the workflow manually from **Actions → Android APK Build & Release → Run workflow**, choose `release`, and check **Publish signed release APK as a GitHub Release**.

---

## 7. Troubleshooting Common Build Failures

- **`Keystore file not found` / signing secret error:** Ensure all three secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_PASSWORD`) are set and the keystore alias is exactly `upload`.
- **`Decoded release keystore is empty`:** Re-encode `my-upload-key.jks` without line breaks or extra spaces and update `RELEASE_KEYSTORE_BASE64`.
- **Android SDK / `android-36.1` not found:** Open the failed step log; the workflow automatically accepts licenses and lets Gradle download missing SDK packages, so check for temporary network errors and click **Re-run failed jobs**.
- **Unit test failure:** Download the **`velvetwave-unit-test-report`** artifact from the failed workflow run and open `index.html` to inspect the exact failing test and stack trace.
- **Compilation or dependency error:** Expand the failing Gradle step in the Actions log (`--stacktrace` is enabled) to see the exact file, line number, or missing artifact.
- **Missing `google-services.json`:** Safe to ignore unless you enable Firebase features (`googleServices.missing.passthrough=true` is enabled in `gradle.properties`).
- **Out of sync workflow after AI Studio export:** Copy back `.github/workflows/android-build.yml` and `.gitignore` before committing.

---

## See Also

- [README.md](README.md) — Project overview, features, tech stack & local setup
- [CONTRIBUTING.md](CONTRIBUTING.md) — Contribution workflow & coding guidelines
- [SECURITY.md](SECURITY.md) — Security posture & vulnerability reporting
- [CHANGELOG.md](CHANGELOG.md) — Version history & notable changes

