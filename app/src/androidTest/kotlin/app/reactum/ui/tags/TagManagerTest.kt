package app.reactum.ui.tags

import android.content.Context
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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
class TagManagerTest {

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

    private fun seedImageWithTag(name: String, tag: String): Long = runBlocking {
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
        val tagId = db.tagDao().insert(TagEntity(name = tag)).takeIf { it != -1L }
            ?: db.tagDao().getByName(tag)!!.id
        db.imageDao().insertJunction(ImageTagCrossRef(id, tagId))
        id
    }

    private fun openTagManager() {
        rule.onNode(hasTestTag("manage-tags")).performClick()
        rule.onNode(hasTestTag("tag-row-pets")).assertExists()
    }

    @Test
    fun renameUpdatesAllImagesChipLabels() {
        val id = seedImageWithTag("a.png", "pets")
        openTagManager()
        rule.onNode(hasTestTag("tag-rename-pets"))
            .performSemanticsAction(SemanticsActions.SetText) {
                it(androidx.compose.ui.text.AnnotatedString("animals"))
            }
        rule.onNode(hasTestTag("tag-save-pets")).performClick()
        rule.waitForIdle()
        // junction preserved under the renamed tag
        assertEquals(listOf("animals"), runBlocking { db.tagDao().tagsForImage(id).first() })
        // library chip row shows the new label
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("tag-chip-animals")).assertExists()
    }

    @Test
    fun deleteRemovesTagEverywhere() {
        val id = seedImageWithTag("a.png", "pets")
        openTagManager()
        rule.onNode(hasTestTag("tag-delete-pets")).performClick()
        rule.onNode(hasTestTag("confirm-delete")).performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertTrue(runBlocking { db.tagDao().tagsForImage(id).first() }.isEmpty())
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("tag-chip-pets")).assertNotPresent()
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertNotPresent() {
        assertTrue(runCatching { assertExists() }.isFailure)
    }
}