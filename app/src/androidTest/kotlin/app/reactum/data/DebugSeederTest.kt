package app.reactum.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.reactum.data.seed.DebugSeeder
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
    fun seedsAssetImagesIdempotently() = runBlocking {
        val repo = GlobalContext.get().get<LibraryRepository>()
        // Self-hygiene: earlier runs leave the asset-named rows behind (idempotent seeder).
        val assetNames = context.assets.list(DebugSeeder.DIR)?.toSet() ?: emptySet()
        val stale = repo.observeLibrary().first()
            .filter { it.image.name in assetNames }.map { it.image.id }
        if (stale.isNotEmpty()) repo.delete(stale)
        val seeded = DebugSeeder.seed(context, repo)
        assertTrue("expected >= 10 seeded rows, got $seeded", seeded >= 10)
        val names = repo.observeLibrary().first().map { it.image.name }.toSet()
        assertTrue("doge.jpg missing: $names", "doge.jpg" in names)
        assertEquals("second run must be a no-op", 0, DebugSeeder.seed(context, repo))
    }
}