package app.reactum.data.seed

import android.content.Context
import androidx.core.content.FileProvider
import app.reactum.BuildConfig
import app.reactum.data.LibraryRepository
import kotlinx.coroutines.flow.first
import java.io.File

/**
 * Debug-only seeder: copies the `assets/seed_images` directory into private storage and imports them
 * through the normal repository pipeline. Idempotent by file name; no-op outside debug builds.
 */
object DebugSeeder {

    const val DIR = "seed_images"
    private const val PROVIDER_AUTHORITY = "app.reactum.filesystem"

    suspend fun seed(context: Context, repository: LibraryRepository): Int {
        if (!BuildConfig.DEBUG) return 0
        val names = context.assets.list(DIR)?.sorted() ?: return 0
        val existing = repository.observeLibrary().first().map { it.image.name }.toSet()
        val missing = names.filter { it !in existing }
        if (missing.isEmpty()) return 0
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val uris = missing.map { name ->
            val file = File(dir, name)
            context.assets.open("$DIR/$name").use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
            name to FileProvider.getUriForFile(context, PROVIDER_AUTHORITY, file)
        }
        val byUri = uris.associate { it.second to it.first }
        repository.import(uris.map { it.second }) { uri -> byUri[uri] }
        return missing.size
    }
}