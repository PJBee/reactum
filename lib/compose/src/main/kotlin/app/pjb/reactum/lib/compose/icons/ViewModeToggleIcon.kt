package app.pjb.reactum.lib.compose.icons

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pjb.reactum.lib.data.prefs.ViewMode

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
            imageVector = if (viewMode == ViewMode.Grid) Icons.Filled.ViewList else Icons.Filled.GridView,
            contentDescription = if (viewMode == ViewMode.Grid) "List view" else "Grid view",
            modifier = Modifier.size(24.dp),
        )
    }
}
