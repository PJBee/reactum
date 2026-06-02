# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Standardize tab FAB styles

## As Is
Library tab FAB uses `primaryContainer`/`onPrimaryContainer` colors with content description "Add". Tags tab FAB uses `primary`/`onPrimary` colors with content description "Add tag".

## To Be
Both Library and Tags FABs use consistent `primaryContainer`/`onPrimaryContainer` colors and content description "Add".

## Requirements
1. R1: Both Library and Tags FABs use `primaryContainer` container color.
2. R2: Both FABs use `onPrimaryContainer` content color.
3. R3: Both FABs use content description "Add".

## Acceptance Criteria
- AC1: Library FAB uses primaryContainer/onPrimaryContainer colors and "Add" description.
- AC2: Tags FAB uses primaryContainer/onPrimaryContainer colors and "Add" description.

## Testing Plan
- T1: Verify both FABs use consistent colors (hard to test directly, verify compilation)
- T2: Verify Tags FAB content description is "Add"

## Implementation Plan
1. Update Tags FAB colors to match Library FAB (primaryContainer/onPrimaryContainer).
2. Update Tags FAB content description to "Add".
3. Add test for Tags FAB content description.
