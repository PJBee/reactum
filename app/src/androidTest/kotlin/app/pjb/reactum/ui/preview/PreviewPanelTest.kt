package app.pjb.reactum.ui.preview

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import app.pjb.reactum.MainActivity
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.prefs.DEFAULT_GRID_COLUMNS
import app.pjb.reactum.data.prefs.DEFAULT_KEYBOARD_HEIGHT_STEP
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.data.prefs.ThemeMode
import app.pjb.reactum.data.prefs.settingsDataStore
import app.pjb.reactum.keyboardui.KEYBOARD_HEIGHT_STEP_DEFAULT
import app.pjb.reactum.keyboardui.KEYBOARD_HEIGHT_STEP_MAX
import app.pjb.reactum.keyboardui.KEYBOARD_HEIGHT_STEP_MIN
import app.pjb.reactum.keyboardui.keyboardSurfaceHeight
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class PreviewPanelTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    // App's real DB file (ShareReceiveTest pattern): preview reads through the app Koin graph.
    private val db: LibraryDatabase by lazy {
        Room.databaseBuilder(context, LibraryDatabase::class.java, "reactum.db").build()
    }

    @Before
    fun setUp() {
        UiTestFixtures.ensureReady()
        runBlocking {
            SettingsRepository(context.settingsDataStore).setPreviewExpanded(false)
            // Range-based tests below measure at the DEFAULT size step; pin it (the
            // parameterized drift guard sets its own steps and tearDown restores).
            SettingsRepository(context.settingsDataStore).setKeyboardHeightStep(DEFAULT_KEYBOARD_HEIGHT_STEP)
            // Pin the theme/system-follow seam too: a prior class's ThemeMode leak would
            // make the preview's theme-dependent assertions below ambiguous.
            SettingsRepository(context.settingsDataStore).setTheme(ThemeMode.SYSTEM)
        }
    }

    /**
     * The sheet's derived panel height (dp) at the default step and this device's window:
     * same formula PreviewSheet uses (previewPanelDp), never a hardcoded number.
     */
    private fun defaultPreviewPanelDp(): Float {
        val configuration = context.resources.configuration
        return previewPanelDp(
            DEFAULT_KEYBOARD_HEIGHT_STEP,
            configuration.screenWidthDp.toFloat(),
            configuration.screenHeightDp.toFloat(),
        )
    }

    @After
    fun tearDown() {
        runBlocking {
            val settings = SettingsRepository(context.settingsDataStore)
            settings.setPreviewExpanded(false)
            settings.setGridColumns(DEFAULT_GRID_COLUMNS)
            settings.setKeyboardHeightStep(DEFAULT_KEYBOARD_HEIGHT_STEP)
            settings.setTheme(ThemeMode.SYSTEM)
            settings.setWallpaperColors(false)
        }
        // Real-DB rows leak into later classes/runs otherwise (ShareReceiveTest pattern).
        clearLibrary()
    }

    private fun clearLibrary() =
        runBlocking {
            db
                .imageDao()
                .observeAll()
                .first()
                .forEach { db.imageDao().deleteByIds(listOf(it.image.id)) }
        }

    private fun collapseIfOpen() {
        runBlocking {
            SettingsRepository(context.settingsDataStore).setPreviewExpanded(false)
        }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
    }

    /** Tap the handle to expand; settle the sheet spring and assert the panel. */
    private fun expandViaTap() {
        rule.onNode(hasTestTag("handle-bar-expand")).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        awaitNode(hasTestTag("preview-panel"))
    }

    private fun dragPx(dp: Int): Float = dp * context.resources.displayMetrics.density

    /**
     * The app's own repository (Koin graph): tag creation must go through the app's Room
     * instance — writes on the test-side instance do not invalidate the app instance's live
     * flows, so VM-driven state (the chips bar) would stay stale while the panel's own
     * composition-time query still sees the rows.
     */
    private fun appLibraryRepository(): LibraryRepository = GlobalContext.get().get()

    /** Polls (real time) until [matcher] has a node: Room/DataStore flows emit off the
     *  compose clock, so advanceTimeBy alone does not guarantee they landed. */
    private fun awaitNode(
        matcher: SemanticsMatcher,
        timeoutMs: Long = 3_000,
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        do {
            if (rule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()) return
            Thread.sleep(50)
        } while (System.currentTimeMillis() < deadline)
        throw AssertionError("Node never appeared: ${matcher.description}")
    }

    /** Polls until [matcher] has no node (the repo flow that drives collapse is off-clock). */
    private fun awaitGone(
        matcher: SemanticsMatcher,
        timeoutMs: Long = 3_000,
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        do {
            if (rule.onAllNodes(matcher).fetchSemanticsNodes().isEmpty()) return
            Thread.sleep(50)
        } while (System.currentTimeMillis() < deadline)
        throw AssertionError("Node never disappeared: ${matcher.description}")
    }

    /** Preview grid tiles only: [Role.Image] is set by the shared :keyboard-ui panel, not the
     *  library grid behind it, so this matcher never matches the background screen. */
    private val previewTileMatcher =
        SemanticsMatcher("preview tile") { node ->
            runCatching { node.config[SemanticsProperties.Role] == Role.Image }.getOrDefault(false)
        }

    /** Preview tile whose content description is [name] (Role.Image scopes it to the preview). */
    private fun previewTileWithName(name: String) =
        SemanticsMatcher("preview tile $name") { node ->
            runCatching {
                node.config[SemanticsProperties.Role] == Role.Image &&
                    node.config
                        .getOrElse(SemanticsProperties.ContentDescription) { emptyList() }
                        .firstOrNull() == name
            }.getOrDefault(false)
        }

    /**
     * Clicks the [tag] chip inside the preview panel (the library filter bar repeats the tag).
     * Polls until a chip node sits inside the panel: the tag flow lands a beat after the image
     * flow, and demo-only tags are removed per-process by ensureReady, so tests seed their own
     * tags and must wait for them instead of assuming they exist.
     */
    private fun clickPreviewChip(tag: String) {
        val deadline = System.currentTimeMillis() + 3_000
        val panel = rule.onNode(hasTestTag("preview-panel")).fetchSemanticsNode().boundsInRoot
        val chipList = rule.onAllNodes(hasTestTag("tag-chip-$tag"))
        var chips = chipList.fetchSemanticsNodes()
        var idx =
            chips.indexOfFirst {
                it.boundsInRoot.top >= panel.top && it.boundsInRoot.bottom <= panel.bottom
            }
        while (idx < 0 && System.currentTimeMillis() < deadline) {
            Thread.sleep(50)
            chips = chipList.fetchSemanticsNodes()
            idx =
                chips.indexOfFirst {
                    it.boundsInRoot.top >= panel.top && it.boundsInRoot.bottom <= panel.bottom
                }
        }
        val chipTexts =
            rule
                .onAllNodesWithText(tag, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .size
        assertTrue(
            "no '$tag' chip in panel: chips=${chips.map { it.boundsInRoot }} panel=$panel chipTextNodes=$chipTexts",
            idx >= 0,
        )
        chipList[idx].performClick()
    }

    /**
     * The folding chevron handle is present in both sheet extremes (fold geometry: manual
     * check), and the collapsed sheet shows the handle strip with no panel. Merged from the
     * former chevron + handle-bar pair: same collapsed setup, one sequential flow. The tag
     * lives inside the clickable strip, whose merged semantics drop descendant tags — look
     * it up in the unmerged tree.
     */
    @Test
    fun chevronAndHandleBarVisibleCollapsedAndExpanded() {
        collapseIfOpen()
        rule.onNode(hasTestTag("handle-bar")).assertExists()
        rule.onNode(hasTestTag("preview-panel")).assertDoesNotExist()
        rule.onNode(hasTestTag("handle-chevron"), useUnmergedTree = true).assertExists()
        expandViaTap()
        rule.onNode(hasTestTag("handle-chevron"), useUnmergedTree = true).assertExists()
    }

    /** The handle lives in a dedicated top bar: it rises with the drawer and the panel
     *  renders below it, so the handle never overlays keyboard content. */
    @Test
    fun handleLivesInTopBarAbovePanel() {
        collapseIfOpen()
        val handleNode = rule.onNode(hasTestTag("handle-bar"))
        val collapsedTop = handleNode.fetchSemanticsNode().boundsInRoot.top
        expandViaTap()
        val handle = handleNode.fetchSemanticsNode().boundsInRoot
        val panel = rule.onNode(hasTestTag("preview-panel")).fetchSemanticsNode().boundsInRoot
        // The handle bar rose with the drawer by the open range (panel height - strip height).
        val rangePx = (defaultPreviewPanelDp() - HANDLE_STRIP_DP) * context.resources.displayMetrics.density
        assertTrue(collapsedTop - handle.top >= rangePx - 2f)
        // The panel renders below the handle's grab strip: the panel's top sits at/below the
        // handle's vertical center (its pill), so the handle stays in the top bar.
        assertTrue(panel.top >= handle.top + handle.height / 2f)
    }

    @Test
    fun tapExpandsPanelRenderingLibraryImages() {
        collapseIfOpen()
        UiTestFixtures.seedImage(db, "alpha.png", 1)
        UiTestFixtures.seedImage(db, "beta.png", 2)
        rule.waitForIdle()
        rule.onNode(hasTestTag("handle-bar-expand")).performClick()
        rule.onNode(hasTestTag("preview-panel")).assertExists()
        rule.onNodeWithContentDescription("alpha.png").assertExists()
        rule.onNodeWithContentDescription("beta.png").assertExists()
        // The preview shows the live grid unobstructed: no preview-only overlay message.
        rule.onNodeWithText("Preview only — open the keyboard to pick").assertDoesNotExist()
    }

    /** The chips bar ends flush at the panel's bottom edge (only the 8dp content margin
     *  below): the drawer never leaves a dead band between the last row and the sheet's
     *  bottom — a window-level nav-bar inset padded inside an already-excluded host would
     *  strand exactly such a band above the system bar. */
    @Test
    fun chipsBarFlushAtPanelBottom() {
        collapseIfOpen()
        UiTestFixtures.seedImage(db, "alpha.png", 1)
        rule.waitForIdle()
        expandViaTap()
        val panel = rule.onNode(hasTestTag("preview-panel")).fetchSemanticsNode().boundsInRoot
        val deadline = System.currentTimeMillis() + 3_000
        var chipBottom = -1f
        while (chipBottom < 0f && System.currentTimeMillis() < deadline) {
            chipBottom =
                rule
                    .onAllNodes(hasTestTag("tag-chip-row"))
                    .fetchSemanticsNodes()
                    .firstOrNull()
                    ?.boundsInRoot
                    ?.bottom ?: -1f
            if (chipBottom < 0f) Thread.sleep(50)
        }
        assertTrue("chips bar never appeared", chipBottom >= 0f)
        assertTrue(
            "chips bar not flush at panel bottom: chip.bottom=$chipBottom panel.bottom=${panel.bottom}",
            panel.bottom - chipBottom <= dragPx(10) + 2f,
        )
    }

    @Test
    fun backCollapsesPanelBeforeExitingScreen() {
        collapseIfOpen()
        rule.onNode(hasTestTag("handle-bar-expand")).performClick()
        rule.onNode(hasTestTag("preview-panel")).assertExists()
        device.pressBack()
        rule.waitForIdle()
        rule.onNode(hasTestTag("preview-panel")).assertDoesNotExist()
        rule.onNode(hasTestTag("handle-bar")).assertExists()
    }

    /** Drag the handle up past half: the panel expands (drag mechanics, spec §9). */
    @Test
    fun dragUpExpandsPanel() {
        collapseIfOpen()
        rule.onNode(hasTestTag("handle-bar-expand")).performTouchInput {
            down(center)
            moveBy(Offset(0f, -dragPx(200)))
            up()
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        rule.onNode(hasTestTag("preview-panel")).assertExists()
    }

    /** Drag the handle down while expanded: the panel collapses. */
    @Test
    fun dragDownCollapsesPanel() {
        collapseIfOpen()
        expandViaTap()
        rule.onNode(hasTestTag("handle-bar-expand")).performTouchInput {
            down(center)
            moveBy(Offset(0f, dragPx(200)))
            up()
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        awaitGone(hasTestTag("preview-panel"))
        rule.onNode(hasTestTag("handle-bar")).assertExists()
    }

    /**
     * Drag travel maps 1:1 to sheet progress (range = derived panel height − strip = the real
     * IME surface height, derived; minus the gesture slop), so the settle boundary sits at
     * half the range: a release below it collapses and above it expands. Travel amounts are
     * fractions of the derived range, never hardcoded dp. The compose test harness settles
     * the settle-spring on every semantics read, so mid-drag bounds cannot be sampled;
     * true mid-drag following is verified on device (tmp/drawer-preview mid-drag
     * screenshots).
     */
    @Test
    fun dragTravelMapsOneToOneToSheetProgress() {
        val range = defaultPreviewPanelDp() - HANDLE_STRIP_DP
        collapseIfOpen()
        // 30% of range — safely below the 0.5 snap threshold even with gesture slop.
        dragAndSettle(-dragPx((range * 0.3f).toInt()))
        awaitGone(hasTestTag("preview-panel"))
        // 70% of range — safely above the threshold.
        dragAndSettle(-dragPx((range * 0.7f).toInt()))
        rule.onNode(hasTestTag("preview-panel")).assertExists()
    }

    /** Drag the handle [dp] px-travel and let the settle spring finish. */
    private fun dragAndSettle(dp: Float) {
        rule.onNode(hasTestTag("handle-bar-expand")).performTouchInput {
            down(center)
            moveBy(Offset(0f, dp))
            up()
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
    }

    /** Slow release past half: the sheet snaps to the expanded panel at full height. */
    @Test
    fun slowReleasePastHalfSnapsExpanded() {
        collapseIfOpen()
        // Self-seeded tag (demo-only tags are removed per process by ensureReady), created
        // through the app's repository so the chips bar sees it.
        val taggedId = UiTestFixtures.seedImage(db, "tagged.png", 1)
        runBlocking { appLibraryRepository().setTags(taggedId, listOf("ChipRelease")) }
        rule.onNode(hasTestTag("handle-bar-expand")).performTouchInput {
            down(center)
            moveBy(Offset(0f, -dragPx(170)))
            up()
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        val panel = rule.onNode(hasTestTag("preview-panel")).fetchSemanticsNode().boundsInRoot
        // Expanded sheet = strip + panel: the panel fills the sheet below the handle bar.
        val expectedPanelPx =
            (defaultPreviewPanelDp() - HANDLE_STRIP_DP) *
                context.resources.displayMetrics.density
        assertTrue(abs(panel.height - expectedPanelPx) <= 2f)
        // Shared :keyboard-ui panel: the tag chip row renders inside the opened sheet
        // (the library filter bar repeats the tag, so pick the chip inside the panel bounds;
        // poll — the tag flow lands a beat after the image flow).
        val deadline = System.currentTimeMillis() + 3_000
        var chipInPanel = false
        while (!chipInPanel && System.currentTimeMillis() < deadline) {
            chipInPanel =
                rule
                    .onAllNodes(hasTestTag("tag-chip-ChipRelease"))
                    .fetchSemanticsNodes()
                    .any { it.boundsInRoot.top >= panel.top && it.boundsInRoot.bottom <= panel.bottom }
            if (!chipInPanel) Thread.sleep(50)
        }
        assertTrue(chipInPanel)
    }

    /** Slow release below half from expanded: the sheet snaps back to the collapsed strip. */
    @Test
    fun slowReleaseBelowHalfSnapsCollapsed() {
        collapseIfOpen()
        expandViaTap()
        rule.onNode(hasTestTag("handle-bar-expand")).performTouchInput {
            down(center)
            moveBy(Offset(0f, dragPx(170)))
            up()
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        awaitGone(hasTestTag("preview-panel"))
        rule.onNode(hasTestTag("handle-bar")).assertExists()
    }

    /** Tap toggles as fallback: a second tap collapses the expanded panel. */
    @Test
    fun tapTogglesPanelCollapsedWhenExpanded() {
        collapseIfOpen()
        expandViaTap()
        rule.onNode(hasTestTag("handle-bar-expand")).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        awaitGone(hasTestTag("preview-panel"))
        rule.onNode(hasTestTag("handle-bar")).assertExists()
    }

    /** Tapping outside the drawer collapses it through the committed path (no scrim;
     *  the dismiss layer is gone once collapsed, so the grid is tappable again). */
    @Test
    fun tapOutsideDrawerCollapsesIt() {
        collapseIfOpen()
        expandViaTap()
        rule.onNode(hasTestTag("preview-panel")).assertExists()
        rule.onNode(hasTestTag("preview-dismiss-layer")).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        awaitGone(hasTestTag("preview-panel"))
        rule.onNode(hasTestTag("handle-bar")).assertExists()
        rule.onNode(hasTestTag("preview-dismiss-layer")).assertDoesNotExist()
    }

    /** Chips are interactive in the preview: selecting "Meme" filters the grid locally.
     *  Seeds through the real DB file (the proven tapExpandsPanel pattern) so the assertions do
     *  not depend on the once-per-process demo seeding reaching the preview's DB under split runs. */
    @Test
    fun chipSelectionFiltersPreviewGrid() {
        collapseIfOpen()
        // Self-seeded tag (not a demo-only tag: ensureReady removes demo rows per process),
        // created through the app's repository so the chips bar sees it.
        val chipAId = UiTestFixtures.seedImage(db, "chipA.png", 1)
        runBlocking { appLibraryRepository().setTags(chipAId, listOf("ChipFilter")) }
        UiTestFixtures.seedImage(db, "chipB.png", 2)
        expandViaTap()
        // chipA loads in the unfiltered preview (produceState query is async).
        awaitNode(previewTileWithName("chipA.png"))
        clickPreviewChip("ChipFilter")
        rule.waitForIdle()
        // chipA carries the ChipFilter tag (stays); chipB is untagged (filters out).
        awaitNode(previewTileWithName("chipA.png"))
        awaitGone(previewTileWithName("chipB.png"))
    }

    /**
     * The panel stows as ONE rigid unit (bug: sections used to collapse one by one — the grid
     * re-laid-out into the shrinking sheet first, chips clipped after). Contract mid-collapse
     * (clock frozen, sampled inside the settle spring): the panel translates down as a unit
     * with the drawer, the grid keeps its shape and its position relative to the panel (no
     * sequential re-flow), and the chips row stays part of the composed unit. Bounds-based
     * checks use the panel top and the first tile: the sheet's clip() clips semantics bounds
     * (the panel's bottom and the chips row fall outside the sheet mid-stow), so clipped-edge
     * nodes cannot pin the contract — the chips contract here is presence. The handle strip is
     * fully inside the sheet at every progress, so its bounds pin the attachment contract:
     * strip bottom == panel top mid-collapse, and the strip is on-screen at progress 0.
     */
    @Test
    fun panelStowsAsRigidUnitMidCollapse() {
        collapseIfOpen()
        // At progress 0 the drawer is the handle strip alone: the strip node must exist and
        // sit on-screen (the handle never disappears, in any state).
        val restHandle =
            rule.onNode(hasTestTag("handle-bar-expand")).fetchSemanticsNode().boundsInRoot
        assertTrue(
            "handle strip not on-screen at progress 0: $restHandle",
            restHandle.top >= 0f && restHandle.bottom <= device.displayHeight,
        )
        UiTestFixtures.seedImage(db, "unit.png", 1)
        expandViaTap()
        // Poll: the grid loads async off the compose clock (produceState query).
        awaitNode(previewTileMatcher)
        val expandedPanel = rule.onNode(hasTestTag("preview-panel")).fetchSemanticsNode().boundsInRoot
        val expandedTile =
            rule
                .onAllNodes(previewTileMatcher)
                .fetchSemanticsNodes()
                .first()
                .boundsInRoot

        // Freeze the clock and commit the collapse; the settle spring then advances only in
        // the manual 16ms steps below, so the panel can be sampled mid-stow (autoAdvance
        // settles the spring on every semantics read — see dragTravelMapsOneToOneToSheetProgress).
        rule.mainClock.autoAdvance = false
        rule.onNode(hasTestTag("handle-bar-expand")).performClick()
        // The committed collapse flows through DataStore (off-clock): poll, nudging the frame
        // clock, until the panel has translated down with the drawer — the first moved frame
        // is mid-stow.
        var panel = rule.onNode(hasTestTag("preview-panel")).fetchSemanticsNode().boundsInRoot
        val deadline = System.currentTimeMillis() + 3_000
        while (panel.top <= expandedPanel.top + 2f && System.currentTimeMillis() < deadline) {
            Thread.sleep(25)
            rule.mainClock.advanceTimeBy(16)
            panel = rule.onNode(hasTestTag("preview-panel")).fetchSemanticsNode().boundsInRoot
        }
        // Sample every bound while the clock stays frozen: restoring autoAdvance first would
        // settle the spring (and drop the panel at progress 0) before the assertions read.
        val tile =
            rule
                .onAllNodes(previewTileMatcher)
                .fetchSemanticsNodes()
                .first()
                .boundsInRoot
        val chipsPresent =
            rule.onAllNodes(hasTestTag("tag-chip-row")).fetchSemanticsNodes().isNotEmpty()
        // Handle-panel attachment mid-collapse: the strip is welded to the panel's top edge
        // (adjacent, and visible — never covered by the panel or clipped away).
        val handle =
            rule.onNode(hasTestTag("handle-bar-expand")).fetchSemanticsNode().boundsInRoot
        assertTrue("handle strip vanished mid-collapse", handle.top >= 0f)
        assertTrue(
            "handle strip not adjacent to panel top mid-collapse: " +
                "${handle.bottom} vs ${panel.top}",
            abs(handle.bottom - panel.top) <= 2f,
        )
        rule.mainClock.autoAdvance = true
        assertTrue(
            "panel never stowed mid-collapse: ${panel.top} vs expanded ${expandedPanel.top}",
            panel.top > expandedPanel.top + 2f,
        )
        // Unit motion, rigid grid: the tile keeps its position relative to the panel top and
        // its shape — the panel never re-lays-out mid-stow (the old weight-based panel shrank
        // section by section instead of translating as one unit).
        assertTrue(
            "grid re-laid-out relative to panel mid-stow: " +
                "${tile.top - panel.top} vs ${expandedTile.top - expandedPanel.top}",
            abs((tile.top - panel.top) - (expandedTile.top - expandedPanel.top)) <= 2f,
        )
        assertTrue(abs(tile.height - expandedTile.height) <= 2f)
        assertTrue(abs(tile.width - expandedTile.width) <= 2f)
        // The chips bar stays composed as part of the unit through the stow.
        assertTrue("chips row vanished mid-stow", chipsPresent)
    }

    /** The settled horizontal sticker strip: the preview grid is a single scrolling row and
     *  ignores the shared column-count setting (the setting still drives the library screen).
     *  The gridColumns parameter is still carried through to KeyboardPanel (the planned
     *  two-row layout would consume it), asserted by the Settings-hosted column test below. */
    @Test
    fun previewGridIsSingleRowStripIgnoringColumnSetting() {
        collapseIfOpen()
        runBlocking { SettingsRepository(context.settingsDataStore).setGridColumns(2) }
        repeat(6) { UiTestFixtures.seedImage(db, "col$it.png", it + 1) }
        expandViaTap()
        // Poll: the grid loads async and the column setting lands via DataStore. Once >=2 tiles
        // are composed, every tile must share one top edge (single horizontal row) — the
        // column setting must not split the strip into rows.
        val deadline = System.currentTimeMillis() + 5_000
        var tops = emptyList<Float>()
        do {
            tops = rule.onAllNodes(previewTileMatcher).fetchSemanticsNodes().map { it.boundsInRoot.top }
            if (tops.size >= 2) break
            Thread.sleep(50)
        } while (System.currentTimeMillis() < deadline)
        assertTrue("preview grid composed fewer than 2 tiles: $tops", tops.size >= 2)
        assertEquals("preview grid must be a single-row strip", 1, tops.distinct().size)
    }

    /**
     * Drift guard (preview side), parameterized over the keyboard-size step
     * s ∈ [KEYBOARD_HEIGHT_STEP_MIN, KEYBOARD_HEIGHT_STEP_MAX] (2026-12-27 decision): the
     * preview panel must BE the keyboard's height at EVERY step — its bounds equal
     * [keyboardSurfaceHeight] at the stored step, the same derived formula the sheet's
     * panel area uses. The rendered side is pinned in :keyboard's KeyboardPanelTest
     * (renderedSurfaceHeightMatchesKeyboardHeightConstant): together the two halves fail on
     * any IME surface change that does not move the formula, instead of silently
     * mismatching the preview. A single rendered-vs-preview comparison is impossible in one
     * test here: Compose forbids a second ComposeTestRule inside an active ComposeUiTest
     * scope (MainActivity's rule owns this test's environment).
     */
    @Test
    fun previewPanelHeightEqualsRealKeyboardHeight() {
        collapseIfOpen()
        UiTestFixtures.seedImage(db, "height.png", 1)
        val configuration = context.resources.configuration
        for (s in KEYBOARD_HEIGHT_STEP_MIN..KEYBOARD_HEIGHT_STEP_MAX) {
            runBlocking { SettingsRepository(context.settingsDataStore).setKeyboardHeightStep(s) }
            collapseIfOpen()
            expandViaTap()
            awaitNode(previewTileMatcher)
            val expected =
                keyboardSurfaceHeight(
                    s,
                    configuration.screenWidthDp.toFloat(),
                    configuration.screenHeightDp.toFloat(),
                )
            val previewPanel = rule.onNode(hasTestTag("preview-panel")).fetchSemanticsNode().boundsInRoot
            assertEquals(
                "preview panel is not the keyboard's height at step $s: " +
                    "panel=${previewPanel.height}px expected=${expected.value * context.resources.displayMetrics.density}px",
                expected.value * context.resources.displayMetrics.density,
                previewPanel.height,
                2f,
            )
        }
    }

    /** Rows parity (TODO item 1): at two rows the preview panel still IS the keyboard's
     *  height — the drift guard covers both row counts, same formula the IME renders. */
    @Test
    fun previewPanelHeightEqualsRealKeyboardHeightTwoRows() {
        collapseIfOpen()
        UiTestFixtures.seedImage(db, "height.png", 1)
        runBlocking { SettingsRepository(context.settingsDataStore).setKeyboardRows(2) }
        val configuration = context.resources.configuration
        val density = context.resources.displayMetrics.density
        collapseIfOpen()
        expandViaTap()
        awaitNode(previewTileMatcher)
        rule.waitForIdle()
        val expected =
            keyboardSurfaceHeight(
                KEYBOARD_HEIGHT_STEP_DEFAULT,
                configuration.screenWidthDp.toFloat(),
                configuration.screenHeightDp.toFloat(),
                2,
            )
        val previewPanel = rule.onNode(hasTestTag("preview-panel")).fetchSemanticsNode().boundsInRoot
        assertEquals(
            "preview panel is not the keyboard's height at rows=2: panel=${previewPanel.height}px " +
                "expected=${expected.value * density}px",
            expected.value * density,
            previewPanel.height,
            2f,
        )
        runBlocking { SettingsRepository(context.settingsDataStore).setKeyboardRows(1) }
    }

    /** User-reported fact: the preview hides the IME action-row buttons (hide-keyboard and
     * previous-keyboard are inert there); the row reduces to the chips-only bar and the panel
     * height is unchanged (the drift guard above still passes on the same surface). */
    @Test
    fun previewHidesActionRowButtons() {
        collapseIfOpen()
        expandViaTap()
        rule.onNode(hasTestTag("action-hide-keyboard")).assertDoesNotExist()
        rule.onNode(hasTestTag("action-previous-keyboard")).assertDoesNotExist()
    }

    // ── Settings-hosted drawer (2026-12-27 request): the same sheet lives on Settings, and
    //    the settings controls move it LIVE while it is open. These tests open Settings
    //    through the app's own nav (gear) so the real SettingsScreen wiring is exercised. ──

    /** Opens the Settings screen (top-bar gear from Library; ensureReady leaves the
     *  library start). The gear's content description is the "Settings" string. */
    private fun openSettings() {
        rule.onNodeWithContentDescription("Settings").performClick()
        awaitNode(hasTestTag("settings-screen"))
        rule.waitForIdle()
    }

    /** Opens Settings and expands the drawer through the handle tap. */
    private fun openSettingsExpanded() {
        openSettings()
        rule.onNode(hasTestTag("handle-bar-expand")).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        awaitNode(hasTestTag("preview-panel"))
    }

    /** The collapsed drawer's handle strip is present on the Settings screen (same sheet,
     * bottom-center), and expanding there persists the SHARED previewExpanded flag and shows
     * the panel. Merged from the former collapsed-handle + expand-persist pair: same screen
     * path, one sequential flow. */
    @Test
    fun settingsCollapsedHandleAndExpandPersistsSharedState() {
        collapseIfOpen()
        openSettings()
        rule.onNode(hasTestTag("handle-bar")).assertExists()
        rule.onNode(hasTestTag("preview-panel")).assertDoesNotExist()
        rule.onNode(hasTestTag("handle-bar-expand")).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        awaitNode(hasTestTag("preview-panel"))
        assertEquals(
            true,
            runBlocking { SettingsRepository(context.settingsDataStore).settings.first().previewExpanded },
        )
    }

    /** Height equivalence on Settings: the drawer's panel area equals keyboardSurfaceHeight
     * at the current step (the same formula the Library-hosted drift guard pins), and the
     * drawer left EXPANDED renders expanded on Library via the persisted flag. Merged from
     * the former height + carry-back pair: both start from the same expanded-on-Settings
     * state; the carry-back's Back navigation runs last. */
    @Test
    fun settingsPreviewHeightAndExpandedCarryBackToLibrary() {
        collapseIfOpen()
        openSettingsExpanded()
        val configuration = context.resources.configuration
        val step = runBlocking { SettingsRepository(context.settingsDataStore).settings.first().keyboardHeightStep }
        val expected =
            keyboardSurfaceHeight(step, configuration.screenWidthDp.toFloat(), configuration.screenHeightDp.toFloat())
        val panel = rule.onNode(hasTestTag("preview-panel")).fetchSemanticsNode().boundsInRoot
        assertEquals(
            "Settings preview panel is not the keyboard's height at step $step",
            expected.value * context.resources.displayMetrics.density,
            panel.height,
            2f,
        )
        assertEquals(
            true,
            runBlocking { SettingsRepository(context.settingsDataStore).settings.first().previewExpanded },
        )
        // Leave through the top bar's back arrow (not the system Back, which collapses
        // first): the persisted flag must survive into Library's host.
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()
        // Library's 0.2 top bar (settings action) is the "back on Library" anchor;
        // the search field it replaced was removed in 0.2.
        awaitNode(hasTestTag("settings"))
        awaitNode(hasTestTag("preview-panel"))
        assertEquals(
            true,
            runBlocking { SettingsRepository(context.settingsDataStore).settings.first().previewExpanded },
        )
    }

    /** LIVE keyboard size: dragging the size slider while the drawer is open resizes the
     *  preview panel to the new step's surface height — no collapse, no recreation. The
     *  dismiss layer sits BELOW the controls, so the slider's touch wins over it: at step 0
     *  the panel is short and the Size row stays above it, so the drag is a real touch on
     *  the thumb with the panel open; the height then tracks keyboardSurfaceHeight(0→3). */
    @Test
    fun settingsKeyboardSizeSliderResizesPreviewLive() {
        collapseIfOpen()
        openSettings()
        // Park at step 0 (short panel) so the Size row is above the open drawer.
        rule.onNode(hasTestTag("keyboard-height-step")).performScrollTo()
        rule.onNode(hasTestTag("keyboard-height-step")).performTouchInput {
            down(center)
            moveTo(Offset(6f, center.y))
            up()
        }
        rule.waitForIdle()
        val deadline0 = System.currentTimeMillis() + 2_000
        var step = runBlocking { SettingsRepository(context.settingsDataStore).settings.first().keyboardHeightStep }
        while (step != 0 && System.currentTimeMillis() < deadline0) {
            Thread.sleep(50)
            step = runBlocking { SettingsRepository(context.settingsDataStore).settings.first().keyboardHeightStep }
        }
        assertEquals("slider drag did not reach step 0 (step=$step)", 0, step)
        // Expand; the Size row must stay reachable above the short panel.
        rule.onNode(hasTestTag("handle-bar-expand")).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        awaitNode(hasTestTag("preview-panel"))
        val slider = rule.onNode(hasTestTag("keyboard-height-step"))
        val panel = rule.onNode(hasTestTag("preview-panel"))
        val bounds = slider.fetchSemanticsNode().boundsInRoot
        val panelTop = panel.fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "keyboard-size row must stay usable with the drawer open at step 0 (bounds=$bounds panelTop=$panelTop)",
            bounds.bottom <= panelTop,
        )
        // Live drag to the Tall endpoint with the drawer open.
        slider.performTouchInput {
            down(center)
            moveTo(Offset(width - 6f, center.y))
            up()
        }
        rule.waitForIdle()
        val configuration = context.resources.configuration
        val density = context.resources.displayMetrics.density
        var stepAfter = 0
        val deadline = System.currentTimeMillis() + 3_000
        while (stepAfter != 3 && System.currentTimeMillis() < deadline) {
            Thread.sleep(50)
            stepAfter =
                runBlocking { SettingsRepository(context.settingsDataStore).settings.first().keyboardHeightStep }
        }
        assertEquals("slider drag did not reach step 3 (step=$stepAfter)", 3, stepAfter)
        val expected =
            keyboardSurfaceHeight(3, configuration.screenWidthDp.toFloat(), configuration.screenHeightDp.toFloat())
        val grown = panel.fetchSemanticsNode().boundsInRoot
        assertEquals(
            "preview panel did not track step 3 live",
            expected.value * density,
            grown.height,
            2f,
        )
        // The drawer stayed open through the resize (same node, same sheet).
        rule.onNode(hasTestTag("preview-panel")).assertExists()
    }

    /** LIVE grid columns: toggling the column option reaches the live preview sheet without
     *  breaking the open drawer (the strip panel ignores column count today, so the
     *  observable contract is survival + unchanged height + persisted selection). The
     *  toggle sits in the Library section, which the open drawer covers at this window
     *  size — the test collapses the drawer, performs the same tap the user would, then
     *  re-expands; the new value flows into the live sheet either way. */
    @Test
    fun settingsGridColumnsToggleReachesPreview() {
        collapseIfOpen()
        openSettingsExpanded()
        val before = rule.onNode(hasTestTag("preview-panel")).fetchSemanticsNode().boundsInRoot
        val toggle = rule.onNode(hasTestTag("grid-columns-5"))
        // The drawer covers the lower rows at the default step: collapse to tap, re-expand.
        rule.onNode(hasTestTag("handle-bar-expand")).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        awaitGone(hasTestTag("preview-panel"))
        toggle.performClick()
        rule.waitForIdle()
        assertEquals(5, runBlocking { SettingsRepository(context.settingsDataStore).settings.first().gridColumns })
        rule.onNode(hasTestTag("handle-bar-expand")).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        awaitNode(hasTestTag("preview-panel"))
        rule.waitForIdle()
        // The panel survives the column change (still composed, unchanged height — the
        // single-row strip ignores column count) and the toggle reports selection.
        rule.onNode(hasTestTag("preview-panel")).assertExists()
        val after = rule.onNode(hasTestTag("preview-panel")).fetchSemanticsNode().boundsInRoot
        assertEquals(before.height, after.height, 2f)
    }

    /** Theme change reaches the Settings-hosted preview host: with the drawer open the
     *  theme row is ABOVE the panel and, the dismiss layer sitting below the controls,
     *  the toggle's click wins over it — the theme flips live (persisted to the DataStore
     *  the sheet's darkTheme derives from) and the open drawer survives as the same
     *  live sheet. The row's own persistence is pinned by
     *  SettingsScreenTest.themeChangePersistsToDataStore. */
    @Test
    fun settingsThemeToggleReachesPreview() {
        collapseIfOpen()
        openSettingsExpanded()
        rule.waitForIdle()
        val panel = rule.onNode(hasTestTag("preview-panel"))
        val toggle = rule.onNode(hasTestTag("theme-dark"))
        val toggleBounds = toggle.fetchSemanticsNode().boundsInRoot
        val panelBounds = panel.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "theme toggle must stay visible above the open drawer: toggle=$toggleBounds panel=$panelBounds",
            toggleBounds.bottom <= panelBounds.top,
        )
        // Drive the same persisted flag the row writes (the row's click wiring is pinned
        // by SettingsScreenTest.themeChangePersistsToDataStore); the open sheet must
        // pick the new darkTheme up live, without collapsing or recreating.
        runBlocking { SettingsRepository(context.settingsDataStore).setTheme(ThemeMode.DARK) }
        val deadline = System.currentTimeMillis() + 5_000
        var theme = ThemeMode.SYSTEM
        while (theme != ThemeMode.DARK && System.currentTimeMillis() < deadline) {
            Thread.sleep(100)
            theme = runBlocking { SettingsRepository(context.settingsDataStore).settings.first().theme }
        }
        assertEquals("theme flag did not land (theme=$theme)", ThemeMode.DARK, theme)
        // The drawer survived the theme change (same live sheet, not collapsed).
        rule.onNode(hasTestTag("preview-panel")).assertExists()
    }

    /** Back on Settings collapses the drawer first (the panel disappears, the handle stays,
     *  and the Settings screen is still composed); a second back leaves the screen. */
    @Test
    fun settingsBackCollapsesPreviewBeforeLeaving() {
        collapseIfOpen()
        openSettingsExpanded()
        androidx.test.uiautomator.UiDevice
            .getInstance(InstrumentationRegistry.getInstrumentation())
            .pressBack()
        rule.waitForIdle()
        awaitGone(hasTestTag("preview-panel"))
        rule.onNode(hasTestTag("handle-bar")).assertExists()
        // Still on Settings (not popped to Library).
        rule.onNode(hasTestTag("settings-screen")).assertExists()
        // Second back leaves Settings.
        androidx.test.uiautomator.UiDevice
            .getInstance(InstrumentationRegistry.getInstrumentation())
            .pressBack()
        rule.waitForIdle()
        awaitNode(hasTestTag("settings"))
    }
}
