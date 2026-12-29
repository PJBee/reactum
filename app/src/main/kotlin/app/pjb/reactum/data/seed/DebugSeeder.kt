package app.pjb.reactum.data.seed

import android.content.Context
import androidx.core.content.FileProvider
import app.pjb.reactum.BuildConfig
import app.pjb.reactum.data.LibraryRepository
import kotlinx.coroutines.flow.first
import java.io.File

/**
 * Debug-only seeder: copies the `assets/seed_images` directory into private storage, imports them
 * through the normal repository pipeline, and applies the [MANIFEST] metadata (display name +
 * flat tags, restored from the prior prototype's SeedTestData seeder). Idempotent by display name;
 * no-op outside debug builds. [remove] is the counterpart: it deletes exactly the manifest
 * images and demo-only tags, leaving user rows untouched.
 */
object DebugSeeder {
    const val DIR = "seed_images"
    private const val PROVIDER_AUTHORITY = "app.pjb.reactum.filesystem"

    /** Display names the seeder writes; used by tests for self-hygiene cleanup. */
    val displayNames: Set<String>
        get() = MANIFEST.mapTo(mutableSetOf()) { it.displayName }

    /**
     * Tags the manifest writes. The seeder reuses existing tags of the same name, so a tag is
     * only a demo artifact when NO remaining image references it — [remove] applies exactly
     * that check before deleting, leaving user-created tags intact.
     */
    val demoTags: Set<String>
        get() = MANIFEST.flatMapTo(mutableSetOf()) { it.tags }

    private data class SeedEntry(
        val asset: String,
        val displayName: String,
        val tags: List<String>,
    )

    private val MANIFEST =
        listOf(
            SeedEntry("chang.gif", "Chang", listOf("Reaction")),
            SeedEntry("doge.jpg", "Doge", listOf("Meme", "Classic")),
            SeedEntry("firstworld.jpg", "First World Problems", listOf("Meme")),
            SeedEntry("fry.jpg", "Not Sure If", listOf("Meme", "Reaction")),
            SeedEntry("larry.gif", "Larry David", listOf("Reaction")),
            SeedEntry("michael.gif", "Michael Scott \"No\"", listOf("Reaction")),
            SeedEntry("perry.gif", "Perry", emptyList()),
            SeedEntry("rogers.gif", "Rogers", emptyList()),
            SeedEntry("smart.jpg", "Roll Safe", listOf("Meme", "Reaction")),
            SeedEntry("spongemock.jpg", "Mocking SpongeBob", listOf("Meme", "Reaction")),
        )

    suspend fun seed(
        context: Context,
        repository: LibraryRepository,
    ): Int {
        val missing = missingEntries(context, repository)
        if (missing.isEmpty()) return 0
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val uris =
            missing.map { entry ->
                val file = File(dir, entry.asset)
                context.assets.open("$DIR/${entry.asset}").use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
                entry to FileProvider.getUriForFile(context, PROVIDER_AUTHORITY, file)
            }
        val byUri = uris.associate { it.second to it.first }
        // Import + tagging run as ONE transaction: a cancellation mid-seed (activity teardown)
        // rolls the whole seed back instead of leaving orphan rows that a later cleanup's
        // delete trips over with FOREIGN KEY failures. Asset copies above stay outside it.
        repository.transaction {
            val outcome = repository.import(uris.map { it.second }) { uri -> byUri[uri]?.displayName }
            // Seed assets are content-distinct, so every entry imports in order; tag by index.
            outcome.importedIds.forEachIndexed { index, id ->
                val tags = uris[index].first.tags
                if (tags.isNotEmpty()) repository.setTags(id, tags)
            }
        }
        return missing.size
    }

    /**
     * Removes exactly the manifest images (rows + copied files via the repository delete path)
     * and the demo tags no remaining image references. Idempotent; no-op outside debug builds.
     */
    suspend fun remove(
        context: Context,
        repository: LibraryRepository,
    ): Int =
        if (!BuildConfig.DEBUG) {
            0
        } else {
            val demo =
                repository
                    .observeLibrary()
                    .first()
                    .filter { it.image.name in displayNames }
            if (demo.isEmpty()) {
                0
            } else {
                repository.delete(demo.map { it.image.id })
                val referenced =
                    repository
                        .observeLibrary()
                        .first()
                        .flatMap { it.tags }
                        .toSet()
                repository.deleteTagsByName(demoTags.filterNot { it in referenced })
                demo.size
            }
        }

    private suspend fun missingEntries(
        context: Context,
        repository: LibraryRepository,
    ): List<SeedEntry> {
        val assetNames =
            context.assets
                .list(DIR)
                ?.toSet()
                .takeIf { BuildConfig.DEBUG } ?: return emptyList()
        val entries = MANIFEST.filter { it.asset in assetNames }
        val existing =
            repository
                .observeLibrary()
                .first()
                .map { it.image.name }
                .toSet()
        return entries.filter { it.displayName !in existing }
    }
}
