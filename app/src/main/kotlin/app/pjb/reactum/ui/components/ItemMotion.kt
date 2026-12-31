package app.pjb.reactum.ui.components

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset

/**
 * Token-driven LazyList/LazyGrid placement animation shared by the two reorderable lists
 * (library grid, tag manager) — motion pass 2026-12-30. When an item's slot changes (import,
 * delete, filter change, reorder commit), the item springs into place instead of snapping:
 * placement on the spatial spec (default speed — the settle should read calm, not bouncy),
 * fade on the effects spec because color/opacity never overshoots. Reduced motion auto-snaps
 * via the platform duration scale (verified: animation-core applies it inside `animateTo`).
 *
 * Usage: `val placement = Modifier.animatedItemPlacement()` (composable context), then
 * `placement.aspectRatio(1f)` etc. — the specs are read once, per composition.
 */
@Composable
fun Modifier.animatedItemPlacement(): LazyItemScope.() -> Modifier {
    val placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val fadeInSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val fadeOutSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    return {
        // animateItem is a LazyItemScope extension (not the deprecated Modifier extension).
        animateItem(
            placementSpec = placementSpec,
            fadeInSpec = fadeInSpec,
            fadeOutSpec = fadeOutSpec,
        )
    }
}
