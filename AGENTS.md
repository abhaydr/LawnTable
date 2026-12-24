# AGENTS.md

Guidelines for AI coding agents and maintainers working on **LawnTable**.

## Purpose

LawnTable is a private, security-hardened, **strictly offline** fork of `LawnchairLauncher/lawnchair` (`16-dev`), trading away convenience features for privacy and reduced attack surface.

- **App name**: `LawnTable`
- **Package ID**: `app.abhaydr.lawntable` (`app.abhaydr.lawntable.debug` for debug builds)
- **Primary branch**: `main` (default LawnTable branch for features and releases)
- **Upstream sync branch**: `16-dev` (tracks upstream `LawnchairLauncher/lawnchair` changes to merge via sync branches into `main`)

## Hard Invariants

1. **Zero network permissions**: `android.permission.INTERNET` and `android.permission.FOREGROUND_SERVICE_DATA_SYNC` must **never** appear in the built APK.
   - Enforced by `.github/workflows/lawntable_build.yml` using `aapt2 dump permissions`.
   - Remove permissions directly from `lawnchair/AndroidManifest.xml` (do not rely solely on `github/AndroidManifest.xml` merger overrides, because sibling flavor sourceSets do not reliably override `lawnchair`).
2. **No silent debug signing in release hardening**: When hardening release builds, fail loudly if signing keys are missing instead of falling back to the debug keystore.
3. **Never rename upstream packages/classes/files**: Keep `app.lawnchair.*` and upstream filenames intact. Only override user-visible identity (`derived_app_name`, `applicationId`, and `github/res/` icon overlays).

## Low-Conflict Upstream Sync Rules

This fork regularly syncs with upstream `LawnchairLauncher/lawnchair`:

- Keep edits to upstream files **minimal and localized** (prefer short early-returns / no-op stubs over deleting large files or reformatting code).
- Keep fork-specific CI in `.github/workflows/lawntable_build.yml`; do **not** edit upstream `ci.yml` or `build_release_apk.yml`.
- Keep custom launcher icons in `github/res/` (wired into the `github` sourceSet in `build.gradle`) instead of overwriting files in `res/`.
- After every upstream merge/rebase, verify the `Verify strict offline permissions` step passes in GitHub Actions.

## Scope

LawnTable's hardening scope is **complete** at strict offline (no `INTERNET` / `FOREGROUND_SERVICE_DATA_SYNC` permissions, no Retrofit/OkHttp dependencies, network call sites stubbed). Do not remove additional permissions, components, or features unless explicitly requested.

## Build & CI

- **Debug CI workflow**: `.github/workflows/lawntable_build.yml` (runs on every `push` and `pull_request`, builds `assembleLawnWithQuickstepGithubDebug`, and enforces the `aapt2` offline permission gate).
- **Release workflow**: `.github/workflows/lawntable_release.yml` (manual `workflow_dispatch` with `version` input, passes `LAWNTABLE_VERSION` to Gradle, requires signing secrets, enforces the `aapt2` gate, and publishes the signed APK with generated changelog).
- **Build command**:
  ```bash
  git submodule update --init --recursive
  ./gradlew assembleLawnWithQuickstepGithubDebug
  ```
- **Toolchain**: JDK 21 (Zulu in CI), Gradle wrapper included in repo.
- **Note**: In Kotlin files where you insert an early `return`, comment out unreachable code below it if Kotlin's smart-cast analysis breaks (e.g., `NightlyBuildsRepository.kt`).
