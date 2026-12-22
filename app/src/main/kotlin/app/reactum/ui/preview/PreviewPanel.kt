package app.reactum.ui.preview

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.reactum.R
import app.reactum.core.SourceQuery
import app.reactum.data.source.LocalLibrarySource
import app.reactum.keyboardui.KeyboardPanel

private const val PANEL_HEIGHT_DP = 300

/**
 * Keyboard-height preview of the real IME surface (shared :keyboard-ui panel, action row
 * hidden): live library images from [LocalLibrarySource], tag chips filter the grid
 * locally, tile taps are no-ops behind the preview-only overlay (guide §7 disabled
 * overlay). The handle owns expand/collapse; the panel has no header row.
 */
@Composable
fun PreviewPanel(
    source: LocalLibrarySource,
    tags: List<String>,
    gridColumns: Int,
    modifier: Modifier = Modifier,
) {
    val images by produceState(initialValue = emptyList(), source) {
        value = source.query(SourceQuery())
    }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(images) { loaded = true }
    var activeTag by remember { mutableStateOf<String?>(null) }
    val filtered =
        remember(images, activeTag) {
            if (activeTag == null) images else images.filter { activeTag in it.tags }
        }
    KeyboardPanel(
        images = filtered,
        tags = tags,
        activeTag = activeTag,
        gridColumns = gridColumns,
        loading = !loaded,
        showActionRow = false,
        overlayMessage = stringResource(R.string.preview_disabled),
        gridFillsHeight = true,
        imageUri = { LocalLibrarySource.fileUri(it.refId.toLong()) },
        onTagSelected = { activeTag = it },
        onImageTap = {},
        modifier =
            modifier
                .fillMaxWidth()
                .height(PANEL_HEIGHT_DP.dp)
                .semantics { testTag = "preview-panel" },
    )
}
