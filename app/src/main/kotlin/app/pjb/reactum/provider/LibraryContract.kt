package app.pjb.reactum.provider

import android.net.Uri
import app.pjb.reactum.core.LibraryProtocol

/**
 * Library provider contract (spec §4): authority, matcher paths, column names.
 * Literal names/values live in [LibraryProtocol] (shared with the IME client); this
 * object keeps the `Uri` builders and the provider-side view of the same names.
 */
object LibraryContract {
    const val AUTHORITY = LibraryProtocol.AUTHORITY

    val BASE_URI: Uri = Uri.parse(LibraryProtocol.BASE_IMAGES_URI)

    /** Single-row settings query (feature A): user preferences the IME is allowed to read. */
    val SETTINGS_URI: Uri = Uri.parse(LibraryProtocol.BASE_SETTINGS_URI)

    fun imageUri(id: Long): Uri = Uri.parse("$BASE_URI/$id")

    fun fileUri(id: Long): Uri = Uri.parse("$BASE_URI/$id/${LibraryProtocol.FILE_SEGMENT}")

    /** Path-segment count of a file URI: `images/<id>/file`. */
    const val FILE_URI_SEGMENTS = 3

    // Column and path constants are re-exported aliases; the per-constant docs (semantics,
    // formats, defaults) live on LibraryProtocol — see it, don't duplicate them here.

    const val COL_ID = LibraryProtocol.COL_ID
    const val COL_GRID_COLUMNS = LibraryProtocol.COL_GRID_COLUMNS

    /** ThemeMode name (SYSTEM/LIGHT/DARK) — the IME resolves its scheme from this (gap 4). */
    const val COL_THEME = LibraryProtocol.COL_THEME

    /** Material You opt-in as 0/1 (AppSettings.wallpaperColors); 0 = Reactum brand palette. */
    const val COL_WALLPAPER_COLORS = LibraryProtocol.COL_WALLPAPER_COLORS

    /** Keyboard-size step 0..3 (AppSettings.keyboardHeightStep, 2026-12-27 decision); drives the IME strip geometry. */
    const val COL_KEYBOARD_HEIGHT_STEP = LibraryProtocol.COL_KEYBOARD_HEIGHT_STEP

    /** FLAG_SECURE opt-in as 0/1 (AppSettings.secureIme, F-26); 0 = screenshots allowed (default). */
    const val COL_SECURE_IME = LibraryProtocol.COL_SECURE_IME
    const val COL_NAME = LibraryProtocol.COL_NAME
    const val COL_MIME = LibraryProtocol.COL_MIME
    const val COL_TAGS = LibraryProtocol.COL_TAGS

    /** Criteria-driven smart-tag names matching this row; see [LibraryProtocol.COL_SMART_TAGS]. */
    const val COL_SMART_TAGS = LibraryProtocol.COL_SMART_TAGS
    const val COL_POSITION = LibraryProtocol.COL_POSITION
    const val COL_WIDTH = LibraryProtocol.COL_WIDTH
    const val COL_HEIGHT = LibraryProtocol.COL_HEIGHT

    /** Chunk size for cursor batching (spec §4): rows are read in pages, never one giant cursor. */
    const val CHUNK = LibraryProtocol.CHUNK
}
