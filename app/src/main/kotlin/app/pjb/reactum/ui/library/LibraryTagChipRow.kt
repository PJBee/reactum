package app.pjb.reactum.ui.library

import androidx.compose.foundation.ScrollState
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R
import app.pjb.reactum.data.UnifiedTag
import app.pjb.reactum.ui.components.TagChipRow

// Settled tag-manager spec decision 6: the manage-tags pencil sits in a fixed seat OUTSIDE
// the scrolling chip row. 48dp = M3 minimum interactive component size (guide §8). No
// trailing fade on the tag bar (owner decision 2027-01-01): the Haze glass tint separates
// the chips from the tiles and the viewport clips them at the seat edge.
internal const val TAG_SEAT_WIDTH_DP = 48

/**
 * Trailing alpha-mask width (owner decision 2027-01-01): 32dp ≈ one short chip label —
 * wide enough to soften the seat cut into a visible ramp, narrow enough not to eat the
 * readable chip area. The mask erases chip CONTENT alpha only (DstIn), so the Haze glass
 * underneath stays continuous; no opaque overlay band.
 */
internal const val TAG_FADE_WIDTH_DP = 32

/**
 * Tag filter row (settled spec decision 6): the scrolling [TagChipRow] with the manage-tags
 * button in a FIXED 48dp seat OUTSIDE the chips (never clipped). The seat edge carries a
 * trailing-only ALPHA-mask fade on the chip content (owner decision 2027-01-01, after the
 * opaque surfaceContainer overlay read as a bright band on the Haze glass): the chips fade
 * smoothly into the glass instead of hard-cutting, only while the row can scroll forward.
 * The seat stays transparent so the Haze glass runs unbroken under the button.
 */
@Composable
internal fun TagChipRowWithSeat(
    tags: List<UnifiedTag>,
    activeTag: String?,
    onTagSelected: (String?) -> Unit,
    onOpenTags: () -> Unit,
) {
    // IntrinsicSize.Min: the seat fillMaxHeight child must size to the
    // CHIP row's height — against the Column's remaining-space constraint they
    // would stretch the row over the grid and push cells off-screen.
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        val chipScrollState = rememberScrollState()
        Box(
            Modifier
                .weight(1f)
                .then(tagTrailingFade(chipScrollState)),
        ) {
            TagChipRow(
                tags = tags,
                activeTag = activeTag,
                onTagSelected = onTagSelected,
                scrollState = chipScrollState,
            )
            // Trailing alpha-mask fade only (owner decision 2027-01-01): masks the chip
            // content's own alpha toward the seat (DstIn) so the Haze glass runs unbroken
            // under it. The old opaque surfaceContainer overlay read as a bright band on
            // the glass and is gone; no leading fade.
        }
        // Transparent seat (owner report 2027-01-01: the Haze header didn't include the
        // tag button): a solid surfaceContainer fill painted over the chrome column's
        // glass and read as a flat patch beside the blurred chips. The chip viewport
        // clips chips at the seat's left edge, so the seat stays transparent and the
        // Haze glass runs unbroken under the manage-tags button.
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

/**
 * Trailing-only alpha mask for the chip viewport (owner decision 2027-01-01): erases the
 * chip CONTENT alpha across [TAG_FADE_WIDTH_DP] at the seat edge so chips fade smoothly
 * into the Haze glass instead of hard-cutting at the seat boundary. Active only while the
 * row can scroll forward (overflow and not at end): at rest with overflow the visible
 * trailing chip fades; at scroll end / no overflow the last chip is fully opaque. Offscreen
 * compositing keeps the DstIn mask scoped to the chips — never the button, the glass, or
 * the grid. Visual only: hit testing and semantics of the chips are untouched.
 */
@Composable
private fun tagTrailingFade(scrollState: ScrollState): Modifier {
    if (!scrollState.canScrollForward) return Modifier
    val brush = rememberTrailingFadeBrush()
    return Modifier
        .semantics { testTag = "library-tag-fade" }
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            val width = TAG_FADE_WIDTH_DP.dp.toPx()
            val zoneWidth = width.coerceAtMost(size.width)
            val zoneStart =
                if (layoutDirection == LayoutDirection.Rtl) 0f else size.width - zoneWidth
            drawRect(
                brush = brush,
                topLeft = Offset(zoneStart, 0f),
                size = Size(zoneWidth, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
}

/** Opaque at the zone's inner edge, transparent at the seat edge; mirrored for RTL. */
@Composable
private fun rememberTrailingFadeBrush(): Brush {
    val layoutDirection = LocalLayoutDirection.current
    return remember(layoutDirection) {
        val colors =
            if (layoutDirection == LayoutDirection.Rtl) {
                listOf(Color.Transparent, Color.Black)
            } else {
                listOf(Color.Black, Color.Transparent)
            }
        Brush.horizontalGradient(colors)
    }
}
