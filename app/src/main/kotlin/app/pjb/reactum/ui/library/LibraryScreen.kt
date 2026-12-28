// Cohesive library screen at the function cap: the variant C §4.6 search-pill palette helper is the 12th.
@file:Suppress("TooManyFunctions")

package app.pjb.reactum.ui.library

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pjb.reactum.BuildConfig
import app.pjb.reactum.R
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.db.ImageEntityWithTags
import app.pjb.reactum.data.prefs.AppSettings
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.data.seed.DebugSeeder
import app.pjb.reactum.data.source.LocalLibrarySource
import app.pjb.reactum.keyboardui.ReactumImageLoader
import app.pjb.reactum.ui.components.SkeletonGrid
import app.pjb.reactum.ui.components.TagChipRow
import app.pjb.reactum.ui.ime.ImeHelperStrip
import app.pjb.reactum.ui.ime.isReactumImeDefault
import app.pjb.reactum.ui.ime.isReactumImeEnabled
import app.pjb.reactum.ui.ime.keyboardSettingsIntent
import app.pjb.reactum.ui.ime.openImePicker
import app.pjb.reactum.ui.preview.PreviewDismissLayer
import app.pjb.reactum.ui.preview.PreviewSheet
import app.pjb.reactum.ui.theme.darkOrNull
import coil.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.android.ext.android.getKoin
import org.koin.core.Koin
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

