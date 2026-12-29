package app.pjb.reactum.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.seed.DebugSeeder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class DebugSeederTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun seedsAssetImagesIdempotently() =
        runBlocking {
            val repo = GlobalContext.get().get<LibraryRepository>()
            // Self-hygiene: earlier runs leave the seeded rows behind (idempotent seeder).
            val stale = demoIds(repo)
            if (stale.isNotEmpty()) repo.delete(stale)
            val seeded = DebugSeeder.seed(context, repo)
            assertTrue("expected >= 10 seeded rows, got $seeded", seeded >= 10)
            val library = repo.observeLibrary().first()
            val doge = library.first { it.image.name == "Doge" }
            val dogeTags = repo.tagsForImage(doge.image.id).first().toSet()
            assertTrue("Doge should carry Meme+Classic, got $dogeTags", dogeTags.containsAll(setOf("Meme", "Classic")))
            assertEquals("second run must be a no-op", 0, DebugSeeder.seed(context, repo))
        }

    /** Removal counterpart: demo rows + demo-only tags go; user rows/tags stay. */
    @Test
    fun removeDeletesDemoRowsAndTagsLeavingUserRowsIntact() =
        runBlocking {
            val db = isolatedDb()
            val repo = isolatedRepo(db)
            // User image referencing a demo tag name + a user-only tag.
            val userUri = UiTestFixtures.seedMediaStore(context, "user.png")
            try {
                val userId = repo.import(listOf(userUri)) { "User Import" }.importedIds.first()
                repo.setTags(userId, listOf("Meme", "User Tag"))
                val demoCount = DebugSeeder.seed(context, repo)
                assertTrue("expected >= 10 seeded rows, got $demoCount", demoCount >= 10)

                val removed = DebugSeeder.remove(context, repo)
                assertEquals("every demo image must be reported removed", demoCount, removed)
                val names = repo.observeLibrary().first().map { it.image.name }
                assertTrue("demo rows must be gone, got $names", names.none { it in DebugSeeder.displayNames })
                assertEquals(listOf("User Import"), names)
                // "Meme" is referenced by the user image → kept; "User Tag" → kept.
                assertEquals(
                    listOf("Meme", "User Tag"),
                    repo.tagsForImage(userId).first(),
                )
                val tagNames = repo.observeTags().first().map { it.name }
                assertTrue("user tags must survive, got $tagNames", tagNames.containsAll(listOf("Meme", "User Tag")))
                assertTrue(
                    "demo-only tags must be gone, got $tagNames",
                    tagNames.none {
                        it in DebugSeeder.demoTags &&
                            it != "Meme"
                    },
                )

                assertEquals("second removal must be a no-op", 0, DebugSeeder.remove(context, repo))
            } finally {
                context.contentResolver.delete(userUri, null, null)
                db.close()
            }
        }

    private suspend fun demoIds(repo: LibraryRepository): List<Long> =
        repo
            .observeLibrary()
            .first()
            .filter { it.image.name in DebugSeeder.displayNames }
            .map { it.image.id }

    private fun isolatedDb(): LibraryDatabase =
        androidx.room.Room
            .databaseBuilder(
                context,
                LibraryDatabase::class.java,
                "seedtest-${java.util.UUID.randomUUID()}",
            ).build()

    private fun isolatedRepo(db: LibraryDatabase): LibraryRepository =
        LibraryRepository(context, ImageStorage(context), db.imageDao(), db.tagDao(), db.smartTagDao(), db)
}
