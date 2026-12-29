package app.pjb.reactum.ui.library

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import app.pjb.reactum.MainActivity
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.import.ImageImporter
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class ReorderTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private lateinit var db: LibraryDatabase

    @Before
    fun setUp() {
        UiTestFixtures.ensureReady()
        // Fresh DB state per test: isolated FILE db (see UiTestFixtures.useIsolatedDb).
        db = UiTestFixtures.useIsolatedDb()
        UiTestFixtures.recreateForTestKoin(rule)
    }

    @After
    fun tearDown() = UiTestFixtures.restoreAppKoin()

    @Test
    fun dragHandleOnEveryCell() {
        UiTestFixtures.seedImage(db, "a.png", 1)
        UiTestFixtures.seedImage(db, "b.png", 2)
        UiTestFixtures.seedImage(db, "c.png", 3)
        // Condition-based wait instead of a fixed 5s sleep loop: the predicate re-evaluates the
        // live semantics tree and the 5_000ms budget covers the slowest emulator render.
        // Single fetch per poll (the old double fetch re-queried the tree after the wait);
        // a timeout here means the tree never reached 3 handles within the budget.
        var handles = 0
        rule.waitUntil(timeoutMillis = 5_000) {
            handles = rule.onAllNodes(hasTestTag("drag-handle")).fetchSemanticsNodes().size
            handles == 3
        }
        val cells = rule.onAllNodes(hasTestTag("image-cell")).fetchSemanticsNodes().size
        assertEquals("handles=$handles cells=$cells", 3, handles)
    }

    @Test
    fun onReorderedPersistsGlobalOrder() {
        // Regression (2026-12-29 FATAL): fullImages was stateIn(WhileSubscribed) with no
        // subscriber, so it stayed emptyList() forever and every drag-reorder died inside
        // reorderedFullIds (subList(0, -1)). Drives the REAL repository + isolated DB:
        // before the wiring fix this throws IllegalArgumentException.
        UiTestFixtures.seedImage(db, "a.png", 1)
        UiTestFixtures.seedImage(db, "b.png", 2)
        UiTestFixtures.seedImage(db, "c.png", 3)
        val repository = GlobalContext.get().get<LibraryRepository>()
        val viewModel = LibraryViewModel(repository, ImageImporter(repository))
        runBlocking {
            // Subscribe like the screen does so the state/tag flows activate.
            viewModel.state.first { it.images.size == 3 }
            // Unfiltered view: drag item 0 (a.png) onto index 2 → global order b, c, a.
            viewModel.onReordered(0, 2)
            // repository.reorder runs on viewModelScope; poll the persisted order.
            withTimeout(5_000) {
                while (true) {
                    val names = db.imageDao().getAllOrdered().map { it.name }
                    if (names == listOf("b.png", "c.png", "a.png")) return@withTimeout
                    delay(50)
                }
            }
        }
    }

    @Test
    fun dragOnHandleStripReordersGrid() {
        UiTestFixtures.seedImage(db, "a.png", 1)
        UiTestFixtures.seedImage(db, "b.png", 2)
        UiTestFixtures.seedImage(db, "c.png", 3)
        var handles = 0
        rule.waitUntil(timeoutMillis = 5_000) {
            handles = rule.onAllNodes(hasTestTag("drag-handle")).fetchSemanticsNodes().size
            handles == 3
        }
        // Real paced touch drag (UiAutomator), ONE cell over so exactly one item crossing
        // commits: a.png swaps onto b.png → visible order b, a, c. Multi-cell fast drags hit
        // the library's stale-index crossing quirk (non-deterministic permutation), and
        // performTouchInput's synchronous burst outruns the drag detector's layout settles.
        // boundsInRoot is WINDOW-local; UiDevice wants display coords — add the decor offset.
        val nodes = rule.onAllNodes(hasTestTag("drag-handle")).fetchSemanticsNodes()
        val decor = IntArray(2)
        rule.runOnUiThread {
            rule.activity.window.decorView
                .getLocationOnScreen(decor)
        }
        val offset = Offset(decor[0].toFloat(), decor[1].toFloat())
        val start = nodes[0].boundsInRoot.center + offset
        val end = nodes[1].boundsInRoot.center + offset
        UiDevice
            .getInstance(InstrumentationRegistry.getInstrumentation())
            .swipe(start.x.toInt(), start.y.toInt(), end.x.toInt(), end.y.toInt(), 40)
        // Reordered grid, no crash: first visible cell is now b.png.
        rule.waitUntil(timeoutMillis = 5_000) {
            rule
                .onAllNodes(hasTestTag("image-cell"))[0]
                .fetchSemanticsNode()
                .config[SemanticsProperties.ContentDescription]
                .contains("b.png")
        }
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
