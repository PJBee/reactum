package app.pjb.reactum.ui.preview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R
import kotlin.math.cos
import kotlin.math.sin

/** Folding chevron arm length (dp): segment length at the 45° fold extremes — 8dp so the
 *  glyph fits between the tab's sides (sides at [SIDE_X_DP] = 27dp from each edge;
 *  half-span 8·cos 45° ≈ 5.7dp — trivially inside). */
private const val CHEVRON_ARM_DP = 8f

/** Folding chevron stroke width (dp). */
private const val CHEVRON_STROKE_DP = 3f

/** Handle touch row side (dp): the guide §8 48dp floor — square transparent touch target
 *  around the grabber, which sits at the row's bottom edge (welded to the panel top). */
private const val TOUCH_ROW_DP = 48f

// --- Tab silhouette geometry (dp, y down: y=0 the tab top, y=[TAB_HEIGHT_DP] the baseline)
// — a soft bell/browser-tab growing out of the bottom edge: rounded top, sides flowing down
// into feet that thin to nothing at the bottom corners. Proportions and corner character per
// the hand-drawn reference (tmp/drawing.svg); the path itself is [tabPath], every segment
// commented there. The path coordinates are named constants below (AGENTS.md: no bare
// geometry literals); mirrors are [TAB_WIDTH_DP] − x formulas, keeping the symmetry explicit.

/** Tab width (dp): the visual grows past the 48dp touch row's width (the touch target stays
 *  the row; the tab is centred on it). Internal: the sheet's continuous handle line centres
 *  the same silhouette over the panel top (see [PreviewSheet]). */
internal const val TAB_WIDTH_DP = 108f

/** Tab height (dp): the rounded top rises from the baseline feet — the baseline y equals
 *  this value (the feet's ground contact). Height tuned visually to 40dp (width stays
 *  [TAB_WIDTH_DP]; ratio 108÷40 = 2.7:1). Internal: the sheet's line welds
 *  the contour's baseline to the panel top (see [PreviewSheet]). */
internal const val TAB_HEIGHT_DP = 40f

/** Side x (dp): the vertical sides sit here (left; the right mirrors via [TAB_WIDTH_DP]).
 *  Scaled with [TAB_WIDTH_DP] (≈25% of the width: 24·108/96 = 27) so side thickness and
 *  foot arcs keep their visual proportions. Internal: the sheet's line ends its runs at the
 *  foot-arc tangents, derived from this. */
internal const val SIDE_X_DP = 27f

/** Corner radius (dp): ONE radius for all four corners — the top corners are exact 90°
 *  quarter circles (kappa cubics) and the foot arcs true quarter circles of the same radius
 *  (the flat top edge spans [TAB_WIDTH_DP] − 2·[SIDE_X_DP] − 2·[CORNER_R_DP] = 34dp). */
private const val CORNER_R_DP = 10f

/** Foot top y (dp): where each foot arc meets its side — derived so the foot arc stays
 *  tangent to side and baseline at [CORNER_R_DP]: TAB_HEIGHT_DP − CORNER_R_DP. */
private const val FOOT_TOP_Y_DP = TAB_HEIGHT_DP - CORNER_R_DP

/** Top corner cubic handle offset (dp): quarter-arc handle = radius · 0.5523 (kappa) — makes
 *  the corner cubics tangent-continuous like true quarter circles. */
private const val CORNER_K_DP = CORNER_R_DP * 0.5523f

/** Foot arc radius (dp): the foot is a TRUE quarter circle of this radius — the SAME as the
 *  top corners — tangent to the vertical side at [FOOT_TOP_Y_DP] and to the baseline at
 *  [TAB_HEIGHT_DP]; the baseline segment from x=0 out to the arc start keeps the foot tip at
 *  zero thickness (thins to nothing at the bottom corner). Internal: the sheet's line runs
 *  end at the arc tangents (foot-arc start minus this radius), see [PreviewSheet]. */
internal const val FOOT_ARC_R_DP = CORNER_R_DP

/** Chevron canvas height (dp): the canvas spans the tab height, so the glyph centres at
 *  mid-height (40 ÷ 2 = 20dp from the tab top). */
private const val CHEVRON_CANVAS_DP = 40f

