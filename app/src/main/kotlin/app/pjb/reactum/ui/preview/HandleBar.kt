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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R
import kotlin.math.cos
import kotlin.math.sin

/** Folding chevron arm length (dp): segment length at the 45° fold extremes, ~20dp visual width. */
private const val CHEVRON_ARM_DP = 10f

/** Folding chevron stroke width (dp). */
private const val CHEVRON_STROKE_DP = 3f

/** Preview tab width (dp): wide tab silhouette — the folding chevron (~23dp at its widest)
 *  plus generous grabber padding. */
private const val TAB_WIDTH_DP = 104f

/** Tab corner radii (dp): rounded TOP corners (tab silhouette), slightly rounded bottom. */
private const val TAB_CORNER_TOP_DP = 14f
private const val TAB_CORNER_BOTTOM_DP = 6f

/** Handle touch row height (dp): the guide §8 48dp floor — transparent padding around the tab. */
private const val TOUCH_ROW_DP = 48f

/**
 * Persistent preview handle: a CENTERED TAB — a wide grabber ([TAB_WIDTH_DP]×
 * [HANDLE_STRIP_DP] dp: surfaceContainerHigh fill with a 1dp onSurfaceVariant outline —
 * the fill alone measured ~1.1:1 against the tinted canvas on device, below the guide §8
 * 3:1 non-text floor — rounded TOP corners with a slightly rounded bottom) holding the
 * folding chevron (Material KeyboardArrow proportions: 45°
 * segments at the extremes, ~20dp visual width, 3dp stroke) — apex up (^) collapsed, flat at
 * half progress, apex down (v) expanded. No full-width band surface: the tab is the drawer's
 * grab handle — a vertical drag reports raw finger deltas and the release velocity so the host
 * sheet can drive its progress 1:1 with the finger; tap toggles as fallback. The tab's touch
 * row is ≥48dp (guide §8) via transparent padding that extends UPWARD from the row bottom, so
 * the touch row's bottom edge stays welded to the panel's top edge. The chevron reads the
 * sheet's continuous [progress], so the fold tracks the finger and the settle spring — the
 * sheet tracks the finger, the chevron tracks the sheet. Host sits above the navigation bar
 * area; the sheet itself keeps a bottom clearance (see [PreviewSheet]).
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
    // Tab silhouette: rounded TOP corners, slightly rounded bottom (ad-hoc radii — no
    // shapes token covers a grabber; the pill precedent used percent = 50).
    val tabShape =
        RoundedCornerShape(
            topStart = TAB_CORNER_TOP_DP.dp,
            topEnd = TAB_CORNER_TOP_DP.dp,
            bottomStart = TAB_CORNER_BOTTOM_DP.dp,
            bottomEnd = TAB_CORNER_BOTTOM_DP.dp,
        )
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
        // welded to the handle row's bottom (== panel top), so the padding extends upward
        // only — the tab surface sits flush against the panel at every progress.
        Box(
            modifier =
                Modifier
                    .width(TAB_WIDTH_DP.dp)
                    .height(TOUCH_ROW_DP.dp)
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
            // The tab: wide grabber sized to the chevron plus comfortable padding, filling the
            // handle row's height ([HANDLE_STRIP_DP] — the row height the sheet's stow math
            // reads, so travel is untouched; a taller tab would clip against the sheet's top
            // edge when expanded). Rounded top corners, slightly rounded bottom.
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(HANDLE_STRIP_DP.dp)
                        .clip(tabShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, MaterialTheme.colorScheme.onSurfaceVariant, tabShape),
                contentAlignment = Alignment.Center,
            ) {
                FoldingChevron(progress = progress)
            }
        }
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
