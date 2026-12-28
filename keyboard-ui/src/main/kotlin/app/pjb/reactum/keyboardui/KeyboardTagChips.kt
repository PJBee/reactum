package app.pjb.reactum.keyboardui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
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
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp

/**
 * §1: tag filter chips — horizontally scrolling row, All chip clears. Emphasis follows
 * variant C (planning/color-contrast-spec.md §4.4/§4.5): selected chips carry a solid
 * accent fill — `primary`/`onPrimary` for ALL selected chips, smart ([smartTags],
 * criteria-driven) included (user override 2026-12-27: no tertiary tint) — while
 * unselected chips keep the 1.5.0 defaults except the border, which uses `outline` (§4.10).
 * Smart tags carry a decorative sparkle (AutoAwesome) identity icon tinted by the chip's
 * content color and a `smart-tag-chip-$name` testTag; manual chips keep the stable
 * `tag-chip-$name` contract.
 */
@Composable
internal fun KeyboardTagChips(
    tags: List<String>,
    smartTags: Set<String>,
    activeTag: String?,
    onTagSelected: (String?) -> Unit,
    scrollState: ScrollState = rememberScrollState(),
) {
    Row(
        // Wrap-content so the parent Box can center it; fills+scrolls when it overflows.
        modifier =
            Modifier
                .semantics { testTag = "tag-chip-row" }
                .horizontalScroll(scrollState)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = activeTag == null,
            onClick = { onTagSelected(null) },
            label = { Text(stringResource(R.string.all_label)) },
            shapes = ExpressiveChipShapes,
            border = chipBorder(selected = activeTag == null),
            colors = chipColors(),
        )
        tags.forEach { tag ->
            val smart = tag in smartTags
            FilterChip(
                selected = tag == activeTag,
                onClick = { onTagSelected(tag) },
                label = { Text(tag) },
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
                shapes = ExpressiveChipShapes,
                border = chipBorder(selected = tag == activeTag),
                colors = chipColors(),
                modifier =
                    Modifier.semantics {
                        testTag = if (smart) "smart-tag-chip-$tag" else "tag-chip-$tag"
                    },
            )
        }
    }
}

/**
 * Variant C chip emphasis (planning/color-contrast-spec.md §4.4/§4.5, user override
 * 2026-12-27: no tertiary tint — the smart identity is the sparkle icon alone): selected
 * chips carry a solid `primary`/`onPrimary` fill with the leading icon tinted to match
 * (also fixes the 1.5.0 mismatch where a selected chip's icon could be `onSecondaryContainer`).
 */
@Composable
private fun chipColors(): SelectableChipColors =
    FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
    )

/**
 * Unselected border override (§4.10): explicit `outline` instead of the 1.5.0 default
 * `outlineVariant`, which fails the 3:1 control-boundary floor against the panel. Selected
 * and disabled borders keep the component defaults (transparent / faint).
 */
@Composable
private fun chipBorder(selected: Boolean): BorderStroke =
    FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = selected,
        borderColor = MaterialTheme.colorScheme.outline,
    )
