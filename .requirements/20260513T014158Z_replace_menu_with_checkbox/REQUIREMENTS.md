# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Replace menu button with checkbox placeholder

## As Is
The top bar has a view mode toggle icon and a MoreVert overflow menu button on the Library tab. The overflow menu shows a "Delete selected" option when images are selected, with a confirmation dialog.

## To Be
The MoreVert overflow menu button is removed from the top bar. In its place (after the view mode toggle), a checkbox IconButton placeholder is visible only on the Library tab. The checkbox is unchecked by default and has no click handler.

## Requirements
1. R1: The MoreVert overflow menu button and its associated dropdown menu and delete confirmation dialog are removed from the top bar.
2. R2: A checkbox IconButton placeholder is added to the top bar actions, visible only on the Library tab (after the view mode toggle).
3. R3: The checkbox is unchecked by default.
4. R4: The checkbox has no click handler (placeholder only).
5. R5: The checkbox uses `Icons.Default.CheckBoxOutlineBlank` for the unchecked state.
6. R6: The checkbox has content description "Select".

## Acceptance Criteria
- AC1: Top bar no longer contains MoreVert icon, DropdownMenu, or AlertDialog for delete confirmation.
- AC2: Top bar contains a checkbox IconButton after the ViewModeToggleIcon on the Library tab.
- AC3: Checkbox shows unchecked outline checkbox icon.
- AC4: Checkbox has no onClick behavior.
- AC5: Checkbox is not visible on Tags or Settings tabs.

## Testing Plan
- Unit/UI tests to verify:
  - T1: MoreVert icon is not present in the top bar
  - T2: Checkbox outline icon exists in the top bar on Library tab
  - T3: Checkbox is not present on Tags tab
  - T4: Checkbox is not present on Settings tab

## Implementation Plan
1. Remove MoreVert IconButton, DropdownMenu, and AlertDialog from MainScreen top bar actions.
2. Add checkbox IconButton placeholder after ViewModeToggleIcon in the Library tab section.
3. Write tests to verify the changes.
