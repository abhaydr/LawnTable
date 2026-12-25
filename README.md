# LawnTable

[![LawnTable Build Debug APK](https://github.com/abhaydr/LawnTable/actions/workflows/lawntable_build.yml/badge.svg)](https://github.com/abhaydr/LawnTable/actions/workflows/lawntable_build.yml)

> **Why this fork exists**
> **LawnTable** is a private, **strictly offline** fork of [Lawnchair 16](https://github.com/LawnchairLauncher/lawnchair). It intentionally removes network permissions and HTTP client libraries in favor of privacy and provably offline operation—while keeping changes minimal so it can stay regularly synced with upstream Lawnchair.

## What's different in LawnTable

- **App name & package ID**: `LawnTable` (`app.abhaydr.lawntable`) — installs alongside upstream Lawnchair without colliding.
- **No `INTERNET` permission**: Stripped directly from the manifest and enforced on every CI build via `aapt2 dump permissions` (builds fail if `INTERNET` or `FOREGROUND_SERVICE_DATA_SYNC` reappears).
- **No HTTP client libraries**: Retrofit and OkHttp (`libs.bundles.retrofit`) are removed from the build, with all network call sites replaced by offline stubs.
- **No background uploads or update checks**: Katbin bug report uploader (`UploaderService`, `BugReportReceiver`), Live Information/announcements, GitHub API contributor fetches, nightly auto-updater, and web search suggestion network calls are disabled.
- **Monochrome icon**: Recolored black/charcoal/gray variant of the launcher icon provided via a `github/res/` overlay.
- **Large Folder widget**: Standalone, resizable home screen widget (defaults to `3×3`, resizable to `2×2`, `2×3`, `4×4`, etc.) with interactive `+` slot buttons, a local searchable app picker, direct one-tap app launching, and Material You / AMOLED / translucent / outlined styling—built without modifying upstream folder code.
- **LawnTable Extras**: Dedicated settings screen above **About** isolating fork-specific options for clean upstream syncs.
- **Clear clipboard**: Home screen gesture and opt-in Quick Settings tile (disabled by default in **LawnTable Extras → Clipboard**; toggling ON prompts to add it via `StatusBarManager.requestAddTileService` on Android 13+). Uses a no-display activity (`Theme.NoDisplay`) and clears immediately in `onCreate()` with an OEM `hasPrimaryClip()` fallback.
- **Hide Private Space when locked**: Toggle in **LawnTable Extras → Private Space** that hides the Private Space entry point at the bottom of the app drawer while locked, working around Android restricting third-party launchers from reading the system `hide_privatespace_entry_point` setting. Falls back to the system setting when readable.

## Building & Releasing

- **Debug builds (automatic)**: Every push and pull request runs `.github/workflows/lawntable_build.yml`, builds `assembleLawnWithQuickstepGithubDebug`, and verifies that `INTERNET` and `FOREGROUND_SERVICE_DATA_SYNC` are absent from the APK.
- **Signed releases (manual)**: Trigger `.github/workflows/lawntable_release.yml` via **Actions → LawnTable Release → Run workflow** with a version string (e.g. `1.0.0`). It builds a signed release APK with `versionName` set to that version, verifies strict offline permissions, and publishes the APK with a generated changelog to GitHub Releases.

```bash
git submodule update --init --recursive
./gradlew assembleLawnWithQuickstepGithubDebug
```
