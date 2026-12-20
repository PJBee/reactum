package app.reactum.pickerui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.reactum.core.ImageMeta

/**
 * Shared tag-chips + image-grid panel (spec §6), consumed by :keyboard and rendered by :app's preview.
 * Grid order = list order (callers pass position-ASC); `enabled=false` grays the grid, blocks taps,
 * and shows [disabledMessage] (pinned string passed by the caller).
 */
@Composable
fun PickerPanel(
    images: List<ImageMeta>,
    tags: List<String>,
    activeTag: String?,
    enabled: Boolean,
    disabledMessage: String,
    onTagSelected: (String?) -> Unit,
    onImageTap: (ImageMeta) -> Unit,
    modifier: Modifier = Modifier,
    cellModel: (ImageMeta) -> Any? = { it.refId },
    loading: Boolean = false,
) {
    Column(modifier) {
        TagChipRow(tags = tags, activeTag = activeTag, onTagSelected = onTagSelected)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (loading && images.isEmpty()) {
                SkeletonGrid(
                    modifier = if (enabled) Modifier else Modifier.alpha(DISABLED_ALPHA),
                )
            } else {
                ImageGrid(
                    images = images,
                    enabled = enabled,
                    cellModel = cellModel,
                    onImageTap = onImageTap,
                    modifier = if (enabled) Modifier else Modifier.alpha(DISABLED_ALPHA),
                )
            }
            if (!enabled) {
                Text(
                    text = disabledMessage,
                    modifier = Modifier.align(Alignment.Center).padding(8.dp),
                )
            }
        }
    }
}

private const val DISABLED_ALPHA = 0.4f