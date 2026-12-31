package app.pjb.reactum.keyboardui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
        ExpressiveTagChip(
            selected = activeTag == null,
            onClick = { onTagSelected(null) },
            label = { Text(stringResource(R.string.all_label)) },
        )
        tags.forEach { tag ->
            val smart = tag in smartTags
            ExpressiveTagChip(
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
                modifier =
                    Modifier.semantics {
                        testTag = if (smart) "smart-tag-chip-$tag" else "tag-chip-$tag"
                    },
            )
        }
    }
}
