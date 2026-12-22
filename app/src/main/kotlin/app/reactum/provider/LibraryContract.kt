package app.reactum.provider

import android.net.Uri

/** Library provider contract (spec §4): authority, matcher paths, column names. */
object LibraryContract {
    const val AUTHORITY = "com.reactum.library"

    val BASE_URI: Uri = Uri.parse("content://$AUTHORITY/images")

    fun imageUri(id: Long): Uri = Uri.parse("$BASE_URI/$id")

    fun fileUri(id: Long): Uri = Uri.parse("$BASE_URI/$id/file")

    /** Path-segment count of a file URI: `images/<id>/file`. */
    const val FILE_URI_SEGMENTS = 3

    const val COL_ID = "_id"
    const val COL_NAME = "name"
    const val COL_MIME = "mime_type"
    const val COL_TAGS = "tags"
    const val COL_POSITION = "position"
    const val COL_WIDTH = "width_px"
    const val COL_HEIGHT = "height_px"

    /** Chunk size for cursor batching (spec §4): rows are read in pages, never one giant cursor. */
    const val CHUNK = 256
}
