# <img src="github/res/drawable/ic_launcher_home_comp.png" width="36" height="36" alt="LawnTable icon" /> LawnTable

[![LawnTable Build Debug APK](https://github.com/abhaydr/LawnTable/actions/workflows/lawntable_build.yml/badge.svg)](https://github.com/abhaydr/LawnTable/actions/workflows/lawntable_build.yml)

> **Why this fork exists**
> **LawnTable** is a private, **strictly offline** fork of [Lawnchair 16](https://github.com/LawnchairLauncher/lawnchair). It intentionally removes network permissions and HTTP client libraries in favor of privacy and provably offline operation—while keeping changes minimal so it can stay regularly synced with upstream Lawnchair.

## What's different in LawnTable

- **Independent identity**: Ships as `LawnTable` (`app.abhaydr.lawntable`) with a monochrome icon overlay, so it installs cleanly alongside Lawnchair.
- **Strictly offline**: Removes `INTERNET` and `FOREGROUND_SERVICE_DATA_SYNC` permissions (enforced in CI with `aapt2`), strips Retrofit/OkHttp, and stubs out all network calls, uploads, and update checks.
- **LawnTable Extras**: Dedicated settings screen at the top of Settings, keeping fork-specific features isolated for clean upstream syncs:
  - **Hide Private Space when locked**: Hides the locked Private Space entry point in the app drawer without requiring privileged system access.
  - **Clear clipboard**: Home screen gesture and opt-in Quick Settings tile (disabled by default) for instant, no-UI clipboard clearing.
  - **Large Folder widget**: Resizable standalone folder widget with `+` slot buttons, searchable local app picker, direct app launching, and a visibility toggle.

## Building & Releasing

- **Debug builds (automatic)**: Every push and pull request runs `.github/workflows/lawntable_build.yml`, builds `assembleLawnWithQuickstepGithubDebug`, and verifies that `INTERNET` and `FOREGROUND_SERVICE_DATA_SYNC` are absent from the APK.
- **Signed releases (manual)**: Trigger `.github/workflows/lawntable_release.yml` via **Actions → LawnTable Release → Run workflow** with a version string (e.g. `1.0.0`). It builds a signed release APK with `versionName` set to that version, verifies strict offline permissions, and publishes the APK with a generated changelog to GitHub Releases.

```bash
git submodule update --init --recursive
./gradlew assembleLawnWithQuickstepGithubDebug
```
