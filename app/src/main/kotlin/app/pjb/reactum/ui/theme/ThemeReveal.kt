package app.pjb.reactum.ui.theme

import android.animation.ValueAnimator
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import kotlin.math.hypot

/** Window in which a captured tap still counts as the cause of a theme change. */
internal const val TAP_WINDOW_MS = 700L

/**
 * Telegram-style circular reveal: when [themeKey] changes right after a tap, the
 * pre-change frame stays frozen in a [androidx.compose.ui.graphics.layer.GraphicsLayer]
 * and is wiped away through a circle growing from the tap point while the new
 * theme draws underneath.
 *
 * Ambient changes (system dark-mode flip, backup restore, first composition,
 * recreation) have no recent tap and apply instantly; reduced motion (animator
 * duration scale 0) does too. Dialog and IME windows are separate windows and
 * are outside the reveal by design; system-bar icon tints switch immediately
 * via `applyReactumThemeAppearance`.
 */
@Composable
internal fun ThemeReveal(
    themeKey: Any,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val layer = rememberGraphicsLayer()
    val radius = remember { Animatable(0f) }
    var revealCenter by remember { mutableStateOf<Offset?>(null) }
    var tap by remember { mutableStateOf<Tap?>(null) }
    val gate = remember { RecordGate() }
    val revealSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()

    LaunchedEffect(themeKey) {
        val candidate = tap
        if (candidate == null ||
            !isRecentTap(candidate.uptimeMillis, SystemClock.uptimeMillis()) ||
            !ValueAnimator.areAnimatorsEnabled()
        ) {
            revealCenter = null
            return@LaunchedEffect
        }
        revealCenter = candidate.position
        radius.snapTo(0f)
        radius.animateTo(1f, revealSpec)
        revealCenter = null
    }

    Box(
        modifier =
            modifier
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            // Initial pass, never consumed: the tap still reaches its target.
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.type == PointerEventType.Press) {
                                val change = event.changes.first()
                                tap = Tap(change.position, change.uptimeMillis)
                            }
                        }
                    }
                }.drawWithContent {
                    val center = revealCenter
                    if (center != null) {
                        this@drawWithContent.drawContent()
                        val reach = farthestCornerRadius(center, size) * radius.asState().value
                        val outside =
                            Path().apply {
                                addRect(Rect(Offset.Zero, size))
                                op(this, Path().apply { addOval(Rect(center, reach)) }, PathOperation.Difference)
                            }
                        clipPath(outside) { drawLayer(layer) }
                    } else if (gate.recordedKey != themeKey) {
                        // Theme changed, no reveal: draw live, keep the frozen frame.
                        gate.recordedKey = themeKey
                        this@drawWithContent.drawContent()
                    } else {
                        layer.record(
                            IntSize(size.width.toInt(), size.height.toInt()),
                        ) { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    }
                },
    ) {
        content()
    }
}

internal data class Tap(
    val position: Offset,
    val uptimeMillis: Long,
)

/** Plain (non-snapshot) gate read and written from the draw pass; no recomposition needed. */
internal class RecordGate {
    var recordedKey: Any? = UNSET

    private companion object {
        val UNSET = Any()
    }
}

internal fun isRecentTap(
    tapUptimeMillis: Long?,
    nowUptimeMillis: Long,
    windowMillis: Long = TAP_WINDOW_MS,
): Boolean = tapUptimeMillis != null && nowUptimeMillis - tapUptimeMillis in 0..windowMillis

/** Distance from [center] to the farthest corner of [size]; the reveal must cover all of it. */
internal fun farthestCornerRadius(
    center: Offset,
    size: Size,
): Float {
    val corners =
        listOf(
            Offset.Zero,
            Offset(size.width, 0f),
            Offset(0f, size.height),
            Offset(size.width, size.height),
        )
    return corners.maxOf { hypot(it.x - center.x, it.y - center.y) }
}
