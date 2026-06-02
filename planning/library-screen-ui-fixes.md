# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Library Screen UI Improvements and Bug Fixes

## Overview
Three issues to resolve in the library screen and navigation flow:
1. Apply visible rounded corners to grid thumbnails
2. Fix image overflow when returning from image detail to library
3. Fix crash during transition from image detail back to library

## Atomic Steps

Each step below is self-contained. It names the file, the exact location, the change, and the verification — no step assumes context from any other step.

---

### Step 1 — Make grid thumbnail corners visibly rounded

**File:** `lib/compose/src/main/kotlin/app/pjb/reactum/lib/compose/grid/ImageGridList.kt`

**Location:** `ImageGridItem` composable, around line 185.

**Change:** Replace `MaterialTheme.shapes.extraSmall` with `MaterialTheme.shapes.medium` on the `Box`'s `.clip(...)` modifier. Do not move the clip — leaving it on the `Box` is correct and continues to clip child content including the `AsyncImage`.

**Before:**
```kotlin
.clip(MaterialTheme.shapes.extraSmall)
```

**After:**
```kotlin
.clip(MaterialTheme.shapes.medium)
```

**Rationale:** `extraSmall` (~4dp) is too small to be visually apparent at thumbnail size. `clip` on a parent `Box` does correctly clip its children in Compose; the previous plan's claim that it doesn't was incorrect. The selection check icon overlay at `TopEnd` sits inside the rounded shape with 4dp padding, so it remains visually correct under `medium`.

**Verify:** Visually inspect the library grid; thumbnails should have clearly rounded corners. The selection check icon should still appear inside the rounded corner without being clipped off.

---

### Step 2 — Verify which transition causes the overflow before changing transition code

**Files to read:**
- `app/src/main/kotlin/app/pjb/reactum/ui/screens/MainScreen.kt`
- Any `NavHost` definition for the app (search: `grep -rn "NavHost\|composable(" app/src/main/kotlin`)

**Investigation:**
1. Identify whether `ImageDetailScreen` is reached via the tab-level `AnimatedContent` in `MainScreen.kt:108` or via a separate `NavController` `NavHost`.
2. Reproduce the overflow with the app running and note: does it occur on (a) tab switching within MainScreen, (b) returning from ImageDetailScreen to MainScreen via the back arrow, or (c) both?

**Decision rule:**
- If overflow occurs only on tab switching → apply the SizeTransform change in Step 2a.
- If overflow occurs only on detail→library back navigation → apply the NavHost transition fix in Step 2b.
- If both → apply both.

**Do not change transition code until this investigation is complete.** The original plan assumed the MainScreen `AnimatedContent` governed the detail→library transition; this is unverified and likely wrong since `ImageDetailScreen` is a separate navigation destination.

---

### Step 2a — Fix tab-switch overflow (apply only if Step 2 confirms tab switching is the cause)

**File:** `app/src/main/kotlin/app/pjb/reactum/ui/screens/MainScreen.kt`

**Location:** Around line 120 in the `AnimatedContent` `transitionSpec`.

**Change:** Replace `SizeTransform(clip = false)` with `SizeTransform(clip = true)`.

**Before:**
```kotlin
}.using(SizeTransform(clip = false))
```

**After:**
```kotlin
}.using(SizeTransform(clip = true))
```

**Verify:** Switch between tabs; no content should bleed past the tab area's bounds during the slide animation.

---

### Step 2b — Fix detail→library overflow (apply only if Step 2 confirms back-navigation is the cause)

**File:** The file containing the `NavHost` that hosts `ImageDetailScreen`. Locate with `grep -rn "ImageDetailScreen(" app/src/main/kotlin`.

**Location:** The `composable(...)` block for the image-detail destination.

**Change:** Add explicit `enterTransition`, `exitTransition`, `popEnterTransition`, and `popExitTransition` arguments to the `composable(...)` call so the popping screen's exit animation does not allow overflow. A minimal safe choice is:

```kotlin
composable(
    route = "...existing route...",
    arguments = listOf(/* existing */),
    enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Left) },
    exitTransition  = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Left) },
    popEnterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Right) },
    popExitTransition  = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Right) },
) { /* existing body */ }
```

If `slideIntoContainer`/`slideOutOfContainer` defaults already clip to bounds, the overflow is resolved by simply defining the transitions explicitly. If overflow persists, wrap the detail-screen content root in `Modifier.clipToBounds()`.

