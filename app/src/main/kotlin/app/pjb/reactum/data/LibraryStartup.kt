package app.pjb.reactum.data

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import app.pjb.reactum.data.db.ImageDao
import app.pjb.reactum.data.db.SmartTagDao
import app.pjb.reactum.data.db.SmartTagEntity
import app.pjb.reactum.data.db.SmartTagPredicate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Startup maintenance, run once per process off the main thread:
 * 1. Seeds the built-in GIF smart tag — fresh installs never run the v1→v2 migration INSERT.
 * 2. Backfills [app.pjb.reactum.data.db.ImageEntity.isAnimated] on legacy rows by decoding each
 *    stored file once (SQL cannot inspect image content). A flag makes later startups a no-op.
 */
class LibraryStartup(
    private val context: Context,
    private val smartTagDao: SmartTagDao,
    private val imageDao: ImageDao,
    private val prefsName: String = PREFS_NAME,
) {
    suspend fun run() {
        smartTagDao.insert(
            SmartTagEntity(
                name = BUILTIN_GIF_NAME,
                predicate = SmartTagPredicate.ANIMATED.name,
                params = EMPTY_PARAMS,
            ),
        )
        backfillAnimated()
    }

    private suspend fun backfillAnimated() =
        withContext(Dispatchers.IO) {
            val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            if (prefs.getBoolean(KEY_BACKFILL_DONE, false)) return@withContext
            imageDao.rowsWithUnknownAnimation().forEach { row ->
                val animated =
                    runCatching {
                        File(context.filesDir, row.relPath)
                            .let { ImageDecoder.decodeDrawable(ImageDecoder.createSource(it)) is AnimatedImageDrawable }
                    }.getOrDefault(false)
                if (animated) imageDao.setAnimated(row.id, true)
            }
            prefs.edit().putBoolean(KEY_BACKFILL_DONE, true).apply()
        }

    companion object {
        const val BUILTIN_GIF_NAME = "GIF"
        const val EMPTY_PARAMS = "{}"
        private const val PREFS_NAME = "reactum_startup"
        private const val KEY_BACKFILL_DONE = "animatedBackfillDone"
    }
}