@Composable
private fun SelectionToolbar(
    count: Int,
    onDelete: () -> Unit,
    onExit: () -> Unit,
) {
    val resources = LocalContext.current.resources
    val countText =
        remember(count) {
            resources.getQuantityString(R.plurals.selected_count, count, count)
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = countText,
            style = MaterialTheme.typography.bodyMedium,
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

/**
 * Test-only hook read: in release ([BuildConfig.DEBUG] is a compile-time `false`) the read
 * is eliminated and every hook returns null — production never sees test state and R8
 * shrinks [LibraryScreenHooks] as unreferenced.
 */
internal inline fun <T> debugHook(read: () -> T): T? = if (BuildConfig.DEBUG) read() else null

/** Test hooks: [intentSink] captures launched intents; [imeEnabledOverride] forces the
 * IME-enabled state so banner tests are deterministic (mirrors SettingsScreenHooks);
 * [imeStatusPollTicks] counts live-status poll ticks so tests can assert the poll
 * only spins while the banner is shown. */
internal object LibraryScreenHooks {
    @Volatile
    var intentSink: ((Intent) -> Unit)? = null
    var imeEnabledOverride by mutableStateOf<Boolean?>(null)

    @Volatile
    var imeStatusPollTicks: Int = 0

    /** Settled spec decision 8: forces the "Reactum is the default IME" state so the
     * helper-strip tests are deterministic (mirrors [imeEnabledOverride]). */
    var imeDefaultOverride by mutableStateOf<Boolean?>(null)

    /** Settled tag-manager spec decision 8: captures the IME-helper strip's "Pick another"
     * (the real path calls InputMethodManager.showInputMethodPicker() — a method call, not
     * an Intent — hence a sink instead of reusing [intentSink]). */
    @Volatile
    var imePickerSink: (() -> Unit)? = null
}

/** Settled spec decision 8 state: "Reactum is the default IME", with the debug-only test
 * hook in front of the real system query (null in release → real value always). */
internal fun reactumImeDefault(context: Context): Boolean? =
    debugHook { LibraryScreenHooks.imeDefaultOverride } ?: context.isReactumImeDefault()

/**
 * Library management screen: grid (position ASC, fixed user column count), search, tag
 * filter, Import FAB, empty state.
 */
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod") // Compose surface: cohesive library screen by design
fun LibraryScreen(
    onOpenSettings: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenKeyboardTest: () -> Unit = {},
) {
    val context = LocalContext.current
    val activity = checkNotNull(LocalActivity.current)
    val imeEnabled = liveImeEnabled(context)
    // Search-field focus drives the IME-helper strip (settled spec decision 8).
    var searchFocused by remember { mutableStateOf(false) }
    val koin = activity.getKoin()
    val viewModel: LibraryViewModel =
        viewModel(
            factory =
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        LibraryViewModel(koin.get(), koin.get()) as T
                },
        )
    val state by viewModel.state.collectAsState()
    // Preview drawer chips (keyboard-surface listing): hidden smart tags drop out here
    // while the filter bar below keeps showing them (per-smart-tag visibility spec).
    val previewTags by viewModel.previewTags.collectAsState()
    val editingId by viewModel.editingId.collectAsState()
    val settingsRepository = remember { koin.get<SettingsRepository>() }
    val settings by settingsRepository.settings.collectAsState(initial = AppSettings())
    val previewExpanded = settings.previewExpanded
    val scope = rememberCoroutineScope()
    val expandPreview: () -> Unit = { scope.launch { settingsRepository.setPreviewExpanded(true) } }
    val collapsePreview: () -> Unit = { scope.launch { settingsRepository.setPreviewExpanded(false) } }
    BackHandler(enabled = previewExpanded) { collapsePreview() }
    val pickLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenMultipleDocuments(),
        ) { uris -> viewModel.onPicked(uris) }
    val snackbarHostState = remember { SnackbarHostState() }
    val importResult by viewModel.importResult.collectAsState()
    var pendingDelete by remember { mutableStateOf(false) }
    LaunchedEffect(importResult) {
        val result = importResult ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            activity.getString(R.string.import_result, result.first, result.second),
        )
    }
    if (pendingDelete) {
        // Guide §2: destructive confirmations are real AlertDialogs (TextButton confirm/dismiss).
        val count = state.selectedIds.size
        AlertDialog(
            onDismissRequest = { pendingDelete = false },
            text = {
                Text(
                    context.resources.getQuantityString(R.plurals.delete_confirm_bulk, count, count),
                )
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.semantics { testTag = "confirm-delete" },
                    onClick = {
                        pendingDelete = false
                        viewModel.bulkDelete()
                    },
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    Scaffold(
        // Guide §2 / variant C: the page canvas is surfaceContainer; the top bar matches it
        // (seamless) and surfaceBright surfaces (search pill, cards) lift off the page.
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            TopAppBar(
                // Variant C §4.8: resting bar color = page canvas; emphasized title (§4.7).
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                title = {
                    Text(
                        stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                    )
                },
                actions = {
                    if (BuildConfig.DEBUG) {
                        // Debug-only menu: seed quick-toggle (same flag + seeder path as the
                        // Settings switch; filled icon = seeded, outlined = clear) plus the
                        // real-IME test screen.
                        DebugMenuAction(
                            seeded = settings.seededImages,
                            onToggleSeed = { enabled ->
                                toggleSeedDemo(enabled, context, koin, scope, snackbarHostState)
                            },
                            onOpenKeyboardTest = onOpenKeyboardTest,
                        )
                    }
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
    ) { padding ->
        Box(
            modifier =
                Modifier
                    .padding(padding)
                    .fillMaxSize(),
        ) {
            // Invisible dismiss layer (shared with Settings' preview), composed BELOW the
            // content so interactive controls and scroll gestures win over it: taps that
            // land on nothing interactive fall through to it and collapse the drawer
            // through the committed path (same spring as handle tap). Gated on the
            // COMMITTED state only (not mid-drag): the sheet's own drag must win.
            PreviewDismissLayer(
                active = previewExpanded,
                onDismiss = collapsePreview,
            )
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(bottom = 28.dp),
            ) {
                // Inline first-run prompt: persists while the IME is disabled, gone once
                // enabled. Full-bleed (no horizontal margin); 8.dp vertical keeps the
                // rhythm against the top bar and the search field below.
                if (!imeEnabled) {
                    EnableKeyboardBanner(
                        modifier = Modifier.padding(vertical = 8.dp),
                        onEnableClick = {
                            val intent = keyboardSettingsIntent()
                            val sink = debugHook { LibraryScreenHooks.intentSink }
                            if (sink != null) sink(intent) else context.startActivity(intent)
                        },
                    )
                }
                // Settled tag-manager spec decision 8: Reactum-as-default-IME helper above
                // the focused search field (typing is impossible while Reactum eats keys).
                if (searchFocused && reactumImeDefault(context) == true) {
                    ImeHelperStrip(
                        onPick = {
                            val sink = debugHook { LibraryScreenHooks.imePickerSink }
                            if (sink != null) sink() else context.openImePicker()
                        },
                    )
                }
                SearchField(
                    query = state.query,
                    onQueryChange = viewModel::onSearch,
                    onFocusedChange = { searchFocused = it },
                )
                // Settled spec decision 6: the pencil lives in a FIXED 48dp seat OUTSIDE the
                // scrolling chip row (never clipped); a surfaceContainer gradient fade lets
                // chips slide under it instead of hitting a hard edge.
                // IntrinsicSize.Min: the fade/seat fillMaxHeight children must size to the
                // CHIP row's height — against the Column's remaining-space constraint they
                // would stretch the row over the grid and push cells off-screen.
                Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Box(Modifier.weight(1f)) {
                        TagChipRow(
                            tags = state.tags,
                            activeTag = state.activeTag,
                            onTagSelected = viewModel::onTagSelected,
                        )
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.CenterEnd)
                                    .fillMaxHeight()
                                    // Fade width = the seat's 48dp so the gradient ends
                                    // exactly where the opaque seat begins (no seam).
                                    .width(TAG_FADE_WIDTH_DP.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color.Transparent, MaterialTheme.colorScheme.surfaceContainer),
                                        ),
                                    ),
                        )
                    }
                    Box(
                        modifier =
                            Modifier
                                .width(TAG_SEAT_WIDTH_DP.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.surfaceContainer),
                        contentAlignment = Alignment.Center,
                    ) {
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
                }
                if (state.multiSelect) {
                    SelectionToolbar(
                        count = state.selectedIds.size,
                        onDelete = { pendingDelete = true },
                        onExit = viewModel::exitMultiSelect,
                    )
                }
                if (state.loading && state.images.isEmpty()) {
                    SkeletonGrid()
                } else if (!state.images.isEmpty()) {
                    LibraryGrid(
                        images = state.images,
                        selectedIds = state.selectedIds,
                        columns = settings.gridColumns,
                        onImageTap = viewModel::onImageTap,
                        onImageLongPress = viewModel::onImageLongPress,
                        onReorder = viewModel::onReordered,
                    )
                }
            }
            // Empty state is a full-area overlay OUTSIDE the content column: centered there it
            // would sit in the space left under the banner/search/tag rows (center below screen
            // center → visual drift toward the bottom). Filling the whole content Box centers
            // the hero on the screen itself. Composed before the dismiss layer/sheet so
            // the preview strip stays on top and tappable.
            if (!state.loading && state.images.isEmpty()) {
                EmptyState()
            }
            // Import FAB lives in the content Box instead of the Scaffold floatingActionButton
            // slot: the Scaffold composes its FAB slot OVER the content, which left the FAB
            // floating on top of the drawer's opaque panel. Composed BEFORE the dismiss layer
            // and PreviewSheet so those draw over it — the FAB is covered while the drawer
            // rises and re-emerges as the panel slides down, with no state-flip popping.
            // Anchored bottom-end with the same 16.dp edge spacing Material3's Scaffold gives
            // its FAB slot (FabSpacing); the content Box already applies the Scaffold padding,
            // so the system nav-bar inset is preserved exactly as the slot had it.
            ExtendedFloatingActionButton(
                onClick = {
                    if (debugHook { LibraryScreenHooks.intentSink } != null) {
                        launchPickImages(context)
                    } else {
                        pickLauncher.launch(arrayOf(IMAGE_MIME))
                    }
                },
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(FAB_EDGE_SPACING),
                // Variant C §2: the import action is an accent element — primary fill with
                // onPrimary icon/label instead of the default tonal container.
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(stringResource(R.string.import_action))
            }
            // Preview drawer: drag-driven continuous progress between the collapsed bar and
            // the expanded panel (guide §3: MotionScheme.standard, no overshoot).
            PreviewSheet(
                source = viewModel.previewSource,
                // Preview chips are name-based (KeyboardPanel contract); smart names included —
                // smart tags are filterable in the keyboard preview like manual tags (decision 7).
                // Keyboard-surface listing: smart tags hidden from the keyboard are absent
                // (settled spec 2026-12-27) — the filter bar above is unaffected.
                tags = previewTags,
                gridColumns = settings.gridColumns,
                // Keyboard-size step seam (2026-12-27 decision): preview drawer height
                // derives from the same geometry the IME uses, at the user's step.
                keyboardHeightStep = settings.keyboardHeightStep,
                // ThemeMode seam (mvp-report gap 4): preview honors the user's
                // theme setting like the IME does; SYSTEM stays with the system.
                darkTheme = settings.theme.darkOrNull(isSystemInDarkTheme()),
                // Wallpaper colors seam: preview honors the Material You opt-in
                // like the IME does; OFF = Reactum brand palette.
                wallpaperColors = settings.wallpaperColors,
                expanded = previewExpanded,
                onExpandedChange = { expanded -> if (expanded) expandPreview() else collapsePreview() },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    editingId?.let { id ->
        val row = state.images.find { it.image.id == id }
        if (row != null) {
            ImageEditorSheet(
                mode = ImageEditorMode.INFO,
                previewUri = LocalLibrarySource.fileUri(row.image.id),
                initialName = row.image.name,
                existingTags = state.tags,
                initialTags = row.tags.toSet(),
                onConfirm = { name, tags ->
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

/** Debug-only developer menu for the library top bar (BuildConfig-gated so release builds
 * never compose it): the sparkle anchor opens a dropdown holding the quick seed toggle
 * (same flag + seeder path as the Settings "Seed demo images" switch — state conveyed by
 * icon shape, filled = seeded, outlined = clear, never color alone, guide §5) and the
 * real-IME test screen. */
@Composable
private fun DebugMenuAction(
    seeded: Boolean,
    onToggleSeed: (Boolean) -> Unit,
    onOpenKeyboardTest: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { menuOpen = true },
            modifier = Modifier.semantics { testTag = "seed-demo-quick" },
        ) {
            Icon(
                imageVector = if (seeded) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome,
                contentDescription = stringResource(R.string.developer_options),
            )
        }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
        ) {
            DropdownMenuItem(
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.seed_demo))
                        Text(
                            text = stringResource(R.string.seed_demo_supporting),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                leadingIcon = {
                    Icon(
                        imageVector =
                            if (seeded) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                    )
                },
                onClick = {
                    menuOpen = false
                    onToggleSeed(!seeded)
                },
                modifier = Modifier.semantics { testTag = "debug-menu-seed" },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.keyboard_test_title)) },
                onClick = {
                    menuOpen = false
                    onOpenKeyboardTest()
                },
                modifier = Modifier.semantics { testTag = "debug-menu-keyboard-test" },
            )
        }
    }
}

