package app.pjb.reactum.ui.library

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.pjb.reactum.MainActivity
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.db.LibraryDatabase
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
