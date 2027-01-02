# Security Policy

## Security Posture

VelvetWave is designed as an **offline-first local Android audio player**:

- **`INTERNET` permission** is HTTPS-only (`android:usesCleartextTraffic="false"` and `res/xml/network_security_config.xml`) with **no analytics, ads, telemetry, or `REQUEST_INSTALL_PACKAGES`**:
  - **Optional update checks (`AppUpdateChecker`):** User-initiated HTTPS checks against `https://github.com/<owner>/<repo>/releases/latest/download/version.json` with a 256 KB response cap and strict `https://github.com/` validation before opening download or checksum links in the browser.
  - **Optional online lyrics lookup (`LyricsProviders`):** HTTPS requests restricted to allowlisted hosts (`lrclib.net`, `api.lyrics.ovh`) with bounded stream reads, rate limiting, and host-allowlisted redirects (max 3).
- **No hardcoded API keys, tokens, or release signing credentials** are stored in source control.
- Release signing keys and passwords are supplied exclusively via environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) or GitHub Actions Secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_PASSWORD`).
- Local database access uses parameterized Room queries (`@Query`), and shared lyric cards/mixtapes are scoped strictly to `cacheDir/shared/` via a non-exported `FileProvider`.
- Incoming `ACTION_VIEW` and `ACTION_SEND` audio intents are filtered to supported URI schemes (`content`, `file`), audio MIME types, and known audio file extensions.

---

## Supported Versions

| Version | Supported |
| :--- | :---: |
| `1.0.x` (`main` branch) | Yes |

---

## Reporting a Vulnerability

**Please do not report security vulnerabilities through public GitHub issues, pull requests, or discussions.**

If you discover a security issue in VelvetWave:

1. Open the repository's **Security** tab on GitHub and select **Report a vulnerability** (GitHub Private Vulnerability Reporting) if enabled by the repository owner.
2. If private advisories are not enabled, open a minimal issue asking the repository owner for a private contact channel **without** posting exploit details, proof-of-concept payloads, or sensitive data.
3. Include in your private report:
   - Affected file, feature, or version (`versionName` / `versionCode` or commit SHA)
   - Device / Android version (if applicable)
   - Clear reproduction steps and expected vs. actual behavior
   - Impact assessment and suggested fix (if you have one)

---

## Secrets & Key Management Notes for Maintainers

- Never commit `.env`, `local.properties`, `key.properties`, `*.jks`, or production `*.keystore` files.
- If a real secret, token, or release keystore is ever accidentally committed to Git history:
  1. **Immediately rotate or revoke** the compromised credential (or generate a new signing key if possible; note Play Store upload keys can be reset via Play Console).
  2. Remove the file from the working tree and verify `.gitignore` excludes it.
  3. Rewrite repository history only after coordination and explicit owner approval (for example, using `git filter-repo`), then force-push and ask collaborators to re-clone.
