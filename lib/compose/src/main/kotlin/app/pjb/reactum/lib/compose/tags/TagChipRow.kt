package app.pjb.reactum.lib.compose.tags

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pjb.reactum.lib.compose.icons.HeroiconsSparkles
import app.pjb.reactum.lib.compose.model.TagUiModel

@Composable
fun TagChipRow(
    tags: List<TagUiModel>,
    selectedIds: Set<Long>,
    multiSelect: Boolean,
    onSelectionChanged: (Set<Long>) -> Unit,
    onLongPressChip: (Long) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp),
) {
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = contentPadding,
    ) {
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
                leadingIcon = if (tag.isSmart) {
                    { Icon(HeroiconsSparkles, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                } else null,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    labelColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.combinedClickable(
                    onClick = {},
                    onLongClick = { onLongPressChip(tag.id) },
                ),
            )
        }
    }
}
