package app.pjb.reactum.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pjb.reactum.R
import app.pjb.reactum.lib.compose.icons.HeroiconsSparkles
import app.pjb.reactum.lib.compose.model.TagUiModel
import app.pjb.reactum.lib.data.entity.SmartTag
import app.pjb.reactum.lib.data.entity.Tag
import app.pjb.reactum.ui.mapping.toUiModel
import app.pjb.reactum.ui.tags.TagViewModel
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Add
import com.composables.icons.materialsymbols.rounded.Delete
import com.composables.icons.materialsymbols.rounded.Label
import org.koin.androidx.compose.koinViewModel

@Composable
fun TagsScreen(
    modifier: Modifier = Modifier,
    paddingValues: PaddingValues = PaddingValues(0.dp),
    viewModel: TagViewModel = koinViewModel(),
) {
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val smartTags = remember { SmartTag.definitions }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newTagName by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_tags)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(MaterialSymbols.Rounded.Add, contentDescription = "Add tag")
            }
        },
        modifier = modifier.padding(paddingValues).fillMaxSize(),
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            SmartTagChipRow(smartTags.map { it.tag.toUiModel() })
            UserTagsList(
                tags = tags,
                onDelete = { viewModel.deleteAsync(it.id) },
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = {
                showCreateDialog = false
                newTagName = ""
            },
            title = { Text("New Tag") },
            text = {
                OutlinedTextField(
                    value = newTagName,
                    onValueChange = { newTagName = it },
                    label = { Text("Tag name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createAsync(newTagName.trim())
                        newTagName = ""
                        showCreateDialog = false
                    },
                    enabled = newTagName.isNotBlank(),
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCreateDialog = false
                    newTagName = ""
                }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SmartTagChipRow(smartTags: List<TagUiModel>) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        items(smartTags, key = { it.id }) { tag ->
            AssistChip(
                onClick = {},
                label = {
                    Text(tag.name)
                },
                leadingIcon = {
                    Icon(
                        HeroiconsSparkles,
                        contentDescription = null,
                        modifier = Modifier.size(AssistChipDefaults.IconSize),
                    )
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    leadingIconContentColor = MaterialTheme.colorScheme.primary,
                ),
            )
        }
    }
}

@Composable
private fun UserTagsList(
    tags: List<Tag>,
    onDelete: (Tag) -> Unit,
    modifier: Modifier = Modifier,
) {
    val userTags = remember(tags) { tags.filter { it.type != SmartTag.TYPE } }
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
    ) {
        items(userTags, key = { it.id }) { tag ->
            ListItem(
                headlineContent = { Text(tag.name) },
                leadingContent = {
                    Icon(
                        MaterialSymbols.Rounded.Label,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                },
                trailingContent = {
                    IconButton(onClick = { onDelete(tag) }) {
                        Icon(
                            MaterialSymbols.Rounded.Delete,
                            contentDescription = "Delete tag ${tag.name}",
                        )
                    }
                },
            )
        }
    }
}
