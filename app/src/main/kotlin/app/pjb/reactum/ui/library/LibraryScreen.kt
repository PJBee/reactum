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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalOffer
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pjb.reactum.BuildConfig
import app.pjb.reactum.R
import app.pjb.reactum.data.ImportFailureKind
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.db.ImageEntityWithTags
import app.pjb.reactum.data.prefs.AppSettings
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.data.seed.DebugSeeder
import app.pjb.reactum.data.source.LocalLibrarySource
import app.pjb.reactum.keyboardui.ReactumImageLoader
import app.pjb.reactum.ui.components.LibraryLoadingIndicator
import app.pjb.reactum.ui.components.TagChipRow
import app.pjb.reactum.ui.components.animatedItemPlacement
import app.pjb.reactum.ui.ime.isReactumImeEnabled
import app.pjb.reactum.ui.ime.keyboardSettingsIntent
import app.pjb.reactum.ui.preview.PreviewDismissLayer
import app.pjb.reactum.ui.preview.PreviewSheet
import app.pjb.reactum.ui.theme.darkOrNull
import coil3.compose.AsyncImage
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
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
    // Collapsed search: the resting 64dp TopAppBar swaps in place for AppBarWithSearch.
    var searchActive by rememberSaveable { mutableStateOf(false) }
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
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Preview drawer chips (keyboard-surface listing): hidden smart tags drop out here
    // while the filter bar below keeps showing them (per-smart-tag visibility spec).
    val previewTags by viewModel.previewTags.collectAsStateWithLifecycle()
    val editingId by viewModel.editingId.collectAsStateWithLifecycle()
    val settingsRepository = remember { koin.get<SettingsRepository>() }
    val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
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
    var pendingDelete by remember { mutableStateOf(false) }
    // One-shot events (Channel): each import result/failure shows exactly once — no
    // dropped repeat while a snackbar is up, no replay when the screen returns. A single
    // successful image is silent; summaries and failures keep their snackbar.
    LaunchedEffect(Unit) {
        viewModel
            .importFeedback
            .filter { event -> event !is ImportEvent.Imported || !event.isSilentSingleImport }
            .collect { event ->
                val message =
                    when (event) {
                        is ImportEvent.Imported ->
                            when (event.storageFailure) {
                                ImportFailureKind.StorageFull -> activity.getString(R.string.import_storage_full)
                                ImportFailureKind.StorageIo -> activity.getString(R.string.import_storage_io)
                                else ->
                                    activity.getString(
                                        R.string.import_result,
                                        event.imported,
                                        event.duplicates,
                                        event.failed,
                                    )
                            }
                        ImportEvent.Failed -> activity.getString(R.string.import_failed)
                    }
                snackbarHostState.showSnackbar(message)
            }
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

    // Library chrome glass (TODO post-0.5 #4): one haze state feeds the header bar and
    // the selection toolbar; the content column below is the captured source.
    val hazeState = rememberHazeState()
    val glassStyle = rememberLibraryGlassStyle()
    // Chrome column height in px, measured per frame (folds animate it); converted to
    // Dp below for the grid's top contentPadding.
    var chromeHeightPx by remember { mutableIntStateOf(0) }
    val chromeHeight = with(LocalDensity.current) { chromeHeightPx.toDp() }

    Scaffold(
        // Guide §2 / variant C: the page canvas is surfaceContainer and surfaceBright
        // surfaces (search pill, cards) lift off the page. Library-only glass exception
        // (owner-approved 2027-01-01, TODO post-0.5 #4): the top bar is translucent Haze
        // glass over the page instead of the seamless solid; the lift-off roles hold.
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            LibraryHeaderBar(
                searchActive = searchActive,
                query = state.query,
                onToggleSearch = {
                    searchActive = !searchActive
                    // Close must not leave an invisibly filtered list behind.
                    if (!searchActive) viewModel.onSearch("")
                },
                onQueryChange = viewModel::onSearch,
                modifier = Modifier.hazeBlur(HazeInput.Sources(hazeState), glassStyle),
            ) {
                // Manage tags as a plain top-bar action (owner pick 2027-01-02, option A):
                // stock icon button in the same cluster style as settings — no circular/
                // tonal container, no floating object over the chip row.
                IconButton(
                    onClick = onOpenTags,
                    modifier = Modifier.semantics { testTag = "manage-tags" },
                ) {
                    Icon(
                        // Stock tag glyph (price-tag silhouette): the action manages tags,
                        // so the icon should name the domain.
                        imageVector = Icons.Filled.LocalOffer,
                        contentDescription = stringResource(R.string.manage_tags),
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.semantics { testTag = "settings" },
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.action_settings),
                    )
                }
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
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        // Full-bleed content Box: the grid viewport extends behind the header AND to the
        // physical screen bottom (TODO post-0.5 #4). Owner bug 2027-01-02: padding the
        // Box with the Scaffold bottom inset stopped the scroll viewport at the nav-bar
        // top, so the scroll end left a dead canvas band behind the transparent nav bar
        // (48dp with 3-button nav, 24dp with gestures). The nav-bar seat is now applied
        // only where controls must clear the nav bar: the grid's bottom contentPadding,
        // the FAB, and the preview sheet. Resting geometry is unchanged: the chrome
        // column is padded below the header and the grid's top contentPadding reserves
        // exactly the chrome height, so the first row sits where it did before.
        val navBarBottomInset = padding.calculateBottomPadding()
        Box(
            modifier = Modifier.fillMaxSize(),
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
            // The captured source for the chrome glass: the grid now spans the whole
            // Box, including the strip behind the header bar.
            if (!state.images.isEmpty()) {
                LibraryGrid(
                    // fillMaxSize: the scroll viewport spans the whole canvas even with
                    // one row. Lazy grids size to content otherwise, and reorderable
                    // translates the dragged tile inside the grid — a content-height
                    // viewport clips the lift at the row's bottom edge (owner bug
                    // 2026-12-30).
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .hazeSource(hazeState),
                    // Top reserves header + chrome column + the 8.dp rhythm gap; the
                    // chrome height is measured per frame so the banner/toolbar folds
                    // shift the first row in sync exactly like the old Column reflow.
                    // Bottom: 8.dp rhythm + 28.dp collapsed-handle seat + the nav-bar
                    // inset, so the resting LAST row clears the nav controls even though
                    // the viewport now draws behind the transparent nav bar.
                    contentPadding =
                        PaddingValues(
                            start = 8.dp,
                            top =
                                padding.calculateTopPadding() +
                                    chromeHeight +
                                    8.dp,
                            end = 8.dp,
                            bottom = 8.dp + 28.dp + navBarBottomInset,
                        ),
                    images = state.images,
                    selectedIds = state.selectedIds,
                    columns = settings.gridColumns,
                    multiSelect = state.multiSelect,
                    onImageTap = viewModel::onImageTap,
                    onImageLongPress = viewModel::onImageLongPress,
                    onDragStarted = viewModel::onDragStarted,
                    onMove = viewModel::onMove,
                    onDragStopped = viewModel::onDragStopped,
                )
            }
            // Chrome column (banner + tag filter + selection toolbar): the same glass as
            // the header over the scrolling grid, so transit items stay hidden between
            // chips. onSizeChanged feeds the grid's top contentPadding each frame.
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = padding.calculateTopPadding())
                        .onGloballyPositioned { coords -> chromeHeightPx = coords.size.height }
                        .hazeBlur(HazeInput.Sources(hazeState), glassStyle),
            ) {
                // Inline first-run prompt: persists while the IME is disabled, gone once
                // enabled. Full-bleed (no horizontal margin); 8.dp vertical keeps the
                // rhythm against the top bar and the search field below.
                // Motion pass: the banner folds instead of popping — it shifts the grid
                // when it appears/disappears, and the fold explains the shift (spatial
                // spec for the size change, effects spec for the fade; reduced motion
                // auto-snaps via the platform duration scale).
                AnimatedVisibility(
                    visible = !imeEnabled,
                    enter =
                        expandVertically(
                            expandFrom = Alignment.Top,
                            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        ) + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                    exit =
                        shrinkVertically(
                            shrinkTowards = Alignment.Top,
                            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        ) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
                ) {
                    EnableKeyboardBanner(
                        modifier = Modifier.padding(vertical = 8.dp),
                        onEnableClick = {
                            val intent = keyboardSettingsIntent()
                            val sink = debugHook { LibraryScreenHooks.intentSink }
                            if (sink != null) sink(intent) else context.startActivity(intent)
                        },
                    )
                }
                // Pure full-width scrolling chips (owner pick 2027-01-02, option A): no
                // seat, fade, or floating control — chips clip naturally at the screen
                // edge; manage-tags lives in the top-bar action cluster.
                TagChipRow(
                    tags = state.tags,
                    activeTag = state.activeTag,
                    onTagSelected = viewModel::onTagSelected,
                )
                // Motion pass: the toolbar folds in/out with the grid shifting under it —
                // expand/shrink on the spatial spec, fade on the effects spec.
                AnimatedVisibility(
                    visible = state.multiSelect,
                    enter =
                        expandVertically(
                            expandFrom = Alignment.Top,
                            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        ) + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                    exit =
                        shrinkVertically(
                            shrinkTowards = Alignment.Top,
                            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        ) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
                ) {
                    SelectionToolbar(
                        count = state.selectedIds.size,
                        onDelete = { pendingDelete = true },
                        onExit = viewModel::exitMultiSelect,
                    )
                }
                if (state.loading && state.images.isEmpty()) {
                    LibraryLoadingIndicator()
                }
            }
            // Empty state is a full-area overlay OUTSIDE the content column: centered there it
            // would sit in the space left under the banner/search/tag rows (center below screen
            // center → visual drift toward the bottom). Filling the whole content Box centers
            // the hero on the screen itself. Composed before the dismiss layer/sheet so
            // the preview strip stays on top and tappable.
            // Motion pass (fade-through, owner-approved 2026-12-31): the hero cross-fades —
            // out as the grid's first items fade in via the shared animateItem fade, in
            // again when the library empties. Overlay-only: no size motion (the hero is
            // full-area, so a size transition would be meaningless).
            AnimatedVisibility(
                visible = !state.loading && state.images.isEmpty(),
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                EmptyState()
            }
            // Import FAB lives in the content Box instead of the Scaffold floatingActionButton
            // slot: the Scaffold composes its FAB slot OVER the content, which left the FAB
            // floating on top of the drawer's opaque panel. Composed BEFORE the dismiss layer
            // and PreviewSheet so those draw over it — the FAB is covered while the drawer
            // rises and re-emerges as the panel slides down, with no state-flip popping.
            // Anchored bottom-end with the same 16.dp edge spacing Material3's Scaffold gives
            // its FAB slot (FabSpacing); the content Box is now full-bleed to the screen
            // bottom, so the FAB re-seats itself above the nav bar via the inset.
            // Two-state Import FAB (TODO post-0.2 #4): extended labeled "+ Import" while the
            // library has no images (first-run CTA), icon-only 56dp standard FAB once it has
            // images (covers less of the grid, stays discoverable). Loading/error states keep
            // the empty-library rule (images empty) so the FAB never flickers mid-transition.
            // The expanded↔collapsed switch is M3's built-in AnimatedContent width/alpha morph
            // on MotionScheme FastSpatial (bounds) + FastEffects (opacity) tokens — snaps under
            // reduced motion; collapsed state is the 56dp standard FAB size token, so no
            // literal geometry lives here.
            val libraryEmpty = state.images.isEmpty()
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
                        .padding(
                            start = FAB_EDGE_SPACING,
                            top = FAB_EDGE_SPACING,
                            end = FAB_EDGE_SPACING,
                            // 16.dp edge spacing + the nav-bar seat: the full-bleed Box
                            // no longer reserves it, so the FAB carries it here.
                            bottom = FAB_EDGE_SPACING + navBarBottomInset,
                        ),
                // Variant C §2: the import action is an accent element — primary fill with
                // onPrimary icon/label instead of the default tonal container.
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                expanded = libraryEmpty,
                icon = {
                    // The extended label sits inside clearAndSetSemantics, so the icon
                    // description carries the a11y name in both states: "Import" extended,
                    // "Import images" collapsed (TODO post-0.2 #4).
                    Icon(
                        Icons.Filled.Add,
                        contentDescription =
                            if (libraryEmpty) {
                                stringResource(R.string.import_action)
                            } else {
                                stringResource(R.string.import_images)
                            },
                    )
                },
                text = { Text(stringResource(R.string.import_action)) },
            )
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
                rows = settings.keyboardRows,
                // ThemeMode seam (mvp-report gap 4): preview honors the user's
                // theme setting like the IME does; SYSTEM stays with the system.
                darkTheme = settings.theme.darkOrNull(isSystemInDarkTheme()),
                // Wallpaper colors seam: preview honors the Material You opt-in
                // like the IME does; OFF = Reactum brand palette.
                wallpaperColors = settings.wallpaperColors,
                expanded = previewExpanded,
                onExpandedChange = { expanded -> if (expanded) expandPreview() else collapsePreview() },
                // Full-bleed Box: the sheet re-seats its ground contact at the nav-bar
                // boundary (the collapsed handle's contract — see PreviewSheet docs).
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = navBarBottomInset),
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
                // Save morphs back to INFO on the same sheet (sheet-local state);
                // do NOT clearEditing here — only dismiss/delete close the sheet.
                onConfirm = { name, tags ->
                    viewModel.saveEdit(id, name, tags)
                },
                onDelete = {
                    viewModel.deleteImage(id)
                    viewModel.clearEditing()
                },
                onDismiss = viewModel::clearEditing,
            )
        }
        // No else: side effects during composition are forbidden. If the row is
        // momentarily absent (filtered / not yet loaded) the sheet simply does not
        // render; onDismiss/onDelete own clearing editingId (onConfirm keeps it open).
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

