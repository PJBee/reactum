package app.reactum.ui.library

import android.content.Intent
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.reactum.R
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import app.reactum.data.source.LocalLibrarySource
import app.reactum.data.db.ImageEntityWithTags
import app.reactum.pickerui.TagChipRow
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.android.ext.android.getKoin

@Composable
private fun SelectionToolbar(count: Int, onDelete: () -> Unit, onExit: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Text(
            text = "$count selected",
            modifier = Modifier.semantics { testTag = "selection-count" },
        )
        Row {
            IconButton(onClick = onExit) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.selection_exit))
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.semantics { testTag = "bulk-delete" },
            ) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.selection_delete))
            }
        }
    }
}

/** Test hook: captures launched intents instead of starting activities (set by instrumentation tests). */
object LibraryScreenHooks {
    @Volatile
    var intentSink: ((Intent) -> Unit)? = null
}

/** Library management screen: grid (position ASC), search, tag filter, Import FAB, empty state. */
@Composable
fun LibraryScreen(onOpenSettings: () -> Unit, onOpenTags: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = checkNotNull(androidx.activity.compose.LocalActivity.current)
    val koin = activity.getKoin()
    val viewModel: LibraryViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
                LibraryViewModel(koin.get(), koin.get()) as T
        },
    )
    val state by viewModel.state.collectAsState()
    val editingId by viewModel.editingId.collectAsState()
    val settingsRepository = remember { activity.getKoin().get<app.reactum.data.prefs.SettingsRepository>() }
    val settings by settingsRepository.settings.collectAsState(initial = app.reactum.data.prefs.AppSettings())
    val previewExpanded = settings.previewExpanded
    val expandPreview: () -> Unit = {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
            settingsRepository.setPreviewExpanded(true)
        }
        Unit
    }
    val collapsePreview: () -> Unit = {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
            settingsRepository.setPreviewExpanded(false)
        }
        Unit
    }
    androidx.activity.compose.BackHandler(enabled = previewExpanded) { collapsePreview() }
    val pickLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris -> viewModel.onPicked(uris) }
    val snackbarHostState = remember { SnackbarHostState() }
    val importResult by viewModel.importResult.collectAsState()
    var pendingDelete by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(importResult) {
        val result = importResult ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            activity.getString(R.string.import_result, result.first, result.second),
        )
    }
    if (pendingDelete) {
        // In-hierarchy scrim: dialog windows are invisible to compose test rules,
        // and this keeps the confirm deterministic (critique pass F1).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.4f))
                .clickable(interactionSource = null, indication = null) {},
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) {
            Surface(
                tonalElevation = 2.dp,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.padding(24.dp),
            ) {
                Column(
                    Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        androidx.compose.ui.platform.LocalContext.current.resources
                            .getQuantityString(
                                R.plurals.delete_confirm_bulk,
                                state.selectedIds.size,
                                state.selectedIds.size,
                            ),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { pendingDelete = false }) {
                            Text(stringResource(android.R.string.cancel))
                        }
                        TextButton(
                            modifier = Modifier.semantics { testTag = "confirm-delete" },
                            onClick = {
                                pendingDelete = false
                                viewModel.bulkDelete()
                            },
                        ) { Text(stringResource(R.string.action_delete)) }
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.action_settings),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (LibraryScreenHooks.intentSink != null) {
                        launchPickImages(context)
                    } else {
                        pickLauncher.launch(arrayOf("image/*"))
                    }
                },
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(stringResource(R.string.import_fab))
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
        Column(
            // Scaffold innerPadding omits the status-bar inset on this Compose build;
            // add it explicitly so the first row clears the app bar.
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 28.dp),
        ) {
            SearchField(
                query = state.query,
                onQueryChange = viewModel::onSearch,
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.weight(1f)) {
                    TagChipRow(
                        tags = state.tags,
                        activeTag = state.activeTag,
                        onTagSelected = viewModel::onTagSelected,
                    )
                }
                IconButton(
                    onClick = onOpenTags,
                    modifier = Modifier.semantics { testTag = "manage-tags" },
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.manage_tags),
                    )
                }
            }
            if (state.multiSelect) {
                SelectionToolbar(
                    count = state.selectedIds.size,
                    onDelete = { pendingDelete = true },
                    onExit = viewModel::exitMultiSelect,
                )
            }
            if (state.loading && state.images.isEmpty()) {
                app.reactum.pickerui.SkeletonGrid()
            } else if (state.images.isEmpty()) {
                EmptyState(onImport = { launchPickImages(context) })
            } else {
                LibraryGrid(
                    images = state.images,
                    onImageTap = viewModel::onImageTap,
                    onImageLongPress = viewModel::onImageLongPress,
                    onReorder = viewModel::onReordered,
                )
            }
        }
            if (previewExpanded) {
                app.reactum.ui.preview.PreviewPanel(
                    source = viewModel.previewSource,
                    tags = state.tags,
                    onCollapse = collapsePreview,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter),
                )
            }
            app.reactum.ui.preview.HandleBar(
                onExpand = expandPreview,
                modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter),
            )
        }
    }

    editingId?.let { id ->
        val row = state.images.find { it.image.id == id }
        if (row != null) {
            EditSheet(
                image = row,
                allTags = state.tags,
                onSave = { name, tags ->
                    viewModel.saveEdit(id, name, tags)
                    viewModel.clearEditing()
                },
                onDelete = {
                    viewModel.deleteImage(id)
                    viewModel.clearEditing()
                },
                onDismiss = viewModel::clearEditing,
            )
        } else {
            // image deleted while sheet open
            viewModel.clearEditing()
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(query) }
    LaunchedEffect(text) {
        delay(SEARCH_DEBOUNCE_MS)
        onQueryChange(text)
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp)
            .semantics { testTag = "search-field" },
        label = { Text(stringResource(R.string.search_hint)) },
        singleLine = true,
        trailingIcon = {
            if (text.isNotEmpty()) {
                IconButton(onClick = { text = "" }) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.clear_search),
                    )
                }
            }
        },
    )
}

