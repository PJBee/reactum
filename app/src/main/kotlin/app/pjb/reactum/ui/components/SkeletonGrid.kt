package app.pjb.reactum.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pjb.reactum.ui.GRID_CELL_MIN_DP

private const val SKELETON_CELLS = 12

/** Gray placeholder cells while the first frame loads. */
@Composable
fun SkeletonGrid(modifier: Modifier = Modifier) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = GRID_CELL_MIN_DP.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        items(SKELETON_CELLS) {
            Box(
                modifier =
                    Modifier
                        .aspectRatio(1f)
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        ),
            )
        }
    }
}