@Composable
@Suppress("LongMethod") // Compose grid: single scrollable surface
private fun LibraryGrid(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(8.dp),
    images: List<ImageEntityWithTags>,
    selectedIds: Set<Long>,
    columns: Int,
    multiSelect: Boolean,
    onImageTap: (Long) -> Unit,
    onImageLongPress: (Long) -> Unit,
    onDragStarted: () -> Unit,
    onMove: (Int, Int) -> Unit,
    onDragStopped: () -> Unit,
) {
    val gridState = rememberLazyGridState()
    val reorderState =
        rememberReorderableLazyGridState(gridState) { from, to ->
            onMove(from.index, to.index)
        }
    LazyVerticalGrid(
        // Fixed user column count (feature A) — the same value the IME grid renders.
        columns = GridCells.Fixed(columns),
        contentPadding = contentPadding,
        state = gridState,
        modifier = modifier.fillMaxWidth().semantics { testTag = "library-grid" },
    ) {
        itemsIndexed(images, key = { _, row -> row.image.id }) { _, row ->
            // Motion pass: token placement/fade so import/delete/filter reflows and the
            // reorder settle glide instead of snapping (shared helper, tag-manager parity).
            val placement = Modifier.animatedItemPlacement()
            ReorderableItem(reorderState, row.image.id) { isDragging ->
                // Outer Box carries NO semantics: a clickable/semantics node here would merge
                // descendant semantics, swallowing the handle's testTag. Clickable + cell
                // semantics live on the image; the handle is a sibling node.
                // Picked-up treatment while dragging (owner 2026-12-29): slight scale-up +
                // elevation shadow, draw-time only (graphicsLayer/shadow) so layout and the
                // reorder geometry are untouched; the library already zIndex-lifts the item.
                val liftScale by animateFloatAsState(
                    targetValue = if (isDragging) DRAG_TILE_LIFT_SCALE else 1f,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "dragTileLift",
                )
                val liftElevation by animateDpAsState(
                    targetValue = if (isDragging) DRAG_TILE_LIFT_ELEVATION else 0.dp,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "dragTileElevation",
                )
                Box(
                    modifier =
                        with(placement) {
                            Modifier
                                .aspectRatio(1f)
                                .graphicsLayer {
                                    scaleX = liftScale
                                    scaleY = liftScale
                                }.shadow(
                                    elevation = liftElevation,
                                    shape = MaterialTheme.shapes.small,
                                    clip = false,
                                )
                        },
                ) {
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
                    // Drag handle: the strip is the touch target, the centered grip pill makes
                    // it visible (owner report 2026-12-29: an invisible handle read as
                    // "reorder doesn't work"). Hidden while multi-select is active — reorder
                    // is meaningless in delete mode and the strip would compete with taps.
                    if (!multiSelect) {
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(DRAG_HANDLE_STRIP_HEIGHT)
                                    .semantics { testTag = "drag-handle" }
                                    .draggableHandle(
                                        onDragStarted = { onDragStarted() },
                                        onDragStopped = { onDragStopped() },
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            // Grip pill: charcoal scrim capsule with a white hairline rim
                            // (owner-selected Option C, 2026-12-29). The dark translucent fill
                            // reads as a soft scrim on light tiles; on dark tiles the white@0.40
                            // rim carries the edge. Fixed colors (not theme tokens) because the
                            // tile behind is arbitrary; fully rounded ends keep it a pill, not a
                            // box.
                            Box(
                                modifier =
                                    Modifier
                                        .width(GRIP_PILL_WIDTH)
                                        .height(GRIP_PILL_HEIGHT)
                                        .clip(CircleShape)
                                        .background(GRIP_PILL_FILL_COLOR.copy(alpha = GRIP_PILL_FILL_ALPHA))
                                        .border(
                                            width = GRIP_PILL_BORDER_WIDTH,
                                            color = GRIP_PILL_BORDER_COLOR.copy(alpha = GRIP_PILL_BORDER_ALPHA),
                                            shape = CircleShape,
                                        ),
                            )
                        }
                    }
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
                    // Motion pass: the badge pops in place (fast spatial scale + effects
                    // fade) instead of appearing instantly; 0.6f is a deliberately small
                    // pop for a 28dp badge — larger scales read as the tile resizing.
                    AnimatedVisibility(
                        visible = row.image.id in selectedIds,
                        modifier = Modifier.align(Alignment.TopEnd),
                        enter =
                            scaleIn(
                                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                initialScale = 0.6f,
                            ) + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                        exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
                    ) {
                        val selectedLabel = stringResource(R.string.cell_selected)
                        Box(
                            modifier =
                                Modifier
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
        // M3 Expressive: MaterialShapes.Flower brand hero above the headline (decorative —
        // no semantics; the text stays the accessible content).
        EmptyStateHero()
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.empty_library_hero),
            style = MaterialTheme.typography.headlineMedium,
        )
    }
}

// Header geometry: 64dp bar (M3 small top app bar token), 56dp search pill, 4dp edge padding,
// 12dp title inset (matches TopAppBar title padding so the resting header is unchanged).
private val SearchHeaderHeight = 64.dp
private val SearchPillHeight = 56.dp
private val SearchHeaderEdgePadding = 4.dp
private val SearchHeaderTitleInset = 12.dp
private const val SEARCH_PILL_CORNER_PERCENT = 50

// 64dp library header: title at rest; tapping search unrolls a 56dp pill leftward across the
// title area (trailing edge anchored at the fixed action cluster) with a token-driven spatial
// spring; the title cross-fades out; actions never move; closing collapses rightward and the
// caller clears the query. Reduced motion (zeroed animator durations) snaps instantly.
@Composable
private fun LibraryHeaderBar(
    searchActive: Boolean,
    query: String,
    onToggleSearch: () -> Unit,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit,
) {
    val motionScheme = MaterialTheme.motionScheme
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(searchActive) {
        if (searchActive) {
            focusRequester.requestFocus()
            keyboardController?.show()
        } else {
            keyboardController?.hide()
        }
    }
    // System back closes the search first instead of leaving the screen.
    BackHandler(searchActive) { onToggleSearch() }
    val unroll by animateFloatAsState(
        targetValue = if (searchActive) 1f else 0f,
        animationSpec = motionScheme.defaultSpatialSpec(),
        label = "searchUnroll",
    )
    val titleAlpha by animateFloatAsState(
        targetValue = if (searchActive) 0f else 1f,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "titleFade",
    )
    Box(
        Modifier
            .fillMaxWidth()
            // Glass exception (TODO post-0.5 #4): the solid surfaceContainer fill is
            // replaced by the caller's hazeBlur modifier; geometry/insets unchanged.
            // The blur must precede windowInsetsPadding so the captured strip also
            // covers the status-bar inset instead of leaving raw content above it.
            .then(modifier)
            .windowInsetsPadding(WindowInsets.statusBars)
            .height(SearchHeaderHeight)
            .padding(horizontal = SearchHeaderEdgePadding),
    ) {
        Row(
            Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                SearchTitlePillArea(
                    maxWidth,
                    unroll,
                    titleAlpha,
                    query,
                    onQueryChange,
                    onToggleSearch,
                    focusRequester,
                    searchActive,
                )
            }
            actions()
        }
        // The single magnifier: glides between its resting action slot and the pill's leading
        // slot along the same spring, alpha 1 the whole way (no vanish/reappear). The action
        // button and the pill slot keep invisible placeholders, so exactly one is ever drawn.
        MorphMagnifier(unroll, searchActive, onToggleSearch, Modifier.align(Alignment.TopStart))
    }
}

// The single leading control: at rest it is the search action icon; on open the same node
// travels to the pill's leading slot while its glyph morphs magnifier -> Close X (crossfade +
// quarter-turn), so exactly one icon is ever drawn on the left. Anchors are pure geometry off
// the header width, so travel cannot desync from the clip reveal.
@Composable
private fun MorphMagnifier(
    unroll: Float,
    searchActive: Boolean,
    onToggleSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val searchNudgePx = with(density) { MORPH_SEARCH_OPTICAL_NUDGE_DP.toPx() }
    BoxWithConstraints(modifier) {
        // Rest slot sits immediately left of the action cluster (cluster + this slot's own
        // 48dp). The cluster carries manage-tags + settings, plus the sparkle menu in debug;
        // the per-build widths keep the slot hugging the cluster instead of leaving dead
        // header space there.
        val clusterWidth = if (BuildConfig.DEBUG) 192.dp else 144.dp
        val restLeft = maxWidth - clusterWidth
        val activeLeft = SearchHeaderEdgePadding + SearchHeaderTitleInset
        Box(
            Modifier
                .align(Alignment.TopStart)
                // Vertical center derived from the overlay's own measured height (the 64dp
                // bar content band, insets excluded), matching the CenterVertically Row that
                // places the settings/debug icons and the pill centerline.
                .padding(start = lerp(restLeft, activeLeft, unroll.coerceIn(0f, 1f)), top = (maxHeight - 48.dp) / 2)
                .size(48.dp)
                .semantics {
                    testTag = "search"
                    role = Role.Button
                }
                // No tap indication: the icon's own morph/travel is the feedback; the default
                // rectangular ripple flashed an ephemeral square on press.
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onToggleSearch,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = stringResource(R.string.search_library),
                modifier =
                    Modifier.graphicsLayer {
                        alpha = 1f - unroll
                        rotationZ = MORPH_GLYPH_ROTATE_DEG * unroll
                        // Stock filled Search ink centroid sits ~1dp above the action
                        // centerline; compensate at rest and fade it out as the X takes over.
                        translationY = searchNudgePx * (1f - unroll)
                    },
            )
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.close_search),
                modifier =
                    Modifier.graphicsLayer {
                        alpha = unroll
                        rotationZ = -MORPH_GLYPH_ROTATE_DEG * (1f - unroll)
                    },
            )
        }
    }
}

