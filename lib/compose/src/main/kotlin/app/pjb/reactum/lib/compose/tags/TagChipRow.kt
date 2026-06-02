// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalLayoutApi::class)

package app.pjb.reactum.lib.compose.tags

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
    wrap: Boolean = false,
) {
    if (wrap) {
        FlowRow(
            modifier = modifier.padding(contentPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy((-4).dp),
        ) {
            smartTags.forEach { tag ->
                SmartTagChip(tag = tag, isSuggested = tag.id in suggestedIds)
            }
            tags.forEach { tag ->
                UserTagChip(
                    tag = tag,
                    isSelected = tag.id in selectedIds,
                    multiSelect = multiSelect,
                    selectedIds = selectedIds,
                    onSelectionChanged = onSelectionChanged,
                    onLongPressChip = onLongPressChip,
                )
            }
        }
    } else {
        LazyRow(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = contentPadding,
        ) {
            items(smartTags, key = { it.id }) { tag ->
                SmartTagChip(tag = tag, isSuggested = tag.id in suggestedIds)
            }
            items(tags, key = { it.id }) { tag ->
                UserTagChip(
                    tag = tag,
                    isSelected = tag.id in selectedIds,
                    multiSelect = multiSelect,
                    selectedIds = selectedIds,
                    onSelectionChanged = onSelectionChanged,
                    onLongPressChip = onLongPressChip,
                )
            }
        }
    }
}

@Composable
private fun SmartTagChip(tag: TagUiModel, isSuggested: Boolean) {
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
        border = if (isSuggested) {
            null
        } else {
            AssistChipDefaults.assistChipBorder(enabled = true)
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = if (isSuggested) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                Color.Transparent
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

@Composable
private fun UserTagChip(
    tag: TagUiModel,
    isSelected: Boolean,
    multiSelect: Boolean,
    selectedIds: Set<Long>,
    onSelectionChanged: (Set<Long>) -> Unit,
    onLongPressChip: (Long) -> Unit,
) {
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
