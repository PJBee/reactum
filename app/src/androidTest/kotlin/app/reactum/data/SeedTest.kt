package app.reactum.data

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.reactum.data.db.LibraryDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.io.File
import java.util.UUID

/**
 * Seeds the app's REAL database with 3 images and LEAVES them seeded: the keyboard module's
 * ProviderProbeTest queries the library provider afterwards (design call 6: adb cannot seed —
 * the shell uid holds no signature permission). Run before the probe:
 *   ./gradlew :app:connectedDebugAndroidTest --tests "*SeedTest*"
 */
@RunWith(AndroidJUnit4::class)
class SeedTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun seedThreeImagesForProviderProbe() = runBlocking {
        val koin = GlobalContext.get()
        val repository = koin.get<LibraryRepository>()
        val db = koin.get<LibraryDatabase>()
        val run = UUID.randomUUID().toString().take(8)
        // Self-hygiene: remove rows from earlier seed runs (e.g. file:// era) so the probe's
        // first-row mime assertion sees only current-seed data.
        val staleIds = db.imageDao().observeAll().first()
            .filter { it.image.name.startsWith("seed-") }
            .map { it.image.id }
        if (staleIds.isNotEmpty()) db.imageDao().deleteByIds(staleIds)
        val png = java.util.Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==",
        )
        val uris = (1..3).map { i ->
            val name = "seed-$run-$i.png"
            File(context.filesDir, "images").mkdirs()
            File(context.filesDir, "images/$name").writeBytes(png)
            // content:// (FileProvider) not file://: contentResolver.getType maps extensions
            // for content URIs; file URIs sniff to application/octet-stream (design note).
            name to androidx.core.content.FileProvider.getUriForFile(
                context,
                "app.reactum.filesystem",
                File(context.filesDir, "images/$name"),
            )
        }
        uris.forEach { (name, uri) ->
            repository.import(listOf(uri)) { name }
        }
        val rows = db.imageDao().observeAll().first()
        assertTrue("expected >= 3 seeded rows, got ${rows.size}", rows.size >= 3)
    }
}