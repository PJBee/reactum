@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.pjb.reactum.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pjb.reactum.lib.compose.grid.ImageGridList
import app.pjb.reactum.source.api.ViewMode
import app.pjb.reactum.R
import app.pjb.reactum.ui.library.LibraryViewModel
import app.pjb.reactum.ui.mapping.toUiModel
import app.pjb.reactum.lib.data.store.ImageFileStore
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Add
import com.composables.icons.materialsymbols.rounded.Check_box
import com.composables.icons.materialsymbols.rounded.Close
import com.composables.icons.materialsymbols.rounded.Image
import com.composables.icons.materialsymbols.rounded.Photo_library
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun LibraryScreen(
    modifier: Modifier = Modifier,
    paddingValues: PaddingValues = PaddingValues(0.dp),
    onNavigateToImport: (uris: List<String>) -> Unit,
    onNavigateToImageDetail: (imageId: Long) -> Unit,
    viewModel: LibraryViewModel = koinViewModel(),
    fileStore: ImageFileStore = koinInject(),
    onAddImage: () -> Unit = {},
    onStartSelection: () -> Unit = {},
    onImportClicked: () -> Unit = {},
) {
    val images by viewModel.images.collectAsStateWithLifecycle()
    val viewModeState by viewModel.viewMode.collectAsStateWithLifecycle()

    var fabExpanded by remember { mutableStateOf(false) }

    BackHandler(fabExpanded) {
        fabExpanded = false
    }

    Box(
        modifier = modifier
            .padding(paddingValues)
            .fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(fabExpanded) {
                    if (!fabExpanded) return@pointerInput
                    detectTapGestures(onTap = { fabExpanded = false })
                },
        ) {
            if (images.isEmpty()) {
                LibraryEmptyState(onImport = onImportClicked)
            } else {
                BoxWithConstraints {
                    val columns = when {
                        maxWidth < 600.dp -> 3
                        maxWidth < 840.dp -> 5
                        else -> 7
                    }
                    ImageGridList(
                        images = remember(images) { images.map { it.toUiModel(fileStore) } },
                        viewMode = viewModeState,
                        columns = StaggeredGridCells.Fixed(columns),
                        onReorder = viewModel::reorder,
                        onImageClick = { onNavigateToImageDetail(it.id) },
                        modifier = Modifier.padding(8.dp),
                    )
                }
            }
        }

        LibraryFabMenu(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            fabExpanded = fabExpanded,
            onFabExpandedChange = { fabExpanded = it },
            onAddImage = onAddImage,
            onSelect = onStartSelection,
        )
    }
}

private const val FAB_MENU_COLLAPSE_MS = 400L

@Composable
private fun LibraryEmptyState(onImport: () -> Unit) {
    val context = LocalContext.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize().padding(24.dp),
    ) {
        Icon(
            MaterialSymbols.Rounded.Photo_library,
            contentDescription = null,
            modifier = Modifier.size(96.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            context.getString(R.string.empty_library_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            context.getString(R.string.empty_library_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onImport) {
            Icon(MaterialSymbols.Rounded.Add, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text(context.getString(R.string.empty_library_button))
        }
    }
}

@Composable
private fun LibraryFabMenu(
    modifier: Modifier = Modifier,
    fabExpanded: Boolean,
    onFabExpandedChange: (Boolean) -> Unit,
    onAddImage: () -> Unit,
    onSelect: () -> Unit,
) {
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    LaunchedEffect(pendingAction) {
        val action = pendingAction ?: return@LaunchedEffect
        delay(FAB_MENU_COLLAPSE_MS)
        action()
        pendingAction = null
    }

    val baseMotionScheme = MaterialTheme.motionScheme
    val motionScheme = remember(baseMotionScheme) {
        SlowExitFabMenuMotionScheme(baseMotionScheme)
    }

    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography,
        motionScheme = motionScheme,
    ) {
    FloatingActionButtonMenu(
        modifier = modifier,
        expanded = fabExpanded,
        button = {
            ToggleFloatingActionButton(
                checked = fabExpanded,
                onCheckedChange = onFabExpandedChange,
                containerColor = ToggleFloatingActionButtonDefaults.containerColor(
                    initialColor = MaterialTheme.colorScheme.primary,
                    finalColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            ) {
                val iconColor = ToggleFloatingActionButtonDefaults.iconColor(
                    initialColor = MaterialTheme.colorScheme.onPrimary,
                    finalColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )(checkedProgress)
                val icon = if (fabExpanded) MaterialSymbols.Rounded.Close
                           else MaterialSymbols.Rounded.Add
                val context = LocalContext.current
                Icon(
                    icon,
                    contentDescription = if (fabExpanded) context.getString(R.string.fab_close_menu)
                                          else context.getString(R.string.fab_open_menu),
                    tint = iconColor,
                )
            }
        },
    ) {
        FloatingActionButtonMenuItem(
            onClick = {
                pendingAction = onSelect
                onFabExpandedChange(false)
            },
            icon = { Icon(MaterialSymbols.Rounded.Check_box, contentDescription = null) },
            text = {
                val context = LocalContext.current
                Text(context.getString(R.string.fab_select))
            },
        )
        FloatingActionButtonMenuItem(
            onClick = {
                pendingAction = onAddImage
                onFabExpandedChange(false)
            },
            icon = { Icon(MaterialSymbols.Rounded.Image, contentDescription = null) },
            text = {
                val context = LocalContext.current
                Text(context.getString(R.string.fab_import))
            },
        )
    }
    }
}

private class SlowExitFabMenuMotionScheme(
    private val base: MotionScheme,
) : MotionScheme by base {

    // Item alpha: slower spring so fade in/out is visible (~200ms)
    private val itemAlphaSpec = spring<Any>(dampingRatio = 1f, stiffness = 600f)

    // Stagger: tween instead of spring so the M3 code does NOT apply visibilityThreshold=1.
    // A spring with threshold=1 causes the 0→N stagger to snap (all items appear at once)
    // while the N→0 direction plays through — making open/close look asymmetric.
    // A tween interpolates smoothly through each integer step in both directions.
    private val staggerSpec = tween<Any>(durationMillis = FAB_MENU_STAGGER_MS, easing = FabMenuStaggerEasing)

    @Suppress("UNCHECKED_CAST")
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> =
        itemAlphaSpec as FiniteAnimationSpec<T>

    @Suppress("UNCHECKED_CAST")
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> =
        staggerSpec as FiniteAnimationSpec<T>
}

private const val FAB_MENU_STAGGER_MS = 240
private val FabMenuStaggerEasing = Easing { it }
