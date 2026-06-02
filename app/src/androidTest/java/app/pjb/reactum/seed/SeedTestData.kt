// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.seed

import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.lib.data.repository.ImageRepository
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Not a test — a one-shot data seeder run on a connected device/emulator.
 *
 * Invoke it with the Gradle wrapper task that filters to this class:
 *
 *     ./gradlew :app:seedTestData
 *
 * It runs in the installed app's process (via `targetContext`), so the images
 * and tags it writes land in the real app database and files dir and are visible
 * the next time you launch Reactum. The reaction images come from the test APK's
 * assets (`app/src/androidTest/assets/test_images`).
 *
 * Re-running is safe: tags are resolved by name (the `tag.name` unique index means
 * a second insert is ignored); the Gradle task clears app data before running
 * so the library starts fresh each time.
 */
@RunWith(AndroidJUnit4::class)
class SeedTestData {

    private data class ImageSeed(
        val asset: String,
        val displayName: String,
        val tags: Set<String>,
    )

    @Test
    fun seed() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val appContext = instrumentation.targetContext // the installed Reactum app
        val testContext = instrumentation.context // the test APK, where assets live

        val repository = ImageRepository(appContext)

        // 1. Create tags. insert uses OnConflictStrategy.IGNORE, so re-runs won't
        //    duplicate; we resolve the actual ids by name afterwards.
        val tagColors = mapOf(
            "Reaction" to 0xFFEF5350.toInt(),
            "Meme" to 0xFF42A5F5.toInt(),
            "Classic" to 0xFF66BB6A.toInt(),
        )
        tagColors.forEach { (name, color) -> repository.insertTag(name, color) }
        val tagIdByName = repository.getTags().associate { it.name to it.id }

        // 2. The images to import, with the tags each should carry.
        val images = listOf(
            ImageSeed("test_images/doge.jpg", "Doge", setOf("Meme", "Classic")),
            ImageSeed("test_images/fry.jpg", "Not Sure If", setOf("Meme", "Reaction")),
            ImageSeed("test_images/firstworld.jpg", "First World Problems", setOf("Meme")),
            ImageSeed("test_images/smart.jpg", "Roll Safe", setOf("Meme", "Reaction")),
            ImageSeed("test_images/spongemock.jpg", "Mocking SpongeBob", setOf("Meme", "Reaction")),
            ImageSeed("test_images/michael.gif", "Michael Scott \"No\"", setOf("Reaction")),
            ImageSeed("test_images/chang.gif", "Chang", setOf("Reaction")),
            ImageSeed("test_images/rogers.gif", "Rogers", emptySet()),
            ImageSeed("test_images/larry.gif", "Larry David", setOf("Reaction")),
            ImageSeed("test_images/perry.gif", "Perry", emptySet()),
        )

        // Temp files must live under filesDir/images/ so the app's FileProvider
        // (authority "<appId>.fileprovider", configured for files-path "images/")
        // can hand back a content:// uri whose mime type resolves correctly — this
        // is what keeps GIFs tagged as image/gif instead of defaulting to png.
        val tmpDir = File(appContext.filesDir, "images").apply { mkdirs() }
        val authority = "${appContext.packageName}.fileprovider"

        for (image in images) {
            val extension = image.asset.substringAfterLast('.')
            val tmpFile = File(tmpDir, "seed_tmp_${System.nanoTime()}.$extension")
            testContext.assets.open(image.asset).use { input ->
                tmpFile.outputStream().use { output -> input.copyTo(output) }
            }
            val uri = FileProvider.getUriForFile(appContext, authority, tmpFile)
            try {
                repository.import(
                    source = uri,
                    displayName = image.displayName,
                    tagIds = image.tags.mapNotNull { tagIdByName[it] }.toSet(),
                )
            } finally {
                tmpFile.delete()
            }
        }
    }
}
