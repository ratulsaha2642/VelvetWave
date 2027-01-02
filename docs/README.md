# VelvetWave Documentation

This index organizes all project documentation in one place. Standard GitHub community files remain in the repository root so GitHub surfaces them automatically, while technical references live under `docs/`.

---

## Guides & References

| Document | Purpose |
| :--- | :--- |
| [../README.md](../README.md) | Project overview, features, tech stack, permissions & quick start |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Package map, state flow, adaptive breakpoints, performance tuning & test suite |
| [../BUILDING.md](../BUILDING.md) | GitHub Actions CI/CD, signing secrets, automated releases & troubleshooting |
| [../CHANGELOG.md](../CHANGELOG.md) | Version history and notable changes |

## Community & Governance

| Document | Purpose |
| :--- | :--- |
| [../CONTRIBUTING.md](../CONTRIBUTING.md) | Local setup, coding conventions, adaptiveness guidelines & PR checklist |
| [../SECURITY.md](../SECURITY.md) | Security posture, HTTPS allowlists & private vulnerability reporting |
| [../CODE_OF_CONDUCT.md](../CODE_OF_CONDUCT.md) | Contributor Covenant Code of Conduct |
| [../LICENSE](../LICENSE) | MIT License |

## Quick Repository Map

- **App source:** `app/src/main/java/com/example/` (see [ARCHITECTURE.md](ARCHITECTURE.md))
- **Resources & strings:** `app/src/main/res/` (English `values/strings.xml`, Bangla `values-bn/strings.xml`)
- **Unit & Robolectric tests:** `app/src/test/java/com/example/` (`22` suites, `180` tests)
- **CI/CD & automation:** `.github/workflows/` (`ci.yml`, `release.yml`, `security.yml`), `.github/dependabot.yml`
- **Version catalog:** `gradle/libs.versions.toml`