// Optical compensation for the stock filled Search glyph (measured luminance centroid
// 248.3px vs the gear/sparkle 251.5px centerline at density 3.0).
private val MORPH_SEARCH_OPTICAL_NUDGE_DP = 1.07.dp

// Quarter-turn each glyph travels while the other crossfades out.
private const val MORPH_GLYPH_ROTATE_DEG = 45f

private fun lerp(
    from: Dp,
    to: Dp,
    fraction: Float,
): Dp = from + (to - from) * fraction

// Title cross-fading out while the search pill unrolls over it; the pill reveals leftward from
// the fixed action cluster edge. At full unroll its left edge matches the resting title inset
// (edge padding + title inset) so the open bar is not flush against the screen edge.
@Composable
private fun SearchTitlePillArea(
    availableWidth: Dp,
    unroll: Float,
    titleAlpha: Float,
    query: String,
    onQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    focusRequester: FocusRequester,
    searchActive: Boolean,
) {
    Box(contentAlignment = Alignment.CenterEnd, modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            modifier =
                Modifier
                    .semantics { testTag = "app-title" }
                    .align(Alignment.CenterStart)
                    .padding(start = SearchHeaderTitleInset)
                    .graphicsLayer { alpha = titleAlpha },
        )
        Box(
            Modifier
                .width((availableWidth - SearchHeaderTitleInset) * unroll)
                .height(SearchPillHeight)
                .semantics { testTag = "search-pill" }
                .clip(RoundedCornerShape(SEARCH_PILL_CORNER_PERCENT))
                .background(MaterialTheme.colorScheme.surfaceBright),
            contentAlignment = Alignment.CenterEnd,
        ) {
            // The collapsed pill's row overflows leftward out of the zero-width clipped
            // pill, so its search field sits hit-testable across the title area; a tap on
            // "empty" header space focused it and raised the IME. The field stays unfocusable
            // while inactive, so collapsed pill content can never grab focus.
            SearchPillRow(
                query,
                onQueryChange,
                onToggleSearch,
                focusRequester,
                availableWidth - SearchHeaderTitleInset,
                searchActive,
            )
        }
    }
}

