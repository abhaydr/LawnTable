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
   - Do **not** add networking, analytics, crash-reporting, telemetry, or cloud SDK dependencies (e.g., Retrofit, OkHttp, Firebase, remote image loaders).
2. **No silent debug signing in release hardening**: When hardening release builds, fail loudly if signing keys are missing instead of falling back to the debug keystore.
3. **Never rename upstream packages/classes/files**: Keep `app.lawnchair.*` and upstream filenames intact. Only override user-visible identity (`derived_app_name`, `applicationId`, and `github/res/` icon overlays).
4. **Least-privilege permissions & opt-in capabilities**: Never enable new sensitive permissions or accessibility capabilities by default. Every capability that reads window content, observes foreground apps, dispatches gestures, takes screenshots, or filters key events must be explicitly opt-in by the user.

## Low-Conflict Upstream Sync & Isolation Rules

This fork regularly syncs with upstream `LawnchairLauncher/lawnchair`:

- **Isolate all LawnTable-specific code** under `lawnchair/src/app/lawnchair/lawntable/<feature>/` (e.g., `clipboard/`, `folder/widget/`, `accessibility/`). Keep each feature modular and self-contained in its own package.
- **Keep hooks in upstream files minimal and localized**:
  - Prefer a single-line delegation call into `app.lawnchair.lawntable.*` (e.g., forwarding callbacks from `LawnchairAccessibilityService.kt` to a LawnTable controller).
  - For disabling upstream network code, prefer short early-returns / no-op stubs over deleting large files or reformatting code.
- **Keep preferences isolated**: Add LawnTable toggles and settings inside `app.lawnchair.lawntable.LawnTableExtrasPreferences` / `LawnTablePreferences` rather than scattering changes across upstream preference screens.
- **Isolate resources & overlays**:
  - Keep custom launcher icons in `github/res/` (wired into the `github` sourceSet in `build.gradle`) instead of overwriting files in `res/`.
  - Prefix new LawnTable strings, drawables, and XML resources with `lawntable_` (or place them in dedicated files) to avoid resource name collisions during upstream merges.
- **Keep manifest additions grouped and minimal**: Place new LawnTable activities/services/receivers/providers together in `lawnchair/AndroidManifest.xml` (e.g., near existing `app.lawnchair.lawntable.*` entries) with `android:exported="false"` unless external invocation is explicitly required.
- **Keep fork-specific CI isolated**: Use `.github/workflows/lawntable_build.yml` and `.github/workflows/lawntable_release.yml`; do **not** edit upstream `ci.yml` or `build_release_apk.yml`.
- **Never reformat upstream files**: Only touch the exact lines required for the change.
- **Post-merge verification**: After every upstream merge/rebase, verify the `Verify strict offline permissions` step passes in GitHub Actions.

## Privacy, Security & Offline-First Principles

- **Local-only data**: Store all user data, settings, rules, snippets, and optional usage metrics strictly on-device in app-private storage (DataStore/Room/SharedPreferences). Never log sensitive content (clipboard text, window text, key events, or package lists) to logcat in release builds.
- **Zero exfiltration**: Even when a feature reads sensitive context locally (e.g., App Lock, OCR, URL cleaning, clipboard auto-clear), process it strictly in memory, avoid writing unnecessary copies to shared storage, and clear references promptly.
- **Fail closed for security features**: Features such as App Lock, Touch Lock, or Private Space hiding should lock safely if state is uncertain or the biometric prompt is cancelled/unavailable.
- **Minimal exported surface**: Default every new `<activity>`, `<service>`, `<receiver>`, and `<provider>` to `android:exported="false"`. If an entry must be exported (e.g., a Quick Settings tile), guard it with the appropriate system permission (such as `android.permission.BIND_QUICK_SETTINGS_TILE`).
- **Clear user disclosure**: Any privacy-sensitive toggle in `LawnTableExtrasPreferences` should clearly state what Android capability it uses and that all processing stays strictly offline on the device.

## Accessibility Service Guidelines

LawnTable includes `app.lawnchair.LawnchairAccessibilityService`. Because the app has zero network permissions, accessibility can power high-trust offline features—provided we keep it minimal and opt-in:

- **Default to minimal overhead**: Keep `eventTypes = 0` and extra flags disabled unless the user turns on a feature that requires them.
- **Update `serviceInfo` dynamically at runtime**: Compute the active `eventTypes`, `packageNames`, and flags from enabled LawnTable features rather than permanently enabling broad listeners in `res/xml/accessibility_service_config.xml`.
- **Use a modular dispatcher**: Place individual accessibility features under `app.lawnchair.lawntable.accessibility.*` and keep `LawnchairAccessibilityService.kt` as a thin forwarding stub (`onServiceConnected`, `onAccessibilityEvent`, `onKeyEvent`, `onDestroy`).
- **Prefer `TYPE_ACCESSIBILITY_OVERLAY`**: For overlays (Touch Lock, dimmers, edge bars, floating controls), use `WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY` instead of requesting `SYSTEM_ALERT_WINDOW`.
- **Prefer zero-extra-capability actions first**: Actions using `performGlobalAction()` (screenshot, power menu, split screen, lock, notifications, recents, combined lock + clear clipboard) require no event listeners or window content access.
- **Gate heavier capabilities behind explicit opt-in**:
  - `TYPE_WINDOW_STATE_CHANGED` — App Lock, mindful delay, auto-clear clipboard on leaving sensitive apps, per-app orientation/keep-awake/dimmer.
  - `canTakeScreenshot` (API 30+) — On-demand offline OCR, QR scanning, color picker, privacy-safe quick crop.
  - `canPerformGestures` (API 24+) — Edge-swipe gestures, one-handed cursor, floating virtual keys.
  - `flagRequestFilterKeyEvents` — Volume/hardware key remapping (e.g., flashlight, media skip, screenshot).
  - `canRetrieveWindowContent` — Power-user opt-in only (URL tracking-param cleaner, universal copy mode, text expander, distraction blocker).

## UI & Architecture Conventions

- **Material 3 Expressive**: Use Material 3 Expressive design tokens (colors, typography, shapes, spacing, elevation) in LawnTable UI and overlays; avoid hardcoding arbitrary values where theme tokens apply.
- **Idiomatic Jetpack Compose**: Prefer declarative, modular, state-hoisted Compose components consistent with Lawnchair's preference screens.
- **Prefer official Android APIs**: Use standard platform/AndroidX APIs (e.g., `BiometricPrompt`, `AccessibilityService.takeScreenshot()`, DataStore) instead of custom re-implementations.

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
