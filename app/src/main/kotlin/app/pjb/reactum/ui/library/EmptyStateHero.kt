package app.pjb.reactum.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star

/** Hero footprint: large enough to read as a brand mark above the headline, small enough
 * to never crowd the (single-line) empty-library copy. 96dp = 2x the 48dp touch-target
 * floor, matching the visual weight of a section icon in the other empty states. */
private const val HERO_SIZE_DP = 96

// Seven-petal brand mark (owner decision 2026-12-29, superseding six: "make it 7 petals").
// Geometry: 2 * PETALS vertices alternating tip (radius 1) and valley (VALLEY_RADIUS)
// around the unit box; CornerRounding swells the star into petals. Measured on device
// 2026-12-29 (pixel silhouette): star()'s first tip lands half a step past north
// (102.86 deg, upper-left), so the unrotated silhouette reads tip-up-left, not tip-north.
// The north fix needs a rotation the public API cannot apply here: graphicsLayer/
// Modifier.rotate measured no-op on this node (pixel-identical silhouettes across four
// verified installs), Outline hides its path, graphics-shapes features are internal, and
// the polar-radii factory degenerates. Orientation fix pending; do not trust comments
// claiming star() starts north.
private const val PETALS = 7
private const val VALLEY_RADIUS = 0.45f
private const val PETAL_ROUNDING = 0.5f

// The polar-radii factory renders degenerate geometry for this input set (verified on
// device 2026-12-29: empty clip), so the bloom uses star(): numVerticesPerRadius = PETALS
// yields exactly 2 * PETALS alternating tip/valley vertices. Rounding is uniform because
// the public factory's per-vertex list is corner-paired and cannot differentiate tips
// from valleys without that degeneration; petal definition comes from VALLEY_RADIUS.
private val sevenPetalStar: RoundedPolygon =
    RoundedPolygon.star(
        numVerticesPerRadius = PETALS,
        innerRadius = VALLEY_RADIUS,
        rounding = CornerRounding(radius = PETAL_ROUNDING),
    )

/** normalized() fits the star into the unit box the shape seam expects. */
private val sevenPetalPolygon: RoundedPolygon = sevenPetalStar.normalized()

/**
 * The empty-state hero: a seven-petal bloom built with `androidx.graphics.shapes.RoundedPolygon`
 * (transitive graphics-shapes, the same library material3's own `MaterialShapes` uses) and
 * drawn via the public `RoundedPolygon.toShape()` seam. Tied to the app's flower mark (the
 * same silhouette family as the IME open-app icon, guide §8) so the shape carries meaning,
 * never ad-hoc decoration. Static by design: the morph animation was preview-only evidence —
 * an always-running morph behind a static message would be gratuitous motion (guide §3).
 *
 * Accessibility: the shape is drawn via clip+background with no semantics, so TalkBack
 * never announces it (decorative, guide §8); the headline text remains the accessible
 * content of the empty state. The `primaryContainer` fill reads on the
 * `surfaceContainer` canvas in light, dark, and dynamic color.
 *
 * Containment: the `@ExperimentalMaterial3ExpressiveApi` opt-in (`toShape`) is localized to
 * this file plus the single swap site in [EmptyState].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun EmptyStateHero(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(HERO_SIZE_DP.dp)
            .clip(sevenPetalPolygon.toShape())
            .background(MaterialTheme.colorScheme.primaryContainer),
    )
}
