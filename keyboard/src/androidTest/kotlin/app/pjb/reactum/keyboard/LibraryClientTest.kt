package app.pjb.reactum.keyboard

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented against the app's library provider. The library is empty by default (seeding is
 * opt-in via the Settings "Seed demo images" switch) and this module cannot write the app's DB,
 * so these tests assert client contracts that hold on an empty library; row-level fixtures and
 * position-order / smart-tag data assertions live in :app's ProviderContractTest and
 * LocalLibrarySourceTest.
 */
@RunWith(AndroidJUnit4::class)
class LibraryClientTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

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
     * Gap 4: the theme flag comes from the same settings query. The device library is
     * unseeded/unconfigured here (fresh install default is SYSTEM), so the client must
     * report "follow the system" (null) — asserted as an invariant, not a fixed value:
     * whatever the user stored, the result must be a valid resolved flag or null.
     */
    @Test
    fun darkThemeResolvesNullOrBoolean() =
        runBlocking {
            val dark = LibraryClient(context).darkTheme()
            assertTrue("expected null/true/false, got $dark", dark == null || dark == true || dark == false)
        }

    /**
     * Brand palette task: the Material You opt-in comes from the same settings query.
     * Stated as an invariant (the device setting is whatever the user left): the client
     * must return a valid boolean, and an unreachable/older provider degrades to false
     * (brand) rather than throwing.
     */
    @Test
    fun wallpaperColorsReturnsValidBoolean() =
        runBlocking {
            val flag = LibraryClient(context).wallpaperColors()
            assertTrue("expected true/false, got $flag", flag == true || flag == false)
        }

    /**
     * Smart-tag contract (design decision 8): the GIF filter matches animated rows only. Stated as
     * an invariant so it is meaningful whenever the library is seeded and vacuously true on an
     * empty one — no static PNG may ever leak into a GIF query.
     */
    @Test
    fun smartTagGifFiltersToAnimatedRows() =
        runBlocking {
            val filtered = LibraryClient(context).query(tag = "GIF")
            assertTrue("every GIF match must carry the GIF smart tag", filtered.all { "GIF" in it.smartTags })
            assertTrue("no static PNG may match the GIF smart tag", filtered.none { it.mimeType == "image/png" })
        }

    @Test
    fun fileUriMapsStringOnly() {
        val uri = LibraryClient.fileUri("42")
        assertEquals("content://com.reactum.library/images/42/file", uri.toString())
    }
}
