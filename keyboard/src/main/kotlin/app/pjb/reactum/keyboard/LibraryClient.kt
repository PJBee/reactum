package app.pjb.reactum.keyboard

import android.content.Context
import android.net.Uri
import app.pjb.reactum.core.DEFAULT_QUERY_LIMIT
import app.pjb.reactum.core.ImageMeta
import app.pjb.reactum.core.LibraryProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Keyboard-side view of the library (Task 17): provider queries + string-only fileUri mapping. */
interface ImageLibrary {
    suspend fun query(
        tag: String?,
        limit: Int = DEFAULT_QUERY_LIMIT,
    ): List<ImageMeta>

    /** User grid column count via the provider settings query; never the app's private DataStore. */
    suspend fun gridColumns(): Int

    /**
     * User theme as a resolved dark flag (mvp-report gap 4): LIGHT → false, DARK → true,
     * SYSTEM/unknown/unreachable → null (follow the system). Same provider settings query
     * as [gridColumns]; never the app's private DataStore.
     */
    suspend fun darkTheme(): Boolean?

    /**
     * Material You opt-in (brand palette otherwise), same provider settings query as
     * [darkTheme]; unknown/unreachable → false (brand — the app default).
     */
    suspend fun wallpaperColors(): Boolean

    /**
     * Keyboard-size step 0..3 (2026-12-27 decision), same provider settings query as
     * [gridColumns]; missing column/unreachable → [DEFAULT_KEYBOARD_HEIGHT_STEP] (the
     * app default of 2, tolerant of an older provider).
     */
    suspend fun keyboardHeightStep(): Int

    /** User grid row count 1..2 via the provider settings query (TODO item 1). */
    suspend fun keyboardRows(): Int
}

