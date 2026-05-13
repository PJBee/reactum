package app.pjb.reactum.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pjb.reactum.R
import app.pjb.reactum.appPrefs
import app.pjb.reactum.database
import app.pjb.reactum.imageRepository
import app.pjb.reactum.lib.compose.grid.ImageGridList
import app.pjb.reactum.lib.compose.icons.ViewModeToggleIcon
import app.pjb.reactum.lib.compose.selection.SelectionState
import app.pjb.reactum.lib.compose.tags.TagChipRow
import app.pjb.reactum.lib.data.entity.Tag
import app.pjb.reactum.lib.data.prefs.ViewMode
import app.pjb.reactum.reactumApp
import app.pjb.reactum.ui.library.LibraryViewModel
import app.pjb.reactum.ui.tags.TagViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("DEPRECATION")
@Composable
fun MainScreen(
    onNavigateToImport: (uris: List<String>) -> Unit,
    onNavigateToImageDetail: (imageId: Long) -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val tabs = listOf(
        MainScreenTab(stringResource(R.string.tab_library), Icons.Default.Home),
        MainScreenTab(stringResource(R.string.tab_tags), Icons.Default.Label),
        MainScreenTab(stringResource(R.string.tab_settings), null),
    )

    BackHandler {
        if (selectedTab != 0) {
            selectedTab = 0
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                actions = {
                    if (selectedTab == 0) {
                        val context = LocalContext.current
                        val reactumApp = context.reactumApp
                        val prefs = reactumApp.appPrefs
                        val vm: LibraryViewModel = viewModel {
                            LibraryViewModel(reactumApp.imageRepository, prefs)
                        }
                        val viewMode by vm.viewMode.collectAsStateWithLifecycle()
                        val selectionState by vm.selection.collectAsStateWithLifecycle()

                        ViewModeToggleIcon(
                            viewMode = viewMode,
                            onToggle = vm::setViewMode,
                        )

                        var showOverflowMenu by remember { mutableStateOf(false) }
                        var showDeleteConfirm by remember { mutableStateOf(false) }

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
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ) {
                tabs.forEachIndexed { index, tab ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(tab.label) },
                        icon = tab.icon?.let { { Icon(it, contentDescription = tab.label) } },
                    )
                }
            }
        },
        floatingActionButton = {
            if (selectedTab == 1) {
                val context = LocalContext.current
                val reactumApp = context.reactumApp
                val repository = reactumApp.imageRepository
                val vm: TagViewModel = viewModel { TagViewModel(repository) }

                var showCreateDialog by remember { mutableStateOf(false) }
                var newTagName by remember { mutableStateOf("") }

                if (showCreateDialog) {
                    AlertDialog(
                        onDismissRequest = { showCreateDialog = false },
                        title = { Text("Create tag") },
                        text = {
                            OutlinedTextField(
                                value = newTagName,
                                onValueChange = { newTagName = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Tag name") },
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                if (newTagName.isNotBlank()) {
                                    val name = newTagName
                                    kotlinx.coroutines.MainScope().launch {
                                        vm.create(name)
                                    }
                                    showCreateDialog = false
                                    newTagName = ""
                                }
                            }) {
                                Text("Create")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                showCreateDialog = false
                                newTagName = ""
                            }) {
                                Text("Cancel")
                            }
                        },
                    )
                }

                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add tag",
                    )
                }
            }
        },
    ) { paddingValues ->
        when (selectedTab) {
            0 -> {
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

                Column(
                    modifier = Modifier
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
                            viewMode = currentViewMode,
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
            }
            1 -> {
                val context = LocalContext.current
                val reactumApp = context.reactumApp
                val repository = reactumApp.imageRepository
                val database = reactumApp.database
                val vm: TagViewModel = viewModel { TagViewModel(repository) }
                val scope = rememberCoroutineScope()

                val tags by vm.tags.collectAsStateWithLifecycle()

                var showRenameDialog by remember { mutableStateOf(false) }
                var showDeleteConfirm by remember { mutableStateOf(false) }
                var editingTag by remember { mutableStateOf<Tag?>(null) }
                var newTagName by remember { mutableStateOf("") }

                Box(
                    modifier = Modifier
                        .padding(paddingValues)
                        .fillMaxSize(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (tags.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("No tags yet")
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(tags, key = { it.id }) { tag ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                            .clickable {
                                                editingTag = tag
                                                newTagName = tag.name
                                                showRenameDialog = true
                                            }
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = tag.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(onClick = {
                                            editingTag = tag
                                            showDeleteConfirm = true
                                        }) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete tag",
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showRenameDialog && editingTag != null) {
                    AlertDialog(
                        onDismissRequest = { showRenameDialog = false },
                        title = { Text("Rename tag") },
                        text = {
                            OutlinedTextField(
                                value = newTagName,
                                onValueChange = { newTagName = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Tag name") },
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                editingTag?.let { tag ->
                                    val id = tag.id
                                    val name = newTagName
                                    scope.launch {
                                        database.tagDao().update(tag.copy(name = name))
                                    }
                                }
                                showRenameDialog = false
                                newTagName = ""
                                editingTag = null
                            }) {
                                Text("Rename")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                showRenameDialog = false
                                newTagName = ""
                                editingTag = null
                            }) {
                                Text("Cancel")
                            }
                        },
                    )
                }

                if (showDeleteConfirm && editingTag != null) {
                    AlertDialog(
                        onDismissRequest = { showDeleteConfirm = false },
                        title = { Text("Delete tag") },
                        text = { Text("Are you sure you want to delete \"${editingTag?.name}\"?") },
                        confirmButton = {
                            TextButton(onClick = {
                                editingTag?.let { tag ->
                                    val id = tag.id
                                    scope.launch {
                                        repository.deleteTag(id)
                                    }
                                }
                                showDeleteConfirm = false
                                editingTag = null
                            }) {
                                Text("Delete")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                showDeleteConfirm = false
                                editingTag = null
                            }) {
                                Text("Cancel")
                            }
                        },
                    )
                }
            }
            2 -> {
                SettingsScreen(
                    modifier = Modifier.padding(paddingValues),
                )
            }
        }
    }
}

data class MainScreenTab(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector?,
)
