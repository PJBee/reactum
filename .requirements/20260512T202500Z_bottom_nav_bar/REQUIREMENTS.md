# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Bottom Navigation Bar - Requirements

## As Is
The app uses a `TopAppBar` combined with a `TabRow` at the top of the `Scaffold` for primary navigation. The `TabRow` contains 3 tabs: Library (with Home icon), Tags (with Label icon), and Settings (no icon). The `TopAppBar` contains tab-dependent action items (view mode toggle and overflow menu with delete, only visible on the Library tab). The `FloatingActionButton` is visible on the Tags tab.

## To Be
The `TabRow` will be replaced with a Material 3 `NavigationBar` at the bottom of the `Scaffold`. The `TopAppBar` will remain at the top but will no longer contain the `TabRow`. The `NavigationBar` will use the `NavigationBarItem` composable with icons and labels for each tab. The `TopAppBar` will keep its action items (view mode toggle, overflow menu) only on the Library tab.

## Requirements

1. Replace the `TabRow` at the top with a `NavigationBar` at the bottom of the `Scaffold`.
2. The `NavigationBar` must display 3 items: Library (Home icon), Tags (Label icon), Settings (cog/gear icon).
3. The `NavigationBar` must use `NavigationBarItem` with both icon and label.
4. The currently selected tab must be visually indicated as selected.
5. The `TopAppBar` must remain at the top and retain its action items (view mode toggle, overflow menu) only on the Library tab.
6. The `FloatingActionButton` must remain on the Tags tab.
7. The `BackHandler` must navigate to the Library tab (index 0) when pressed from a non-library tab.
8. The Settings tab must use a new icon (Settings icon).

## Acceptance Criteria

1. **AC1**: `NavigationBar` appears at the bottom of the screen with 3 items.
2. **AC2**: Each `NavigationBarItem` displays an icon and a label (Library, Tags, Settings).
3. **AC3**: The Library tab is selected by default when the screen loads.
4. **AC4**: Tapping a tab navigates to the corresponding screen content.
5. **AC5**: The selected tab is visually highlighted (selected indicator).
6. **AC6**: The `TopAppBar` action items (view mode toggle, overflow menu) are only visible on the Library tab.
7. **AC7**: The `FloatingActionButton` for creating tags is only visible on the Tags tab.
8. **AC8**: Pressing back from Tags or Settings tab navigates to the Library tab.
9. **AC9**: The Settings tab displays a Settings icon.

## Testing Plan

### Unit/Instrumentation Tests for MainScreen
1. `bottom_nav_shows_library_tags_and_settings_items` - Verify all 3 navigation bar items exist
2. `library_tab_is_selected_by_default` - Verify Library is selected on initial render
3. `tapping_tags_tab_shows_tags_screen` - Verify tab switching to Tags
4. `tapping_settings_tab_shows_settings_screen` - Verify tab switching to Settings
5. `back_from_tags_navigates_to_library` - Verify back handler behavior
6. `top_app_bar_actions_only_visible_on_library_tab` - Verify action items visibility
7. `fab_only_visible_on_tags_tab` - Verify FAB visibility

### Existing Test Updates
- Update `tab_row_shows_library_tags_and_settings_tabs` to test `NavigationBar` instead of `TabRow`
- Update `library_tab_is_active_by_default` to assert `NavigationBar` item selection
- Update `switching_to_tags_tab_shows_tags_screen` to click `NavigationBar` item

## Implementation Plan

1. **Add Settings icon import** - Import `Icons.Default.Settings` for the Settings tab
2. **Replace TabRow with NavigationBar** - Move tabs from `topBar` to `bottomBar` slot using `NavigationBar`
3. **Convert Tab to NavigationBarItem** - Replace `Tab` composables with `NavigationBarItem`
4. **Add Settings icon to tabs list** - Update `MainScreenTab` data class or icons list to include Settings icon
5. **Verify BackHandler still works** - Ensure back handler logic is unchanged
6. **Update tests** - Modify existing tests to target `NavigationBar` instead of `TabRow`
