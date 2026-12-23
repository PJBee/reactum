package app.pjb.reactum.keyboard

import androidx.compose.runtime.Composable
import app.pjb.reactum.core.ImageMeta
import app.pjb.reactum.keyboardui.FieldState
import app.pjb.reactum.keyboardui.KeyboardPanel as KeyboardSurface

/**
 * IME entry point onto the shared :keyboard-ui surface: maps the keyboard's field
 * classification and provider URI mapping, action row visible.
 */
@Composable
fun KeyboardPanel(
    images: List<ImageMeta>,
    tags: List<String>,
    activeTag: String?,
    fieldState: FieldState,
    loading: Boolean,
    gridColumns: Int,
    onTagSelected: (String?) -> Unit,
    onImageTap: (ImageMeta) -> Unit,
    onBackspace: () -> Unit,
    onOpenApp: () -> Unit,
) {
    KeyboardSurface(
        images = images,
        tags = tags,
        activeTag = activeTag,
        gridColumns = gridColumns,
        fieldState = fieldState,
        loading = loading,
        showActionRow = true,
        imageUri = { LibraryClient.fileUri(it.refId) },
        onTagSelected = onTagSelected,
        onImageTap = onImageTap,
        onBackspace = onBackspace,
        onOpenApp = onOpenApp,
    )
}
