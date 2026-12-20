package app.reactum.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.reactum.R
import app.reactum.data.LibraryRepository
import app.reactum.data.db.ImageEntityWithTags
import kotlinx.coroutines.launch
import org.koin.android.ext.android.getKoin

/**
 * Edit sheet (spec §6): rename, tag toggles + inline create, delete.
 * All mutations go through [LibraryRepository]; dismiss closes the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditSheet(
    image: ImageEntityWithTags,
    allTags: List<String>,
    onDismiss: () -> Unit,
) {
    val activity = checkNotNull(androidx.activity.compose.LocalActivity.current)
    val repository = remember { activity.getKoin().get<LibraryRepository>() }
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(image.image.name) }
    var newTag by remember { mutableStateOf("") }
    val selected = remember { mutableStateOf(image.tags.toMutableSet()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { testTag = "edit-name" },
                label = { Text(stringResource(R.string.edit_name_label)) },
                singleLine = true,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                allTags.forEach { tag ->
                    FilterChip(
                        selected = tag in selected.value,
                        onClick = {
                            val next = selected.value.toMutableSet()
                            if (!next.add(tag)) next.remove(tag)
                            selected.value = next
                        },
                        label = { Text(tag) },
                        modifier = Modifier.semantics { testTag = "edit-tag-chip-$tag" },
                    )
                }
            }

            OutlinedTextField(
                value = newTag,
                onValueChange = { newTag = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { testTag = "edit-new-tag" },
                label = { Text(stringResource(R.string.edit_new_tag_label)) },
                singleLine = true,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val tags = selected.value + newTag.trim()
                        scope.launch {
                            repository.rename(image.image.id, name.trim().ifBlank { image.image.name })
                            repository.setTags(image.image.id, tags.filter(String::isNotEmpty))
                            onDismiss()
                        }
                    },
                    modifier = Modifier.semantics { testTag = "edit-confirm" },
                ) {
                    Text(stringResource(R.string.edit_confirm))
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.semantics { testTag = "edit-cancel" },
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
                Button(
                    onClick = {
                        scope.launch {
                            repository.delete(listOf(image.image.id))
                            onDismiss()
                        }
                    },
                    modifier = Modifier.semantics { testTag = "edit-delete" },
                ) {
                    Text(stringResource(R.string.edit_delete))
                }
            }
        }
    }
}