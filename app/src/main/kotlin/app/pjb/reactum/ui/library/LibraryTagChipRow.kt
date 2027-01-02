package app.pjb.reactum.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R
import app.pjb.reactum.data.UnifiedTag
import app.pjb.reactum.ui.components.TagChipRow

/**
 * Visible tonal circle of the floating manage-tags button: the stock M3
 * [FilledTonalIconButton] container size (guide §8: 40dp container inside a 48dp
 * minimum touch target).
 */
internal const val TAG_BUTTON_CIRCLE_DP = 40

/** Row edge → circle inset; echoes the chip row's 8dp resting inset. */
internal const val TAG_BUTTON_END_MARGIN_DP = 8

/** Gap kept between the last chip and the circle when fully scrolled clear. */
internal const val TAG_BUTTON_CLEAR_GAP_DP = 8

/**
 * Trailing scroll content space for the chip row: end margin + circle + clear gap = 56dp,
 * so the last chip can always scroll fully clear of the floating button (and short content
 * never parks a chip under it).
 */
internal val TAG_ROW_TRAILING_CONTENT_DP =
    (TAG_BUTTON_END_MARGIN_DP + TAG_BUTTON_CIRCLE_DP + TAG_BUTTON_CLEAR_GAP_DP).dp

/**
 * Tag filter row (settled spec decision 6, owner pick 2027-01-01): the full-width scrolling
 * [TagChipRow] with the manage-tags button as a floating circular tonal control pinned at
 * the trailing edge, OVER the chips. No reserved seat, no clip wall, no fade/opaque overlay:
 * chips scroll edge-to-edge and pass under the circle; the trailing content padding
 * ([TAG_ROW_TRAILING_CONTENT_DP]) keeps the last chip clear of the circle at scroll end.
 * The stock 48dp touch halo overflows the 40dp wrapper invisibly (nothing clips), so the
 * row keeps the chip row's height and the grid is not pushed.
 */
@Composable
internal fun TagChipRowWithFloatingButton(
    tags: List<UnifiedTag>,
    activeTag: String?,
    onTagSelected: (String?) -> Unit,
    onOpenTags: () -> Unit,
) {
    Box(Modifier.fillMaxWidth()) {
        TagChipRow(
            tags = tags,
            activeTag = activeTag,
            onTagSelected = onTagSelected,
            scrollState = rememberScrollState(),
            modifier = Modifier.fillMaxWidth(),
            trailingContentPadding = TAG_ROW_TRAILING_CONTENT_DP,
        )
        // Wrapper pins the visible circle at the trailing edge; the button's 48dp touch
        // halo overflows it invisibly, keeping the row height at the chip row's height.
        Box(
            modifier =
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = TAG_BUTTON_END_MARGIN_DP.dp)
                    .size(TAG_BUTTON_CIRCLE_DP.dp),
            contentAlignment = Alignment.Center,
        ) {
            FilledTonalIconButton(
                onClick = onOpenTags,
                modifier = Modifier.semantics { testTag = "manage-tags" },
            ) {
                Icon(
                    // Stock tag glyph (price-tag silhouette) instead of the pencil: the
                    // action manages tags, so the icon should name the domain.
                    imageVector = Icons.Filled.LocalOffer,
                    contentDescription = stringResource(R.string.manage_tags),
                )
            }
        }
    }
}