/** Same seed/remove path as the Settings switch: persist the flag, run [DebugSeeder]
 * (seed → import demo images+tags; clear → remove exactly them), report the count through
 * the snackbar (guide §7). */
private fun toggleSeedDemo(
    enabled: Boolean,
    context: Context,
    koin: Koin,
    scope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
) {
    scope.launch {
        val settingsRepository = koin.get<SettingsRepository>()
        settingsRepository.setSeededImages(enabled)
        val repository = koin.get<LibraryRepository>()
        val count =
            if (enabled) {
                DebugSeeder.seed(context, repository)
            } else {
                DebugSeeder.remove(context, repository)
            }
        snackbarHostState.showSnackbar(
            context.getString(
                if (enabled) R.string.seed_demo_result else R.string.seed_demo_removed,
                count,
            ),
        )
    }
}

/**
 * Library search — variant C §4.6: a filled `surfaceBright` pill (CircleShape) with a
 * placeholder + leading search icon instead of a floating label. Rest shows no outline or
 * underline; focus adds a 2dp `primary` ring around the pill (the only focus signal besides
 * the caret). The component's own container and indicator stay transparent so the
 * parent-drawn fill + ring are the only visible surface treatment. The `search-field` test
 * tag, `clear_search` description, 300ms debounce, and single-line behavior are unchanged.
 */
