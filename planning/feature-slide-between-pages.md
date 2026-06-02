# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Plan: Horizontal Slide Page Transition Between Tabs

## Goal
Add a horizontal sliding animation to `MainScreen` that triggers when the user switches between tabs (Tags, Library, Settings). The slide direction should indicate navigation direction:
- **Forward** (e.g., Tags → Library): new content slides in from the right, old content slides out to the left
- **Backward** (e.g., Library → Tags): new content slides in from the left, old content slides out to the right

## Approach

### 1. Replace `when` with `AnimatedContent` in `MainScreen.kt`

**File:** `app/src/main/kotlin/app/pjb/reactum/ui/screens/MainScreen.kt`

Add imports:
- `androidx.compose.animation.AnimatedContent`
- `androidx.compose.animation.ExperimentalAnimationApi`
- `androidx.compose.animation.slideInHorizontally`
- `androidx.compose.animation.slideOutHorizontally`
- `androidx.compose.animation.fadeIn`
- `androidx.compose.animation.fadeOut`
- `androidx.compose.animation.with`
- `androidx.compose.animation.SizeTransform`
- `androidx.compose.animation.core.tween`

Replace the `when (selectedTab)` block with `AnimatedContent(targetState = selectedTab, ...)` and configure `transitionSpec`:
- When `targetState > initialState` (forward): slide in from right + fade in, slide out to left + fade out
- When `targetState < initialState` (backward): slide in from left + fade in, slide out to right + fade out
- Use `SizeTransform(clip = false)` to allow out-of-bounds sliding
- Animation duration: 300ms (standard Material Motion duration)

Wrap each screen in `Box(Modifier.fillMaxSize())` inside the `AnimatedContent` lambda to ensure consistent sizing and prevent jumpy animations when screens have different heights during the transition.

### 2. Direction awareness

`AnimatedContent`'s `transitionSpec` provides `initialState` and `targetState` (the old and new `selectedTab` values). Comparing them determines direction — no additional state tracking needed.

### 3. Padding consistency

`TagsScreen` currently receives `paddingValues` directly (not via `Modifier.padding(paddingValues)`), while `LibraryScreen` and `SettingsScreen` use `Modifier.padding(paddingValues)`. Preserve this difference when rewriting the `when` block inside `AnimatedContent`.

### 4. Existing instrumentation tests

**File:** `app/src/androidTest/java/app/pjb/reactum/ui/MainScreenTest.kt`

No changes needed. Tests use `onNodeWithText(...).performClick()` to switch tabs — the `NavigationBarItem` click behavior is unchanged, and the animation is visual-only.

## Trade-offs

- **`AnimatedContent` vs `Crossfade`**: `AnimatedContent` supports directional transitions via `transitionSpec`; `Crossfade` only does crossfade. `AnimatedContent` is the right choice.
- **`AnimatedContent` vs manual `AnimatedVisibility`**: `AnimatedContent` is designed for content keyed by a state value — exactly this use case.
- **Direction-aware sliding**: `initialState > targetState` comparison is simple and works for adjacent and non-adjacent tab jumps.

## Files to Change

1. `app/src/main/kotlin/app/pjb/reactum/ui/screens/MainScreen.kt` — Replace `when` with `AnimatedContent` + `transitionSpec`
