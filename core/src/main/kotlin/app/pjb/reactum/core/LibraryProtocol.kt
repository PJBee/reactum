package app.pjb.reactum.core

/**
 * Single source of truth for both sides of the library provider seam: the `:app` provider
 * (`LibraryProvider`/`LibraryContract`) and the IME client (`:keyboard`'s `LibraryClient`).
 * Lives in `:core` because the IME cannot depend on `:app`, so the mirrored literals this
 * replaces could otherwise drift silently. Pure JVM: strings and ints only, no `android.*`.
 */
object LibraryProtocol {
    /** Provider authority — also declared in `:app`'s AndroidManifest `<provider>`. */
    const val AUTHORITY = "com.reactum.library"

    /** URI scheme every provider URI carries (platform constant; single definition — the
     * app-side `Uri` builders and the IME client's string mapping all derive from these). */
    const val SCHEME = "content"

    /** Match path for the all-images query (`content://<authority>/images`). */
    const val IMAGES_PATH = "images"

    /** Match path for the single-row settings query. */
    const val SETTINGS_PATH = "settings"

    /** Base images URI — the single string both sides parse/query against. */
    const val BASE_IMAGES_URI = "$SCHEME://$AUTHORITY/$IMAGES_PATH"

    /** Base settings URI — mirrors `LibraryContract.SETTINGS_URI`. */
    const val BASE_SETTINGS_URI = "$SCHEME://$AUTHORITY/$SETTINGS_PATH"

    /** Last path segment of a file URI (`images/<id>/file`). */
    const val FILE_SEGMENT = "file"

    const val COL_ID = "_id"
    const val COL_GRID_COLUMNS = "grid_columns"

    /** ThemeMode name (SYSTEM/LIGHT/DARK) — the IME resolves its scheme from this (gap 4). */
    const val COL_THEME = "theme"

    /** Material You opt-in as 0/1 (AppSettings.wallpaperColors); 0 = Reactum brand palette. */
    const val COL_WALLPAPER_COLORS = "wallpaper_colors"

    /** Keyboard-size step 0..3 (AppSettings.keyboardHeightStep, 2026-12-27 decision). */
    const val COL_KEYBOARD_HEIGHT_STEP = "keyboard_height_step"

    /** FLAG_SECURE opt-in as 0/1 (AppSettings.secureIme, F-26); 0 = screenshots allowed (default). */
    const val COL_SECURE_IME = "secure_ime"

    /**
     * Criteria-driven smart-tag names matching this row (design decision 8: evaluated in SQL by
     * the provider, e.g. "GIF" ↔ isAnimated). Same unit-separator (`\u001F`) joining semantics as
     * [COL_TAGS]; empty string when no smart tag matches. Names are reserved — manual assignment
     * is rejected — so [COL_TAGS] only ever carries manually assigned tags.
     */
    const val COL_SMART_TAGS = "smart_tags"

    const val COL_NAME = "name"
    const val COL_MIME = "mime_type"
    const val COL_TAGS = "tags"
    const val COL_POSITION = "position"
    const val COL_WIDTH = "width_px"
    const val COL_HEIGHT = "height_px"

    /** Chunk size for cursor batching (spec §4): rows are read in pages, never one giant cursor. */
    const val CHUNK = 256
}
