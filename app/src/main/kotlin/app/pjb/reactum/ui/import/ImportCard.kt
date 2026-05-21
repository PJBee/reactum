package app.pjb.reactum.ui.import

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pjb.reactum.lib.compose.image.AppAsyncImage
import app.pjb.reactum.lib.compose.model.TagUiModel
import app.pjb.reactum.lib.compose.tags.TagChipRow

@Composable
fun ImportCard(
    item: ImportItem,
    tags: List<TagUiModel>,
    onDisplayNameChanged: (String) -> Unit,
    onTagIdsChanged: (Set<Long>) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth().padding(8.dp),
        colors = CardDefaults.cardColors(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            AppAsyncImage(
                model = item.uri,
                contentDescription = item.displayName,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = item.displayName,
                onValueChange = onDisplayNameChanged,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                label = { androidx.compose.material3.Text("Name") },
            )

            if (tags.isNotEmpty()) {
                TagChipRow(
                    tags = tags,
                    selectedIds = item.tagIds,
                    multiSelect = true,
                    onSelectionChanged = onTagIdsChanged,
                    onLongPressChip = {},
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        }
    }
}
