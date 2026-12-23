package app.pjb.reactum.data

import android.content.Context
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.db.LibraryDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.io.File
import java.util.Base64
import java.util.UUID

/**
 * Seeds the app's REAL database with 3 static PNGs + 1 animated GIF and LEAVES them seeded:
 * the keyboard module's ProviderProbeTest queries the library provider afterwards (design call 6:
 * adb cannot seed — the shell uid holds no signature permission). The GIF row gives the smart-tag
 * contract ("GIF" in smart_tags) an end-to-end fixture. Run before the probe:
 *   ./gradlew :app:connectedDebugAndroidTest --tests "*SeedTest*"
 */
@RunWith(AndroidJUnit4::class)
class SeedTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun seedImagesForProviderProbe() =
        runBlocking {
            val koin = GlobalContext.get()
            val repository = koin.get<LibraryRepository>()
            val db = koin.get<LibraryDatabase>()
            val run = UUID.randomUUID().toString().take(8)
            // Self-hygiene: remove rows from earlier seed runs (e.g. file:// era) so the probe's
            // first-row mime assertion sees only current-seed data.
            val staleIds =
                db
                    .imageDao()
                    .observeAll()
                    .first()
                    .filter { it.image.name.startsWith("seed-") }
                    .map { it.image.id }
            if (staleIds.isNotEmpty()) db.imageDao().deleteByIds(staleIds)
            // Distinct colors per tile: same-color 1x1 PNGs merge visually into one block in the
            // keyboard grid, hiding per-cell rendering (count/squareness) from screenshots.
            val seedPngs =
                listOf(
                    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR4nGP4EBX1HwAGhgKkfnv3SQAAAABJRU5ErkJggg==",
                    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR4nGOI2pf3HwAFggKG44YuXwAAAABJRU5ErkJggg==",
                    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR4nGNI6fnwHwAGGALgyqMGSwAAAABJRU5ErkJggg==",
                ).map { Base64.getDecoder().decode(it) }
            val uris =
                (1..3).map { i ->
                    val name = "seed-$run-$i.png"
                    File(context.filesDir, "images").mkdirs()
                    File(context.filesDir, "images/$name").writeBytes(seedPngs[i - 1])
                    // content:// (FileProvider) not file://: contentResolver.getType maps extensions
                    // for content URIs; file URIs sniff to application/octet-stream (design note).
                    name to
                        FileProvider.getUriForFile(
                            context,
                            UiTestFixtures.TEST_AUTHORITY,
                            File(context.filesDir, "images/$name"),
                        )
                }
            uris.forEach { (name, uri) ->
                repository.import(listOf(uri)) { name }
            }
            // Animated GIF: the real calm debug asset (the generated flashing fixture was
            // visually jarring in the library/keyboard). Import-time detection sets isAnimated,
            // which the provider's SQL-backed smart_tags column turns into the "GIF" chip
            // (design decision 8).
            val gifName = "seed-$run-gif.gif"
            File(context.filesDir, "images/$gifName")
                .writeBytes(context.assets.open("seed_images/perry.gif").use { it.readBytes() })
            repository.import(
                listOf(
                    FileProvider.getUriForFile(
                        context,
                        UiTestFixtures.TEST_AUTHORITY,
                        File(context.filesDir, "images/$gifName"),
                    ),
                ),
            ) {
                gifName
            }
            val rows = db.imageDao().observeAll().first()
            assertTrue("expected >= 3 seeded rows, got ${rows.size}", rows.size >= 3)
            assertTrue(
                "expected the seeded GIF to be detected as animated",
                rows.any { it.image.name == gifName && it.image.isAnimated },
            )
        }
}
