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
import androidx.compose.ui.graphics.drawscope.clipPath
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
 *  glyph fits between the tab's sides (24dp apart; half-span 8·cos 45° ≈ 5.7dp). */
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

/** Tab width (dp): 2:1 with its height — the visual grows past the 48dp touch row's width
 *  (the touch target stays the row; the tab is centred on it). */
private const val TAB_WIDTH_DP = 96f

/** Tab height (dp): the rounded top rises from the baseline feet — the baseline y equals
 *  this value (the feet's ground contact). Height tuned visually to 40dp (width stays
 *  [TAB_WIDTH_DP]; the ratio is deliberately no longer 2:1). */
private const val TAB_HEIGHT_DP = 40f

/** Side x (dp): the vertical sides sit here (left; the right mirrors via [TAB_WIDTH_DP]). */
private const val SIDE_X_DP = 24f

/** Corner radius (dp): ONE radius for all four corners — the top corners are exact 90°
 *  quarter circles (kappa cubics) and the foot arcs true quarter circles of the same radius
 *  (the flat top edge spans [TAB_WIDTH_DP] − 2·[SIDE_X_DP] − 2·[CORNER_R_DP] = 28dp). */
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
 *  zero thickness (thins to nothing at the bottom corner). */
private const val FOOT_ARC_R_DP = CORNER_R_DP

/** Chevron canvas height (dp): the canvas spans the tab height, so the glyph centres at
 *  mid-height (40 ÷ 2 = 20dp from the tab top). */
private const val CHEVRON_CANVAS_DP = 40f

/** Outline stroke width (dp): 2dp centred on the open path, clipped to the fill interior —
 *  the outer half is cut away, leaving a 1dp visible line. */
private const val OUTLINE_STROKE_DP = 2f

/**
 * Persistent preview handle: a CENTERED SOFT TAB — a bell/browser-tab silhouette growing out
 * of the drawer's bottom edge ([tabPath]: rounded top, sides flowing down into feet that
 * thin to nothing at the bottom corners; surfaceContainerHigh fill with a 1dp
 * onSurfaceVariant outline), [TAB_WIDTH_DP]×[TAB_HEIGHT_DP] (wider than tall) aligned
 * BottomCenter in the touch box, the space above it transparent. The tab holds the folding
 * chevron (centred at mid-height; Material KeyboardArrow fold: apex up (^) collapsed, flat
 * at half progress, apex down (v) expanded). No full-width band surface: the tab is the
 * drawer's handle — a vertical drag reports raw finger deltas and the release velocity so
 * the host sheet can drive its progress 1:1 with the finger; tap toggles as fallback. The
 * tab's baseline sits at the drawer's bottom edge: the sheet anchors flush against the host's
 * content bottom (see [PreviewSheet]), and the touch row [TOUCH_ROW_DP] (guide §8 48dp
 * floor) matches the strip height, so the row's bottom edge stays welded to the panel's top
 * edge — which also carries the extended full-width border line (see [HandleStrip] in
 * [PreviewSheet]). The chevron reads the sheet's continuous [progress], so the fold tracks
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
        // Touch box: 96×48dp — the tab's width, so the tab's size request is never
        // constrained by the parent (a 48dp-wide parent would clip the 96dp tab box and the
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
            // The grabber: a soft tab growing out of the drawer's bottom edge — 96×40dp
            // (height tuned visually, width unchanged), BottomCenter in the touch box (same
            // width; the 8dp gap above the tab stays transparent; the baseline sits at the
            // row bottom == panel top). Fill surfaceContainerHigh +
            // 1dp onSurfaceVariant outline (the fill alone reads ~1.1:1 on the tinted
            // canvas); drawn in a Canvas, NOT Modifier.border — a border would draw a line
            // along the baseline.
            // Theme colors read in composable context (the draw lambda is not composable).
            val fillColor = MaterialTheme.colorScheme.surfaceContainerHigh
            val outlineColor = MaterialTheme.colorScheme.onSurfaceVariant
            Box(modifier = Modifier.size(width = TAB_WIDTH_DP.dp, height = TAB_HEIGHT_DP.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Fill: the silhouette closed along the baseline.
                    val fill = tabPath().apply { close() }
                    drawPath(fill, fillColor)
                    // Outline: the OPEN path stroked 2dp, clipped to the fill interior — the
                    // outer half of the stroke is cut away, leaving a 1dp visible line and no
                    // line along the bottom edge.
                    clipPath(fill) {
                        drawPath(
                            path = tabPath(),
                            color = outlineColor,
                            style = Stroke(width = OUTLINE_STROKE_DP.dp.toPx()),
                        )
                    }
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
 * The tab silhouette as an OPEN [Path] (dp, y down: y=0 the tab top, y=32 the baseline): a
 * soft bell/browser-tab — flat top with exact 90° quarter-circle corners ([CORNER_R_DP],
 * kappa cubics), vertical sides, feet flowing down and thinning to nothing at the bottom
 * corners. Every number is multiplied by 1.dp.toPx(); no close() — the caller adds it for
 * the fill copy (the baseline) and draws this open path for the outline. Symmetric about the
 * centre; every join tangent-smooth (no visible corners), every segment commented.
 */
