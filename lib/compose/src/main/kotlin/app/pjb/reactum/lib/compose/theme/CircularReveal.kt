// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.compose.theme

import android.graphics.Path
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalInspectionMode
import kotlin.math.sqrt

/**
 * Draws [snapshot] over this composable's content, clipped to everything outside an expanding
 * circle. As [progress] goes from 0 to 1 the circle grows from [origin], progressively revealing
 * the composable's own content through the growing hole in the snapshot layer.
 *
 * When [snapshot] is null, [fallbackColor] is painted in its place (use the old theme's
 * background color as a rough approximation).
 *
 * [origin] is in the composable's local pixel coordinates.
 */
fun Modifier.circularReveal(
    progress: Float,
    origin: Offset,
    snapshot: ImageBitmap?,
    fallbackColor: Color = Color.Transparent,
): Modifier = drawWithContent {
    drawContent()

    val radius = maxRevealRadius(origin, size) * progress
    val path = Path().apply {
        addCircle(origin.x, origin.y, radius, Path.Direction.CW)
    }.asComposePath()

    if (snapshot != null) {
        clipPath(path, clipOp = ClipOp.Difference) {
            drawImage(snapshot)
        }
    } else {
        clipPath(path, clipOp = ClipOp.Difference) {
            drawRect(fallbackColor)
        }
    }
}

/**
 * Full-screen overlay that animates a circular reveal expanding from [origin].
 *
 * Place this as a sibling drawn on top of the content you want to transition into. The animation
 * starts immediately on first composition and calls [onComplete] when finished. Changing [key]
 * restarts the animation from the beginning, even if the composable was never removed from the
 * tree.
 *
 * @param key         Any value — restarts the animation when it changes.
 * @param snapshot    Screenshot of the outgoing screen. When null, [fallbackColor] is used instead.
 * @param origin      Where the circle expands from, in root/screen pixel coordinates.
 * @param durationMillis Animation length in milliseconds.
 * @param easing      Animation easing curve.
 * @param fallbackColor Solid color to use when [snapshot] is unavailable (approximate old background).
 * @param onComplete  Called on the main thread when the animation finishes.
 */
@Composable
fun CircularRevealOverlay(
    key: Any,
    snapshot: ImageBitmap?,
    origin: Offset,
    durationMillis: Int = 600,
    easing: Easing = FastOutSlowInEasing,
    fallbackColor: Color = Color.Transparent,
    onComplete: () -> Unit,
) {
    if (LocalInspectionMode.current) return

    val animatable = remember { Animatable(0f) }
    LaunchedEffect(key) {
        animatable.snapTo(0f)
        animatable.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMillis, easing = easing),
        )
        onComplete()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .circularReveal(
                progress = animatable.value,
                origin = origin,
                snapshot = snapshot,
                fallbackColor = fallbackColor,
            ),
    )
}

/** Distance from [origin] to the farthest corner of [size] — the minimum radius that fully covers the canvas. */
private fun maxRevealRadius(origin: Offset, size: Size): Float {
    val dx = maxOf(origin.x, size.width - origin.x)
    val dy = maxOf(origin.y, size.height - origin.y)
    return sqrt(dx * dx + dy * dy)
}
