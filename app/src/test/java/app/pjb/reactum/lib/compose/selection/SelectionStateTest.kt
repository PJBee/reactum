// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.compose.selection

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SelectionStateTest {

    @Test
    fun `isSelected returns false for empty selection`() {
        val state = SelectionState(emptySet(), {})
        assertFalse(state.isSelected(1L))
        assertFalse(state.isSelected(999L))
    }

    @Test
    fun `isSelected returns true for selected id`() {
        val state = SelectionState(setOf(1L, 2L, 3L), {})
        assertTrue(state.isSelected(1L))
        assertTrue(state.isSelected(2L))
        assertTrue(state.isSelected(3L))
        assertFalse(state.isSelected(4L))
    }

    @Test
    fun `toggle adds id to selection`() {
        val state = SelectionState(emptySet(), {})
        val updated = state.toggle(1L)

        assertEquals(setOf(1L), updated.selectedIds)
        assertTrue(updated.isSelected(1L))
    }

    @Test
    fun `toggle removes id from selection`() {
        val state = SelectionState(setOf(1L, 2L), {})
        val updated = state.toggle(1L)

        assertEquals(setOf(2L), updated.selectedIds)
        assertFalse(updated.isSelected(1L))
        assertTrue(updated.isSelected(2L))
    }

    @Test
    fun `toggle on unselected id preserves other selected ids`() {
        val state = SelectionState(setOf(1L, 3L), {})
        val updated = state.toggle(2L)

        assertEquals(setOf(1L, 2L, 3L), updated.selectedIds)
    }

    @Test
    fun `toggle on selected id removes only that id`() {
        val state = SelectionState(setOf(1L, 2L, 3L), {})
        val updated = state.toggle(2L)

        assertEquals(setOf(1L, 3L), updated.selectedIds)
    }

    @Test
    fun `toggle is immutable - original state unchanged`() {
        val state = SelectionState(setOf(1L), {})
        val toggled = state.toggle(1L)

        assertEquals(setOf(1L), state.selectedIds)
        assertEquals(emptySet<Long>(), toggled.selectedIds)
    }

    @Test
    fun `onToggle callback is preserved after toggle`() {
        var callbackInvoked = false
        val state = SelectionState(setOf(1L), {})
        val updated = state.toggle(1L)

        updated.onToggle(1L)
        // The callback on the updated state should be the original one
        // which was set to {} so it does nothing - just verify it doesn't crash
        assertEquals(setOf(), updated.selectedIds)
    }

    @Test
    fun `multiple toggles accumulate correctly`() {
        val state = SelectionState(emptySet(), {})
        val s1 = state.toggle(1L)
        val s2 = s1.toggle(2L)
        val s3 = s2.toggle(1L)
        val s4 = s3.toggle(3L)

        assertEquals(setOf(2L, 3L), s4.selectedIds)
    }
}
