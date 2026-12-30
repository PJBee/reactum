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
    fun dragLifecyclePersistsOnceOnStop() {
        // Regression (owner report 2026-12-29, sideways oscillation): the old wiring persisted
        // on EVERY crossing (fire-and-forget Room write inside onMove), so consecutive
        // crossings computed against stale order and each whole-list write erased the previous
        // one — tiles jumped between two positions while held. The drag lifecycle must render
        // the working order synchronously, write NOTHING mid-drag, and persist the final order
        // exactly once on stop. Drives the REAL repository + isolated DB.
        UiTestFixtures.seedImage(db, "a.png", 1)
        UiTestFixtures.seedImage(db, "b.png", 2)
        UiTestFixtures.seedImage(db, "c.png", 3)
        UiTestFixtures.seedImage(db, "d.png", 4)
        val repository = GlobalContext.get().get<LibraryRepository>()
        val viewModel = LibraryViewModel(repository, ImageImporter(repository))
        runBlocking {
            // Subscribe like the screen does so the state/tag flows activate.
            viewModel.state.first { it.images.size == 4 }
            viewModel.onDragStarted()
            viewModel.onMove(0, 3) // a.png → end; working order b, c, d, a
            val expected = listOf("b.png", "c.png", "d.png", "a.png")
            // The rendered order follows the drag with NO DB write (state is a stateIn combine:
            // await the emission, then prove the persisted order is untouched mid-drag).
            withTimeout(5_000) {
                viewModel.state.first { s -> s.images.map { it.image.name } == expected }
            }
            assertEquals(
                listOf("a.png", "b.png", "c.png", "d.png"),
                db.imageDao().getAllOrdered().map { it.name },
            )
            viewModel.onDragStopped()
            // Persisted exactly once — the complete global order.
            withTimeout(5_000) {
                while (db.imageDao().getAllOrdered().map { it.name } != expected) {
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
        // Real paced touch drag (UiAutomator), ONE cell over: a.png swaps onto b.png →
        // visible order b, a, c. Multi-crossing sideways drags are covered by
        // sidewaysMultiCrossingDragReordersDeterministically. performTouchInput's synchronous
        // burst outruns the drag detector's layout settles, hence UiAutomator pacing.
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
    fun sidewaysMultiCrossingDragReordersDeterministically() {
        // Owner repro: sideways drag across the 3-column grid with MULTIPLE crossings while
        // held. a.png (cell 0) dragged onto cell 2 crosses b then c → final order b, c, a,
        // d, e, f. The old async-onMove wiring produced non-deterministic permutations here
        // (stale-base crossings erasing each other); the working order makes it deterministic.
        listOf("a", "b", "c", "d", "e", "f").forEachIndexed { i, name ->
            UiTestFixtures.seedImage(db, "$name.png", i + 1)
        }
        var handles = 0
        rule.waitUntil(timeoutMillis = 5_000) {
            handles = rule.onAllNodes(hasTestTag("drag-handle")).fetchSemanticsNodes().size
            handles == 6
        }
        val nodes = rule.onAllNodes(hasTestTag("drag-handle")).fetchSemanticsNodes()
        val decor = IntArray(2)
        rule.runOnUiThread {
            rule.activity.window.decorView
                .getLocationOnScreen(decor)
        }
        val offset = Offset(decor[0].toFloat(), decor[1].toFloat())
        val start = nodes[0].boundsInRoot.center + offset
        val end = nodes[2].boundsInRoot.center + offset
        UiDevice
            .getInstance(InstrumentationRegistry.getInstrumentation())
            .swipe(start.x.toInt(), start.y.toInt(), end.x.toInt(), end.y.toInt(), 60)
        // Stable under the finger and settled: a.png in cell 2, b.png in cell 0, no crash.
        rule.waitUntil(timeoutMillis = 5_000) {
            val cells = rule.onAllNodes(hasTestTag("image-cell")).fetchSemanticsNodes()
            cells.size == 6 &&
                cells[0].config[SemanticsProperties.ContentDescription].contains("b.png") &&
                cells[2].config[SemanticsProperties.ContentDescription].contains("a.png")
        }
        val expected = listOf("b.png", "c.png", "a.png", "d.png", "e.png", "f.png")
        runBlocking {
            withTimeout(5_000) {
                while (db.imageDao().getAllOrdered().map { it.name } != expected) {
                    delay(50)
                }
            }
        }
    }

    @Test
    fun applyDisplayOrderSplicesSubsetViewsIntoGlobalOrder() {
        // global order [1,2,3,4]; tag view shows [1,3]; drag moves view item 0 after item 1
        // → final display [3,1]; anchor = pre-drag display first (1) → [3,1,2,4].
        val result =
            LibraryViewModel.applyDisplayOrder(
                displayIds = listOf(3L, 1L),
                anchorId = 1L,
                fullIds = listOf(1L, 2L, 3L, 4L),
            )
        assertEquals(listOf(3L, 1L, 2L, 4L), result)
    }
}
