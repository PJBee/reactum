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
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pjb.reactum.lib.compose.grid.ImageGridList
import app.pjb.reactum.source.api.ViewMode
import app.pjb.reactum.R
import app.pjb.reactum.ui.library.LibraryViewModel
import app.pjb.reactum.ui.mapping.toUiModel
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Add
import com.composables.icons.materialsymbols.rounded.Check_box_outline_blank
import com.composables.icons.materialsymbols.rounded.Close
import com.composables.icons.materialsymbols.rounded.Image
import com.composables.icons.materialsymbols.rounded.Photo_library
import org.koin.androidx.compose.koinViewModel

@Composable
fun LibraryScreen(
    modifier: Modifier = Modifier,
    paddingValues: PaddingValues = PaddingValues(0.dp),
    onNavigateToImport: (uris: List<String>) -> Unit,
    onNavigateToImageDetail: (imageId: Long) -> Unit,
    viewModel: LibraryViewModel = koinViewModel(),
    onAddImage: () -> Unit = {},
    onStartSelection: () -> Unit = {},
    onImportClicked: () -> Unit = {},
    onToggleOverflowMenu: () -> Unit = {},
    isOverflowMenuExpanded: Boolean = false,
    onDismissOverflowMenu: () -> Unit = {},
    onDeleteSelected: () -> Unit = {},
    viewMode: ViewMode? = null,
    onToggleViewMode: () -> Unit = {},
    selectionSelectedCount: Int = 0,
) {
    val images by viewModel.images.collectAsStateWithLifecycle()
    val viewModeState by viewModel.viewMode.collectAsStateWithLifecycle()

    Box(
        modifier = modifier
            .padding(paddingValues)
            .fillMaxSize(),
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
                    images = remember(images) { images.map { it.toUiModel() } },
                    viewMode = viewModeState,
                    columns = GridCells.Fixed(columns),
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        ) {
            LibraryFabMenu(
                onAddImage = onAddImage,
                onSelect = onStartSelection,
            )
        }
    }
}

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
    onAddImage: () -> Unit,
    onSelect: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    FloatingActionButtonMenu(
        expanded = expanded,
        button = {
            ToggleFloatingActionButton(
                checked = expanded,
                onCheckedChange = { expanded = it },
                containerColor = ToggleFloatingActionButtonDefaults.containerColor(
                    initialColor = MaterialTheme.colorScheme.primary,
                    finalColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            ) {
                val iconColor = ToggleFloatingActionButtonDefaults.iconColor(
                    initialColor = MaterialTheme.colorScheme.onPrimary,
                    finalColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )(checkedProgress)
                val icon = if (expanded) MaterialSymbols.Rounded.Close
                           else MaterialSymbols.Rounded.Add
                val context = LocalContext.current
                Icon(
                    icon,
                    contentDescription = if (expanded) context.getString(R.string.fab_close_menu)
                                          else context.getString(R.string.fab_open_menu),
                    tint = iconColor,
                )
            }
        },
    ) {
        FloatingActionButtonMenuItem(
            onClick = { expanded = false; onSelect() },
            icon = { Icon(MaterialSymbols.Rounded.Check_box_outline_blank, contentDescription = null) },
            text = {
                val context = LocalContext.current
                Text(context.getString(R.string.fab_select))
            },
        )
        FloatingActionButtonMenuItem(
            onClick = { expanded = false; onAddImage() },
            icon = { Icon(MaterialSymbols.Rounded.Image, contentDescription = null) },
            text = {
                val context = LocalContext.current
                Text(context.getString(R.string.fab_import))
            },
        )
    }
}
