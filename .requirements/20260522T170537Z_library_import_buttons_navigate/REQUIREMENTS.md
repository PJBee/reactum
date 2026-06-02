# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# REQUIREMENTS: Library Screen Import Buttons Navigate to Import Screen

## As Is

The `LibraryScreen` composable has two UI entry points for importing images:

1. **Empty library state** (`LibraryEmptyState`) — displays an "Import" button when the library has no images. This button calls `onImportClicked` callback.
2. **FAB menu** (`LibraryFabMenu`) — displays an "Import" menu item (labeled "fab_import") that calls `onAddImage` callback.

In `MainScreen`, these callbacks are wired as:
- `onImportClicked` is not explicitly passed (defaults to empty lambda `{}`)
- `onAddImage` is not explicitly passed (defaults to empty lambda `{}`)
- `onNavigateToImport` is passed but never used by either button

The import screen route is `"import/{uris}"` and is navigated via `navController.navigate("import/${uris.joinToString("|")}")` in `AppNavHost`.

## To Be

Both import buttons on the library screen (empty library "Import" button and FAB menu "Import" item) should open the import screen by calling `onNavigateToImport` with an empty list of URIs.

## Requirements

1. The empty library state "Import" button must navigate to the import screen.
2. The FAB menu "Import" item must navigate to the import screen.
3. Both buttons should pass an empty URI list to the import screen (the import screen will show an empty state for the user to select images).

## Acceptance Criteria

1. When the library is empty and the user taps the "Import" button in the empty state, the app navigates to the import screen with an empty URI list.
2. When the user taps the "Import" item in the FAB menu, the app navigates to the import screen with an empty URI list.
3. The existing `onNavigateToImport` callback parameter on `LibraryScreen` is used by both buttons.

## Testing Plan

1. **Unit test**: Test that `LibraryEmptyState` calls `onImport` with the correct navigation behavior — verify the callback is invoked.
2. **Unit test**: Test that `LibraryFabMenu` calls `onAddImage` (renamed to indicate import navigation) when the import menu item is tapped.
3. **Integration test**: Verify `MainScreen` passes `onNavigateToImport` to both `onImportClicked` and `onAddImage` parameters of `LibraryScreen`.

## Implementation Plan

### Step 1: Wire `onImportClicked` in MainScreen to `onNavigateToImport(emptyList())`
- In `MainScreen`, pass `onNavigateToImport` as the `onImportClicked` parameter to `LibraryScreen`.
- Test: Verify `onImportClicked` callback is wired to `onNavigateToImport`.

### Step 2: Wire `onAddImage` in MainScreen to `onNavigateToImport(emptyList())`
- In `MainScreen`, pass `onNavigateToImport` as the `onAddImage` parameter to `LibraryScreen`.
- Test: Verify `onAddImage` callback is wired to `onNavigateToImport`.

### Step 3: Build verification
- Run `./gradlew :app:assembleDebug` to confirm no build errors.
