package app.pjb.reactum.provider

import android.net.Uri

/** Library provider contract (spec §4): authority, matcher paths, column names. */
object LibraryContract {
    const val AUTHORITY = "com.reactum.library"

    val BASE_URI: Uri = Uri.parse("content://$AUTHORITY/images")

    /** Single-row settings query (feature A): user preferences the IME is allowed to read. */
    val SETTINGS_URI: Uri = Uri.parse("content://$AUTHORITY/settings")

    fun imageUri(id: Long): Uri = Uri.parse("$BASE_URI/$id")

    fun fileUri(id: Long): Uri = Uri.parse("$BASE_URI/$id/file")

    /** Path-segment count of a file URI: `images/<id>/file`. */
    const val FILE_URI_SEGMENTS = 3

    const val COL_ID = "_id"
    const val COL_GRID_COLUMNS = "grid_columns"

    /** ThemeMode name (SYSTEM/LIGHT/DARK) — the IME resolves its scheme from this (gap 4). */
    const val COL_THEME = "theme"

    /** Material You opt-in as 0/1 (AppSettings.wallpaperColors); 0 = Reactum brand palette. */
    const val COL_WALLPAPER_COLORS = "wallpaper_colors"

    /** Keyboard-size step 0..3 (AppSettings.keyboardHeightStep, 2026-12-27 decision); drives the IME strip geometry. */
    const val COL_KEYBOARD_HEIGHT_STEP = "keyboard_height_step"
    const val COL_NAME = "name"
    const val COL_MIME = "mime_type"
    const val COL_TAGS = "tags"

    /**
     * Criteria-driven smart-tag names matching this row (design decision 8: evaluated in SQL by
     * the provider, e.g. "GIF" ↔ isAnimated). Same unit-separator (`\u001F`) joining semantics as
     * [COL_TAGS]; empty string when no smart tag matches. Names are reserved — manual assignment
     * is rejected — so [COL_TAGS] only ever carries manually assigned tags.
     */
    const val COL_SMART_TAGS = "smart_tags"
    const val COL_POSITION = "position"
    const val COL_WIDTH = "width_px"
    const val COL_HEIGHT = "height_px"

    /** Chunk size for cursor batching (spec §4): rows are read in pages, never one giant cursor. */
    const val CHUNK = 256
}