private fun DrawScope.tabPath(): Path = Path().apply { tabPathOn(density) } // DrawScope.density is the px-per-dp Float

/**
 * The same silhouette on this [Path]: every coordinate is its dp constant × 1dp in px
 * ([density]). Separated from [DrawScope.tabPath] so [TouchTabShape] can reuse it.
 */
private fun Path.tabPathOn(scale: Float) {
    val dp = scale
    val footR = FOOT_ARC_R_DP * dp
    // Left foot arc centre: FOOT_ARC_R_DP below the side top, so the arc is tangent to
    // the side (vertical) and to the baseline (horizontal) — a true quarter circle.
    val footCx = SIDE_X_DP * dp - footR
    moveTo(0f, TAB_HEIGHT_DP * dp) // baseline left corner — the foot thins to nothing here
    lineTo(footCx, TAB_HEIGHT_DP * dp) // baseline foot segment, tangent into the arc
    // Left foot: quarter circle (radius [FOOT_ARC_R_DP]) from the baseline up to the
    // side — centre (footCx, FOOT_TOP_Y_DP): start angle 90° (baseline point), sweep
    // −90° up to the side point (24,32), matching the current point for a tangent join.
    arcTo(
        rect =
            Rect(
                left = footCx - footR,
                top = (FOOT_TOP_Y_DP - FOOT_ARC_R_DP) * dp,
                right = footCx + footR,
                bottom = (FOOT_TOP_Y_DP + FOOT_ARC_R_DP) * dp,
            ),
        startAngleDegrees = 90f,
        sweepAngleDegrees = -90f,
        forceMoveTo = false,
    )
    lineTo(SIDE_X_DP * dp, CORNER_R_DP * dp) // left side up to the corner arc
    // Left top corner: exact 90° quarter circle (radius [CORNER_R_DP], kappa handles) —
    // vertical tangent at the side, horizontal at the top edge (y = 0).
    cubicTo(
        SIDE_X_DP * dp,
        (CORNER_R_DP - CORNER_K_DP) * dp,
        (SIDE_X_DP + CORNER_R_DP - CORNER_K_DP) * dp,
        0f,
        (SIDE_X_DP + CORNER_R_DP) * dp,
        0f,
    )
    lineTo((TAB_WIDTH_DP - SIDE_X_DP - CORNER_R_DP) * dp, 0f) // flat top edge
    // Right top corner (mirror of the left): top edge → side, same quarter circle.
    cubicTo(
        (TAB_WIDTH_DP - SIDE_X_DP - CORNER_R_DP + CORNER_K_DP) * dp,
        0f,
        (TAB_WIDTH_DP - SIDE_X_DP) * dp,
        (CORNER_R_DP - CORNER_K_DP) * dp,
        (TAB_WIDTH_DP - SIDE_X_DP) * dp,
        CORNER_R_DP * dp,
    )
    lineTo((TAB_WIDTH_DP - SIDE_X_DP) * dp, FOOT_TOP_Y_DP * dp) // right side
    // Right foot: mirror quarter circle (centre mirrored): from the side down to the
    // baseline — centre (TAB_WIDTH_DP − footCx, FOOT_TOP_Y_DP): start 180°, sweep −90°.
    arcTo(
        rect =
            Rect(
                left = (TAB_WIDTH_DP * dp - footCx) - footR,
                top = (FOOT_TOP_Y_DP - FOOT_ARC_R_DP) * dp,
                right = (TAB_WIDTH_DP * dp - footCx) + footR,
                bottom = (FOOT_TOP_Y_DP + FOOT_ARC_R_DP) * dp,
            ),
        startAngleDegrees = 180f,
        sweepAngleDegrees = -90f,
        forceMoveTo = false,
    )
    lineTo(TAB_WIDTH_DP * dp, TAB_HEIGHT_DP * dp) // baseline foot segment to the corner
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
