# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Predictive Back Gesture Handling

## `enableOnBackInvokedCallback`

- **API level**: Android 13 (API 33) introduced the `OnBackInvokedCallback` platform API; Android 14 (API 34) added predictive back gesture animations; Android 15 (API 35) enables predictive back by default (no developer option needed)
- **Opt-in flag**: Set `android:enableOnBackInvokedCallback="true"` in `AndroidManifest.xml` on `<application>` or `<activity>` tag
- **App-level default**: Setting at `<application>` establishes default for all activities; can override per-activity
- **Opting out**: `android:enableOnBackInvokedCallback="false"` disables predictive animations and ignores `OnBackInvokedCallback` calls, but `OnBackPressedCallback` continues to work
- **`OnBackInvokedCallback` interface** (platform API, no AndroidX needed):
  ```kotlin
  window.setOnBackInvokedCallback(
      android.window.OnBackInvokedCallback { /* handle back */ }
  )
  ```
- **Android 16+** added `PRIORITY_SYSTEM_NAVIGATION_OBSERVER` for observer callbacks that don't consume the back event (useful for logging/business logic without blocking predictive animations)
- **`OnBackPressedCallback`** (AndroidX, recommended): Always called regardless of `enableOnBackInvokedCallback` setting; use `isEnabled` property to toggle

## `BackHandler` in Compose

- **`BackHandler(enabled, handler)`**: Intercepts back gesture without tracking progress; simplest API for most use cases
  - Must be called **unconditionally**; use `enabled` parameter to control activation
  - **Stack precedence**: Last composed handler (among enabled ones) takes precedence — same behavior as `OnBackPressedCallback` stack
  - Legacy mode: `ActivityFlags.isOnBackPressedLifecycleOrderMaintained = false` restores add/remove-on-start/stop lifecycle behavior
- **`PredictiveBackHandler(enabled) { flow -> ... }`**: Handles custom back gestures with real-time progress tracking
  - Requires `androidx.activity:activity:1.6.0+`
  - Receives `Flow<BackEventCompat>` with `progress` (0.0–1.0), `touchX`, `touchY`
  - Use `try { flow.collect { ... } } catch (e: CancellationException) { ... }` to handle completion vs cancellation
  - Same stack behavior: innermost `PredictiveBackHandler`/`BackHandler` takes precedence
- **`LocalOnBackInvokedCallback`**: CompositionLocal providing the platform callback; not commonly needed directly — prefer `BackHandler`/`PredictiveBackHandler`
- **Compose Navigation** (2.8.0-alpha06+): Auto-supports predictive back animations with standard `enterTransition`/`exitTransition`/`popEnterTransition`/`popExitTransition`
- **Material3 components**: `ModalBottomSheet` auto-supports predictive back
- **Compose Multiplatform**: `BackHandler`/`PredictiveBackHandler` available since v1.8.0-alpha03 via `org.jetbrains.compose.ui:ui-backhandler`

## IME-side back gesture handling

- **IMEs run in a separate process** from the host app; back gestures are handled at the **Activity/window level**, not within the IME itself
- When user swipes back with IME visible: the system dismisses the IME automatically, then continues the back gesture on the host activity
- **`InputMethodService`** does not receive back gesture events directly; the IME's window is torn down by the system before the host activity's back callbacks fire
- **`InputConnection`**: No API to intercept back gestures — it only handles text input/commit operations
- **`onEvaluateFullscreenMode()`**: IME can enter fullscreen mode, but back gesture behavior is still controlled by the host app's `OnBackPressedCallback`/`BackHandler`
- **For IME authors**: If you need to react to the IME being dismissed (e.g., via back gesture), use `onHideWindow()` callback in `InputMethodService` — this fires when the IME window is hidden, including due to back navigation
- **No dedicated predictive back API exists for IMEs** — the gesture is a system-level navigation feature, not an IME feature
- **Gotcha**: If the host app has an enabled `OnBackPressedCallback` that doesn't pop the back stack, the IME may not dismiss on back gesture since the system defers to the app's callback

