package app.pjb.reactum.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.PaddingValues
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pjb.reactum.lib.compose.grid.ImageGridList
import app.pjb.reactum.lib.compose.icons.ViewModeToggleIcon
import app.pjb.reactum.lib.compose.selection.SelectionState
import app.pjb.reactum.lib.compose.tags.TagChipRow
import app.pjb.reactum.lib.data.prefs.ViewMode
import app.pjb.reactum.reactumApp
import app.pjb.reactum.ui.library.LibraryViewModel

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
    viewMode: ViewMode? = null,
    onToggleViewMode: () -> Unit = {},
    selectionSelectedCount: Int = 0,
) {
    val context = LocalContext.current
    val reactumApp = context.reactumApp
    val repository = reactumApp.imageRepository
    val prefs = reactumApp.appPrefs
    val vm: LibraryViewModel = viewModel {
        LibraryViewModel(repository, prefs)
    }

    val images by vm.images.collectAsStateWithLifecycle()
    val tags by vm.tags.collectAsStateWithLifecycle()
    val currentViewMode by vm.viewMode.collectAsStateWithLifecycle()
    val selectedTagIds by vm.selectedTagIds.collectAsStateWithLifecycle()
    val selectionState by vm.selection.collectAsStateWithLifecycle()

    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .padding(paddingValues)
            .fillMaxSize(),
    ) {
        if (tags.isNotEmpty()) {
            TagChipRow(
                tags = tags,
                selectedIds = selectedTagIds,
                multiSelect = true,
                onSelectionChanged = { vm.setSelectedTags(it) },
                onLongPressChip = {},
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }

        if (images.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No images yet",
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
        } else {
            ImageGridList(
                images = images,
                viewMode = viewMode ?: currentViewMode,
                onReorder = vm::reorder,
                selection = if (selectionState.selectedIds.isNotEmpty()) selectionState else null,
                onImageClick = { imageWithTags ->
                    if (selectionState.selectedIds.isNotEmpty()) {
                        vm.selection.value?.onToggle?.invoke(imageWithTags.image.id)
                    } else {
                        onNavigateToImageDetail(imageWithTags.image.id)
                    }
                },
                onImageLongClick = { imageWithTags ->
                    vm.selection.value?.onToggle?.invoke(imageWithTags.image.id)
                },
                tagsForImage = { imageId ->
                    images.find { it.image.id == imageId }?.tags ?: emptyList()
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete images") },
            text = { Text("Are you sure you want to delete ${selectionState.selectedIds.size} selected images?") },
            confirmButton = {
                TextButton(onClick = {
                    vm.bulkDelete(selectionState.selectedIds)
                    showDeleteConfirm = false
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}
