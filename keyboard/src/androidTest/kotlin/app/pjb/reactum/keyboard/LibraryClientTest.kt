package app.pjb.reactum.keyboard

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Instrumented against the seeded provider (run SeedTest first). */
@RunWith(AndroidJUnit4::class)
class LibraryClientTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun queryReturnsMetasInPositionOrder() =
        runBlocking {
            val metas = LibraryClient(context).query(tag = null)
            assertTrue("expected seeded rows", metas.size >= 3)
            val seedNames = metas.filter { it.name.startsWith("seed-") }.map { it.name }
            assertEquals(seedNames.sorted(), seedNames) // provider returns position ASC; seeds were position-ordered
        }

    @Test
    fun queryWithTagFilters() =
        runBlocking {
            val metas = LibraryClient(context).query(tag = "nonexistent-tag-xyz")
            assertTrue(metas.isEmpty())
        }

    @Test
    fun limitIsHonored() =
        runBlocking {
            val metas = LibraryClient(context).query(tag = null, limit = 2)
            assertTrue("expected <= 2, got ${metas.size}", metas.size <= 2)
        }

    /** Feature A: the IME reads the column count through the provider settings query. */
    @Test
    fun gridColumnsReturnsProviderValue() =
        runBlocking {
            val columns = LibraryClient(context).gridColumns()
            assertTrue("expected 2..5, got $columns", columns in 2..5)
        }

    /**
     * Smart tags (design decision 8): the provider attaches criteria names to rows in
     * smart_tags; the keyboard filters by the union of manual + smart tags with zero
     * criteria logic. Requires the SeedTest animated GIF row.
     */
    @Test
    fun smartTagGifFiltersToAnimatedRows() =
        runBlocking {
            val library = LibraryClient(context)
            val all = library.query(tag = null)
            assertTrue(
                "expected the seeded animated GIF among metas",
                all.any { it.name.startsWith("seed-") && "GIF" in it.smartTags },
            )
            val filtered = library.query(tag = "GIF")
            assertTrue("expected GIF matches", filtered.isNotEmpty())
            assertTrue(filtered.all { "GIF" in it.smartTags })
            assertTrue(
                "static seeded rows must not match GIF",
                filtered.none { it.name.startsWith("seed-") && it.mimeType == "image/png" },
            )
        }

    @Test
    fun fileUriMapsStringOnly() {
        val uri = LibraryClient.fileUri("42")
        assertEquals("content://com.reactum.library/images/42/file", uri.toString())
    }
}
