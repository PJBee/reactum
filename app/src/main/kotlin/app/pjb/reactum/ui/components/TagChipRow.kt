package app.pjb.reactum.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R
import app.pjb.reactum.data.UnifiedTag

/**
 * Horizontally scrollable tag chips: one FilterChip per tag + an "All" chip that clears the
 * filter. Order comes from the API (smart tags first) — never re-sort here. Smart tags
 * (criteria-driven) render with the deeper tertiary tint when selected (design decision 9),
 * carry a decorative sparkle (AutoAwesome) identity icon tinted by the chip's content color,
 * and carry a `smart-tag-chip-$name` testTag; manual chips keep the stable `tag-chip-$name`
 * contract and default styling.
 */
@Composable
fun TagChipRow(
    tags: List<UnifiedTag>,
    activeTag: String?,
    onTagSelected: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = activeTag == null,
            onClick = { onTagSelected(null) },
            label = { Text(stringResource(R.string.all_label)) },
        )
        tags.forEach { tag ->
            val smart = tag.kind == UnifiedTag.Kind.Smart
            FilterChip(
                selected = tag.name == activeTag,
                onClick = { onTagSelected(tag.name) },
                label = { Text(tag.name) },
                leadingIcon =
                    if (smart) {
                        {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier =
                                    Modifier
                                        .size(FilterChipDefaults.IconSize)
                                        .semantics { testTag = "smart-icon" },
                            )
                        }
                    } else {
                        null
                    },
                colors =
                    if (smart) {
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    } else {
                        FilterChipDefaults.filterChipColors()
                    },
                modifier =
                    Modifier.semantics {
                        testTag = if (smart) "smart-tag-chip-${tag.name}" else "tag-chip-${tag.name}"
                    },
            )
        }
    }
}
