package app.pjb.reactum.lib.compose.tags

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.pjb.reactum.lib.compose.icons.HeroiconsSparkles
import app.pjb.reactum.lib.compose.model.TagUiModel

@Composable
fun TagChipRow(
    smartTags: List<TagUiModel>,
    tags: List<TagUiModel>,
    selectedIds: Set<Long>,
    multiSelect: Boolean,
    onSelectionChanged: (Set<Long>) -> Unit,
    onLongPressChip: (Long) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp),
    suggestedIds: Set<Long> = emptySet(),
) {
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = contentPadding,
    ) {
        val displayedSmartTags = if (suggestedIds.isNotEmpty()) {
            smartTags.filter { it.id in suggestedIds }
        } else {
            smartTags
        }

        items(displayedSmartTags, key = { it.id }) { tag ->
            val isSuggested = tag.id in suggestedIds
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
                    containerColor = if (isSuggested) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    labelColor = if (isSuggested) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    leadingIconContentColor = if (isSuggested) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                ),
            )
        }

        if (smartTags.isNotEmpty() && tags.isNotEmpty()) {
            item {
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        items(tags, key = { it.id }) { tag ->
            val isSelected = tag.id in selectedIds

            FilterChip(
                selected = isSelected,
                onClick = {
                    if (multiSelect) {
                        val newSelection = if (isSelected) {
                            selectedIds - tag.id
                        } else {
                            selectedIds + tag.id
                        }
                        onSelectionChanged(newSelection)
                    } else {
                        onSelectionChanged(if (isSelected) emptySet() else setOf(tag.id))
                    }
                },
                label = {
                    Text(tag.name)
                },
                modifier = Modifier.combinedClickable(
                    onClick = {},
                    onLongClick = { onLongPressChip(tag.id) },
                ),
            )
        }
    }
}