/**
 * Persistent preview handle: a CENTERED SOFT TAB — a bell/browser-tab silhouette growing out
 * of the drawer's bottom edge ([tabPath]: rounded top, sides flowing down into feet that
 * thin to nothing at the bottom corners; surfaceContainer fill, NO outline of its own —
 * the single continuous handle line is drawn sheet-level over the unit, see [PreviewSheet]),
 * [TAB_WIDTH_DP]×[TAB_HEIGHT_DP] (wider than tall) aligned
 * BottomCenter in the touch box, the space above it transparent. The tab holds the folding
 * chevron (centred at mid-height; Material KeyboardArrow fold: apex up (^) collapsed, flat
 * at half progress, apex down (v) expanded). No full-width band surface: the tab is the
 * drawer's handle — a vertical drag reports raw finger deltas and the release velocity so
 * the host sheet can drive its progress 1:1 with the finger; tap toggles as fallback. The
 * tab's baseline sits at the drawer's bottom edge: the sheet anchors flush against the host's
 * content bottom (see [PreviewSheet]), and the touch row [TOUCH_ROW_DP] (guide §8 48dp
 * floor) matches the strip height, so the row's bottom edge stays welded to the panel's top
 * edge — over which the sheet draws the single continuous handle line (full-width runs that
 * curve up over this silhouette, see [PreviewSheet]). The chevron reads the sheet's
 * continuous [progress], so the fold tracks
 * the finger and the settle spring — the sheet tracks the finger, the chevron tracks the
 * sheet.
 */
@Composable
fun HandleBar(
    progress: Float,
    onGrab: () -> Unit,
    onDrag: (deltaYPx: Float) -> Unit,
    onRelease: (velocityYPxPerSec: Float) -> Unit,
    onReleaseCancel: () -> Unit,
    onTapToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val handleLabel = stringResource(R.string.preview_keyboard)
    // Gesture callbacks change identity every recomposition; the gesture modifier must not go stale.
    val currentOnGrab by rememberUpdatedState(onGrab)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnRelease by rememberUpdatedState(onRelease)
    val currentOnReleaseCancel by rememberUpdatedState(onReleaseCancel)
    val currentOnTapToggle by rememberUpdatedState(onTapToggle)
    Box(modifier = modifier.semantics { testTag = "handle-bar" }) {
        // Outer node carries "handle-bar"; the interactive node carries "handle-bar-expand".
        // (A clickable node merges descendant semantics — tags must live on distinct nodes.)
        // Touch box: 108×48dp — the tab's width, so the tab's size request is never
        // constrained by the parent (a 48dp-wide parent would clip the 108dp tab box and the
        // path would spill); its 48dp height is the guide §8 touch floor and == the strip
        // height, with the bottom edge welded to the handle row's bottom (== panel top ==
        // the sheet's bottom when collapsed) — the tab's baseline sits at the box bottom at
        // every progress, the 8dp gap above the tab transparent.
        Box(
            modifier =
                Modifier
                    .size(width = TAB_WIDTH_DP.dp, height = TOUCH_ROW_DP.dp)
                    .clip(TouchTabShape)
                    .previewHandleDrag(
                        onGrab = { currentOnGrab() },
                        onDrag = { deltaYPx -> currentOnDrag(deltaYPx) },
                        onRelease = { velocityYPxPerSec -> currentOnRelease(velocityYPxPerSec) },
                        onReleaseCancel = { currentOnReleaseCancel() },
                    ).clickable { currentOnTapToggle() }
                    .semantics {
                        testTag = "handle-bar-expand"
                        contentDescription = handleLabel
                    },
            contentAlignment = Alignment.BottomCenter,
        ) {
            // The grabber: a soft tab growing out of the drawer's bottom edge — 108×40dp
            // (height tuned visually), BottomCenter in the touch box (same
            // width; the 8dp gap above the tab stays transparent; the baseline sits at the
            // row bottom == panel top). Fill surfaceContainer ONLY (same surface as the
            // preview panel — no tonal step) — no outline here:
            // the single continuous handle line (full-width runs curving up over this
            // silhouette) is drawn sheet-level in [PreviewSheet]'s PreviewTopLine, over the
            // unit; a per-tab outline would draw a line along the baseline and T-junction
            // the sheet's line at the feet.
            // Theme color read in composable context (the draw lambda is not composable).
            val fillColor = MaterialTheme.colorScheme.surfaceContainer
            Box(modifier = Modifier.size(width = TAB_WIDTH_DP.dp, height = TAB_HEIGHT_DP.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Fill: the silhouette closed along the baseline — the baseline chord is
                    // fill-only, never stroked (the sheet's line meets the feet at the tips).
                    val fill = tabPath().apply { close() }
                    drawPath(fill, fillColor)
                }
                // Chevron centred horizontally; the canvas spans the tab height so the glyph
                // centres at mid-height (40 ÷ 2 = 20dp from the tab top), clear of the foot
                // flare (which starts at FOOT_TOP_Y_DP).
                FoldingChevron(
                    progress = progress,
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(CHEVRON_CANVAS_DP.dp),
                )
            }
        }
    }
}

