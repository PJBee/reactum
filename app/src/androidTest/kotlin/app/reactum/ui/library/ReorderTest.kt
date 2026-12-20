package app.reactum.ui.library

import android.content.Context
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.reactum.MainActivity
import app.reactum.data.LibraryRepository
import app.reactum.data.db.ImageEntity
import app.reactum.data.db.LibraryDatabase
import app.reactum.di.dbModule
import app.reactum.di.repoModule
import app.reactum.di.vmModule
import kotlinx.coroutines.flow.first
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
class ReorderTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()
    @org.junit.Before
    fun skipOnboarding() = app.reactum.ui.SkipOnboarding.apply()


    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: LibraryDatabase
    private lateinit var repository: LibraryRepository

    @Before
    fun setUp() {
        // Unique FILE db per test: in-memory DBs are keyed by class name (data leaks across
        // tests) and closing them races live VM flows (pool-closed crashes). Files leak in the
        // test device's data dir — acceptable for instrumentation tests.
        db = Room.databaseBuilder(
            context,
            LibraryDatabase::class.java,
            "reorder-test-${java.util.UUID.randomUUID()}",
        ).build()
        repository = LibraryRepository(context, app.reactum.data.ImageStorage(context), db.imageDao(), db.tagDao())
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

    private fun seed(name: String, position: Int): Long = runBlocking {
        db.imageDao().insert(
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
    }

    @Test
    fun repositoryReorderRenumbersGapFreeAndPersists() = runBlocking {
        val a = seed("a.png", 1)
        val b = seed("b.png", 2)
        val c = seed("c.png", 3)

        // move c to front: [c, a, b]
        repository.reorder(listOf(c, a, b))

        assertEquals(1, db.imageDao().getById(c)!!.position)
        assertEquals(2, db.imageDao().getById(a)!!.position)
        assertEquals(3, db.imageDao().getById(b)!!.position)

        // persists across a fresh observation of the DB
        val order = db.imageDao().observeAll().first().map { it.image.name }
        assertEquals(listOf("c.png", "a.png", "b.png"), order)
    }

    @Test
    fun dragHandleOnEveryCell() {
        seed("a.png", 1)
        seed("b.png", 2)
        seed("c.png", 3)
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
        val result = LibraryViewModel.reorderedFullIds(
            from = 0,
            to = 1,
            fullIds = listOf(1L, 2L, 3L, 4L),
            displayIds = listOf(1L, 3L),
        )
        assertEquals(listOf(3L, 1L, 2L, 4L), result)
    }
}