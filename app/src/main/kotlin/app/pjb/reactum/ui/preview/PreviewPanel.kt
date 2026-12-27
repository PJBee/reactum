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
 * Faithful preview of the real IME surface (shared :keyboard-ui panel with the action
 * row, exactly as [app.pjb.reactum.keyboard.KeyboardPanel] renders it): live library
 * images from [LocalLibrarySource], tag chips filter the grid through the source query,
 * tile taps are no-ops (the grid renders unobstructed — no preview-only overlay); the
 * action row's delete/open-app buttons are hidden here (inert in the preview — the row
 * keeps its height via the chips-only bar, CHIPS_BOX_HEIGHT). Height comes from the host
 * [PreviewSheet], which derives the panel area from [app.pjb.reactum.keyboardui.KEYBOARD_PANEL_HEIGHT_DP]
 * so the preview IS the keyboard's height; the panel has no header row.
 */
@Composable
fun PreviewPanel(
    source: LocalLibrarySource,
    tags: List<String>,
    gridColumns: Int,
    // ThemeMode seam (mvp-report gap 4): the host resolves the user's theme setting;
    // LIGHT → false, DARK → true, SYSTEM → null (the panel follows the system then).
    darkTheme: Boolean? = null,
    // Material You opt-in (Wallpaper colors setting); false = Reactum brand palette.
    wallpaperColors: Boolean = false,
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
        // Chips-only bar: the delete/open-app buttons are inert in the preview, so the
        // row shows just the tag chips (same 56dp height — the drift guard still holds).
        showActionRow = false,
        gridFillsHeight = true,
        darkTheme = darkTheme,
        wallpaperColors = wallpaperColors,
        imageUri = { LocalLibrarySource.fileUri(it.refId.toLong()) },
        onTagSelected = { activeTag = it },
        onImageTap = {},
        modifier =
            modifier
                .fillMaxWidth()
                .semantics { testTag = "preview-panel" },
    )
}
