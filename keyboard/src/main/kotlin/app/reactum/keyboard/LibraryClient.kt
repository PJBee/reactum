package app.reactum.keyboard

import android.content.Context
import android.net.Uri
import app.reactum.core.ImageMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Keyboard-side view of the library (Task 17): provider queries + string-only fileUri mapping. */
interface ImageLibrary {
    suspend fun query(
        tag: String?,
        limit: Int = 200,
    ): List<ImageMeta>
}

class LibraryClient(
    private val context: Context,
) : ImageLibrary {
    companion object {
        const val BASE = "content://com.reactum.library/images"

        /** String mapping only (spec §8): no provider round-trip to build the file URI. */
        fun fileUri(refId: String): Uri = Uri.parse("$BASE/$refId/file")
    }

    override suspend fun query(
        tag: String?,
        limit: Int,
    ): List<ImageMeta> =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val cursor = resolver.query(Uri.parse(BASE), null, null, null, null) ?: return@withContext emptyList()
            cursor.use {
                val idIdx = it.getColumnIndexOrThrow("_id")
                val nameIdx = it.getColumnIndexOrThrow("name")
                val mimeIdx = it.getColumnIndexOrThrow("mime_type")
                val tagsIdx = it.getColumnIndexOrThrow("tags")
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
                        )
                    if (tag == null || tag in meta.tags) metas += meta
                }
                metas
            }
        }
}
