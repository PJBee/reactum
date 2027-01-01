package app.pjb.reactum.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Pure-JVM tests for the settings read-path coercion extracted from
 * `SettingsRepository` (review M7): out-of-band stored values (corrupt DataStore
 * writes, downgrades) must coerce to the documented defaults/clamps, never crash.
 */
class SettingsCoercionTest {
    @Test
    fun coerceGridColumnsUsesDefaultAndClamps() {
        assertEquals(DEFAULT_GRID_COLUMNS, coerceGridColumns(null))
        // Out-of-range high value clamps to the largest selectable count (5).
        assertEquals(5, coerceGridColumns(9))
        // Out-of-range low value clamps to the smallest selectable count (2).
        assertEquals(2, coerceGridColumns(0))
        assertEquals(4, coerceGridColumns(4))
    }

    @Test
    fun coerceKeyboardHeightStepUsesDefaultAndClamps() {
        assertEquals(DEFAULT_KEYBOARD_HEIGHT_STEP, coerceKeyboardHeightStep(null))
        // Steps are 0..3 (2026-12-27 decision): high garbage clamps to Tall (3).
        assertEquals(3, coerceKeyboardHeightStep(7))
        assertEquals(0, coerceKeyboardHeightStep(-1))
    }

    /** Rows (TODO item 1): missing → 1; out-of-range clamps into 1..2. */
    @Test
    fun coerceKeyboardRowsUsesDefaultAndClamps() {
        assertEquals(1, coerceKeyboardRows(null))
        assertEquals(2, coerceKeyboardRows(9))
        assertEquals(1, coerceKeyboardRows(0))
        assertEquals(2, coerceKeyboardRows(2))
    }

    @Test
    fun coercedEnumOrNullRejectsGarbageAndAcceptsNames() {
        assertNull("not-a-mode".coercedEnumOrNull<ThemeMode>())
        assertNull("".coercedEnumOrNull<ShareInMode>())
        assertNull((null as String?).coercedEnumOrNull<ThemeMode>())
        assertEquals(ThemeMode.DARK, "DARK".coercedEnumOrNull<ThemeMode>())
        assertEquals(ShareInMode.QUICK, "QUICK".coercedEnumOrNull<ShareInMode>())
    }
}
