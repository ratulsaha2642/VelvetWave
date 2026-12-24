## Summary

<!-- Briefly describe what this pull request changes and why. -->

## Type of Change

- [ ] Bug fix (`fix`)
- [ ] New feature (`feat`)
- [ ] Performance optimization (`perf`)
- [ ] Refactor / cleanup (`refactor`)
- [ ] Documentation (`docs`)
- [ ] Tests (`test`)
- [ ] CI / build (`ci`)

## Verification

- [ ] `./gradlew :app:testDebugUnitTest --no-configuration-cache` passes
- [ ] `./gradlew :app:assembleDebug` succeeds
- [ ] Tested on device or Robolectric (specify below if applicable)

## Safety & Repository Checklist

- [ ] No API keys, passwords, keystores, `.env`, or local machine paths added
- [ ] No generated APKs/AABs or unnecessary large binaries committed
- [ ] `signingConfigs` in `app/build.gradle.kts` and pinned SDK/AGP versions left intact (unless intentionally changed)
- [ ] User-facing strings updated in `values/strings.xml` (and `values-bn/strings.xml` if applicable)
- [ ] Documentation updated (`README.md`, `BUILDING.md`, or `CHANGELOG.md`) if behavior or setup changed