// Pill content at full unroll width: close affordance, magnifier, query field, conditional
// clear. Clipped by the parent's animating width, so it reveals leftward as the pill unrolls.
@Composable
private fun SearchPillRow(
    query: String,
    onQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    focusRequester: FocusRequester,
    pillWidth: Dp,
    active: Boolean,
) {
    Row(
        Modifier
            .requiredWidth(pillWidth)
            .height(SearchPillHeight)
            .padding(horizontal = SearchHeaderEdgePadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Leading slot: the overlay morph node (magnifier at rest, Close X active) is the
        // only leading icon; this reserves its 48dp target inside the pill.
        Spacer(Modifier.width(48.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier =
                Modifier
                    .weight(1f)
                    .then(if (active) Modifier.semantics { testTag = "search-field" } else Modifier)
                    .focusProperties { canFocus = active },
            textStyle = MaterialTheme.typography.titleMedium,
            singleLine = true,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox = { inner ->
                Box {
                    if (query.isEmpty()) {
                        Text(stringResource(R.string.search_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    inner()
                }
            },
        )
        // Reserved clear slot: the field width never shifts when the X appears.
        val clearDesc = stringResource(R.string.clear_search)
        Box(Modifier.size(48.dp)) {
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.semantics { testTag = "search-clear" },
                ) {
                    Icon(imageVector = Icons.Filled.Close, contentDescription = clearDesc)
                }
            }
        }
    }
}

// Drag-handle grip geometry (LibraryGrid): a transparent 20dp touch strip along each tile's
// bottom edge carrying one centered capsule (36x8dp, fully rounded) — charcoal scrim fill with
// a 1dp white hairline rim (owner-selected Option C, 2026-12-29). Sized to read as a handle at
// 2-5 grid columns without covering tile content; colors/alphas fixed (not theme tokens) because
// the image behind is arbitrary.
private val DRAG_HANDLE_STRIP_HEIGHT = 20.dp
private val GRIP_PILL_WIDTH = 36.dp
private val GRIP_PILL_HEIGHT = 8.dp
private val GRIP_PILL_BORDER_WIDTH = 1.dp

// Charcoal scrim fill: dark translucent body reads on light tiles; on dark tiles the white
// rim carries the edge instead. RGB(32,32,32) @0.55 composites to ~#3B on white, ~#1B on black.
private val GRIP_PILL_FILL_COLOR = Color(0xFF202020)
private const val GRIP_PILL_FILL_ALPHA = 0.55f

// White hairline rim: edge definition on dark imagery where the charcoal scrim would vanish.
private val GRIP_PILL_BORDER_COLOR = Color.White
private const val GRIP_PILL_BORDER_ALPHA = 0.40f

// Picked-up treatment for the dragged tile (LibraryGrid): scale/elevation at draw time only,
// animation via MaterialTheme.motionScheme so it stays token-driven. Owner 2026-12-29 ("try
// more"): 1.05/6dp read too subtle, so the lift is stronger at 1.08 scale + 8dp shadow.
private const val DRAG_TILE_LIFT_SCALE = 1.08f
private val DRAG_TILE_LIFT_ELEVATION = 8.dp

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
            // Mutation-as-read: the hook's increment IS the observable tick count tests
            // assert on (poll spins only while the banner is shown).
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
