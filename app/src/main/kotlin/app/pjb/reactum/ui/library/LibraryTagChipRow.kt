package app.pjb.reactum.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R
import app.pjb.reactum.data.UnifiedTag
import app.pjb.reactum.keyboardui.HorizontalScrollEdgeFades
import app.pjb.reactum.ui.components.TagChipRow

// Settled tag-manager spec decision 6: the manage-tags pencil sits in a fixed seat OUTSIDE
// the scrolling chip row. 48dp = M3 minimum interactive component size (guide §8); the
// trailing fade is narrower (40dp) — a soft vignette over the chips ahead of the seat,
// not a seat-width gradient (owner report 2026-12-31: full-width white wash read as a bar).
internal const val TAG_SEAT_WIDTH_DP = 48
internal const val TAG_FADE_WIDTH_DP = 40

/**
 * Tag filter row (settled spec decision 6): the scrolling [TagChipRow] with the manage-tags
 * pencil in a FIXED 48dp seat OUTSIDE the chips (never clipped); a soft surfaceContainer
 * trailing fade lets chips slide under the seat instead of hitting a hard edge — end-edge
 * only via the shared [HorizontalScrollEdgeFades] (owner report 2026-12-31: the leading-edge
 * fade washed the clipped selected chip white at scroll end; peeking content signals the
 * hidden side, so the fade is an affordance for content ahead only).
 */
@Composable
internal fun TagChipRowWithSeat(
    tags: List<UnifiedTag>,
    activeTag: String?,
    onTagSelected: (String?) -> Unit,
    onOpenTags: () -> Unit,
) {
    // IntrinsicSize.Min: the fade/seat fillMaxHeight children must size to the
    // CHIP row's height — against the Column's remaining-space constraint they
    // would stretch the row over the grid and push cells off-screen.
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        // Hoisted so the edge fades read where chips hide (snapshot-observed).
        val chipScrollState = rememberScrollState()
        Box(Modifier.weight(1f)) {
            TagChipRow(
                tags = tags,
                activeTag = activeTag,
                onTagSelected = onTagSelected,
                scrollState = chipScrollState,
            )
            HorizontalScrollEdgeFades(
                chipScrollState.canScrollForward,
                fadeWidth = TAG_FADE_WIDTH_DP.dp,
                endTestTag = "library-fade-end",
            )
        }
        // Transparent seat (owner report 2027-01-01: the Haze header didn't include the
        // tag button): a solid surfaceContainer fill painted over the chrome column's
        // glass and read as a flat patch beside the blurred chips. The chip viewport
        // clips chips at the seat's left edge and the 40dp trailing fade veils the
        // approach, so the seat stays transparent and the Haze glass runs unbroken
        // under the manage-tags button.
        Box(
            modifier = Modifier.width(TAG_SEAT_WIDTH_DP.dp).fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            IconButton(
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
