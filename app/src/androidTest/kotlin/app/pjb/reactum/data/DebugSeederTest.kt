package app.pjb.reactum.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
            val assetNames = context.assets.list(DebugSeeder.DIR)?.toSet() ?: emptySet()
            val stale =
                repo
                    .observeLibrary()
                    .first()
                    .filter { it.image.name in assetNames || it.image.name in DebugSeeder.displayNames }
                    .map { it.image.id }
            if (stale.isNotEmpty()) repo.delete(stale)
            val seeded = DebugSeeder.seed(context, repo)
            assertTrue("expected >= 10 seeded rows, got $seeded", seeded >= 10)
            val library = repo.observeLibrary().first()
            val doge = library.first { it.image.name == "Doge" }
            val dogeTags = repo.tagsForImage(doge.image.id).first().toSet()
            assertTrue("Doge should carry Meme+Classic, got $dogeTags", dogeTags.containsAll(setOf("Meme", "Classic")))
            assertEquals("second run must be a no-op", 0, DebugSeeder.seed(context, repo))
        }
}
