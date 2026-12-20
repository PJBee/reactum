package app.reactum.ui.library

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

@RunWith(AndroidJUnit4::class)
class LibraryScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: LibraryDatabase
    private var capturedIntent: Intent? = null

    @Before
    fun setUp() {
        // Unique FILE db per test: in-memory DBs are keyed by class name (data leaks across
        // tests) and closing them races live VM flows (pool-closed crashes).
        db = Room.databaseBuilder(
            context,
            LibraryDatabase::class.java,
            "uitest-${java.util.UUID.randomUUID()}",
        ).allowMainThreadQueries().build()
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
        LibraryScreenHooks.intentSink = { capturedIntent = it }
        // The compose rule launches the activity BEFORE @Before methods run, so it resolved
        // the app Koin; recreate it now that the test Koin (in-memory DB) is in place.
        rule.activityRule.scenario.recreate()
    }

    @After
    fun tearDown() {
        LibraryScreenHooks.intentSink = null
        // Room in-memory DBs are keyed by class name — without stopKoin+close the next test
        // reuses THIS db (data leaks across tests). stopKoin cancels VM scopes first so the
        // closed DB is never queried; the app Koin is restored for later test classes.
        stopKoin()
        startKoin {
            androidContext(context)
            modules(dbModule, repoModule, vmModule)
        }
        // Restore BEFORE closing: a live activity recomposing in this window must not
        // resolve the test DB's (about-to-close) instances.
        // db intentionally NOT closed (see setUp)
    }

    /** Seeds images at the given positions (names may be inserted out of position order). */
    private fun seed(vararg specs: Pair<String, Int>, tags: Map<String, List<String>> = emptyMap()) {
        runBlocking {
            specs.forEach { (name, position) ->
                val id = db.imageDao().insert(
                    ImageEntity(
                        name = name,
                        relPath = "images/$name",
                        mimeType = "image/png",
                        widthPx = null,
                        heightPx = null,
                        sizeBytes = 1L,
                        position = position,
                        createdAt = 0L,
                        updatedAt = 0L,
                    ),
                )
                tags[name].orEmpty().forEach { tag ->
                    val tagId = db.tagDao().insert(TagEntity(name = tag)).takeIf { it != -1L }
                        ?: db.tagDao().getByName(tag)!!.id
                    db.imageDao().insertJunction(ImageTagCrossRef(id, tagId))
                }
            }
        }
    }

    /** Cell names in tree (== grid display) order, via semantics content descriptions. */
    private fun cellNames(): List<String> =
        rule.onAllNodes(hasTestTag("image-cell")).fetchSemanticsNodes()
            .map { it.config[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription]?.first().orEmpty() }

    @Test
    fun gridShowsImagesInPositionOrder() {
        seed("c.png" to 1, "a.png" to 2, "b.png" to 3)
        rule.waitForIdle()
        assertEquals(listOf("c.png", "a.png", "b.png"), cellNames())
    }

    @Test
    fun typingSearchFiltersByName() {
        seed("cat.png" to 1, "dog.png" to 2)
        rule.onNode(hasTestTag("search-field")).performTextInput("cat")
        rule.mainClock.advanceTimeBy(SEARCH_DEBOUNCE_MS + 100)
        rule.waitForIdle()
        assertEquals(listOf("cat.png"), cellNames())
    }

    @Test
    fun selectingTagFiltersToTaggedImagesInPositionOrder() {
        seed("a.png" to 1, "b.png" to 2, "c.png" to 3, tags = mapOf("a.png" to listOf("pets"), "c.png" to listOf("pets")))
        rule.onNodeWithText("pets").performClick()
        rule.waitForIdle()
        assertEquals(listOf("a.png", "c.png"), cellNames())
    }

    @Test
    fun emptyLibraryShowsEnableKeyboardAndImportButtons() {
        rule.waitForIdle()
        rule.onNodeWithText("Enable Reactum keyboard").assertIsDisplayed()
        rule.onNodeWithText("Import images").assertIsDisplayed()
    }

    @Test
    fun fabClickFiresPickImagesIntent() {
        seed("a.png" to 1)
        rule.onNodeWithText("Import").performClick()
        assertEquals(android.provider.MediaStore.ACTION_PICK_IMAGES, capturedIntent?.action)
    }
}