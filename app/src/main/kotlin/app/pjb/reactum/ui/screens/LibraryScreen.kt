// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pjb.reactum.lib.compose.grid.ImageGridList
import app.pjb.reactum.R
import app.pjb.reactum.ui.library.LibraryViewModel
import app.pjb.reactum.ui.mapping.toUiModel
import app.pjb.reactum.lib.data.store.ImageFileStore
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Add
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
    onImportClicked: () -> Unit = {},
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
