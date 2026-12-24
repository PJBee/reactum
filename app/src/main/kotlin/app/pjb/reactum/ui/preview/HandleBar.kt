package app.pjb.reactum.ui.preview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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

/** Folding chevron arm length (dp): segment length at the 45° fold extremes, ~20dp visual width. */
private const val CHEVRON_ARM_DP = 10f

/** Folding chevron stroke width (dp). */
private const val CHEVRON_STROKE_DP = 3f

/** Handle touch row side (dp): the guide §8 48dp floor — square transparent touch target
 *  around the grabber, which sits at the row's bottom edge (welded to the panel top). */
private const val TOUCH_ROW_DP = 48f

// --- Reference-silhouette geometry (dp against the nominal HANDLE_STRIP_DP² box, y down),
// per the hand-drawn reference: a SQUARE-WAVE PULSE — horizontal baseline feet with rounded
// ends extending left/right, vertical sides rising from the feet to a raised plateau with
// rounded (convex) top corners; every transition filleted: the two base corners (vertical
// side → foot top) are concave fillets. Mirrored left-right about the centre; every radius
// and control point commented.

/** Plateau width (dp): the rounded-top cap spans the centred span — the vertical sides sit at
 *  these edges; feet run wider out to the box edges. */
private const val PLATEAU_WIDTH_DP = 24f

/** Fillet radius (dp): shared by the convex plateau top corners and the concave base fillets
 *  (side → foot top) — every transition carries the same radius. */
private const val FILLET_R_DP = 6f

/** Fillet handle offset (dp): quarter-arc cubic handle = radius · 0.5523 (kappa) — makes the
 *  cubic fillets/roundings tangent-continuous like true arcs. */
private const val FILLET_K_DP = 3.31f

/** Foot top y (dp): the flat feet slab spans [foot top, size] — 6dp-tall baseline feet. */
private const val FOOT_TOP_Y_DP = 38f

/** Foot tip x (dp): the foot top edge runs to here before the rounded tip. */
private const val FOOT_TIP_X_DP = 42f

/** Foot tip rounding control 1 x (dp): horizontal tangent at the foot-top edge end — the tip
 *  rounding leaves the top edge smoothly (y = [FOOT_TOP_Y_DP]). */
private const val FOOT_TIP_C1_X_DP = 43.5f

/** Foot tip rounding control 2 (dp): on the tip's outer x, just below the top edge — the
 *  rounding turns down the tip. */
private const val FOOT_TIP_C2_X_DP = 44f
private const val FOOT_TIP_C2_Y_DP = 39.5f

/** Foot tip end y (dp): where the tip rounding meets the tip's outer side (down to the
 *  baseline). */
private const val FOOT_TIP_END_Y_DP = 41f

/** Chevron plateau band (dp): the chevron centres in the plateau (top edge to the base
 *  fillets), not the whole box — per the reference ("chevron centered in the plateau"). */
private const val CHEVRON_PLATEAU_DP = 24f

/**
 * Persistent preview handle: a CENTERED SQUARE GRABBER — a [HANDLE_STRIP_DP]² reference
 * silhouette ([PedestalHandleShape]: surfaceContainerHigh fill with a 1dp onSurfaceVariant
 * outline; square-wave pulse — vertical sides rising from flat baseline feet (rounded ends,
 * wider than the plateau) to a raised plateau with convex rounded top corners and concave base
 * fillets, flush at the screen bottom) holding the folding
 * chevron (Material KeyboardArrow proportions: 45°
 * segments at the extremes, ~20dp visual width, 3dp stroke) — apex up (^) collapsed, flat at
 * half progress, apex down (v) expanded, centred in the plateau. No full-width band surface:
 * the grabber is the
 * drawer's handle — a vertical drag reports raw finger deltas and the release velocity so
 * the host sheet can drive its progress 1:1 with the finger; tap toggles as fallback. The
 * grabber's ground contact sits at the drawer's bottom edge: the sheet anchors flush against
 * the host's bottom (no nav-bar clearance — see [PreviewSheet]), so the handle's bottom edge
 * is flush with the bottom of the screen content area. The grabber's touch row is
 * [TOUCH_ROW_DP]² (guide §8 48dp floor) via transparent padding that extends UPWARD from the
 * row bottom, so the touch row's bottom edge stays welded to the panel's top edge. The
 * chevron reads the sheet's continuous [progress], so the fold tracks the finger and the
 * settle spring — the sheet tracks the finger, the chevron tracks the sheet.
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
        // The touch row is ≥48dp (guide §8) via transparent padding; its bottom edge stays
        // welded to the handle row's bottom (== panel top == the sheet's bottom when
        // collapsed), so the padding extends upward only — the grabber's ground contact sits
        // flush against the panel/screen bottom at every progress.
        Box(
            modifier =
                Modifier
                    .size(TOUCH_ROW_DP.dp)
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
            // The grabber: the square-wave silhouette, filling the handle row's height
            // ([HANDLE_STRIP_DP] — the row height the sheet's stow math reads, so travel is
            // untouched; a taller grabber would clip against the sheet's top edge when
            // expanded). surfaceContainerHigh fill with a 1dp onSurfaceVariant outline (the
            // tab's contrast precedent — the fill alone reads ~1.1:1 on the tinted canvas).
            Box(
                modifier =
                    Modifier
                        .size(HANDLE_STRIP_DP.dp)
                        .clip(PedestalHandleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, MaterialTheme.colorScheme.onSurfaceVariant, PedestalHandleShape),
                contentAlignment = Alignment.Center,
            ) {
                // Chevron centred in the plateau band (top edge to just past the waist), not
                // the whole box — per the reference sketch.
                FoldingChevron(
                    progress = progress,
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(CHEVRON_PLATEAU_DP.dp),
                )
            }
        }
    }
}

/**
 * The grabber silhouette as a [Shape]: the hand-drawn reference — a square-wave pulse:
 * vertical sides rising from flat baseline feet (rounded ends, wider than the plateau) to a
 * rounded-top plateau; convex top corners, concave base fillets, flush at the baseline. The
 * geometry constants are dp against the nominal
 * [HANDLE_STRIP_DP]² box, scaled to the actually measured size so the outline always fills
 * the grabber's box exactly; mirrored left-right about the centre.
 */