class LibraryClient(
    private val context: Context,
) : ImageLibrary {
    companion object {
        /** Provider seam constants live in :core (LibraryProtocol) — the IME cannot depend on :app. */
        const val BASE = LibraryProtocol.BASE_IMAGES_URI

        /** Settings query path (feature A): mirrors LibraryContract.SETTINGS_URI. */
        private const val SETTINGS = LibraryProtocol.BASE_SETTINGS_URI

        /** Fallback when the provider is unreachable or returns no row; matches the app default of 3. */
        const val DEFAULT_GRID_COLUMNS = 3

        /** Fallback when the provider is unreachable or returns no row; matches the app default of 2. */
        const val DEFAULT_KEYBOARD_HEIGHT_STEP = 2

        /** App default grid row count (TODO item 1); older providers default here. */
        const val DEFAULT_KEYBOARD_ROWS = 1

        /** String mapping only (spec §8): no provider round-trip to build the file URI. */
        fun fileUri(refId: String): Uri = Uri.parse("$BASE/$refId/${LibraryProtocol.FILE_SEGMENT}")
    }

    override suspend fun gridColumns(): Int =
        withContext(Dispatchers.IO) {
            runCatching {
                val cursor = context.contentResolver.query(Uri.parse(SETTINGS), null, null, null, null)
                cursor
                    ?.use {
                        if (it.moveToFirst()) {
                            it.getInt(it.getColumnIndexOrThrow(LibraryProtocol.COL_GRID_COLUMNS))
                        } else {
                            DEFAULT_GRID_COLUMNS
                        }
                    } ?: DEFAULT_GRID_COLUMNS
            }.getOrDefault(DEFAULT_GRID_COLUMNS)
        }

    override suspend fun darkTheme(): Boolean? =
        withContext(Dispatchers.IO) {
            runCatching {
                val cursor = context.contentResolver.query(Uri.parse(SETTINGS), null, null, null, null)
                cursor
                    ?.use {
                        if (it.moveToFirst()) {
                            when (it.getString(it.getColumnIndexOrThrow(LibraryProtocol.COL_THEME))) {
                                "DARK" -> true
                                "LIGHT" -> false
                                else -> null
                            }
                        } else {
                            null
                        }
                    } ?: null
            }.getOrNull()
        }

    override suspend fun wallpaperColors(): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val cursor = context.contentResolver.query(Uri.parse(SETTINGS), null, null, null, null)
                cursor
                    ?.use {
                        if (it.moveToFirst()) {
                            // Tolerant lookup: an older provider without the column simply
                            // yields the app default (brand).
                            val index = it.getColumnIndex(LibraryProtocol.COL_WALLPAPER_COLORS)
                            index >= 0 && it.getInt(index) != 0
                        } else {
                            false
                        }
                    } ?: false
            }.getOrDefault(false)
        }

    override suspend fun keyboardHeightStep(): Int =
        withContext(Dispatchers.IO) {
            runCatching {
                val cursor = context.contentResolver.query(Uri.parse(SETTINGS), null, null, null, null)
                cursor
                    ?.use {
                        if (it.moveToFirst()) {
                            // Tolerant lookup: an older provider without the column simply
                            // yields the app default (2).
                            val index = it.getColumnIndex(LibraryProtocol.COL_KEYBOARD_HEIGHT_STEP)
                            if (index >= 0) it.getInt(index) else DEFAULT_KEYBOARD_HEIGHT_STEP
                        } else {
                            DEFAULT_KEYBOARD_HEIGHT_STEP
                        }
                    } ?: DEFAULT_KEYBOARD_HEIGHT_STEP
            }.getOrDefault(DEFAULT_KEYBOARD_HEIGHT_STEP)
        }

    override suspend fun keyboardRows(): Int =
        withContext(Dispatchers.IO) {
            runCatching {
                val cursor = context.contentResolver.query(Uri.parse(SETTINGS), null, null, null, null)
                cursor
                    ?.use {
                        if (it.moveToFirst()) {
                            // Tolerant lookup: an older provider without the column simply
                            // yields the app default (1 row).
                            val index = it.getColumnIndex(LibraryProtocol.COL_KEYBOARD_ROWS)
                            if (index >= 0) it.getInt(index) else DEFAULT_KEYBOARD_ROWS
                        } else {
                            DEFAULT_KEYBOARD_ROWS
                        }
                    } ?: DEFAULT_KEYBOARD_ROWS
            }.getOrDefault(DEFAULT_KEYBOARD_ROWS)
        }

    override suspend fun query(
        tag: String?,
        limit: Int,
    ): List<ImageMeta> =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val cursor = resolver.query(Uri.parse(BASE), null, null, null, null) ?: return@withContext emptyList()
            cursor.use {
                val idIdx = it.getColumnIndexOrThrow(LibraryProtocol.COL_ID)
                val nameIdx = it.getColumnIndexOrThrow(LibraryProtocol.COL_NAME)
                val mimeIdx = it.getColumnIndexOrThrow(LibraryProtocol.COL_MIME)
                val tagsIdx = it.getColumnIndexOrThrow(LibraryProtocol.COL_TAGS)
                // Tolerant lookup: an older provider without smart_tags simply yields no smart names.
                val smartTagsIdx = it.getColumnIndex(LibraryProtocol.COL_SMART_TAGS)
                val metas = mutableListOf<ImageMeta>()
                while (it.moveToNext() && metas.size < limit) {
                    val meta =
                        ImageMeta(
                            refId = it.getLong(idIdx).toString(),
                            sourceId = "library",
                            name = it.getString(nameIdx),
                            mimeType = it.getString(mimeIdx),
                            tags =
                                it
                                    .getString(tagsIdx)
                                    .orEmpty()
                                    .split('\u001F')
                                    .filter(String::isNotEmpty),
                            smartTags =
                                if (smartTagsIdx >= 0) {
                                    it
                                        .getString(smartTagsIdx)
                                        .orEmpty()
                                        .split('\u001F')
                                        .filter(String::isNotEmpty)
                                        .toSet()
                                } else {
                                    emptySet()
                                },
                        )
                    // Filtering routes through the union (design decision 8): the provider owns
                    // criteria evaluation; the keyboard only matches names, smart or manual.
                    if (tag == null || tag in meta.tags || tag in meta.smartTags) metas += meta
                }
                metas
            }
        }
}