/**
 * The tab silhouette as an OPEN [Path] (dp, y down: y=0 the tab top, y=TAB_HEIGHT_DP the
 * baseline): a soft bell/browser-tab — flat top with exact 90° quarter-circle corners
 * ([CORNER_R_DP], kappa cubics), vertical sides, feet flowing down and thinning to nothing
 * at the bottom corners. Every number is multiplied by 1.dp.toPx(); no close() — the fill
 * copy adds it (the baseline chord is fill-only, never stroked). Symmetric about the
 * centre; every join tangent-smooth (no visible corners), every segment commented.
 */
private fun DrawScope.tabPath(): Path = Path().apply { tabPathOn(density) } // DrawScope.density is the px-per-dp Float

/**
 * The same silhouette on this [Path]: every coordinate is its dp constant × 1dp in px
 * ([scale]), placed with the silhouette's top-left corner at ([left], [top]) px (both default
 * to the origin: [HandleBar]'s fill copy and [TouchTabShape] build at the origin; the
 * sheet's continuous handle line builds it centred on the panel top, see [PreviewSheet]).
 * Separated from [DrawScope.tabPath] so [TouchTabShape] can reuse it.
 */
internal fun Path.tabPathOn(
    scale: Float,
    left: Float = 0f,
    top: Float = 0f,
    includeFootBaseline: Boolean = true,
) {
    val dp = scale
    val footR = FOOT_ARC_R_DP * dp
    // Left foot arc centre, in silhouette-local x (the placement offsets are added per use):
    // FOOT_ARC_R_DP below the side top, so the arc is tangent to the side (vertical) and to
    // the baseline (horizontal) — a true quarter circle. The RIGHT foot mirrors this LOCAL
    // value about the tab centre ([TAB_WIDTH_DP] − x), never the placed one.
    val footCxLocal = SIDE_X_DP * dp - footR
    val footCx = left + footCxLocal
    if (includeFootBaseline) {
        // Fill copy: start at the foot tip and run the baseline foot segment into the arc
        // tangent, so close() chords back across the baseline (the foot thins to nothing).
        moveTo(left, top + TAB_HEIGHT_DP * dp) // baseline left corner — the foot thins to nothing here
        lineTo(footCx, top + TAB_HEIGHT_DP * dp) // baseline foot segment, tangent into the arc
    }
    // Outline copy (includeFootBaseline = false): no moveTo — the baseline foot segment is
    // fill-only, never stroked (a stroked foot segment would be a line along the tab's
    // bottom), and the caller has already placed the current point at the left arc tangent
    // so the stroke stays ONE subpath (arcTo joins from the current point; an empty path
    // starts the arc's own subpath).
    // Left foot: quarter circle (radius [FOOT_ARC_R_DP]) from the baseline up to the
    // side — centre (footCx, top + FOOT_TOP_Y_DP): start angle 90° (baseline point), sweep
    // −90° up to the side point, matching the current point for a tangent join.
    arcTo(
        rect =
            Rect(
                left = footCx - footR,
                top = top + (FOOT_TOP_Y_DP - FOOT_ARC_R_DP) * dp,
                right = footCx + footR,
                bottom = top + (FOOT_TOP_Y_DP + FOOT_ARC_R_DP) * dp,
            ),
        startAngleDegrees = 90f,
        sweepAngleDegrees = -90f,
        forceMoveTo = false,
    )
    lineTo(left + SIDE_X_DP * dp, top + CORNER_R_DP * dp) // left side up to the corner arc
    // Left top corner: exact 90° quarter circle (radius [CORNER_R_DP], kappa handles) —
    // vertical tangent at the side, horizontal at the top edge (y = top).
    cubicTo(
        left + SIDE_X_DP * dp,
        top + (CORNER_R_DP - CORNER_K_DP) * dp,
        left + (SIDE_X_DP + CORNER_R_DP - CORNER_K_DP) * dp,
        top,
        left + (SIDE_X_DP + CORNER_R_DP) * dp,
        top,
    )
    lineTo(left + (TAB_WIDTH_DP - SIDE_X_DP - CORNER_R_DP) * dp, top) // flat top edge
    // Right top corner (mirror of the left): top edge → side, same quarter circle.
    cubicTo(
        left + (TAB_WIDTH_DP - SIDE_X_DP - CORNER_R_DP + CORNER_K_DP) * dp,
        top,
        left + (TAB_WIDTH_DP - SIDE_X_DP) * dp,
        top + (CORNER_R_DP - CORNER_K_DP) * dp,
        left + (TAB_WIDTH_DP - SIDE_X_DP) * dp,
        top + CORNER_R_DP * dp,
    )
    lineTo(left + (TAB_WIDTH_DP - SIDE_X_DP) * dp, top + FOOT_TOP_Y_DP * dp) // right side
    // Right foot: mirror quarter circle (centre mirrored about the tab centre): from the
    // side down to the baseline — centre (left + TAB_WIDTH_DP − footCxLocal, top +
    // FOOT_TOP_Y_DP): start 180° (side point), sweep −90° to the baseline foot segment.
    arcTo(
        rect =
            Rect(
                left = (left + TAB_WIDTH_DP * dp - footCxLocal) - footR,
                top = top + (FOOT_TOP_Y_DP - FOOT_ARC_R_DP) * dp,
                right = (left + TAB_WIDTH_DP * dp - footCxLocal) + footR,
                bottom = top + (FOOT_TOP_Y_DP + FOOT_ARC_R_DP) * dp,
            ),
        startAngleDegrees = 180f,
        sweepAngleDegrees = -90f,
        forceMoveTo = false,
    )
    if (includeFootBaseline) {
        lineTo(left + TAB_WIDTH_DP * dp, top + TAB_HEIGHT_DP * dp) // baseline foot segment to the corner
    }
}