private object PedestalHandleShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline =
        Outline.Generic(
            Path().apply {
                // The silhouette's HANDLE_STRIP_DP units map onto the measured box width
                // (units → px), so the outline always fills the grabber's box exactly.
                val scale = size.width / HANDLE_STRIP_DP

                // Silhouette units (dp against the nominal box) → px.
                val u: (Float) -> Float = { value -> value * scale }

                val plateauL = (HANDLE_STRIP_DP - PLATEAU_WIDTH_DP) / 2f
                rightProfile(u, plateauL)
                leftProfile(u, plateauL)
                close()
            },
        )

    /** Clockwise right half (y down): plateau top edge → convex top corner → vertical side →
     *  concave base fillet → right foot (top edge, rounded tip, outer side) → baseline. */
    private fun Path.rightProfile(
        u: (Float) -> Float,
        plateauL: Float,
    ) {
        val plateauR = HANDLE_STRIP_DP - plateauL
        moveTo(u(plateauL + FILLET_R_DP), 0f)
        lineTo(u(plateauR - FILLET_R_DP), 0f) // plateau top edge
        // Right top corner (convex rounding, radius FILLET_R): top edge → vertical side.
        cubicTo(
            u(plateauR - FILLET_K_DP),
            0f,
            u(plateauR),
            u(FILLET_R_DP - FILLET_K_DP),
            u(plateauR),
            u(FILLET_R_DP),
        )
        lineTo(u(plateauR), u(FOOT_TOP_Y_DP - FILLET_R_DP)) // right vertical side
        // Right base fillet (concave, radius FILLET_R): vertical side → foot top edge.
        cubicTo(
            u(plateauR),
            u(FOOT_TOP_Y_DP - FILLET_K_DP),
            u(plateauR + FILLET_K_DP),
            u(FOOT_TOP_Y_DP),
            u(plateauR + FILLET_R_DP),
            u(FOOT_TOP_Y_DP),
        )
        lineTo(u(FOOT_TIP_X_DP), u(FOOT_TOP_Y_DP)) // right foot top edge
        // Right foot tip (convex rounding): top edge → tip outer side.
        cubicTo(
            u(FOOT_TIP_C1_X_DP),
            u(FOOT_TOP_Y_DP),
            u(FOOT_TIP_C2_X_DP),
            u(FOOT_TIP_C2_Y_DP),
            u(HANDLE_STRIP_DP),
            u(FOOT_TIP_END_Y_DP),
        )
        lineTo(u(HANDLE_STRIP_DP), u(HANDLE_STRIP_DP)) // foot tip outer side → baseline
        lineTo(0f, u(HANDLE_STRIP_DP)) // baseline: foot bottoms, full width, flush
    }

    /** Left half (x-mirror of the right, traversed bottom-up): left foot tip → foot top edge →
     *  concave base fillet → vertical side → left top corner → plateau top edge start. */
    private fun Path.leftProfile(
        u: (Float) -> Float,
        plateauL: Float,
    ) {
        lineTo(0f, u(FOOT_TIP_END_Y_DP)) // left foot tip outer side → up
        // Left foot tip (mirror of the right, traversed bottom-up).
        cubicTo(
            u(HANDLE_STRIP_DP - FOOT_TIP_C2_X_DP),
            u(FOOT_TIP_C2_Y_DP),
            u(HANDLE_STRIP_DP - FOOT_TIP_C1_X_DP),
            u(FOOT_TOP_Y_DP),
            u(HANDLE_STRIP_DP - FOOT_TIP_X_DP),
            u(FOOT_TOP_Y_DP),
        )
        lineTo(u(plateauL - FILLET_R_DP), u(FOOT_TOP_Y_DP)) // left foot top edge
        // Left base fillet (concave, mirror): foot top edge → vertical side.
        cubicTo(
            u(plateauL - FILLET_K_DP),
            u(FOOT_TOP_Y_DP),
            u(plateauL),
            u(FOOT_TOP_Y_DP - FILLET_K_DP),
            u(plateauL),
            u(FOOT_TOP_Y_DP - FILLET_R_DP),
        )
        lineTo(u(plateauL), u(FILLET_R_DP)) // left vertical side
        // Left top corner (convex rounding, mirror): side → top edge.
        cubicTo(
            u(plateauL),
            u(FILLET_R_DP - FILLET_K_DP),
            u(plateauL + FILLET_K_DP),
            0f,
            u(plateauL + FILLET_R_DP),
            0f,
        )
    }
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
