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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pjb.reactum.lib.compose.grid.ImageGridList
import app.pjb.reactum.lib.compose.icons.ViewModeToggleIcon
import app.pjb.reactum.lib.compose.selection.SelectionState
import app.pjb.reactum.lib.compose.tags.TagChipRow
import app.pjb.reactum.lib.data.prefs.ViewMode
import app.pjb.reactum.reactumApp
import app.pjb.reactum.ui.library.LibraryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    modifier: Modifier = Modifier,
    onNavigateToTags: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToImport: (uris: List<String>) -> Unit,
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
    val viewMode by vm.viewMode.collectAsStateWithLifecycle()
    val selectedTagIds by vm.selectedTagIds.collectAsStateWithLifecycle()
    val selectionState by vm.selection.collectAsStateWithLifecycle()

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Reactum") },
                actions = {
                    ViewModeToggleIcon(
                        viewMode = viewMode,
                        onToggle = vm::setViewMode,
                    )

                    IconButton(onClick = { showOverflowMenu = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More options",
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Tag manager") },
                            onClick = {
                                onNavigateToTags()
                                showOverflowMenu = false
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Settings") },
                            onClick = {
                                onNavigateToSettings()
                                showOverflowMenu = false
                            },
                        )
                        if (selectionState.selectedIds.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Delete selected (${selectionState.selectedIds.size})") },
                                onClick = {
                                    showDeleteConfirm = true
                                    showOverflowMenu = false
                                },
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onNavigateToImport(emptyList()) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add images",
                )
            }
        },
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues)) {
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
                    viewMode = viewMode,
                    onReorder = vm::reorder,
                    selection = if (selectionState.selectedIds.isNotEmpty()) selectionState else null,
                    onImageClick = { imageWithTags ->
                        if (selectionState.selectedIds.isNotEmpty()) {
                            vm.selection.value?.onToggle?.invoke(imageWithTags.image.id)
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
