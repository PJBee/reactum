package app.reactum.pickerui

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.reactum.core.ImageMeta
import coil.compose.AsyncImage

/**
 * Read-only image grid: list order IS the display order (callers pass position-ASC).
 * Animated GIF/WebP render natively via Coil's platform ImageDecoder path (minSDK 31) — no extra artifact.
 */
private const val SKELETON_CELLS = 12

/** Gray placeholder cells while the first frame loads (critique F2). */
@Composable
fun SkeletonGrid(modifier: Modifier = Modifier) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 72.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        items(SKELETON_CELLS) {
            Box(
                modifier = Modifier
                    .aspectRatio(1f)
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    ),
            )
        }
    }
}

@Composable
internal fun ImageGrid(
    images: List<ImageMeta>,
    enabled: Boolean,
    cellModel: (ImageMeta) -> Any?,
    onImageTap: (ImageMeta) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 72.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        items(images, key = { it.refId }) { image ->
            Box(
                modifier = Modifier
                    .aspectRatio(1f)
                    .background(Color.Transparent)
                    .semantics { contentDescription = image.name }
                    .clickable(enabled = enabled) { onImageTap(image) },
            ) {
                AsyncImage(
                    model = cellModel(image),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}