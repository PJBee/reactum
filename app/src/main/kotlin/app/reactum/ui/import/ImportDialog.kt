package app.reactum.ui.import

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.reactum.R

/**
 * Review-mode import dialog (spec §9): name + tag chips for existing library tags
 * (guide §1) plus a free-text field merged on confirm.
 */
@Composable
fun ImportDialog(
    allTags: List<String>,
    onConfirm: (name: String, tags: List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var newTag by remember { mutableStateOf("") }
    val selected = remember { mutableStateOf(mutableSetOf<String>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_review_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { testTag = "import-name" },
                    label = { Text(stringResource(R.string.import_name_label)) },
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
                            modifier = Modifier.semantics { testTag = "import-tag-chip-$tag" },
                        )
                    }
                }
                OutlinedTextField(
                    value = newTag,
                    onValueChange = { newTag = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { testTag = "import-new-tag" },
                    label = { Text(stringResource(R.string.import_new_tag_label)) },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val extra = newTag.split(',').map(String::trim).filter(String::isNotEmpty)
                    onConfirm(name.trim(), selected.value.toList() + extra)
                },
            ) {
                Text(stringResource(R.string.import_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
        modifier = Modifier.padding(16.dp),
    )
}