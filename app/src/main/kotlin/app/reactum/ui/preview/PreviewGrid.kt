package app.reactum.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.reactum.core.ImageMeta
import app.reactum.data.source.LocalLibrarySource
import app.reactum.ui.GRID_CELL_MIN_DP
import app.reactum.ui.components.SkeletonGrid
import coil.compose.AsyncImage

private const val DISABLED_ALPHA = 0.4f

/**
 * App-local keyboard-style preview grid (guide §2/§7): list order IS the display order,
 * skeleton while loading, alpha-dimmed with a centered message when disabled.
 */
@Composable
fun PreviewGrid(
    images: List<ImageMeta>,
    loading: Boolean,
    enabled: Boolean,
    disabledMessage: String,
    onImageTap: (ImageMeta) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (loading) {
        SkeletonGrid(modifier)
        return
    }
    Box(modifier.fillMaxWidth()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = GRID_CELL_MIN_DP.dp),
            modifier = if (enabled) Modifier else Modifier.alpha(DISABLED_ALPHA),
        ) {
            items(images, key = { it.refId }) { image ->
                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .clickable(enabled = enabled) { onImageTap(image) }
                        .semantics { contentDescription = image.name },
                ) {
                    AsyncImage(
                        model = LocalLibrarySource.fileUri(image.refId.toLong()),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        if (!enabled) {
            Text(
                text = disabledMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}