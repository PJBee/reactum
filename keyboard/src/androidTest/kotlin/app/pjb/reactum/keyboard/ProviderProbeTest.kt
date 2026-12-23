package app.pjb.reactum.keyboard

import android.content.Context
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runtime signature gate (design calls 1+6): runs as the KEYBOARD package, which holds
 * com.reactum.permission.ACCESS_LIBRARY via signature match with the companion app.
 * Requires :app seeded first (SeedTest) and both APKs installed with the shared debug key.
 */
@RunWith(AndroidJUnit4::class)
class ProviderProbeTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun keyboardHoldsSignaturePermissionAndQueriesLibrary() {
        val cursor =
            context.contentResolver.query(
                Uri.parse("content://com.reactum.library/images"),
                null,
                null,
                null,
                null,
            )
        // SecurityException here would mean the signature gate failed (design call 1).
        assertNotNull("provider query returned null cursor", cursor)
        cursor!!.use {
            assertTrue("expected seeded rows, got ${it.count}", it.count >= 3)
            val expected =
                listOf("_id", "name", "mime_type", "tags", "smart_tags", "position", "width_px", "height_px")
            expected.forEach { col ->
                assertTrue(
                    "missing column $col; have ${it.columnNames.joinToString()}",
                    col in it.columnNames,
                )
            }
            // Order-independent membership: SeedTest leaves >=3 png rows named
            // seed-<run>-<n>.png; other persisted rows (e.g. DebugSeeder's Chang gif) may
            // sort first, so row order is not the contract — seeded rows are.
            val nameIdx = it.getColumnIndexOrThrow("name")
            val mimeIdx = it.getColumnIndexOrThrow("mime_type")
            val smartIdx = it.getColumnIndexOrThrow("smart_tags")
            var seededPngs = 0
            var seededAnimated = 0
            while (it.moveToNext()) {
                if (it.getString(nameIdx).startsWith("seed-")) {
                    val mime = it.getString(mimeIdx)
                    assertTrue("seeded row must be a png or gif, got $mime", mime == "image/png" || mime == "image/gif")
                    if (mime == "image/png") seededPngs++
                    if (it.getString(smartIdx).orEmpty().contains("GIF")) seededAnimated++
                }
            }
            assertTrue("expected >= 3 seeded png rows, got $seededPngs", seededPngs >= 3)
            // Smart-tag end-to-end gate (design decision 8): the seeded animated GIF must
            // arrive with the criteria-evaluated "GIF" name attached by the provider's SQL.
            assertTrue("expected the seeded animated GIF to carry the GIF smart tag", seededAnimated >= 1)
        }
    }
}
