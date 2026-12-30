package app.pjb.reactum.provider

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.room.Room
import app.pjb.reactum.core.LibraryProtocol
import app.pjb.reactum.data.db.ImageEntityWithSmartTags
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.db.MIGRATION_1_2
import app.pjb.reactum.data.db.MIGRATION_2_3
import app.pjb.reactum.data.db.MIGRATION_3_4
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.data.prefs.settingsDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * Signature-guarded read-only library provider (spec §4).
 *
 * Built lazily per process from the app's real DB file; providers are created before
 * Application.onCreate, so Koin is deliberately not used here.
 */
@Suppress("TooManyFunctions") // platform-mandated ContentProvider overrides
class LibraryProvider : ContentProvider() {
    private val database: LibraryDatabase by lazy {
        Room
            .databaseBuilder(
                checkNotNull(context).applicationContext,
                LibraryDatabase::class.java,
                "reactum.db",
            )
            // The IME process can open this file before the app process has migrated it —
            // without the migrations a v2 file crashes the provider (Room identity check).
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .build()
    }

    override fun onCreate(): Boolean = true

    /**
     * Query dispatch over the two match paths (`images[/id]`, `settings`).
     *
     * [projection], [sortOrder], and [selection] other than the literal `"limit"` selection
     * are intentionally ignored; callers must not pass them — doing so yields silently wrong
     * results, not an error. The columns cursor carries are fixed ([contractColumns]); the
     * only honored selection is the row-count cap (`"limit"` with `selectionArgs[0]`).
     */
    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val segments = uri.pathSegments ?: return null
        return when {
            segments.size == 1 && segments[0] == LibraryProtocol.IMAGES_PATH ->
                queryAll(limitOf(selection, selectionArgs))
            segments.size == 1 && segments[0] == LibraryProtocol.SETTINGS_PATH -> querySettings()
            segments.size == 2 && segments[0] == LibraryProtocol.IMAGES_PATH ->
                segments[1].toLongOrNull()?.let { querySingle(it) }
            else -> null
        }
    }

    private fun limitOf(
        selection: String?,
        args: Array<out String>?,
    ): Int? = if (selection == "limit" && args != null && args.isNotEmpty()) args[0].toIntOrNull() else null

    /** Chunked (batched) read: pages of [LibraryContract.CHUNK], honoring an optional limit. */
    private fun queryAll(limit: Int?): Cursor {
        val cursor = MatrixCursor(contractColumns())
        var offset = 0
        while (limit == null || offset < limit) {
            val remaining = limit?.let { it - offset } ?: Int.MAX_VALUE
            val pageSize = minOf(LibraryContract.CHUNK, remaining)
            val page =
                runBlocking {
                    database.imageDao().pageWithSmartTags(limit = pageSize, offset = offset)
                }
            page.forEach { row -> cursor.addRow(row.toCursorRow()) }
            offset += page.size
            if (page.size < pageSize) break
        }
        return cursor
    }

    /**
     * Settings query (feature A + mvp-report gap 4): one row exposing the user preferences
     * the IME may read (grid column count, ThemeMode name). Same-process DataStore via the
     * shared delegate — no Koin here, matching the provider's construction policy.
     */
    private fun querySettings(): Cursor {
        val repository = SettingsRepository(checkNotNull(context).settingsDataStore)
        val settings = runBlocking { repository.settings.first() }
        return MatrixCursor(
            arrayOf(
                LibraryContract.COL_GRID_COLUMNS,
                LibraryContract.COL_THEME,
                LibraryContract.COL_WALLPAPER_COLORS,
                LibraryContract.COL_KEYBOARD_HEIGHT_STEP,
                LibraryContract.COL_SECURE_IME,
            ),
        ).apply {
            addRow(
                arrayOf<Any?>(
                    settings.gridColumns,
                    settings.theme.name,
                    // 0/1 int: MatrixCursor carries no Boolean column type; the IME
                    // reads it back with getInt (same seam as the grid column count).
                    if (settings.wallpaperColors) 1 else 0,
                    // Keyboard-size step 0..3 (2026-12-27 decision): same int seam
                    // as the grid column count.
                    settings.keyboardHeightStep,
                    // FLAG_SECURE opt-in (F-26): same 0/1 int seam as wallpaper colors.
                    if (settings.secureIme) 1 else 0,
                ),
            )
        }
    }

    private fun querySingle(id: Long): Cursor? {
        val row = runBlocking { database.imageDao().getByIdWithSmartTags(id) } ?: return null
        val cursor = MatrixCursor(contractColumns())
        cursor.addRow(cursorRow(row))
        return cursor
    }

    private fun contractColumns() =
        arrayOf(
            LibraryContract.COL_ID,
            LibraryContract.COL_NAME,
            LibraryContract.COL_MIME,
            LibraryContract.COL_TAGS,
            LibraryContract.COL_SMART_TAGS,
            LibraryContract.COL_POSITION,
            LibraryContract.COL_WIDTH,
            LibraryContract.COL_HEIGHT,
        )

    private fun ImageEntityWithSmartTags.toCursorRow(): Array<Any?> = cursorRow(this)

    private fun cursorRow(row: ImageEntityWithSmartTags): Array<Any?> =
        arrayOf(
            row.image.id,
            row.image.name,
            row.image.mimeType,
            row.tags.joinToString("\u001F"),
            row.smartTags.joinToString("\u001F"),
            row.image.position,
            row.image.widthPx,
            row.image.heightPx,
        )

    @Suppress("ReturnCount") // guard-clause validation is the idiomatic shape for provider entry points
    override fun openFile(
        uri: Uri,
        mode: String,
    ): ParcelFileDescriptor? {
        val segments = uri.pathSegments ?: return null
        if (
            segments.size != LibraryContract.FILE_URI_SEGMENTS ||
            segments[0] != LibraryProtocol.IMAGES_PATH ||
            segments[2] != LibraryProtocol.FILE_SEGMENT
        ) {
            return null
        }
        val id = segments[1].toLongOrNull() ?: return null
        val row = runBlocking { database.imageDao().getById(id) } ?: return null
        val file = File(checkNotNull(context).filesDir, row.relPath)
        if (!file.exists()) return null
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode))
    }

    override fun getType(uri: Uri): String? {
        val segments = uri.pathSegments ?: return null
        return when {
            segments.size == 1 -> "vnd.android.cursor.dir/vnd.reactum.images"
            segments.size == 2 -> "vnd.android.cursor.item/vnd.reactum.image"
            segments.size == LibraryContract.FILE_URI_SEGMENTS && segments[2] == LibraryProtocol.FILE_SEGMENT ->
                segments[1].toLongOrNull()?.let { id -> runBlocking { database.imageDao().getById(id)?.mimeType } }
            else -> null
        }
    }

    // Read-only in v1: mutators are unsupported.
    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = throw UnsupportedOperationException("library provider is read-only in v1")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = throw UnsupportedOperationException("library provider is read-only in v1")

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = throw UnsupportedOperationException("library provider is read-only in v1")
}
