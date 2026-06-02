// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.compose.icons

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Grid_view
import com.composables.icons.materialsymbols.rounded.View_list
import app.pjb.reactum.source.api.ViewMode

@Composable
fun ViewModeToggleIcon(
    viewMode: ViewMode,
    onToggle: (ViewMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = {
            onToggle(
                if (viewMode == ViewMode.Grid) ViewMode.List else ViewMode.Grid
            )
        },
        modifier = modifier,
    ) {
        Icon(
            imageVector = if (viewMode == ViewMode.Grid) MaterialSymbols.Rounded.View_list else MaterialSymbols.Rounded.Grid_view,
            contentDescription = if (viewMode == ViewMode.Grid) "List view" else "Grid view",
            modifier = Modifier.size(24.dp),
        )
    }
}
