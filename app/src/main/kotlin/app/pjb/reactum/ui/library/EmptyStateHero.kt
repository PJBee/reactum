package app.pjb.reactum.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/** Hero footprint: large enough to read as a brand mark above the headline, small enough
 * to never crowd the (single-line) empty-library copy. 96dp = 2x the 48dp touch-target
 * floor, matching the visual weight of a section icon in the other empty states. */
private const val HERO_SIZE_DP = 96

/**
 * The empty-state hero rendered with material3 1.5.0 `MaterialShapes.Flower`
 * (`@ExperimentalMaterial3ExpressiveApi`), tied to the app's flower mark (the same
 * silhouette as the IME open-app icon, guide §8) so the shape carries meaning, never
 * ad-hoc decoration. Static by design: the morph animation was preview-only evidence —
 * an always-running morph behind a static message would be gratuitous motion (guide §3).
 *
 * Accessibility: the shape is drawn via clip+background with no semantics, so TalkBack
 * never announces it (decorative, guide §8); the headline text remains the accessible
 * content of the empty state. The `primaryContainer` fill reads on the
 * `surfaceContainer` canvas in light, dark, and dynamic color.
 *
 * Containment: the opt-in is localized to this file plus the single swap site in
 * [EmptyState].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun EmptyStateHero(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(HERO_SIZE_DP.dp)
            .clip(MaterialShapes.Flower.toShape())
            .background(MaterialTheme.colorScheme.primaryContainer),
    )
}
