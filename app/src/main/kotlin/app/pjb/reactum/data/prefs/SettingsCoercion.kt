package app.pjb.reactum.data.prefs

/*
 * Pure coercion helpers for the settings read path (review M7): DataStore values
 * can be corrupted out-of-band (adb backup restores, downgrades, hand edits), so
 * every stored value passes through here instead of being trusted raw. Extracted
 * verbatim from `SettingsRepository` and covered by JVM tests
 * (`app/src/test/.../SettingsCoercionTest.kt`).
 */

/**
 * Grid columns from storage: missing → [DEFAULT_GRID_COLUMNS]; out-of-range
 * clamps into the selectable set (same bounds as the write-side `coerceIn` in
 * `setGridColumns`), so a corrupt 9 reads as the largest option, not the default.
 */
internal fun coerceGridColumns(stored: Int?): Int =
    stored?.coerceIn(GRID_COLUMN_OPTIONS.first(), GRID_COLUMN_OPTIONS.last())
        ?: DEFAULT_GRID_COLUMNS

/**
 * Keyboard-size step from storage: missing → [DEFAULT_KEYBOARD_HEIGHT_STEP];
 * out-of-range clamps into [KEYBOARD_HEIGHT_STEP_RANGE] (0 = Short … 3 = Tall).
 */
internal fun coerceKeyboardHeightStep(stored: Int?): Int =
    stored?.coerceIn(KEYBOARD_HEIGHT_STEP_RANGE.first(), KEYBOARD_HEIGHT_STEP_RANGE.last())
        ?: DEFAULT_KEYBOARD_HEIGHT_STEP

/**
 * Keyboard grid rows from storage: missing → [DEFAULT_KEYBOARD_ROWS] (1);
 * out-of-range clamps into [KEYBOARD_ROWS_RANGE] (1..2, TODO item 1).
 */
internal fun coerceKeyboardRows(stored: Int?): Int =
    stored?.coerceIn(KEYBOARD_ROWS_RANGE.first(), KEYBOARD_ROWS_RANGE.last())
        ?: DEFAULT_KEYBOARD_ROWS

/** Enum name from storage → enum value; garbage (or absent) → null (caller applies the default). */
internal inline fun <reified T : Enum<T>> String?.coercedEnumOrNull(): T? =
    this?.let { runCatching { enumValueOf<T>(it) }.getOrNull() }
