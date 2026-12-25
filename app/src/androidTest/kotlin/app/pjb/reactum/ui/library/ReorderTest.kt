package app.pjb.reactum.ui.library

import android.content.Context
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.MainActivity
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.ImageStorage
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.db.LibraryDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReorderTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: LibraryDatabase
    private lateinit var repository: LibraryRepository

    @Before
    fun setUp() {
        UiTestFixtures.ensureReady()
        // Fresh DB state per test: isolated FILE db (see UiTestFixtures.useIsolatedDb).
        db = UiTestFixtures.useIsolatedDb()
        repository = LibraryRepository(context, ImageStorage(context), db.imageDao(), db.tagDao(), db.smartTagDao(), db)
        UiTestFixtures.recreateForTestKoin(rule)
    }

    @After
    fun tearDown() = UiTestFixtures.restoreAppKoin()

    @Test
    fun repositoryReorderRenumbersGapFreeAndPersists() =
        runBlocking {
            val a = UiTestFixtures.seedImage(db, "a.png", 1)
            val b = UiTestFixtures.seedImage(db, "b.png", 2)
            val c = UiTestFixtures.seedImage(db, "c.png", 3)

            // move c to front: [c, a, b]
            repository.reorder(listOf(c, a, b))

            assertEquals(1, db.imageDao().getById(c)!!.position)
            assertEquals(2, db.imageDao().getById(a)!!.position)
            assertEquals(3, db.imageDao().getById(b)!!.position)

            // persists across a fresh observation of the DB
            val order =
                db
                    .imageDao()
                    .observeAll()
                    .first()
                    .map { it.image.name }
            assertEquals(listOf("c.png", "a.png", "b.png"), order)
        }

    @Test
    fun dragHandleOnEveryCell() {
        UiTestFixtures.seedImage(db, "a.png", 1)
        UiTestFixtures.seedImage(db, "b.png", 2)
        UiTestFixtures.seedImage(db, "c.png", 3)
        var count = 0
        var cells = 0
        repeat(50) {
            rule.waitForIdle()
            count = rule.onAllNodes(hasTestTag("drag-handle")).fetchSemanticsNodes().size
            cells = rule.onAllNodes(hasTestTag("image-cell")).fetchSemanticsNodes().size
            if (count == 3) return
            Thread.sleep(100)
        }
        assertEquals("handles=$count cells=$cells", 3, count)
    }

    @Test
    fun reorderedFullIdsSplicesSubsetViewsIntoGlobalOrder() {
        // global order [1,2,3,4]; tag view shows [1,3]; drag view item 0 onto 1 → view [3,1]
        val result =
            LibraryViewModel.reorderedFullIds(
                from = 0,
                to = 1,
                fullIds = listOf(1L, 2L, 3L, 4L),
                displayIds = listOf(1L, 3L),
            )
        assertEquals(listOf(3L, 1L, 2L, 4L), result)
    }
}
