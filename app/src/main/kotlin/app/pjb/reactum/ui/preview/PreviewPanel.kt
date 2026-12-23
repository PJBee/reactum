package app.pjb.reactum.ui.preview

import androidx.compose.foundation.layout.fillMaxWidth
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
import app.pjb.reactum.R
import app.pjb.reactum.core.SourceQuery
import app.pjb.reactum.data.source.LocalLibrarySource
import app.pjb.reactum.keyboardui.KeyboardPanel

/**
 * Keyboard-height preview of the real IME surface (shared :keyboard-ui panel, action row
 * hidden): live library images from [LocalLibrarySource], tag chips filter the grid
 * locally, tile taps are no-ops behind the preview-only overlay (guide §7 disabled
 * overlay). Height comes from the host [PreviewSheet]; the panel has no header row.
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
                .semantics { testTag = "preview-panel" },
    )
}
