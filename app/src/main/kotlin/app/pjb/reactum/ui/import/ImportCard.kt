package app.pjb.reactum.ui.import

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pjb.reactum.lib.compose.image.AppAsyncImage
import app.pjb.reactum.lib.compose.model.TagUiModel
import app.pjb.reactum.lib.compose.tags.TagChipRow
import app.pjb.reactum.R
import com.composables.icons.materialsymbols.rounded.Broken_image
import com.composables.icons.materialsymbols.MaterialSymbols

@Composable
fun ImportCard(
    item: ImportItem,
    smartTags: List<TagUiModel>,
    userTags: List<TagUiModel>,
    onDisplayNameChanged: (String) -> Unit,
    onTagIdsChanged: (Set<Long>) -> Unit,
    effectiveTagIds: Set<Long>,
    sameTagsForAll: Boolean,
    modifier: Modifier = Modifier,
) {
    val filteredSmartTags = remember(smartTags, item.mimeType) {
        smartTags.filter { smartTag ->
            if (smartTag.id == -2L) {
                val mime = item.mimeType ?: ""
                mime.contains("gif", ignoreCase = true) ||
                    mime.contains("video", ignoreCase = true) ||
                    mime.contains("image/gif", ignoreCase = true)
            } else {
                true
            }
        }
    }

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.elevatedCardElevation(4.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 2f)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        RoundedCornerShape(28.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Broken_image,
                        contentDescription = stringResource(R.string.import_image_placeholder),
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.outlineVariant,
                    )
                    Text(
                        text = stringResource(R.string.import_image_placeholder),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            OutlinedTextField(
                value = item.displayName,
                onValueChange = onDisplayNameChanged,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                label = { Text(stringResource(R.string.import_title_field)) },
                placeholder = { Text(stringResource(R.string.import_title_placeholder)) },
                singleLine = true,
            )

            Text(
                text = stringResource(R.string.import_tags_label),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
            )
            TagChipRow(
                smartTags = filteredSmartTags,
                tags = userTags,
                selectedIds = effectiveTagIds,
                multiSelect = true,
                onSelectionChanged = onTagIdsChanged,
                onLongPressChip = {},
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
