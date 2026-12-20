package app.reactum.ui.import

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.reactum.data.db.LibraryDatabase
import app.reactum.data.prefs.SettingsRepository
import app.reactum.data.prefs.ShareInMode
import app.reactum.data.prefs.settingsDataStore
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Base64

@RunWith(AndroidJUnit4::class)
class ShareReceiveTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    // Share-receive imports through the app's Koin graph → the app's real DB file.
    private val db: LibraryDatabase by lazy {
        Room.databaseBuilder(context, LibraryDatabase::class.java, "reactum.db").build()
    }

    private val pngBytes: ByteArray
        get() = Base64.getDecoder().decode(PNG_BASE64)

    private fun shareIntent(): Intent = Intent(Intent.ACTION_SEND).apply {
        // Explicit component: bare SEND would resolve to the system's default handler.
        setClassName(context.packageName, "app.reactum.ui.import.ShareReceiveActivity")
        type = "image/png"
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val file = File(dir, "shared.png").apply { writeBytes(pngBytes) }
        putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(context, TEST_AUTHORITY, file))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private fun clearLibrary() = runBlocking {
        db.imageDao().observeAll().first().forEach { db.imageDao().deleteByIds(listOf(it.image.id)) }
    }

    @Test
    fun sendImageImportsWithDateNameInQuickMode() {
        clearLibrary()
        runBlocking {
            SettingsRepository(context.settingsDataStore).setShareInMode(ShareInMode.QUICK)
        }
        ActivityScenario.launch<ShareReceiveActivity>(shareIntent())
        val name = pollName()
        assertTrue(
            "expected a date-formatted name, got $name",
            name?.matches(Regex("""\d{4}-\d{2}-\d{2} \d{2}-\d{2}-\d{2}""")) == true,
        )
        clearLibrary()
    }

    @Test
    fun sendImageShowsReviewDialogInReviewMode() {
        clearLibrary()
        runBlocking {
            SettingsRepository(context.settingsDataStore).setShareInMode(ShareInMode.REVIEW)
        }
        ActivityScenario.launch<ShareReceiveActivity>(shareIntent())
        Thread.sleep(500) // let any (incorrect) import land
        val count = runBlocking { db.imageDao().observeAll().first().size }
        assertEquals(0, count)
        clearLibrary()
    }

    private fun pollName(): String? {
        repeat(50) {
            val rows = runBlocking { db.imageDao().observeAll().first() }
            if (rows.isNotEmpty()) return rows.first().image.name
            Thread.sleep(100)
        }
        return null
    }

    private companion object {
        const val TEST_AUTHORITY = "app.reactum.filesystem"
        const val PNG_BASE64 =
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
    }
}