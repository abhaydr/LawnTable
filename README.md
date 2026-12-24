# LawnTable

[![LawnTable Build APK](https://github.com/abhaydr/LawnTable/actions/workflows/lawntable_build.yml/badge.svg)](https://github.com/abhaydr/LawnTable/actions/workflows/lawntable_build.yml)

> **Why this fork exists**
> **LawnTable** is a private, security-hardened, **strictly offline** fork of [Lawnchair 16](https://github.com/LawnchairLauncher/lawnchair). It intentionally trades away convenience and cloud-connected features in favor of privacy, minimal attack surface, and provably offline operation—while keeping changes small so it can stay regularly synced with upstream Lawnchair.

## What's different in LawnTable

- **App name & package ID**: `LawnTable` (`app.abhaydr.lawntable`) — installs alongside upstream Lawnchair without colliding.
- **No `INTERNET` permission**: Stripped from the manifest and enforced on every CI build via `aapt2 dump permissions` (builds fail if `INTERNET` or `FOREGROUND_SERVICE_DATA_SYNC` reappears).
- **No background uploads or update checks**: Katbin bug report uploader (`UploaderService`, `BugReportReceiver`), Live Information/announcements, GitHub API contributor fetches, nightly auto-updater, and web search suggestion network calls are disabled.
- **Monochrome icon**: Recolored black/charcoal/gray variant of the launcher icon provided via a `github/res/` overlay.

## Hardening roadmap

- [x] **Segment 1 (Phase 1)**: Strict offline — `INTERNET` removed, network call sites stubbed, CI `aapt2` gate active.
- [ ] **Segment 1 (Phase 2)**: Remove Retrofit / OkHttp HTTP client dependencies from the build.
- [ ] **Segment 2**: Strip unnecessary sensitive and high-privilege permissions.
- [ ] **Segment 3**: Reduce exported components and attack surface.
- [ ] **Segment 4**: Disable cloud backup and local search history exposure.
- [ ] **Segment 5**: Disable third-party integrations (Smartspacer, Feed Bridge, root helpers).
- [ ] **Segment 6**: Release signing and ProGuard/log-stripping hardening.

## Building

Build the offline debug APK locally or via GitHub Actions (`.github/workflows/lawntable_build.yml`):

```bash
git submodule update --init --recursive
./gradlew assembleLawnWithQuickstepGithubDebug
```

Every commit automatically builds the APK and verifies that `INTERNET` and `FOREGROUND_SERVICE_DATA_SYNC` are absent from the final package.

---

## Upstream

Based on **Lawnchair 16** (Launcher3 from Android 16). See [AGENTS.md](AGENTS.md) for fork maintenance and low-conflict upstream sync guidelines.
