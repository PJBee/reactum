package app.pjb.reactum.keyboard

import app.pjb.reactum.core.ImageMeta
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic cache tests: lazy load, reuse, hide-eviction with delayed release. */
@OptIn(ExperimentalCoroutinesApi::class)
class GridCacheTest {
    private class CountingLibrary(
        private val metas: List<ImageMeta>,
    ) : ImageLibrary {
        var queries = 0

        override suspend fun query(
            tag: String?,
            limit: Int,
        ): List<ImageMeta> {
            queries++
            return metas
        }

        override suspend fun gridColumns(): Int = LibraryClient.DEFAULT_GRID_COLUMNS

        override suspend fun darkTheme(): Boolean? = null

        override suspend fun wallpaperColors(): Boolean = false

        override suspend fun keyboardHeightStep(): Int = LibraryClient.DEFAULT_KEYBOARD_HEIGHT_STEP

        override suspend fun keyboardRows(): Int = LibraryClient.DEFAULT_KEYBOARD_ROWS
    }

    private fun meta(
        id: Long,
        vararg tags: String,
        smartTags: Set<String> = emptySet(),
    ) = ImageMeta(
        refId = id.toString(),
        sourceId = "library",
        name = "img-$id.png",
        mimeType = "image/png",
        tags = tags.toList(),
        smartTags = smartTags,
    )

    @Test
    fun chipsIncludeSmartTagNames() =
        runTest {
            val cache =
                GridCache(
                    library = CountingLibrary(listOf(meta(1, smartTags = setOf("GIF")))),
                    scope = backgroundScope,
                )
            cache.show()
            assertEquals(listOf("GIF"), cache.tags())
        }

    /** Settled tag-manager spec (2026-12-27): chip order matches the library's unified
     * listing — smart first (alphabetical), then manual in the GIVEN order (the provider
     * hands rows over in `tags.sortOrder`, so GridCache must not re-sort). */
    @Test
    fun chipsOrderPutsSmartFirstThenManualInProviderOrder() =
        runTest {
            val cache =
                GridCache(
                    library =
                        CountingLibrary(
                            listOf(
                                meta(1, "zeta", "alpha", smartTags = setOf("GIF")),
                                meta(2, "Beta", smartTags = setOf("ZED")),
                            ),
                        ),
                    scope = backgroundScope,
                )
            cache.show()
            assertEquals(listOf("GIF", "ZED", "zeta", "alpha", "Beta"), cache.tags())
        }

    @Test
    fun firstShowLoadsSecondShowHitsCache() =
        runTest {
            val library = CountingLibrary(listOf(meta(1), meta(2, "pets")))
            var coilClears = 0
            val cache =
                GridCache(
                    library = library,
                    scope = backgroundScope,
                    onEvict = { coilClears++ },
                )

            val first = cache.show()
            assertEquals(2, first.size)
            assertEquals(1, library.queries)

            val second = cache.show()
            assertEquals(2, second.size)
            assertEquals("second show must not re-query", 1, library.queries)
            assertEquals(listOf("pets"), cache.tags())
        }

    @Test
    fun hideEvictsAfterDelayedRelease() =
        runTest {
            val library = CountingLibrary(listOf(meta(1)))
            var coilClears = 0
            val cache =
                GridCache(
                    library = library,
                    scope = backgroundScope,
                    onEvict = { coilClears++ },
                )

            cache.show()
            cache.hide()
            // before the delayed release fires: still cached
            advanceTimeBy(GridCache.EVICT_DELAY_MS - 1)
            testScheduler.advanceUntilIdle()
            assertEquals(0, coilClears)

            advanceTimeBy(2)
            testScheduler.advanceUntilIdle()
            assertEquals(1, coilClears)
            assertNull(cache.peek())

            // next show reloads
            cache.show()
            assertEquals(2, library.queries)
            assertTrue(cache.peek()!!.isNotEmpty())
        }

    @Test
    fun showBeforeEvictionDelayFiresCancelsPendingEviction() =
        runTest {
            val library = CountingLibrary(listOf(meta(1)))
            var coilClears = 0
            val cache = GridCache(library = library, scope = backgroundScope, onEvict = { coilClears++ })

            cache.show()
            cache.hide()
            advanceTimeBy(GridCache.EVICT_DELAY_MS / 2)
            testScheduler.advanceUntilIdle()
            cache.show() // cancels the pending eviction
            advanceTimeBy(GridCache.EVICT_DELAY_MS)
            testScheduler.advanceUntilIdle()
            assertEquals("canceled eviction must not fire", 0, coilClears)
            assertEquals(1, library.queries)
        }
}
