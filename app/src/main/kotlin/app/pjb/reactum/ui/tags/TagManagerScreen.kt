package app.pjb.reactum.ui.tags

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.UnifiedTag
import app.pjb.reactum.data.db.TagEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.getKoin

/**
 * Tag manager (spec §6): manual tags get inline rename + delete (cascade via Room FK);
 * smart tags (criteria-driven) render in a "Smart" section with the deeper tertiary tint
 * and NO manual-tag affordances — membership is criteria-driven, so renaming/deleting a
 * row would not change membership (design decision 9).
 */
@Composable
@Suppress("LongMethod") // Compose surface: tag list with inline rename/delete dialogs
fun TagManagerScreen(onBack: () -> Unit) {
    val activity = checkNotNull(LocalActivity.current)
    val repository = remember { activity.getKoin().get<LibraryRepository>() }
    val scope = rememberCoroutineScope()
    // Management lists ALL smart tags: criteria are shown even when they match nothing. The
    // zero-match filter belongs to chips/filters (LibraryViewModel), not the management view.
    val tags by repository.observeAllTagsUnified(includeEmptySmartTags = true).collectAsState(initial = emptyList())
    var pendingDelete by remember { mutableStateOf<Pair<TagEntity, Int>?>(null) }
    val pending = pendingDelete
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            confirmButton = {
                TextButton(
                    modifier = Modifier.semantics { testTag = "confirm-delete" },
                    onClick = {
                        pendingDelete = null
                        scope.launch { repository.deleteTag(pending.first.id) }
                    },
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
            title = {
                Text(
                    LocalContext.current.resources
                        .getQuantityString(
                            R.plurals.delete_confirm_tag,
                            pending.second,
                            pending.first.name,
                            pending.second,
                        ),
                )
            },
        )
    }

    Scaffold(
        // Guide §2 / variant C: surfaceContainer canvas + matching large bar (seamless);
        // surfaceBright cards and the primary section label lift off the page.
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            LargeTopAppBar(
                // Variant C §4.8: resting bar color = page canvas (seamless).
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                title = {
                    Text(
                        stringResource(R.string.tag_manager_title),
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        val smartTags = tags.filterIsInstance<UnifiedTag.Smart>()
        val manualTags = tags.filterIsInstance<UnifiedTag.Manual>()
        LazyColumn(
            modifier =
                Modifier
                    .padding(padding)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Guide §2: section labels sit on the canvas, outside the cards.
            if (smartTags.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.tag_section_smart),
                        style = MaterialTheme.typography.labelLarge,
                        // Variant C §2: section labels carry the accent color.
                        color = MaterialTheme.colorScheme.primary,
                        modifier =
                            Modifier
                                .padding(top = 8.dp, bottom = 4.dp)
                                .semantics { testTag = "tag-section-smart" },
                    )
                }
                // Decision 9: the deeper tertiary tint marks the criteria-driven section.
                item {
                    Surface(
                        // Variant C §2: card lifts to surfaceBright; smart rows inside keep
                        // their tertiaryContainer tint (unchanged).
                        color = MaterialTheme.colorScheme.surfaceBright,
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Column {
                            smartTags.forEachIndexed { index, tag ->
                                if (index > 0) HorizontalDivider()
                                SmartTagRow(tag)
                            }
                        }
                    }
                }
            }
            // Guide §2 grouped list: ONE rounded container, dividers between rows.
            item {
                Surface(
                    // Variant C §2: card lifts to surfaceBright off the page canvas.
                    color = MaterialTheme.colorScheme.surfaceBright,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column {
                        manualTags.forEachIndexed { index, tag ->
                            if (index > 0) HorizontalDivider()
                            TagRow(
                                tag = tag.entity,
                                onRename = { newName ->
                                    scope.launch { repository.renameTag(tag.entity.id, newName) }
                                },
                                onDelete = {
                                    scope.launch {
                                        val count =
                                            repository
                                                .observeLibrary()
                                                .first()
                                                .count { tag.name in it.tags }
                                        pendingDelete = tag.entity to count
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Smart-tag row: name on the deeper tertiary tint with a decorative sparkle (AutoAwesome)
 * identity icon, no rename field / delete button — criteria-driven membership cannot be
 * edited per row.
 */
@Composable
private fun SmartTagRow(tag: UnifiedTag.Smart) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.tertiaryContainer)
                // Guide §2/§8: rows ≥72dp.
                .heightIn(min = 72.dp)
                .padding(horizontal = 16.dp)
                .semantics { testTag = "smart-tag-row-${tag.name}" },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.semantics { testTag = "smart-icon" },
        )
        Text(
            text = tag.name,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
    }
}

@Composable
private fun TagRow(
    tag: TagEntity,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
) {
    var text by remember(tag.id) { mutableStateOf(tag.name) }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                // Guide §2/§8: rows ≥72dp.
                .heightIn(min = 72.dp)
                .padding(horizontal = 16.dp)
                .semantics { testTag = "tag-row-${tag.name}" },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier =
                Modifier
                    .weight(1f)
                    .semantics { testTag = "tag-rename-${tag.name}" },
            singleLine = true,
        )
        TextButton(
            onClick = { onRename(text.trim().ifBlank { tag.name }) },
            modifier = Modifier.semantics { testTag = "tag-save-${tag.name}" },
        ) {
            Text(stringResource(R.string.tag_save))
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.semantics { testTag = "tag-delete-${tag.name}" },
        ) {
            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.tag_delete))
        }
    }
}
