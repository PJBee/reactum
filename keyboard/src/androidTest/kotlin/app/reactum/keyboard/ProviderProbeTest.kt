package app.reactum.keyboard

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
            val expected = listOf("_id", "name", "mime_type", "tags", "position", "width_px", "height_px")
            expected.forEach { col ->
                assertTrue(
                    "missing column $col; have ${it.columnNames.joinToString()}",
                    col in it.columnNames,
                )
            }
            it.moveToFirst()
            assertEquals("image/png", it.getString(it.getColumnIndexOrThrow("mime_type")))
        }
    }
}
