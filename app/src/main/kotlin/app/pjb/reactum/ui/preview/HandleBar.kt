package app.pjb.reactum.ui.preview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

/**
 * Persistent preview handle: a folding chevron centered in the strip (Material KeyboardArrow
 * proportions: 45° segments at the extremes, ~20dp visual width, 3dp stroke) — apex up (^)
 * collapsed, flat at half progress, apex down (v) expanded. The strip is the drawer's grab
 * handle: a vertical drag reports raw finger deltas and the release velocity so the host
 * sheet can drive its progress 1:1 with the finger; tap toggles as fallback (guide §8: 48dp
 * hit target on the 28dp strip). The chevron reads the sheet's continuous [progress], so the
 * fold tracks the finger and the settle spring — the sheet tracks the finger, the chevron
 * tracks the sheet. Host sits above the navigation bar area.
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
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    // Guide §8: 48dp hit target on the 28dp visual strip.
                    .minimumInteractiveComponentSize()
                    .height(28.dp)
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
            contentAlignment = Alignment.Center,
        ) {
            FoldingChevron(progress = progress)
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
