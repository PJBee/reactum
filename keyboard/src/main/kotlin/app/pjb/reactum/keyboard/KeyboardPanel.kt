package app.pjb.reactum.keyboard

import androidx.compose.runtime.Composable
import app.pjb.reactum.core.ImageMeta
import app.pjb.reactum.keyboardui.FieldState
import app.pjb.reactum.keyboardui.KEYBOARD_HEIGHT_STEP_DEFAULT
import app.pjb.reactum.keyboardui.KEYBOARD_ROWS_DEFAULT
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
    // Keyboard-size step 0..3 (2026-12-27 decision), from the provider settings
    // query; drives the derived strip geometry on the shared surface.
    keyboardHeightStep: Int = KEYBOARD_HEIGHT_STEP_DEFAULT,
    rows: Int = KEYBOARD_ROWS_DEFAULT,
    onTagSelected: (String?) -> Unit,
    onImageTap: (ImageMeta) -> Unit,
    onOpenApp: () -> Unit,
    // "Hide keyboard" action button (TODO item 5, 2026-12-31): retract the IME only.
    onHideKeyboard: () -> Unit = {},
    // "Previous keyboard" action button (TODO item 5): tap switches to the previously
    // used IME (picker fallback), long-press opens the system input-method picker.
    onPreviousKeyboard: () -> Unit,
    onShowImePicker: () -> Unit,
    darkTheme: Boolean? = null,
    wallpaperColors: Boolean = false,
) {
    KeyboardSurface(
        images = images,
        tags = tags,
        activeTag = activeTag,
        gridColumns = gridColumns,
        keyboardHeightStep = keyboardHeightStep,
        rows = rows,
        fieldState = fieldState,
        loading = loading,
        showActionRow = true,
        // The IME window's bottom edge sits at the screen bottom, under the system
        // nav bar: pad the panel content above it (the app preview host anchors
        // above the nav area instead and leaves this off).
        navigationBarInset = true,
        // ThemeMode seam (mvp-report gap 4): the service resolves the persisted
        // ThemeMode setting through the provider settings query; null = system.
        // Wallpaper colors seam: same provider settings query; false = Reactum brand.
        darkTheme = darkTheme,
        wallpaperColors = wallpaperColors,
        imageUri = { LibraryClient.fileUri(it.refId) },
        onTagSelected = onTagSelected,
        onImageTap = onImageTap,
        onOpenApp = onOpenApp,
        onHideKeyboard = onHideKeyboard,
        onPreviousKeyboard = onPreviousKeyboard,
        onShowImePicker = onShowImePicker,
    )
}
