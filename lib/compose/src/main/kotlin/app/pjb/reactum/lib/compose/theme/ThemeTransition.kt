// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.compose.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap

const val ThemeTransitionDuration = 800

private val LightBackground = Color(0xFFFFFBFE)
private val DarkBackground = Color(0xFF1C1B1F)

data class ThemeTransitionRequest(
    val clickPosition: Offset,
    val targetDark: Boolean,
    val snapshot: ImageBitmap? = null,
)

@Composable
fun ThemeTransitionOverlay(
    request: ThemeTransitionRequest,
    onAnimationComplete: () -> Unit,
) {
    CircularRevealOverlay(
        key = request,
        snapshot = request.snapshot,
        origin = request.clickPosition,
        fallbackColor = if (request.targetDark) LightBackground else DarkBackground,
        durationMillis = ThemeTransitionDuration,
        onComplete = onAnimationComplete,
    )
}