## Fallback patterns for pre-Android 15

- **Android 13–14**: Predictive back animations are opt-in via `enableOnBackInvokedCallback` + developer option "Predictive back animations" enabled; without it, behavior falls back to standard back navigation
- **Android 12 and below**: No predictive back at all; `OnBackPressedCallback` and `BackHandler` still work (they are AndroidX APIs, not version-dependent); `OnBackInvokedCallback` platform API does not exist
- **No code-level fallback needed** for back event handling if using `OnBackPressedCallback`/`BackHandler` — they work across all API levels
- **For predictive animations**: If you need back-to-home animations on Android 13–14, users must enable the developer option; there is no programmatic way to force it
- **`OnBackPressedDispatcher`** (the underlying AndroidX mechanism) has worked since Activity 1.0.0 (2018), so the callback-based approach is universally compatible

## Gotchas

- **Predictive back preview / animation customization**: The system controls the predictive animation. `PredictiveBackHandler` lets you react to progress but **cannot customize the system animation** itself. For custom in-app animations, use `PredictiveBackHandler` with `graphicsLayer`/`AnimatedVisibility` to simulate predictive behavior
- **Enabled callback blocks predictive animation**: If any `OnBackPressedCallback`/`BackHandler` is enabled at the root activity (e.g., for logging), predictive back-to-home animation is **suppressed** — the system assumes the app handles back completely
- **`isEnabled` must be state-driven**: Do not conditionally add/remove callbacks; instead, toggle `isEnabled` based on UI state. Conditional calls can change composition order, causing unpredictable handler precedence
- **Multiple handlers conflict**: Last-composed wins. If you have `BackHandler` + `PredictiveBackHandler` in the same scope, the one composed later takes priority. Use separate composables for separate responsibilities
- **Bottom sheets and dialogs**: Material3 `ModalBottomSheet` has built-in predictive back support. Custom dialogs need their own `BackHandler`
- **WebView**: Requires special handling — must implement `OnBackPressedCallback` that checks `webView.canGoBack()` first, then delegates to parent
- **Testing**: On Android 13–14, enable via Settings > Developer options > "Predictive back animations". On Android 15+, always enabled for opted-in apps. No emulator-specific gesture needed — standard back gesture works

## Sources

- [Add support for the predictive back gesture — Android Developers](https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture)
- [About Predictive back — Jetpack Compose](https://developer.android.com/develop/ui/compose/system/predictive-back)
- [Set up predictive back — Compose](https://developer.android.com/develop/ui/compose/system/predictive-back-setup)
- [Access progress manually (PredictiveBackHandler) — Compose](https://developer.android.com/develop/ui/compose/system/predictive-back-progress)
- [Test the predictive back gesture animation — Compose](https://developer.android.com/develop/ui/compose/system/predictive-back-test)
- [BackHandler API reference](https://developer.android.com/reference/kotlin/androidx/activity/compose/BackHandler.composable)
- [PredictiveBackHandler API reference](https://developer.android.com/reference/kotlin/androidx/activity/compose/PredictiveBackHandler.composable)
- [Handle back gestures and predictive back animations — Navigation](https://developer.android.com/guide/navigation/navigation-event/handle-back)
- [Predictive back design — Material Design](https://developer.android.com/design/ui/mobile/guides/patterns/predictive-back)
- [Material Components Predictive Back](https://github.com/material-components/material-components-android/blob/master/docs/foundations/PredictiveBack.md)
- [Handling gesture back navigation codelab](https://codelabs.developers.google.com/handling-gesture-back-navigation)
- [Add predictive back animations codelab](https://developer.android.com/codelabs/predictive-back)
- [InputMethodService reference](https://developer.android.com/reference/android/inputmethodservice/InputMethodService)
- [Handle input method visibility](https://developer.android.com/develop/ui/views/touch-and-input/keyboard-input/visibility)
