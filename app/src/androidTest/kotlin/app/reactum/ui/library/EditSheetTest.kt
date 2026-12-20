package app.reactum.ui.library

import android.content.Context
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.semantics.SemanticsActions
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.reactum.MainActivity
import app.reactum.data.db.ImageEntity
import app.reactum.data.db.ImageTagCrossRef
import app.reactum.data.db.LibraryDatabase
import app.reactum.data.db.TagEntity
import app.reactum.di.dbModule
import app.reactum.di.repoModule
import app.reactum.di.vmModule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

@RunWith(AndroidJUnit4::class)
class EditSheetTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()
    @org.junit.Before
    fun skipOnboarding() = app.reactum.ui.SkipOnboarding.apply()


    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: LibraryDatabase

    @Before
    fun setUp() {
        // Unique FILE db per test: in-memory DBs are keyed by class name (data leaks across
        // tests) and closing them races live VM flows (pool-closed crashes).
        db = Room.databaseBuilder(
            context,
            LibraryDatabase::class.java,
            "uitest-${java.util.UUID.randomUUID()}",
        ).build()
        stopKoin()
        startKoin {
            androidContext(context)
            modules(
                module {
                    single { db }
                    single { db.imageDao() }
                    single { db.tagDao() }
                },
                repoModule,
                vmModule,
            )
        }
        rule.activityRule.scenario.recreate()
    }

    @After
    fun tearDown() {
        stopKoin()
        startKoin {
            androidContext(context)
            modules(dbModule, repoModule, vmModule)
        }
        // db intentionally NOT closed (see setUp)
    }

    private fun seedImage(name: String, tags: List<String> = emptyList()): Long = runBlocking {
        val id = db.imageDao().insert(
            ImageEntity(
                name = name,
                relPath = "images/$name",
                mimeType = "image/png",
                widthPx = null,
                heightPx = null,
                sizeBytes = 1L,
                position = 1,
                createdAt = 0L,
                updatedAt = 0L,
            ),
        )
        tags.forEach { tag ->
            val tagId = db.tagDao().insert(TagEntity(name = tag)).takeIf { it != -1L }
                ?: db.tagDao().getByName(tag)!!.id
            db.imageDao().insertJunction(ImageTagCrossRef(id, tagId))
        }
        id
    }

    private fun openSheet() {
        rule.onNode(hasTestTag("image-cell")).performClick()
        rule.onNode(hasTestTag("edit-name")).assertExists()
    }

    @Test
    fun tapImageOpensSheetWithCurrentName() {
        seedImage("sunset.png")
        openSheet()
        assertEquals("sunset.png", rule.onNode(hasTestTag("edit-name")).editableText())
    }

    @Test
    fun renamePersistsToRepository() {
        val id = seedImage("sunset.png")
        openSheet()
        rule.onNode(hasTestTag("edit-name"))
            .performSemanticsAction(SemanticsActions.SetText) {
                it(androidx.compose.ui.text.AnnotatedString("sunset.png-edited"))
            }
        rule.onNode(hasTestTag("edit-confirm")).performClick()
        val name = pollName(id)
        assertEquals("sunset.png-edited", name)
    }

    private fun pollName(id: Long): String? {
        repeat(50) {
            val current = runBlocking { db.imageDao().getById(id)?.name }
            if (current == "sunset.png-edited") return current
            rule.waitForIdle()
            Thread.sleep(100)
        }
        return runBlocking { db.imageDao().getById(id)?.name }
    }

    @Test
    fun togglingTagUpdatesImageTags() {
        val id = seedImage("a.png", tags = listOf("pets"))
        openSheet()
        // "funny" exists? no — seed only "pets"; toggle "pets" OFF via chip, confirm
        rule.onNode(hasTestTag("edit-tag-chip-pets")).performClick()
        rule.onNode(hasTestTag("edit-confirm")).performClick()
        rule.waitForIdle()
        val tags = runBlocking { db.tagDao().tagsForImage(id).first() }
        assertTrue("expected pets removed, got $tags", tags.isEmpty())
    }

    @Test
    fun creatingNewTagFromSheetAttachesIt() {
        val id = seedImage("a.png")
        openSheet()
        rule.onNode(hasTestTag("edit-new-tag")).performTextInput("funny")
        rule.waitForIdle()
        rule.onNode(hasTestTag("edit-confirm")).performClick()
        val tags = pollTags(id)
        assertEquals(listOf("funny"), tags)
    }

    private fun pollTags(id: Long): List<String> {
        repeat(50) {
            val current = runBlocking { db.tagDao().tagsForImage(id).first() }
            if (current.isNotEmpty()) return current
            rule.waitForIdle()
            Thread.sleep(100)
        }
        return runBlocking { db.tagDao().tagsForImage(id).first() }
    }

    @Test
    fun deleteRemovesTheImage() {
        val id = seedImage("a.png", tags = listOf("pets"))
        openSheet()
        rule.onNode(hasTestTag("edit-delete")).performClick()
        rule.onNode(hasTestTag("confirm-delete")).performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertNull(runBlocking { db.imageDao().getById(id) })
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.editableText(): String =
        fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText]
            ?.text.orEmpty()
}