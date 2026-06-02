# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Edge-to-Edge in Compose

## Edge-to-Edge Enforcement
- Android 15 (API 35) enforces edge-to-edge by default when targeting SDK 35+
- App content draws behind status bar, caption bar, and navigation bar
- Without `enableEdgeToEdge()`, older devices show black bars (not truly edge-to-edge)

## `enableEdgeToEdge()`
- **Package:** `androidx.activity:activity-compose`
- **Where to call:** In each Activity's `onCreate()`, before `super.onCreate()` or `setContent()`
- For multi-activity apps, call on **every** activity
- Can also be called in `DialogFragment.onStart()` via `WindowCompat.enableEdgeToEdge(dialog?.window)`
- **What it does:**
  - Sets `setDecorFitsSystemWindows(false)` — content extends behind system bars
  - Makes system bars transparent (gesture nav) or translucent scrim (3-button nav)
  - Sets proper appearance light/dark flags based on current theme
  - Backwards compatible to API 21
- **Signature:**
  ```kotlin
  enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.light(scrim, darkIcons),
      navigationBarStyle = SystemBarStyle.light(scrim, darkIcons)
  )
  ```
- Default (no args): transparent bars; 3-button nav gets translucent scrim for contrast
- Source: https://developer.android.com/develop/ui/compose/system/setup-e2e

## `SystemBarStyle.auto()`
- `SystemBarStyle.auto(lightColor, darkColor)` — auto-detects light/dark theme and applies correct icon tint
- In light mode: dark icons (system expects light background behind icons)
- In dark mode: light icons (system expects dark background)
- `SystemBarStyle.light(color, darkIcons)` — explicit light mode style
- `SystemBarStyle.dark(color)` — explicit dark mode, sets light icons
- `auto(transparent, transparent)` is the common edge-to-edge pattern with `Color.Transparent`
- Handles API level differences internally (e.g., `isAppearanceLightStatusBars` on API 23+)
- Source: https://developer.android.com/reference/androidx/activity/SystemBarStyle

## Status Bar & Navigation Bar Contrast
- **Status bar:**
  - Transparent by default with `enableEdgeToEdge()`
  - On light backgrounds with transparent status bar, need dark icons for contrast
  - Can create translucent gradient overlay composable for protection
- **Navigation bar:**
  - Gesture navigation: fully transparent (no scrim)
  - 3-button navigation: translucent scrim applied by default for contrast
  - To make 3-button nav fully transparent: `window.isNavigationBarContrastEnforced = false` (API 29+)
  - To create translucent nav bar: `window.isNavigationBarContrastEnforced = true`
- **Contrast enforcement flags** (API 29+, can be set in theme XML):
  - `android:enforceStatusBarContrast`
  - `android:enforceNavigationBarContrast`
- Gesture navigation has invisible system bar at bottom — content should avoid placing interactive elements there
- Source: https://developer.android.com/develop/ui/compose/system/system-bars

## IME Insets via `WindowInsets.ime`
- `WindowInsets.ime` — inset representing soft keyboard height
- **Modifiers:**
  - `.imePadding()` — applies IME height as bottom padding; **auto-consumes** insets
  - `.windowInsetsPadding(WindowInsets.ime)` — same, explicit form
  - `.consumeWindowInsets(WindowInsets.ime)` — consumes without applying padding
  - `.navigationBarsWithImePadding()` — combined nav bar + IME padding (deprecated/inconsistent)
- **IME animations:** Backported to API 21; inset changes animate automatically with keyboard
- **`Modifier.imeNestedScroll()`:** (experimental, `@OptIn(ExperimentalLayoutApi::class)`)
  - On API R (28)+, adds nested scroll to scroll container — opens IME when scrolling to bottom
  - Pairs with `imePadding()` for full keyboard handling
- **Padding vs displacement:**
  - Compose uses **padding** approach (not `adjustResize` window flag)
  - `WindowCompat.setDecorFitsSystemWindows(window, false)` is recommended for true edge-to-edge + IME
  - IME animations are handled automatically by Compose's inset system
- **Scaffold interaction:**
  - Scaffold's `paddingValues` handles system bar insets automatically
  - When IME opens, `imePadding()` and Scaffold padding interact — may need `.consumeWindowInsets()` to avoid double padding
  - `WindowInsets.isImeVisible` — check if IME is currently visible
- Source: https://developer.android.com/develop/ui/compose/system/insets-ui
- Source: https://developer.android.com/develop/ui/compose/system/keyboard-animations

## Gotchas
- **API 28 and below:** No edge-to-edge enforcement; `enableEdgeToEdge()` is needed for backwards compat
- **API 23:** `isAppearanceLightStatusBars` available; `isAppearanceLightNavigationBars` is API 27+
- **3-button nav:** Always gets translucent scrim by default — must explicitly disable contrast enforcement for full transparency
- **IME + Scaffold:** Known issue where Scaffold padding + `imePadding()` can cause double bottom padding; use `.consumeWindowInsets()` on Scaffold content
- **`imeNestedScroll()`** is experimental — may change
- **Dialogs/Bottom sheets:** Need separate `enableEdgeToEdge()` call per window; `DialogFragment` must call in `onStart()`
- **Dynamic colors:** When using dynamic colors, `Color.Transparent` may not compose well with scrim values — test on devices with/without dynamic color support
- **Accompanist `SystemUiController`** is deprecated (Aug 2023) — migrate to `enableEdgeToEdge()` + `WindowInsetsControllerCompat`

## Sources
- https://developer.android.com/develop/ui/compose/system/setup-e2e
- https://developer.android.com/develop/ui/compose/system/system-bars
- https://developer.android.com/develop/ui/compose/system/insets-ui
- https://developer.android.com/develop/ui/compose/system/keyboard-animations
- https://developer.android.com/design/ui/mobile/guides/foundations/system-bars
- https://proandroiddev.com/going-edge-to-edge-with-compose-without-losing-it-be6cd093aef7
- https://www.nutrient.io/blog/edge-to-edge-support-on-android-15/
