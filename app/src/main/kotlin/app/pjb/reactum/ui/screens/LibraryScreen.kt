package app.pjb.reactum.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp

@Composable
fun LibraryScreen(
    modifier: Modifier = Modifier,
    paddingValues: PaddingValues = PaddingValues(0.dp),
    onNavigateToImport: (uris: List<String>) -> Unit,
    onNavigateToImageDetail: (imageId: Long) -> Unit,
    onToggleOverflowMenu: () -> Unit = {},
    isOverflowMenuExpanded: Boolean = false,
    onDismissOverflowMenu: () -> Unit = {},
    onDeleteSelected: () -> Unit = {},
    viewMode: app.pjb.reactum.lib.data.prefs.ViewMode? = null,
    onToggleViewMode: () -> Unit = {},
    selectionSelectedCount: Int = 0,
) {
    Box(
        modifier = modifier
            .padding(paddingValues)
            .fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text("Library")
    }
}
