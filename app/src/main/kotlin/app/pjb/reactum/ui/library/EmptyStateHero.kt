package app.pjb.reactum.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Hero footprint: large enough to read as a brand mark above the headline, small enough
 * to never crowd the (single-line) empty-library copy. 96dp = 2x the 48dp touch-target
 * floor, matching the visual weight of a section icon in the other empty states. */
private const val HERO_SIZE_DP = 96

// Custom seven-petal bloom (owner decision 2026-12-29: MaterialShapes offers a fixed
// 8-petal Flower and RoundedPolygon.toShape() yields an unrotatable phase on device, so
// the hero is drawn here with explicit polar geometry instead). Geometry: 2 * PETALS
// vertices alternating an outer tip (radius R) and an inner valley (VALLEY_RATIO * R)
// around the box center; vertex i sits at angle -90 deg + i * (180/PETALS) deg, so the
// FIRST vertex is an outer tip at exactly north (12 o'clock) and tips/valleys interleave
// every 360/(2*PETALS) deg. The sharp star is smoothed into soft petals by walking the
// vertex ring with quadratic curves whose control points are the vertices and whose end
// points are edge midpoints (classic rounded-polygon construction); no path effect needed.
private const val PETALS = 7
private const val VALLEY_RATIO = 0.45f
private const val MID_PUSH = 1.4f

/**
 * The empty-state hero: a seven-petal bloom drawn on a [Canvas] with explicit polar
 * geometry (see constants above), tied to the app's flower mark (the same silhouette
 * family as the IME open-app icon, guide §8) so the shape carries meaning, never
 * ad-hoc decoration. Static by design: the morph animation was preview-only evidence —
 * an always-running morph behind a static message would be gratuitous motion (guide §3).
 *
 * Accessibility: [Canvas] carries no semantics, so TalkBack never announces the shape
 * (decorative, guide §8); the headline text remains the accessible content of the empty
 * state. The `primaryContainer` fill reads on the `surfaceContainer` canvas in light,
 * dark, and dynamic color.
 */
@Composable
internal fun EmptyStateHero(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primaryContainer
    Box(
        modifier
            .size(HERO_SIZE_DP.dp)
            .drawBehind {
                val width = size.width
                val centerX = width / 2f
                val centerY = width / 2f
                val outerRadius = width / 2f
                val valleyRadius = outerRadius * VALLEY_RATIO
                val count = PETALS * 2
                val xs = FloatArray(count)
                val ys = FloatArray(count)
                repeat(count) { i ->
                    val angle = -PI.toFloat() / 2f + i.toFloat() * (PI.toFloat() / PETALS)
                    val radius = if (i % 2 == 0) outerRadius else valleyRadius
                    xs[i] = centerX + radius * cos(angle)
                    ys[i] = centerY + radius * sin(angle)
                }
                // Start where the last quadratic ends: the pushed midpoint of edge
                // (count - 1) -> 0, so the ring closes smoothly.
                val bloom = Path()
                bloom.moveTo(
                    centerX + ((xs[count - 1] + xs[0]) / 2f - centerX) * MID_PUSH,
                    centerY + ((ys[count - 1] + ys[0]) / 2f - centerY) * MID_PUSH,
                )
                repeat(count) { i ->
                    val next = (i + 1) % count
                    // The curve endpoint (edge midpoint) is pushed outward along its
                    // radius by MID_PUSH so each quadratic bulges into a plump petal
                    // lobe instead of hugging the sharp star edge; the vertex stays the
                    // control point, which keeps every tip rounded and at full radius.
                    val mx = centerX + ((xs[i] + xs[next]) / 2f - centerX) * MID_PUSH
                    val my = centerY + ((ys[i] + ys[next]) / 2f - centerY) * MID_PUSH
                    bloom.quadraticTo(xs[i], ys[i], mx, my)
                }
                bloom.close()
                drawIntoCanvas { canvas ->
                    canvas.drawPath(bloom, Paint().apply { this.color = color })
                }
            },
    )
}
