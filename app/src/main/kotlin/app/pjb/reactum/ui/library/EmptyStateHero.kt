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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star

/** Hero footprint: large enough to read as a brand mark above the headline, small enough
 * to never crowd the (single-line) empty-library copy. 96dp = 2x the 48dp touch-target
 * floor, matching the visual weight of a section icon in the other empty states. */
private const val HERO_SIZE_DP = 96

// Six-petal brand mark (owner decision 2026-12-29: "don't love the 8-petal flower" — six
// won over seven for symmetric spacing at 96dp). A rounded star with PETALS tips:
// innerRadius is the valley depth (fraction of the tip radius), PETAL_ROUNDING the shared
// corner radius that swells the star into petals; normalized() fits the unit box.
// graphics-shapes' star places its first tip east, so the draw rotates a petal up (below),
// matching the app's flower mark orientation.
private const val PETALS = 6
private const val VALLEY_RADIUS = 0.45f
private const val PETAL_ROUNDING = 0.5f

/** graphics-shapes places the first star tip east; rotate a petal up to match the mark. */
private const val PETAL_UP_ROTATION_DEG = -90f

private val sixPetalStar: RoundedPolygon =
    RoundedPolygon.star(
        numVerticesPerRadius = PETALS,
        innerRadius = VALLEY_RADIUS,
        rounding = CornerRounding(radius = PETAL_ROUNDING),
    )

/** normalized() fits the star into the unit box the shape seam expects. */
private val sixPetalPolygon: RoundedPolygon = sixPetalStar.normalized()

/**
 * The empty-state hero: a six-petal bloom built with `androidx.graphics.shapes.RoundedPolygon`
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
            .clip(sixPetalPolygon.toShape())
            .background(MaterialTheme.colorScheme.primaryContainer)
            .graphicsLayer { rotationZ = PETAL_UP_ROTATION_DEG },
    )
}
