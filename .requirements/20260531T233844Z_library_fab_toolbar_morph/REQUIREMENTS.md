# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Plan B: Library FAB → Import Toolbar Shared-Element Morph

## As Is

- `MainScreen.kt` wraps the entire Scaffold in a `SharedTransitionLayout` (line 136).
- The Library FAB (`FloatingActionButton` in the Scaffold's `floatingActionButton` slot, lines 180-217) uses `sharedBounds` keyed to `CREATE_TAG_SHARED_KEY` for morphing into the create-tag dialog on the Tags tab.
- When the Library FAB is tapped and `importUris` becomes non-null, the Import screen opens with `ReactumFloatingToolbar` positioned at `Alignment.BottomCenter` (ImportScreen.kt line 127).
- The Library FAB and the Import toolbar are visually disconnected — the FAB fades/scales out and the toolbar slides in from the side. No shared-element morph between them.
- The FAB's AnimatedVisibility uses `scaleIn() + fadeIn()` enter and `scaleOut() + fadeOut()` exit transitions (lines 186-187).
- `ImportContent` does not accept any shared-transition modifier.

## To Be

- When the Library FAB is tapped and the Import screen opens, the FAB physically morphs (position, size, and corner shape) into the Import toolbar pill via Compose's shared-bounds API.
- On back/close (`importUris = null`), the toolbar morphs back into the FAB.
- The FAB's shared key is selected by tab to avoid colliding with the create-tag dialog morph on the Tags tab.
- The FAB's AnimatedVisibility enter/exit transitions are softened to plain `fadeIn()` / `fadeOut()` so the shared element drives size/position changes.
- The toolbar is repositioned to `BottomEnd` for horizontal alignment with the original FAB position.

## Requirements

1. A new constant `IMPORT_FAB_SHARED_KEY` is defined alongside `CREATE_TAG_SHARED_KEY`.
2. The Library FAB's `sharedBounds` key is selected by tab: `IMPORT_FAB_SHARED_KEY` when `selectedTab == TAB_LIBRARY`, `CREATE_TAG_SHARED_KEY` when `selectedTab == TAB_TAGS`.
3. The FAB's AnimatedVisibility enter transition changes from `scaleIn() + fadeIn()` to `fadeIn()`, and exit changes from `scaleOut() + fadeOut()` to `fadeOut()`.
4. The Import toolbar receives a `sharedBounds` modifier built at the `ImportContent` call site inside the `AnimatedContent` content lambda, using both `SharedTransitionScope` and the lambda's `AnimatedVisibilityScope`.
5. `ImportContent` accepts a new parameter `toolbarSharedModifier: Modifier = Modifier` and applies it to the `ReactumFloatingToolbar` call.
6. The toolbar's alignment changes from `BottomCenter` to `BottomEnd` with `end = 16.dp` padding.
7. The create-tag dialog morph (Tags tab) continues to work unchanged.

## Acceptance Criteria

1. `IMPORT_FAB_SHARED_KEY` constant exists in `MainScreen.kt` as a `private const val`.
2. FAB uses `rememberSharedContentState(key = fabSharedKey)` where `fabSharedKey` is computed by tab.
3. FAB AnimatedVisibility enter is `fadeIn()` and exit is `fadeOut()` (no scaleIn/scaleOut).
4. `ImportContent` call site builds `Modifier.sharedBounds(...)` with `IMPORT_FAB_SHARED_KEY`, passes `this` as `animatedVisibilityScope`, and includes `clipInOverlayDuringTransition`.
5. `ImportContent` signature includes `toolbarSharedModifier: Modifier = Modifier` parameter.
6. `ReactumFloatingToolbar` in `ImportScreen.kt` uses `align(Alignment.BottomEnd)` and `.padding(end = 16.dp)`.
7. The modifier chain reaches `HorizontalFloatingToolbar` root (via existing `modifier` parameter on `ReactumFloatingToolbar`).
8. Build succeeds with zero warnings/errors.
9. Tags tab create-tag dialog morph still works.

## Testing Plan

- Build verification: `./gradlew :app:compileDebugKotlin` — all code compiles.
- Build verification: `./gradlew :app:assembleDebug` — full debug build succeeds.
- Visual verification: Open Library tab → tap FAB → confirm FAB morphs into toolbar pill.
- Visual verification: Press back → confirm toolbar morphs back into FAB.
- Visual verification: Switch to Tags tab → tap FAB → confirm create-tag dialog morph still works.

## Implementation Plan

1. **Step 1:** Add `IMPORT_FAB_SHARED_KEY` constant to `MainScreen.kt` (line 87 area).
2. **Step 2:** In FAB's `sharedBounds`, replace hardcoded `CREATE_TAG_SHARED_KEY` with a `fabSharedKey` computed by tab.
3. **Step 3:** Change FAB AnimatedVisibility enter/exit to plain `fadeIn()` / `fadeOut()`.
4. **Step 4:** At the `ImportContent` call site (inside `AnimatedContent` content lambda), build a `Modifier.sharedBounds(...)` with `IMPORT_FAB_SHARED_KEY` and pass it as `toolbarSharedModifier`.
5. **Step 5:** Add `toolbarSharedModifier: Modifier = Modifier` parameter to `ImportContent` and apply it to `ReactumFloatingToolbar` modifier chain. Also change alignment to `BottomEnd` with `end = 16.dp`.
6. **Step 6:** Verify `ReactumFloatingToolbar` passes `modifier` through to `HorizontalFloatingToolbar` (it does at line 68 — no change needed).
7. **Step 7:** Build and verify compilation.
