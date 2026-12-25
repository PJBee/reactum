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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import app.pjb.reactum.core.SourceQuery
import app.pjb.reactum.data.source.LocalLibrarySource
import app.pjb.reactum.keyboardui.KeyboardPanel

/**
 * Keyboard-height preview of the real IME surface (shared :keyboard-ui panel, action row
 * hidden): live library images from [LocalLibrarySource], tag chips filter the grid
 * through the source query, tile taps are no-ops (the grid renders unobstructed — no preview-only
 * overlay). Height comes from the host [PreviewSheet]; the panel has no header row.
 */
@Composable
fun PreviewPanel(
    source: LocalLibrarySource,
    tags: List<String>,
    gridColumns: Int,
    modifier: Modifier = Modifier,
) {
    var activeTag by remember { mutableStateOf<String?>(null) }
    // Tag filtering routes through the source (repository.byTag): smart names hit the criteria
    // query (GIF → animated), manual names the junction query — never filtered in-memory here.
    val images by produceState(initialValue = emptyList(), source, activeTag) {
        value = source.query(SourceQuery(tags = activeTag?.let { listOf(it) } ?: emptyList()))
    }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(images) { loaded = true }
    KeyboardPanel(
        images = images,
        tags = tags,
        activeTag = activeTag,
        // Ignored by the panel's default horizontal strip; kept for the retained
        // VerticalGrid seam path (the setting still drives the library screen).
        gridColumns = gridColumns,
        loading = !loaded,
        showActionRow = false,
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
