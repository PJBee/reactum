package app.pjb.reactum.ui.library

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect

// Readability-first glass style for the library chrome (Haze research:
// planning/2026-12-31-haze-blur-research.md; owner decisions: library-only
// exception to the seamless top-bar rule, readability-first tint).
//
// 24.dp blur erases meme detail behind the bar, 0.12 noise kills banding on
// smooth gradients, and the surfaceContainer tint at 0.65 keeps title/actions
// on a near-canvas backdrop in light/dark/Material You. The fallback effect
// keeps the no-blur scrim (platforms below API 31, shader-init failure) in the
// same tonal family. The style is keyed on the container color so a theme flip
// (Material You toggle, light/dark) rebuilds it.
@Composable
internal fun rememberLibraryGlassStyle(): HazeBlurStyle {
    val containerColor = MaterialTheme.colorScheme.surfaceContainer
    return remember(containerColor) {
        val tint = HazeColorEffect.tint(containerColor.copy(alpha = LIBRARY_GLASS_TINT_ALPHA))
        HazeBlurStyle {
            blurRadius(LibraryGlassBlurRadius)
            noiseFactor(LIBRARY_GLASS_NOISE_FACTOR)
            colorEffects(listOf(tint))
            fallbackColorEffect(tint)
        }
    }
}

private val LibraryGlassBlurRadius = 24.dp
private const val LIBRARY_GLASS_NOISE_FACTOR = 0.12f
private const val LIBRARY_GLASS_TINT_ALPHA = 0.65f
