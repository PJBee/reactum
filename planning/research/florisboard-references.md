# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# FlorisBoard Reference Files — Research Notes

## LifecycleInputMethodService.kt

- **Path:** `app/src/main/kotlin/dev/patrickgold/florisboard/ime/lifecycle/LifecycleInputMethodService.kt`
- **What it does:** Extends `InputMethodService` and implements `LifecycleOwner`, `ViewModelStoreOwner`, `SavedStateRegistryOwner`. Manages a `LifecycleRegistry` that maps Android IME lifecycle callbacks (`onCreate`, `onWindowShown`, `onWindowHidden`, `onDestroy`) to Compose-compatible lifecycle events. Provides `installViewTreeOwners()` to wire the decor view to Compose's view-tree owners (lifecycle, ViewModelStore, SavedStateRegistry).
- **Lesson:** IME services don't have a native `Lifecycle` — this bridge is essential for Compose in an IME. The `installViewTreeOwners()` call must happen before any Compose composition, so that `LocalLifecycleOwner` etc. are available in the view tree. Pattern: a single base service class that all IME entry points extend.

## ImeRootView.kt

- **Path:** `app/src/main/kotlin/dev/patrickgold/florisboard/ime/window/ImeRootView.kt`
- **What it does:** A `AbstractComposeView` that serves as the bridge between the native IME dialog view and the Compose UI tree. Provides `CompositionLocalProvider` for `LocalInputFeedbackController` and `LocalWindowController`, wraps content with `ProvideLocalizedResources` and `FlorisImeTheme`, then renders `ImeRootWindow()`. Forces `LayoutDirection.Ltr` at the root to keep window positioning logic consistent, with a nested component for actual layout direction.
- **Lesson:** The IME root Compose view is a thin native→Compose adapter. Composition locals for IME-specific services (window controller, input feedback) should be provided at the root level. Forcing LTR at the root and overriding per-component is a pragmatic approach for IME window positioning.

## EditorInstance.kt

- **Path:** `app/src/main/kotlin/dev/patrickgold/florisboard/ime/editor/EditorInstance.kt`
- **What it does:** Core input editing logic. Manages text input via `InputConnection`, handles character committing, text deletion, selection, clipboard operations (cut/copy/paste/select-all), gesture input, and undo/redo. Contains nested state classes: `AutoSpaceState` (auto-space before punctuation), `PhantomSpaceState` (pre-emptive space after punctuation), `MassSelectionState` (multi-select via glide). Uses `AtomicInteger` for thread-safe state flags. Delegates to `keyboardManager`, `nlpManager`, `clipboardManager`, and `subtypeManager` for cross-cutting concerns.
- **Lesson:** Editor state (auto-space, phantom-space, mass selection) uses bit-flag `AtomicInteger` for lock-free concurrency. The editor is the single point for all text mutations — every operation (commit, delete, paste, gesture) goes through centralized methods that coordinate state transitions. The "phantom space" pattern (predictive space insertion) is a reusable concept for input correction.

## Routes.kt

- **Path:** `app/src/main/kotlin/dev/patrickgold/florisboard/app/Routes.kt`
- **What it does:** Defines all app navigation routes as nested `@Serializable` sealed objects within `Routes` (Setup, Settings, Devtools, Ext). Uses a custom `@Deeplink` annotation + `composableWithDeepLink()` extension that auto-generates deep links with `basePath = "ui://florisboard/<path>"`. The `AppNavHost` composable sets up a `NavHost` with slide transitions (enter/exit) and scale-out transitions (pop-exit).
- **Lesson:** Route definitions are data classes/objects with `@Serializable` and `@Deeplink` — navigation is type-safe and declarative. Deep links are auto-registered via the custom annotation, avoiding manual URI string duplication. Transition animations are centralized in `AppNavHost`.

## Theming

- **SnyggTheme (`lib/snygg/src/main/kotlin/org/florisboard/lib/snygg/SnyggTheme.kt`):** Custom CSS-like stylesheet language ("Snygg") compiled at runtime. Supports element rules, attributes, selectors, dynamic colors (light/dark scheme), font families, and variable substitution. Pre-compiles styles into a lookup map keyed by element name for O(1) query.
- **FlorisImeTheme (`app/src/main/kotlin/.../ime/theme/FlorisImeTheme.kt`):** Compose theme composable that wraps `MaterialTheme` → `ProvideSnyggTheme`. Resolves active theme info, creates `FlorisAssetResolver`, compiles Snygg stylesheet, and passes root attributes (`mode`, `shiftState`) for dynamic styling.
- **ThemeManager (`app/src/main/kotlin/.../ime/theme/ThemeManager.kt`):** Central theme manager. Loads themes from extension ZIP files, caches `ThemeInfo`, evaluates active theme based on mode (day/night/follow-system/follow-time), and provides `activeThemeInfo` as a `StateFlow`. Themes are extension componentsserialized as `ime.extension.theme`.
- **ThemeExtension (`app/src/main/kotlin/.../ime/theme/ThemeExtension.kt`):** Extension point for third-party themes. `ThemeExtension` declares `themes: List<ThemeExtensionComponentImpl>`, each with a stylesheet path.
- **FlorisImeUi (`app/src/main/kotlin/.../ime/theme/FlorisImeUi.kt`):** Enum of all stylable UI elements (root, window, key, clipboard, smartbar, media, etc.) with element names and translation resource IDs. Serves as the schema for what can be themed.
- **App Theme (`app/src/main/kotlin/.../app/apptheme/Theme.kt`):** Settings UI theme using `MaterialTheme` with dynamic color scheme. Supports light/dark/auto/amoled modes with a seed accent color.
- **Lesson:** Theming is a two-layer system: (1) App-level `MaterialTheme` for settings UI, (2) IME-level Snygg stylesheet for keyboard UI. Snygg is a CSS-like language compiled to a lookup map — themes are distributed as ZIP extensions. The `FlorisImeUi` enum defines the stylable surface area. Themes are extension-first: third parties can ship `.snygg` stylesheets in ZIP packages.