@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onFocusedChange: (Boolean) -> Unit = {},
) {
    var text by rememberSaveable { mutableStateOf(query) }
    LaunchedEffect(text) {
        delay(SEARCH_DEBOUNCE_MS)
        onQueryChange(text)
    }
    val searchHint = stringResource(R.string.search_hint)
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    // Settled spec decision 8: focus drives the IME-helper strip above the field.
    LaunchedEffect(focused) { onFocusedChange(focused) }
    TextField(
        value = text,
        onValueChange = { text = it },
        modifier =
            Modifier
                .fillMaxWidth()
                // Tightened app-bar → search rhythm (user report: too much padding above
                // the search bar): 24dp → 8dp, matching the grid's 8dp content padding.
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
                // Fill first, then the focus ring: draw order puts the ring over the fill
                // (the transparent TextField container draws over both), so the 2dp border
                // stays visible at the pill edge. Transparent when unfocused = no outline
                // at rest (§4.6).
                .background(MaterialTheme.colorScheme.surfaceBright, CircleShape)
                .border(
                    width = 2.dp,
                    color = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = CircleShape,
                ).semantics {
                    testTag = "search-field"
                    // Persistent accessible name for TalkBack once the field is filled
                    // (the placeholder alone is not announced as the field name, §6).
                    contentDescription = searchHint
                },
        shape = CircleShape,
        placeholder = { Text(searchHint) },
        leadingIcon = {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingIcon = {
            if (text.isNotEmpty()) {
                IconButton(onClick = { text = "" }) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.clear_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        interactionSource = interactionSource,
        singleLine = true,
        colors = searchFieldColors(),
    )
}

/** Variant C §4.6 search-pill palette: the component's container and indicator stay
 * transparent (the parent modifier chain draws the surfaceBright fill and the 2dp focus
 * ring), entered text is onSurface, placeholder/icons onSurfaceVariant. */
@Composable
private fun searchFieldColors(): TextFieldColors =
    TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        // No underline at rest or on focus (§4.6): the focus ring replaces it.
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
    )

@Composable
@Suppress("LongMethod") // Compose grid: single scrollable surface
private fun LibraryGrid(
    images: List<ImageEntityWithTags>,
    selectedIds: Set<Long>,
    columns: Int,
    onImageTap: (Long) -> Unit,
    onImageLongPress: (Long) -> Unit,
    onReorder: (Int, Int) -> Unit,
) {
    val gridState = rememberLazyGridState()
    val reorderState =
        rememberReorderableLazyGridState(gridState) { from, to ->
            onReorder(from.index, to.index)
        }
    LazyVerticalGrid(
        // Fixed user column count (feature A) — the same value the IME grid renders.
        columns = GridCells.Fixed(columns),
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
                        imageLoader = ReactumImageLoader.get(LocalContext.current),
                        // Crop, not Coil's Fit default: Fit letterboxes non-square images
                        // inside the square tile, leaving their corners away from the clip's
                        // rounded corners. Crop fills the tile so every image is clipped
                        // consistently — same scale as the IME grid.
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(2.dp)
                                // Feature B: rounded image corners, same token as the IME grid.
                                .clip(MaterialTheme.shapes.small)
                                .combinedClickable(
                                    onClick = { onImageTap(row.image.id) },
                                    onLongClick = { onImageLongPress(row.image.id) },
                                ).semantics {
                                    testTag = "image-cell"
                                    contentDescription = row.image.name
                                },
                    )
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(20.dp)
                                .draggableHandle()
                                .semantics { testTag = "drag-handle" },
                    )
                    // Animated cells carry a "GIF" marker bottom-right (library screen only).
                    // Semantics-only node: no pointer input, so tile taps pass through to the
                    // image beneath; clearAndSetSemantics keeps ONE announced node ("GIF")
                    // instead of a duplicate text node.
                    if (row.image.isAnimated) {
                        val gifLabel = stringResource(R.string.gif_badge)
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .background(
                                        MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f),
                                        MaterialTheme.shapes.extraSmall,
                                    ).clearAndSetSemantics {
                                        testTag = "gif-badge"
                                        contentDescription = gifLabel
                                    },
                        ) {
                            Text(
                                text = gifLabel,
                                style = MaterialTheme.typography.labelSmall,
                                // White-on-scrim: this material3 version has no onScrim token;
                                // a scrim pill reads as an overlay, so fixed light text is the
                                // theme-stable choice.
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }
                    // Guide §5: selection carries a non-color signal — a check badge per cell.
                    if (row.image.id in selectedIds) {
                        val selectedLabel = stringResource(R.string.cell_selected)
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                                    .semantics {
                                        testTag = "cell-selected"
                                        contentDescription = selectedLabel
                                    },
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier =
                                    Modifier
                                        .padding(4.dp)
                                        .size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

// Enable/disable lives solely in the inline banner (guide §7 persistent state): the empty
// state carries only the hero, so "Enable Reactum" is never rendered twice. Importing is
// offered solely by the persistent Import FAB (user decision 2026-12-27).
@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.empty_library_hero),
            style = MaterialTheme.typography.headlineMedium,
        )
    }
}