**Verify:** Open an image, press back; no content should overflow the screen bounds during the slide-back animation.

---

### Step 3 — Crash fix: wrap suspend DAO call in try/catch and surface null/failure as navigate-back

**File:** `app/src/main/kotlin/app/pjb/reactum/ui/screens/ImageDetailScreen.kt`

**Location:** The `LaunchedEffect(imageId)` block at lines 63–69.

**Change:** Wrap the suspend call in try/catch and introduce a `loadError` state.

**Before:**
```kotlin
LaunchedEffect(imageId) {
    val result = database.imageDao().observeSingleWithTags(imageId)
    result?.let {
        imageWithTags = it
        displayName = it.image.displayName
    }
}
```

**After:**
```kotlin
var loadError by remember { mutableStateOf(false) }

LaunchedEffect(imageId) {
    try {
        val result = database.imageDao().observeSingleWithTags(imageId)
        if (result != null) {
            imageWithTags = result
            displayName = result.image.displayName
        } else {
            loadError = true
        }
    } catch (e: Exception) {
        loadError = true
    }
}
```

**Verify:** Open the detail screen for a valid image (loads normally). Manually invoke a non-existent imageId (or delete the underlying file in dev) and confirm the app does not crash.

---

### Step 4 — Move both `onNavigateBack()` side-effect triggers out of the composition body and into `LaunchedEffect`

**File:** `app/src/main/kotlin/app/pjb/reactum/ui/screens/ImageDetailScreen.kt`

**Location:** Lines 71–73 (the `if (navigateBack) { onNavigateBack() }` block) and any `if (loadError) onNavigateBack()` introduced by Step 3.

**Change:** Replace the bare `if (...) { onNavigateBack() }` in the composition body with a `LaunchedEffect` keyed on the trigger state.

**Before:**
```kotlin
if (navigateBack) {
    onNavigateBack()
}
```

**After:**
```kotlin
LaunchedEffect(navigateBack) {
    if (navigateBack) onNavigateBack()
}

LaunchedEffect(loadError) {
    if (loadError) onNavigateBack()
}
```

(If Step 3 has not been applied, omit the `loadError` block.)

**Rationale:** Calling navigation as a direct side effect during composition is a Compose anti-pattern — composition can run multiple times, causing repeated `popBackStack` calls and racing with the database query. `LaunchedEffect` keyed on the flag fires exactly once per state transition.

**Verify:** Delete an image from the detail screen; the screen pops back exactly once and does not crash.

---

### Step 5 — Follow-up (optional, do not block on this): convert `observeSingleWithTags` to a `Flow`

**Files:**
- `lib/data/src/main/java/app/pjb/reactum/lib/data/dao/ImageDao.kt`
- `app/src/main/kotlin/app/pjb/reactum/ui/screens/ImageDetailScreen.kt`

**Change:** Add a `Flow<ImageWithTags?>` variant of `observeSingleWithTags` (the existing name suggests it was *intended* to be a Flow). In `ImageDetailScreen`, consume it with `collectAsStateWithLifecycle(initialValue = null)`.

**Rationale:** A Flow emits `null` automatically when the row is deleted, which removes the need for the try/catch + `loadError` plumbing entirely and makes the detail screen reactive to tag edits and renames.

**Verify:** Edit a tag on the image from another screen and observe the detail screen update without manual refresh.

---

### Step 6 — Build verification

Run:
```bash
./gradlew :app:assembleDebug
```

Read the full output. Resolve any new warnings or errors introduced by the steps above before proceeding.

---

### Step 7 — Test verification

Run:
```bash
./gradlew :app:testDebugUnitTest :lib:data:testDebugUnitTest :lib:compose:testDebugUnitTest
```

All existing tests should continue to pass. No new tests are required for Steps 1–4; consider adding a test for Step 5 if implemented.

---

## Files Touched

| Step | File |
|------|------|
| 1    | `lib/compose/src/main/kotlin/app/pjb/reactum/lib/compose/grid/ImageGridList.kt` |
| 2a   | `app/src/main/kotlin/app/pjb/reactum/ui/screens/MainScreen.kt` (conditional) |
| 2b   | NavHost host file (conditional — locate via grep) |
| 3, 4 | `app/src/main/kotlin/app/pjb/reactum/ui/screens/ImageDetailScreen.kt` |
| 5    | `lib/data/.../ImageDao.kt` + `ImageDetailScreen.kt` (optional) |
