// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Arrow_back
import com.composables.icons.materialsymbols.rounded.Delete
import com.composables.icons.materialsymbols.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pjb.reactum.lib.compose.image.AppAsyncImage
import app.pjb.reactum.lib.compose.tags.TagChipRow
import app.pjb.reactum.lib.data.db.AppDatabase
import app.pjb.reactum.lib.data.entity.ImageWithTags
import app.pjb.reactum.lib.data.entity.SmartTag
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.lib.data.store.ImageFileStore
import app.pjb.reactum.ui.mapping.toUiModel
import app.pjb.reactum.ui.toolbar.ImageDetailEditToolbar
import org.koin.compose.koinInject
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageDetailScreen(
    modifier: Modifier = Modifier,
    imageId: Long,
    onNavigateBack: () -> Unit,
) {
   val repository = koinInject<ImageRepository>()
    val database = koinInject<AppDatabase>()
    val fileStore = koinInject<ImageFileStore>()
    val scope = rememberCoroutineScope()

    var imageWithTags by remember { mutableStateOf<ImageWithTags?>(null) }
    var displayName by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isEditMode by remember { mutableStateOf(false) }
    var editedName by remember { mutableStateOf("") }
    var navigateBack by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf(false) }

    LaunchedEffect(imageId) {
        try {
            val result = database.imageDao().observeSingleWithTags(imageId)
            if (result != null) {
                imageWithTags = result
                displayName = result.image.displayName
            } else {
                loadError = true
            }
        } catch (e: Exception) {
            loadError = true
        }
    }

    LaunchedEffect(navigateBack) {
        if (navigateBack) onNavigateBack()
    }

    LaunchedEffect(loadError) {
        if (loadError) onNavigateBack()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Image Details") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Arrow_back,
                            contentDescription = "Back",
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Delete,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        },
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            imageWithTags?.let { iwts ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Top,
                ) {
               AppAsyncImage(
                    model = fileStore.providerUriFor(iwts.image.fileName),
                    contentDescription = iwts.image.displayName,
                    modifier = Modifier.fillMaxWidth(),
                )

                Column(modifier = Modifier.padding(16.dp)) {
                    if (isEditMode) {
                        OutlinedTextField(
                            value = editedName,
                            onValueChange = { editedName = it },
                            label = { Text("Name") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text(
                            text = "Name",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }

                    val userTags = iwts.tags.filter { it.type != SmartTag.TYPE }
                    val smartTagSuggestions = SmartTag.suggestionIdsFor(iwts.image.mimeType)
                    // Display-only screen: show only the smart tags that apply to this image.
                    val applicableSmartTags = SmartTag.allTags()
                        .filter { it.id in smartTagSuggestions }
                        .map { it.toUiModel() }

                    if (userTags.isNotEmpty() || smartTagSuggestions.isNotEmpty()) {
                        Text(
                            text = "Tags",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                        )
                        TagChipRow(
                            smartTags = applicableSmartTags,
                            tags = userTags.map { it.toUiModel() },
                            selectedIds = iwts.tags.map { it.id }.toSet() + smartTagSuggestions,
                            multiSelect = false,
                            onSelectionChanged = {},
                            onLongPressChip = {},
                            modifier = Modifier.fillMaxWidth(),
                            suggestedIds = smartTagSuggestions,
                        )
                    }
                }
            }

            if (isEditMode) {
                ImageDetailEditToolbar(
                    onSave = {
                        scope.launch {
                            repository.rename(imageId, editedName)
                        }
                        displayName = editedName
                        isEditMode = false
                    },
                    onCancel = { isEditMode = false },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
                )
            } else {
                FloatingActionButton(
                    onClick = {
                        editedName = displayName
                        isEditMode = true
                    },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                ) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Edit,
                        contentDescription = "Edit",
                    )
                }
            }
        }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete image") },
            text = { Text("Are you sure you want to delete this image?") },
            confirmButton = {
                TextButton(onClick = {
                    imageWithTags?.let {
                        val id = it.image.id
                        scope.launch {
                            repository.delete(id)
                            navigateBack = true
                        }
                    }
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
