package app.pjb.reactum.provider

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.room.Room
import app.pjb.reactum.data.db.ImageEntity
import app.pjb.reactum.data.db.ImageEntityWithTags
import app.pjb.reactum.data.db.LibraryDatabase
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
            ).build()
    }

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val segments = uri.pathSegments ?: return null
        return when {
            segments.size == 1 && segments[0] == "images" -> queryAll(limitOf(selection, selectionArgs))
            segments.size == 1 && segments[0] == "settings" -> querySettings()
            segments.size == 2 && segments[0] == "images" ->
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
                    database.imageDao().page(limit = pageSize, offset = offset)
                }
            page.forEach { row -> cursor.addRow(row.toCursorRow()) }
            offset += page.size
            if (page.size < pageSize) break
        }
        return cursor
    }

    /**
     * Settings query (feature A): one row exposing the user preferences the IME may read
     * (grid column count). Same-process DataStore via the shared delegate — no Koin here,
     * matching the provider's construction policy.
     */
    private fun querySettings(): Cursor {
        val repository = SettingsRepository(checkNotNull(context).settingsDataStore)
        val columns = runBlocking { repository.gridColumns() }
        return MatrixCursor(arrayOf(LibraryContract.COL_GRID_COLUMNS)).apply {
            addRow(arrayOf(columns))
        }
    }

    private fun querySingle(id: Long): Cursor? {
        val row = runBlocking { database.imageDao().getById(id) } ?: return null
        val tags = runBlocking { database.tagDao().tagsForImage(id).first() }
        val cursor = MatrixCursor(contractColumns())
        cursor.addRow(cursorRow(row, tags))
        return cursor
    }

    private fun contractColumns() =
        arrayOf(
            LibraryContract.COL_ID,
            LibraryContract.COL_NAME,
            LibraryContract.COL_MIME,
            LibraryContract.COL_TAGS,
            LibraryContract.COL_POSITION,
            LibraryContract.COL_WIDTH,
            LibraryContract.COL_HEIGHT,
        )

    private fun ImageEntityWithTags.toCursorRow(): Array<Any?> = cursorRow(image, tags)

    private fun cursorRow(
        image: ImageEntity,
        tags: List<String>,
    ): Array<Any?> =
        arrayOf(
            image.id,
            image.name,
            image.mimeType,
            tags.joinToString("\u001F"),
            image.position,
            image.widthPx,
            image.heightPx,
        )

    @Suppress("ReturnCount") // guard-clause validation is the idiomatic shape for provider entry points
    override fun openFile(
        uri: Uri,
        mode: String,
    ): ParcelFileDescriptor? {
        val segments = uri.pathSegments ?: return null
        if (segments.size != LibraryContract.FILE_URI_SEGMENTS || segments[0] != "images" || segments[2] != "file") {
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
            segments.size == LibraryContract.FILE_URI_SEGMENTS && segments[2] == "file" ->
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