/**
 * The tab silhouette as a [Shape], for clipping the touch box's indication to the tab: the
 * touch box is taller than the tab (48dp floor vs 40dp tab), so the outline is translated to
 * the box bottom — a tap highlights only the silhouette, never the transparent gap or the
 * flare's outside corners.
 */
private object TouchTabShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline =
        Outline.Generic(
            Path().apply {
                tabPathOn(density.density)
                translate(Offset(0f, size.height - TAB_HEIGHT_DP * density.density))
            },
        )
}

/**
 * Progress-driven folding chevron: two segments meeting at an apex, sized to the Material
 * KeyboardArrowUp/Down glyph proportions (verified from icons-core: outer polyline 12 wide
 * by 6 tall in a 24 viewport → 45° segments at the extremes). Hinge fold: both arms keep
 * constant length and pivot at the apex, whose swing angle sweeps 45°·(1 − 2·progress) from
 * up (progress 0, ^) through flat (0.5) to down (1, v) while the endpoints sweep outward on
 * unfolding, widening the glyph. The apexDy/2 split keeps the glyph's bounding box vertically
 * centered at every progress; [progress] is clamped defensively to [0, 1].
 */
@Composable
private fun FoldingChevron(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(
        modifier =
            modifier
                .semantics { testTag = "handle-chevron" }
                .fillMaxSize(),
    ) {
        val arm = CHEVRON_ARM_DP.dp.toPx()
        // π/4 rad = 45°: the KeyboardArrow segment angle at the fold extremes; (1 − 2p) swings
        // it from up (+45°) through flat (0°) to down (−45°).
        val angle = Math.PI.toFloat() / 4f * (1f - 2f * progress.coerceIn(0f, 1f))
        // sin projection: vertical offset of the apex from the endpoints' line (arm length fixed).
        val apexDy = arm * sin(angle)
        val centerX = size.width / 2f
        val centerY = size.height / 2f
        val path =
            Path().apply {
                // cos projection: endpoint horizontal half-span, sweeping outward as the fold
                // opens; apexDy/2 straddle keeps the glyph bbox vertically centered.
                moveTo(centerX - arm * cos(angle), centerY + apexDy / 2f)
                lineTo(centerX, centerY - apexDy / 2f)
                lineTo(centerX + arm * cos(angle), centerY + apexDy / 2f)
            }
        drawPath(
            path = path,
            color = color,
            style =
                Stroke(
                    width = CHEVRON_STROKE_DP.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
        )
    }
}

/**
 * Vertical-drag gesture adapter for the handle strip: reports raw finger deltas and the
 * release velocity (EMA of per-event velocity, ignoring single-event spikes) so the host
 * sheet drives its progress 1:1 with the finger.
 */
private fun Modifier.previewHandleDrag(
    onGrab: () -> Unit,
    onDrag: (deltaYPx: Float) -> Unit,
    onRelease: (velocityYPxPerSec: Float) -> Unit,
    onReleaseCancel: () -> Unit,
): Modifier =
    pointerInput(Unit) {
        var lastNanos = 0L
        var velocityYPxPerSec = 0f
        detectVerticalDragGestures(
            onDragStart = {
                lastNanos = 0L
                velocityYPxPerSec = 0f
                onGrab()
            },
            onDragEnd = { onRelease(velocityYPxPerSec) },
            onDragCancel = { onReleaseCancel() },
            onVerticalDrag = { _, dragAmountPx ->
                val now = System.nanoTime()
                val dtSec = (now - lastNanos) / 1_000_000_000f
                lastNanos = now
                if (dtSec > 0f) {
                    velocityYPxPerSec = 0.5f * velocityYPxPerSec + 0.5f * (dragAmountPx / dtSec)
                }
                onDrag(dragAmountPx)
            },
        )
    }
