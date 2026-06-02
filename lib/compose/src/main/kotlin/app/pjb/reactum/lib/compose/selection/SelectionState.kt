// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.compose.selection

data class SelectionState(
    val selectedIds: Set<Long>,
    val onToggle: (Long) -> Unit,
) {
    fun isSelected(id: Long): Boolean = id in selectedIds

    fun toggle(id: Long): SelectionState {
        return copy(
            selectedIds = if (id in selectedIds) {
                selectedIds - id
            } else {
                selectedIds + id
            },
        )
    }
}