internal const val SEARCH_DEBOUNCE_MS = 300L

// Settled tag-manager spec decision 6: the manage-tags pencil sits in a fixed seat OUTSIDE
// the scrolling chip row. 48dp = M3 minimum interactive component size (guide §8); the
// gradient fade matches the seat width so it ends exactly where the opaque seat begins.
internal const val TAG_SEAT_WIDTH_DP = 48
internal const val TAG_FADE_WIDTH_DP = 48

/** Cadence of the live IME-status poll behind the enable-keyboard banner. */
internal const val IME_STATUS_POLL_INTERVAL_MS = 500L

private fun readImeStatus(context: Context): Boolean =
    debugHook { LibraryScreenHooks.imeEnabledOverride } ?: context.isReactumImeEnabled()

/**
 * Live IME status for the enable-keyboard banner. Enabling an IME is a privileged system
 * action with no observable signal back into the app, so while the banner is shown the
 * status source is polled (the override hook wins when set, for deterministic tests).
 * The poll stops as soon as the status flips to enabled — a hidden banner never spins it.
 */
@Composable
private fun liveImeEnabled(context: Context): Boolean {
    val override = debugHook { LibraryScreenHooks.imeEnabledOverride }
    var enabled by remember(override) { mutableStateOf(override ?: context.isReactumImeEnabled()) }
    LaunchedEffect(enabled) {
        if (enabled) return@LaunchedEffect
        while (true) {
            delay(IME_STATUS_POLL_INTERVAL_MS)
            debugHook { LibraryScreenHooks.imeStatusPollTicks++ }
            if (readImeStatus(context)) {
                enabled = true
                break
            }
        }
    }
    return enabled
}

/** Edge spacing of the Import FAB inside the content Box — matches Material3 Scaffold's
 * FAB slot spacing (FabSpacing = 16.dp) so the FAB keeps its exact former anchor. */
private val FAB_EDGE_SPACING = 16.dp

private const val IMAGE_MIME = "image/*"

private fun launchPickImages(context: android.content.Context) {
    // ACTION_PICK_IMAGES needs API 33+ (minSdk is 31) — older devices fall back to the document picker.
    val intent =
        if (Build.VERSION.SDK_INT >= 33) {
            Intent(MediaStore.ACTION_PICK_IMAGES).apply {
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(IMAGE_MIME))
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
        } else {
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                setType(IMAGE_MIME)
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
        }
    val sink = debugHook { LibraryScreenHooks.intentSink }
    if (sink != null) sink(intent) else context.startActivity(intent)
}
