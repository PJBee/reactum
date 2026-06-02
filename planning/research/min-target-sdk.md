# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Step 2 — min/target/compile SDK

## Current stable SDK levels (as of May 2026)

| Level | Value | Status |
|-------|-------|--------|
| `compileSdk` | **36** (Android 16) | Stable since March 2025 (revision 1) |
| `targetSdk` | **35** (Android 15) recommended; **36** (Android 16) if targeting latest | Google Play requires target >= 35 for new apps/updates (since Aug 31 2025) |
| `minSdk` | **28** (Android 9.0 Pie) | AnimatedImageDecoder support (API 28+); Google Play does not mandate a minSdk floor beyond what device install base justifies |

Source: [SDK Platform release notes](https://developer.android.com/tools/releases/platforms), [Meet Google Play's target API level requirement](https://developer.android.com/google/play/requirements/target-sdk)

## `minSdk = 28` assessment

- **Raised to 28.** Android 9.0 (API 28) covers ~98%+ of active devices. `AnimatedImageDecoder` for native animated WebP support requires API 28+.
- `minSdk = 28` is correct for this project.

## Behavior changes in Android 15 (API 35) and Android 16 (API 36)

### IMEs

- **IME is explicitly exempt** from foreground service background-start restrictions: "Your app is the device's current input method" is listed as an exemption ([Restrictions on starting a foreground service from the background](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)).
- **Predictive back**: Android 15 enabled predictive back animations for apps that opted in (dev option removed). Android 16 makes predictive back system animations **default for apps targeting API 36+**; `onBackPressed` is no longer called and `KEYCODE_BACK` is not dispatched unless the app migrates or opts out via `android:enableOnBackInvokedCallback="false"` ([behavior-changes-16](https://developer.android.com/about/versions/16/behavior-changes-16#migration-or-opt-out-required-for-predictive-back)).
- **Edge-to-edge for IMEs**: No explicit IME-specific edge-to-edge exemption. IME windows will inherit edge-to-edge enforcement when the host app targets API 35+. IME composables should handle `WindowInsets.ime` and `WindowInsets.systemBars`.

### FileProvider

- No major FileProvider API changes in Android 15 or 16.
- **Scoped storage** remains as introduced in Android 10/11. Android 15 refined permissions (one-time media access via Photo Picker preferred over persistent `READ_MEDIA_IMAGES`/`READ_MEDIA_VIDEO`).
- **Photo Picker in Android 16**: Users who limit access to "selected photos" will see app-owned photos pre-selected ([Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-all#app-owned-photos)).
- FileProvider's `grantUriPermission()` and `requestPermission()` continue to work as before for sharing content to other apps.

### Foreground activities from background

- **Android 12+**: Apps targeting API 31+ cannot start foreground services from background (with exemptions). **IME is an exemption** — critical for custom IMEs that may need foreground services.
- **Android 15 additions**:
  - `dataSync` and `mediaProcessing` FGS types now have a **6-hour timeout** in any 24-hour period. System calls `Service.onTimeout(int, int)`; service must call `stopSelf()` within seconds or gets a `RemoteServiceException` ([behavior-changes-15](https://developer.android.com/about/versions/15/behavior-changes-15#datasync-timeout)).
  - `BOOT_COMPLETED` receivers **cannot** launch `camera`, `dataSync`, `mediaPlayback`, `mediaProjection`, or `phoneCall` FGS types ([behavior-changes-15](https://developer.android.com/about/versions/15/behavior-changes-15#fgs-boot-completed)).
  - `SYSTEM_ALERT_WINDOW` exemption narrowed: app must have the permission **and** a visible overlay window ([behavior-changes-15](https://developer.android.com/about/versions/15/behavior-changes-15#fgs-sysalert)).
  - **Background network access**: Network requests outside valid process lifecycle throw `UnknownHostException`/`IOException` ([behavior-changes-all](https://developer.android.com/about/versions/15/behavior-changes-all#background-network-access-restrictions)).
  - **StrictMode for intents**: `detectUnsafeIntentLaunch()` available ([behavior-changes-15](https://developer.android.com/about/versions/15/behavior-changes-15#safer-intents)).
- **Android 16 additions**:
  - JobScheduler quota enforcement for active standby buckets; jobs started while app is visible but continue after becoming invisible adhere to runtime quota ([behavior-changes-all](https://developer.android.com/about/versions/16/behavior-changes-all#jobscheduler-quota-optimizations)).
  - `scheduleAtFixedRate`: at most **one** missed execution executes when app returns to valid lifecycle (was: all missed executions) ([behavior-changes-16](https://developer.android.com/about/versions/16/behavior-changes-16#fixed-rate-work-scheduling-optimization)).
  - **Safer Intents** (opt-in): Strict intent matching via `intentMatchingFlags` manifest attribute ([behavior-changes-16](https://developer.android.com/about/versions/16/behavior-changes-16#safer-intents)).

### Edge-to-edge

- **Android 15**: Edge-to-edge is **enforced by default** for apps targeting API 35+. `setStatusBarColor`/`setNavigationBarColor` deprecated and disabled for gesture nav. `windowOptOutEdgeToEdgeEnforcement` still works but is deprecated. `LAYOUT_IN_DISPLAY_CUTOUT_MODE` DEFAULT/NEVER interpreted as ALWAYS for non-floating windows. `Configuration` no longer excludes system bars. `elegantTextHeight` defaults to `true`. `EditText` has locale-aware minimum line height. ([behavior-changes-15](https://developer.android.com/about/versions/15/behavior-changes-15#edge-to-edge-enforcement))
- **Android 16**: `windowOptOutEdgeToEdgeEnforcement` **disabled** on Android 16 devices for apps targeting API 36+. Cannot opt out of edge-to-edge. Predictive back default for 3-button nav. Orientation/resizability/aspect-ratio restrictions ignored on displays >= 600dp. ([behavior-changes-16](https://developer.android.com/about/versions/16/behavior-changes-16#edge-to-edge-opt-out-going-away))
- **Compose**: Use `enableEdgeToEdge()`, `Scaffold` padding values, `WindowInsets.ime`, `WindowInsets.systemBars`, `WindowInsets.displayCutout`. Material 3 components (`TopAppBar`, `BottomAppBar`, `NavigationBar`) auto-handle insets.

## Key implications for this project

1. **IME exemption** for FGS background-start is critical — custom IMEs can start FGS from background.
2. **Edge-to-edge is mandatory** for API 35+ — IME window must handle insets properly.
3. **Predictive back becomes default** at API 36 — IME back gesture handling needs migration.
4. **`dataSync` FGS timeout** at API 35 — if IME uses `dataSync` type, must implement `onTimeout()`.
5. **Background network restrictions** at API 35 — network calls in IME must be lifecycle-aware.
6. **`minSdk = 28` remains correct** — animated WebP support via `AnimatedImageDecoder` requires API 28+.