@Composable
private fun LibraryGrid(
    images: List<ImageEntityWithTags>,
    onImageTap: (Long) -> Unit,
    onImageLongPress: (Long) -> Unit,
    onReorder: (Int, Int) -> Unit,
) {
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val reorderState = rememberReorderableLazyGridState(gridState) { from, to ->
        onReorder(from.index, to.index)
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 96.dp),
        contentPadding = PaddingValues(8.dp),
        state = gridState,
        modifier = Modifier.fillMaxWidth(),
    ) {
        itemsIndexed(images, key = { _, row -> row.image.id }) { _, row ->
            ReorderableItem(reorderState, row.image.id) {
                // Outer Box carries NO semantics: a clickable/semantics node here would merge
                // descendant semantics, swallowing the handle's testTag. Clickable + cell
                // semantics live on the image; the handle is a sibling node.
                Box(modifier = Modifier.aspectRatio(1f)) {
                    AsyncImage(
                        model = LocalLibrarySource.fileUri(row.image.id),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(2.dp)
                            .combinedClickable(
                                onClick = { onImageTap(row.image.id) },
                                onLongClick = { onImageLongPress(row.image.id) },
                            )
                            .semantics {
                                testTag = "image-cell"
                                contentDescription = row.image.name
                            },
                    )
                    Box(
                        modifier = Modifier
                            .align(androidx.compose.ui.Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(20.dp)
                            .draggableHandle()
                            .semantics { testTag = "drag-handle" },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyState(onImport: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
    ) {
        Button(
            onClick = {
                val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
                val sink = LibraryScreenHooks.intentSink
                if (sink != null) sink(intent) else context.startActivity(intent)
            },
        ) {
            Text(stringResource(R.string.enable_keyboard))
        }
        Button(
            onClick = onImport,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Text(stringResource(R.string.import_images))
        }
    }
}

internal const val SEARCH_DEBOUNCE_MS = 300L

private fun launchPickImages(context: android.content.Context) {
    // ACTION_PICK_IMAGES needs API 33+ (minSdk is 31) — older devices fall back to the document picker.
    val intent = if (Build.VERSION.SDK_INT >= 33) {
        Intent(MediaStore.ACTION_PICK_IMAGES).apply {
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*"))
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
    } else {
        Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            setType("image/*")
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
    }
    val sink = LibraryScreenHooks.intentSink
    if (sink != null) sink(intent) else context.startActivity(intent)
}