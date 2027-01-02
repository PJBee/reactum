package app.pjb.reactum.ui.components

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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R
import app.pjb.reactum.data.UnifiedTag
import app.pjb.reactum.keyboardui.ExpressiveTagChip

/**
 * Horizontally scrollable tag chips: one FilterChip per tag + an "All" chip that clears the
 * filter. Order comes from the API (smart tags first) — never re-sort here. Emphasis follows
 * variant C (planning/color-contrast-spec.md §4.4/§4.5, user override 2026-12-27): selected
 * chips carry a solid `primary`/`onPrimary` fill — smart (criteria-driven) tags included —
 * while unselected chips keep the 1.5.0 defaults except the border, which uses `outline`
 * (§4.10: the default `outlineVariant` border is under the 3:1 control-boundary floor).
 * Smart tags carry a decorative sparkle (AutoAwesome) identity icon (tinted by the chip's
 * content color, so it follows `onPrimary` when selected) and a `smart-tag-chip-$name`
 * testTag; manual chips keep the stable `tag-chip-$name` contract. [scrollState] is hoistable
 * so a hosting wrapper can read the scroll position; the row carries the stable
 * `library-tag-chip-row` testTag (distinct from the keyboard's `tag-chip-row` — both can be
 * composed in one app tree via the preview panel). [trailingContentPadding] adds scroll
 * content space after the last chip so a floating trailing control (library's manage-tags
 * circle) never parks a chip under it.
 */
@Composable
fun TagChipRow(
    tags: List<UnifiedTag>,
    activeTag: String?,
    onTagSelected: (String?) -> Unit,
    scrollState: ScrollState = rememberScrollState(),
    modifier: Modifier = Modifier,
    trailingContentPadding: Dp = 0.dp,
) {
    Row(
        modifier =
            modifier
                .semantics { testTag = "library-tag-chip-row" }
                .horizontalScroll(scrollState)
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .padding(end = trailingContentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ExpressiveTagChip(
            selected = activeTag == null,
            onClick = { onTagSelected(null) },
            label = { Text(stringResource(R.string.all_label)) },
        )
        tags.forEach { tag ->
            val smart = tag.kind == UnifiedTag.Kind.Smart
            ExpressiveTagChip(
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
                modifier =
                    Modifier.semantics {
                        testTag = if (smart) "smart-tag-chip-${tag.name}" else "tag-chip-${tag.name}"
                    },
            )
        }
    }
}
