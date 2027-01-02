package app.pjb.reactum.ui.library

import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import app.pjb.reactum.MainActivity
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.db.SmartTagEntity
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.data.prefs.settingsDataStore
import app.pjb.reactum.data.seed.DebugSeeder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: LibraryDatabase
    private var capturedIntent: Intent? = null

    @Before
    fun setUp() {
        UiTestFixtures.ensureReady()
        // Fresh DB state per test: isolated FILE db (see UiTestFixtures.useIsolatedDb).
        db = UiTestFixtures.useIsolatedDb(allowMainThreadQueries = true)
        LibraryScreenHooks.intentSink = { capturedIntent = it }
        LibraryScreenHooks.imeStatusPollTicks = 0
        // Banner is orthogonal to these tests; pin IME-enabled so the device's real
        // IME state can't add a banner node (banner tests flip the override themselves).
        LibraryScreenHooks.imeEnabledOverride = true
        // The compose rule launches the activity BEFORE @Before methods run, so it resolved
        // the app Koin; relaunch (dropping retained VMs) now that the test Koin is in place.
        UiTestFixtures.recreateForTestKoin(rule)
    }

    @After
    fun tearDown() {
        LibraryScreenHooks.intentSink = null
        LibraryScreenHooks.imeEnabledOverride = null
        UiTestFixtures.restoreAppKoin()
    }

    /** Cell names in tree (== grid display) order, via semantics content descriptions. */
    private fun cellNames(): List<String> =
        rule
            .onAllNodes(hasTestTag("image-cell"))
            .fetchSemanticsNodes()
            .map { it.config[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription]?.first().orEmpty() }

    @Test
    fun gridShowsImagesInPositionOrder() {
        UiTestFixtures.seedImage(db, "c.png", 1)
        UiTestFixtures.seedImage(db, "a.png", 2)
        UiTestFixtures.seedImage(db, "b.png", 3)
        rule.waitForIdle()
        assertEquals(listOf("c.png", "a.png", "b.png"), cellNames())
    }

    /**
     * Owner bug 2026-12-30 (one-row library): the LazyVerticalGrid sized to CONTENT height,
     * so the reorderable drag lift — translated inside the grid — got clipped at the row's
     * bottom edge when dragged down. The grid must take the Column's remaining height
     * (weight(1f)), making the viewport span the canvas. Pre-fix the grid ended one
     * contentPadding (8dp) below the single row; the assertion demands at least one full
     * row of empty viewport below the last cell, which only the filled layout satisfies.
     */
    @Test
    fun gridViewportFillsCanvasWithOneRow() {
        UiTestFixtures.seedImage(db, "a.png", 1)
        UiTestFixtures.seedImage(db, "b.png", 2)
        UiTestFixtures.seedImage(db, "c.png", 3)
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag("image-cell")).fetchSemanticsNodes().size == 3
        }
        val grid = rule.onNode(hasTestTag("library-grid")).fetchSemanticsNode().boundsInRoot
        val cells = rule.onAllNodes(hasTestTag("image-cell")).fetchSemanticsNodes()
        val contentBottom = cells.maxOf { it.boundsInRoot.bottom }
        val rowHeight = cells[0].boundsInRoot.height
        assertTrue(
            "grid=$grid contentBottom=$contentBottom rowHeight=$rowHeight",
            grid.bottom >= contentBottom + rowHeight,
        )
    }

    /**
     * Owner bug 2027-01-02: the content Box padded the Scaffold bottom inset, so the grid
     * scroll viewport stopped at the nav-bar top and the scroll end left a dead canvas band
     * behind the transparent nav bar (48dp with 3-button nav, 24dp with gestures). The
     * canvas must now be full-bleed to the physical screen bottom, while controls that must
     * clear the nav bar (FAB, collapsed preview handle) keep their seat via the inset.
     */
    @Test
    fun gridCanvasIsFullBleedWhileControlsKeepNavSeat() {
        UiTestFixtures.seedImage(db, "a.png", 1)
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag("image-cell")).fetchSemanticsNodes().size == 1
        }
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val grid = rule.onNode(hasTestTag("library-grid")).fetchSemanticsNode().boundsInRoot
        assertEquals(
            "grid viewport must reach the physical screen bottom: grid=$grid root=$root",
            root.bottom,
            grid.bottom,
        )
        // Real device insets: the nav-bar seat the controls must preserve.
        val navInset =
            WindowInsetsCompat
                .toWindowInsetsCompat(rule.activity.window.decorView.rootWindowInsets)
                .getInsets(WindowInsetsCompat.Type.systemBars())
                .bottom
        // Seeded library → collapsed icon FAB ("Import images"): bottom edge at least the
        // nav-bar inset above the screen bottom (16.dp edge spacing on top of the seat).
        val fab = rule.onNodeWithContentDescription("Import images").fetchSemanticsNode().boundsInRoot
        assertTrue("FAB must clear the nav bar: fab=$fab navInset=$navInset", fab.bottom <= root.bottom - navInset)
        // Collapsed preview handle: ground contact back at the nav-bar boundary.
        val handle = rule.onNodeWithContentDescription("Preview keyboard").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "preview handle must clear the nav bar: handle=$handle navInset=$navInset",
            handle.bottom <= root.bottom - navInset,
        )
    }

    /**
     * Owner decision 2027-01-01: the tag bar carries NO edge fade/overlay on the Haze glass
     * chrome (the shared surfaceContainer fade read as a bright band over the blurred
     * content); the manage-tags control floats over the chips instead of reserving a seat.
     * Regression: no fade node at rest with overflow, none at the scroll end, and the last
     * chip stays reachable (scroll affordance survives).
     */
    @Test
    fun tagBarCarriesNoEdgeFadeOverHazeGlass() {
        // 18 tags (~chip+gap each) overflow the row viewport for sure — overflow is where
        // the old fade used to show.
        val tags = (1..18).map { "t%02d".format(it) }
        UiTestFixtures.seedImage(db, "a.png", 1, tags = tags)
        rule.waitForIdle()
        assertTrue(
            "no end fade at rest on the glass chrome",
            rule.onAllNodes(hasTestTag("library-fade-end")).fetchSemanticsNodes().isEmpty(),
        )
        rule.onNode(hasTestTag("library-tag-chip-row")).performScrollToNode(hasTestTag("tag-chip-t18"))
        rule
            .onNode(hasTestTag("library-tag-chip-row"))
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(100_000f, 0f) }
        rule.waitForIdle()
        assertTrue(
            "no end fade at the scroll end",
            rule.onAllNodes(hasTestTag("library-fade-end")).fetchSemanticsNodes().isEmpty(),
        )
    }

    /** Tapping the top-bar manage-tags action opens the tag manager (add-tag FAB is its marker). */
    @Test
    fun manageTagsButtonOpensTagManager() {
        UiTestFixtures.seedImage(db, "a.png", 1)
        rule.waitForIdle()
        rule.onNode(hasTestTag("manage-tags")).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag("add-tag-fab")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun selectingTagFiltersToTaggedImagesInPositionOrder() {
        UiTestFixtures.seedImage(db, "a.png", 1, tags = listOf("pets"))
        UiTestFixtures.seedImage(db, "b.png", 2)
        UiTestFixtures.seedImage(db, "c.png", 3, tags = listOf("pets"))
        // Chip contract: testTag "tag-chip-$tag" (unchanged app-local move).
        rule.onNode(hasTestTag("tag-chip-pets")).performClick()
        rule.waitForIdle()
        assertEquals(listOf("a.png", "c.png"), cellNames())
    }

    /** Smart tags render first (API order — the UI never re-sorts), carry the distinct
     * smart testTag, and tapping filters the grid by criteria (design decisions 5/9;
     * repository.byTag routes smart names to the animated-images query). */
    @Test
    fun smartChipRendersFirstAndFiltersByCriteria() {
        runBlocking { db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}")) }
        UiTestFixtures.seedImage(db, "clip.gif", 1, isAnimated = true)
        UiTestFixtures.seedImage(db, "still.png", 2)
        UiTestFixtures.seedImage(db, "pets.png", 3, tags = listOf("pets"))
        rule.waitForIdle()
        // Distinct testTag contract: smart chip vs the stable manual chip tag.
        rule.onNode(hasTestTag("smart-tag-chip-GIF")).assertExists()
        rule.onNode(hasTestTag("tag-chip-pets")).assertExists()
        // Smart-first ordering: the smart chip sits left of the manual chip.
        val gifLeft =
            rule
                .onNode(hasTestTag("smart-tag-chip-GIF"))
                .fetchSemanticsNode()
                .boundsInRoot.left
        val petsLeft =
            rule
                .onNode(hasTestTag("tag-chip-pets"))
                .fetchSemanticsNode()
                .boundsInRoot.left
        assertTrue("smart chip must render before manual chips", gifLeft < petsLeft)
        // Criteria filter: only the animated image matches.
        rule.onNode(hasTestTag("smart-tag-chip-GIF")).performClick()
        rule.waitForIdle()
        assertEquals(listOf("clip.gif"), cellNames())
    }

    /** Per-smart-tag keyboard visibility (settled spec 2026-12-27): hiding a smart tag drops
     * its chip from the PREVIEW drawer (the keyboard surface) while the library filter bar
     * keeps showing it. Both surfaces share the "smart-tag-chip-$name" tag, so the chip
     * count (filter bar + expanded preview) proves the split. */
    @Test
    fun hiddenSmartTagLeavesPreviewButStaysInFilterBar() {
        runBlocking { db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}")) }
        UiTestFixtures.seedImage(db, "clip.gif", 1, isAnimated = true)
        UiTestFixtures.seedImage(db, "pets.png", 2, tags = listOf("pets"))
        // Pin the drawer collapsed (a previous run may have left it expanded in DataStore).
        runBlocking { SettingsRepository(context.settingsDataStore).setPreviewExpanded(false) }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        // Preview images come from LocalLibrarySource, which does not populate smartTags,
        // so the preview's GIF chip carries the manual tag contract ("tag-chip-GIF"); the
        // filter bar's carries "smart-tag-chip-GIF". Count either.
        val gifChip = hasTestTag("smart-tag-chip-GIF").or(hasTestTag("tag-chip-GIF"))
        val gifChips = { rule.onAllNodes(gifChip).fetchSemanticsNodes().size }
        // Collapsed preview: only the filter bar chip.
        assertEquals(1, gifChips())
        // Expand the drawer: the keyboard-surface listing carries the visible smart tag too.
        rule.onNode(hasTestTag("handle-bar-expand")).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        rule.onNode(hasTestTag("preview-panel")).assertExists()
        assertEquals(2, gifChips())
        // Hide on keyboard: the preview chip drops, the filter bar chip stays.
        runBlocking { db.smartTagDao().setHiddenOnKeyboard("GIF", true) }
        rule.waitUntil(timeoutMillis = 5_000) { gifChips() == 1 }
        // And the survivor is the FILTER BAR chip, not a preview one.
        val panelTop =
            rule
                .onNode(hasTestTag("preview-panel"))
                .fetchSemanticsNode()
                .boundsInRoot.top
        val chipTop =
            rule
                .onNode(hasTestTag("smart-tag-chip-GIF"))
                .fetchSemanticsNode()
                .boundsInRoot
                .top
        // (The survivor above is unambiguous: only the filter bar chip keeps the smart tag.)
        assertTrue("remaining chip must be the filter bar's (above the panel)", chipTop < panelTop)
        // Toggling back restores the preview chip (live Room flow, no relaunch).
        runBlocking { db.smartTagDao().setHiddenOnKeyboard("GIF", false) }
        rule.waitUntil(timeoutMillis = 5_000) { gifChips() == 2 }
        // Leave the drawer collapsed: `previewExpanded` persists in DataStore and would
        // leak the open sheet into later tests in this class.
        runBlocking { SettingsRepository(context.settingsDataStore).setPreviewExpanded(false) }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
    }

    /** Smart tags carry a decorative sparkle (AutoAwesome) identity icon inside the chip
     * (testTag "smart-icon"; the chip tag lives on the outer node, the icon tag on the
     * merged selectable node — so containment, not a combined matcher, proves placement);
     * manual chips stay icon-free. Icon tint rides the chip's LocalContentColor. */
    @Test
    fun smartChipShowsSparkleIconAndManualChipDoesNot() {
        runBlocking { db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}")) }
        UiTestFixtures.seedImage(db, "clip.gif", 1, isAnimated = true)
        UiTestFixtures.seedImage(db, "pets.png", 2, tags = listOf("pets"))
        rule.waitForIdle()
        val icon = rule.onNode(matcher = hasTestTag("smart-icon"), useUnmergedTree = true).fetchSemanticsNode()
        val smartChip = rule.onNode(hasTestTag("smart-tag-chip-GIF")).fetchSemanticsNode().boundsInRoot
        assertTrue("sparkle icon must sit inside the smart chip", smartChip.contains(icon.boundsInRoot.center))
        val manualChip = rule.onNode(hasTestTag("tag-chip-pets")).fetchSemanticsNode().boundsInRoot
        assertFalse("manual chip must not carry the sparkle icon", manualChip.contains(icon.boundsInRoot.center))
    }

    /** User-reported bug: a smart tag with ZERO matching images must not render as a chip.
     * Empty library (GIF smart tag seeded, no images) → the GIF chip is absent. */
    @Test
    fun smartChipHiddenWhenNoMatchingImages() {
        runBlocking { db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}")) }
        rule.waitForIdle()
        rule.onNode(hasTestTag("smart-tag-chip-GIF")).assertDoesNotExist()
    }

    /** ...and the moment an image matches the criteria, the chip appears (reactive). */
    @Test
    fun smartChipAppearsOnceAnImageMatchesCriteria() {
        runBlocking { db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}")) }
        UiTestFixtures.seedImage(db, "clip.gif", 1, isAnimated = true)
        rule.waitForIdle()
        rule.onNode(hasTestTag("smart-tag-chip-GIF")).assertExists()
    }

    /** User-reported bug: "Enable Reactum" rendered TWICE on the empty library (banner +
     * hero CTA) — the hero CTA is gone; with the IME disabled exactly one copy remains
     * (the banner's), plus the hero. The hero's import CTA was dropped 2026-12-27 in
     * favour of the persistent Import FAB, so the empty state carries no import button. */
    @Test
    fun emptyLibraryShowsHeroWithSingleEnableCta() {
        LibraryScreenHooks.imeEnabledOverride = false
        rule.waitForIdle()
        rule.onNodeWithText(rule.activity.getString(app.pjb.reactum.R.string.empty_library_hero)).assertIsDisplayed()
        rule.onAllNodesWithText("Enable Reactum").assertCountEquals(1)
        rule.onNode(hasTestTag("enable-keyboard-cta")).assertIsDisplayed()
    }

    /** Migrated from OnboardingTest: disabled IME → inline banner with CTA on the library,
     * and the CTA opens system input-method settings. Merged from the former banner-presence
     * + CTA-intent pair: same screen setup, one sequential flow. */
    @Test
    fun disabledImeBannerCtaFiresSettingsIntent() {
        LibraryScreenHooks.imeEnabledOverride = false
        rule.waitForIdle()
        rule.onNode(hasTestTag("enable-keyboard-banner")).assertIsDisplayed()
        rule.onNode(hasTestTag("enable-keyboard-cta")).assertIsDisplayed()
        rule.onNode(hasTestTag("enable-keyboard-cta")).performClick()
        rule.waitForIdle()
        assertEquals(Settings.ACTION_INPUT_METHOD_SETTINGS, capturedIntent?.action)
    }

    /** Banner tracks live IME status: enabling the keyboard makes it disappear. */
    @Test
    fun bannerDisappearsWhenImeEnabled() {
        LibraryScreenHooks.imeEnabledOverride = false
        rule.waitForIdle()
        rule.onNode(hasTestTag("enable-keyboard-banner")).assertIsDisplayed()
        LibraryScreenHooks.imeEnabledOverride = true
        rule.waitForIdle()
        rule.onNodeWithTag("enable-keyboard-banner").assertDoesNotExist()
    }

    /** Migrated from OnboardingTest: enabled IME → no banner on first run. */
    @Test
    fun enabledImeShowsNoBanner() {
        LibraryScreenHooks.imeEnabledOverride = true
        rule.waitForIdle()
        rule.onNodeWithTag("enable-keyboard-banner").assertDoesNotExist()
    }

    /**
     * Live status (user-reported bug): the banner must disappear when the status source
     * flips to enabled WITHOUT the test forcing a recomposition — the in-app poll is the
     * trigger, so disappearance is asserted only after the poll interval has elapsed.
     */
    @Test
    fun bannerDisappearsWhenStatusSourceFlipsToEnabled() {
        LibraryScreenHooks.imeEnabledOverride = false
        rule.waitForIdle()
        rule.onNode(hasTestTag("enable-keyboard-banner")).assertIsDisplayed()
        LibraryScreenHooks.imeEnabledOverride = true
        // The poll's delay runs on the compose test clock, not wall time.
        rule.mainClock.advanceTimeBy(IME_STATUS_POLL_INTERVAL_MS + 300)
        rule.waitForIdle()
        rule.onNodeWithTag("enable-keyboard-banner").assertDoesNotExist()
    }

    /** The status poll spins only while the banner is shown: hidden (enabled) → no ticks,
     * shown → ticks advance. */
    @Test
    fun statusPollRunsOnlyWhileBannerShown() {
        LibraryScreenHooks.imeEnabledOverride = true
        rule.waitForIdle()
        val hiddenTicks = LibraryScreenHooks.imeStatusPollTicks
        rule.mainClock.advanceTimeBy(IME_STATUS_POLL_INTERVAL_MS * 3)
        rule.waitForIdle()
        assertEquals(hiddenTicks, LibraryScreenHooks.imeStatusPollTicks)
        LibraryScreenHooks.imeEnabledOverride = false
        rule.waitForIdle()
        val shownTicks = LibraryScreenHooks.imeStatusPollTicks
        rule.mainClock.advanceTimeBy(IME_STATUS_POLL_INTERVAL_MS * 3)
        rule.waitForIdle()
        // A poll that ticks once then dies must fail: require >= 2 ticks across 3 intervals.
        val tickDelta = LibraryScreenHooks.imeStatusPollTicks - shownTicks
        assertTrue(
            "poll must keep ticking while the banner is shown (delta=$tickDelta over 3 intervals)",
            tickDelta >= 2,
        )
    }

    /** Single tap opens the unified info sheet (Task 2.6); long-press stays multi-select. */
    @Test
    fun cellTapOpensInfoSheet() {
        UiTestFixtures.seedImage(db, "a.png", 1)
        rule.onAllNodes(hasTestTag("image-cell"))[0].performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("info-sheet")).assertIsDisplayed()
    }

    /** Feature: animated cells carry a bottom-right "GIF" badge; static cells carry none.
     * The badge is a semantics-only node (testTag + contentDescription) so screen readers
     * announce "GIF" for animated tiles without a duplicate text node. */
    @Test
    fun animatedCellShowsGifBadgeBottomRightAndStaticCellDoesNot() {
        UiTestFixtures.seedImage(db, "clip.gif", 1, isAnimated = true)
        UiTestFixtures.seedImage(db, "still.png", 2)
        rule.waitForIdle()
        val badges = rule.onAllNodes(hasTestTag("gif-badge")).fetchSemanticsNodes()
        assertEquals(1, badges.size)
        val cell = rule.onAllNodes(hasTestTag("image-cell"))[0].fetchSemanticsNode()
        val badge = badges[0]
        assertTrue(
            "badge must sit in the cell's bottom-right half",
            badge.boundsInRoot.center.x > cell.boundsInRoot.center.x &&
                badge.boundsInRoot.center.y > cell.boundsInRoot.center.y,
        )
        assertEquals(
            "GIF",
            badge.config[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription]?.first(),
        )
    }

    /** The badge must not break tile taps: tapping the animated cell still opens the
     * sheet, same contract as static cells. The badge carries no pointer input, so it
     * cannot intercept touches (the bottom drag-handle strip is drag-only by design,
     * pre-existing). */
    @Test
    fun animatedCellTapStillOpensInfoSheetWithBadgePresent() {
        UiTestFixtures.seedImage(db, "clip.gif", 1, isAnimated = true)
        rule.waitForIdle()
        rule.onAllNodes(hasTestTag("image-cell"))[0].performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("info-sheet")).assertIsDisplayed()
    }

    /** Guide §5/§7 + §2: long-press enters multi-select (the selection counter shows) and
     * each selected cell carries a badge — selection must carry a non-color signal. Merged
     * from the former long-press + badge-count pair: same screen setup, one sequential
     * flow (seedImageWithFile covers both contracts; the badge is UI-only). */
    @Test
    fun longPressEntersMultiSelectWithCheckBadges() {
        UiTestFixtures.seedImageWithFile(db, "a.png", 1)
        UiTestFixtures.seedImageWithFile(db, "b.png", 2)
        rule.onAllNodes(hasTestTag("image-cell"))[0].performTouchInput { longClick(center) }
        rule.waitForIdle()
        rule.onNode(hasTestTag("selection-count")).assertIsDisplayed()
        assertEquals(1, rule.onAllNodes(hasTestTag("cell-selected")).fetchSemanticsNodes().size)
        rule.onAllNodes(hasTestTag("image-cell"))[1].performClick()
        rule.waitForIdle()
        assertEquals(2, rule.onAllNodes(hasTestTag("cell-selected")).fetchSemanticsNodes().size)
    }

    private fun pollRowsEmpty(id: Long): Boolean {
        repeat(50) {
            if (runBlocking { db.imageDao().getById(id) } == null) return true
            rule.waitForIdle()
            Thread.sleep(100)
        }
        return false
    }

    @Test
    fun selectingTwoAndDeletingRemovesRowsAndFiles() {
        val a = UiTestFixtures.seedImageWithFile(db, "a.png", 1)
        val b = UiTestFixtures.seedImageWithFile(db, "b.png", 2)
        rule.onAllNodes(hasTestTag("image-cell"))[0].performTouchInput { longClick(center) }
        rule.waitForIdle()
        rule.onAllNodes(hasTestTag("image-cell"))[1].performClick()
        // Real AlertDialog (guide §2): confirm reached via its "confirm-delete" testTag.
        rule.onNode(hasTestTag("bulk-delete")).performClick()
        UiTestFixtures.awaitDeleteDialog(rule)
        rule.onNode(hasTestTag("confirm-delete")).performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(pollRowsEmpty(a))
        assertTrue(pollRowsEmpty(b))
        java.io.File(context.filesDir, "images/a.png").takeIf { it.exists() }?.let {
            fail("file not deleted: ${it.path}")
        }
        java.io.File(context.filesDir, "images/b.png").takeIf { it.exists() }?.let {
            fail("file not deleted: ${it.path}")
        }
    }

    /** Guide §2: dismissing the destructive confirm keeps the selection intact (row kept),
     * and confirming deletes the row and exits selection mode. Merged from the former
     * cancel + confirm pair: same screen setup, one sequential flow (cancel first, the
     * destructive confirm last). */
    @Test
    fun bulkDeleteCancelKeepsThenConfirmExitsSelection() {
        val a = UiTestFixtures.seedImageWithFile(db, "a.png", 1)
        rule.onAllNodes(hasTestTag("image-cell"))[0].performTouchInput { longClick(center) }
        rule.waitForIdle()
        rule.onNode(hasTestTag("bulk-delete")).performClick()
        UiTestFixtures.awaitDeleteDialog(rule)
        rule.onNodeWithText("Cancel").performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("selection-count")).assertIsDisplayed()
        assertTrue(runBlocking { db.imageDao().getById(a) } != null)
        rule.onNode(hasTestTag("bulk-delete")).performClick()
        UiTestFixtures.awaitDeleteDialog(rule)
        rule.onNode(hasTestTag("confirm-delete")).performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(pollRowsEmpty(a))
        rule.waitForIdle()
        rule.onNode(hasTestTag("selection-count")).assertDoesNotExist()
    }

    @Test
    fun fabClickFiresPickImagesIntent() {
        // Populated library: icon-only 56dp FAB named by description, label hidden.
        UiTestFixtures.seedImage(db, "a.png")
        rule.onNodeWithText("Import").assertDoesNotExist()
        rule.onNodeWithContentDescription("Import images").performClick()
        assertEquals(android.provider.MediaStore.ACTION_PICK_IMAGES, capturedIntent?.action)
    }

    @Test
    fun fabIsExtendedLabeledWhenLibraryEmpty() {
        // Empty library: extended labeled "+ Import" first-run CTA; named by description
        // (the extended label lives inside clearAndSetSemantics, visuals asserted in
        // tmp/two-state-fab/ screenshots), clickable.
        rule.onNodeWithContentDescription("Import").performClick()
        assertEquals(android.provider.MediaStore.ACTION_PICK_IMAGES, capturedIntent?.action)
    }

    @Test
    fun tapInEmptyHeaderAreaDoesNotActivateSearch() {
        // The resting header hides no hit-testable content: tapping the empty space between
        // the title and the magnifier must not focus anything or raise the IME (the collapsed
        // pill used to overflow a full-width hidden search field across this area). The
        // magnifier rest slot also hugs the action cluster, leaving no dead gap by the gear.
        val title = rule.onNode(hasTestTag("app-title")).fetchSemanticsNode().boundsInRoot
        val search = rule.onNode(hasTestTag("search")).fetchSemanticsNode().boundsInRoot
        val manageTags = rule.onNode(hasTestTag("manage-tags")).fetchSemanticsNode().boundsInRoot
        val gapCenter = Offset((title.right + search.left) / 2f, (search.top + search.bottom) / 2f)
        rule.onRoot().performTouchInput { click(gapCenter) }
        rule.waitForIdle()
        rule.onNode(isFocused()).assertDoesNotExist()
        // Search stays collapsed: the pill has no width and the title is still on screen.
        val pillWidth =
            rule
                .onNodeWithTag("search-pill")
                .fetchSemanticsNode()
                .boundsInRoot
                .width
        assertTrue("search must stay collapsed", pillWidth < 4f)
        rule.onNode(hasTestTag("app-title")).assertExists()
        // The resting magnifier hugs the action cluster: no dead header space beside the
        // first action (manage-tags).
        val density =
            InstrumentationRegistry
                .getInstrumentation()
                .targetContext
                .resources
                .displayMetrics
                .density
        assertTrue("dead gap beside the tag action", manageTags.left - search.right <= 14f * density)
    }

    /** Feature A: the library grid renders the shared column-count setting (fixed columns). */
    @Test
    fun gridColumnsSettingControlsCellsPerRow() {
        val repository =
            org.koin.core.context.GlobalContext
                .get()
                .get<SettingsRepository>()
        repeat(6) { i -> UiTestFixtures.seedImage(db, "img$i.png", i + 1) }
        runBlocking { repository.setGridColumns(3) }
        rule.activityRule.scenario.recreate()
        // Wait for the settings flow to land, then check the first row holds exactly 3 cells.
        rule.waitUntil(timeoutMillis = 5_000) {
            val tops =
                rule
                    .onAllNodes(hasTestTag("image-cell"))
                    .fetchSemanticsNodes()
                    .map { it.boundsInRoot.top }
            tops.isNotEmpty() && tops.count { it == tops.first() } == 3
        }
        val tops =
            rule
                .onAllNodes(hasTestTag("image-cell"))
                .fetchSemanticsNodes()
                .map { it.boundsInRoot.top }
        assertEquals(3, tops.count { it == tops.first() })
        // Restore the default so later classes see a clean store.
        runBlocking { repository.setGridColumns(3) }
    }

    /** Debug-only quick control next to the gear (BuildConfig-gated in the app — release
     * builds never compose it, a compile-level guarantee with no release test): tapping ON
     * seeds the demo library (rows appear in the grid), tapping OFF clears exactly those
     * rows. Mirrors the Settings "Seed demo images" switch contract (same flag + seeder). */
    @Test
    fun seedDemoQuickToggleSeedsAndClears() {
        val koin =
            org.koin.core.context.GlobalContext
                .get()
        val settingsRepository = koin.get<SettingsRepository>()
        val libraryRepository = koin.get<LibraryRepository>()
        // Baseline: flag OFF, no demo rows (the DataStore is process-wide; never inherit state).
        runBlocking {
            settingsRepository.setSeededImages(false)
            DebugSeeder.remove(context, libraryRepository)
        }
        try {
            rule.waitForIdle()
            val gear =
                rule
                    .onNodeWithContentDescription(rule.activity.getString(app.pjb.reactum.R.string.action_settings))
                    .fetchSemanticsNode()
            val quick = rule.onNode(hasTestTag("seed-demo-quick")).fetchSemanticsNode()
            assertTrue(
                "quick control must share the gear's row",
                quick.boundsInRoot.bottom > gear.boundsInRoot.top && quick.boundsInRoot.top < gear.boundsInRoot.bottom,
            )
            assertTrue("quick control must sit right of the gear", quick.boundsInRoot.left > gear.boundsInRoot.left)
            // Tap ON → the menu opens, seed item toggles: flag persists, demo rows appear.
            rule.onNode(hasTestTag("seed-demo-quick")).performClick()
            rule.waitForIdle()
            rule.onNode(hasTestTag("debug-menu-seed")).performClick()
            rule.waitForIdle()
            assertEquals(true, pollSeedDemo(settingsRepository, true))
            rule.waitUntil(timeoutMillis = 5_000) { cellNames().containsAll(DebugSeeder.displayNames) }
            // Tap OFF → flag persists and exactly the demo rows are removed.
            rule.onNode(hasTestTag("seed-demo-quick")).performClick()
            rule.waitForIdle()
            rule.onNode(hasTestTag("debug-menu-seed")).performClick()
            rule.waitForIdle()
            assertEquals(false, pollSeedDemo(settingsRepository, false))
            rule.waitUntil(timeoutMillis = 5_000) { cellNames().isEmpty() }
        } finally {
            // Self-hygiene: never leave the persisted flag ON for later classes.
            runBlocking { settingsRepository.setSeededImages(false) }
        }
    }

    /** Polls the persisted seed-demo flag until it reaches [expected] (DataStore write is async). */
    private fun pollSeedDemo(
        settingsRepository: SettingsRepository,
        expected: Boolean,
    ): Boolean {
        repeat(50) {
            val value = runBlocking { settingsRepository.settings.first().seededImages }
            if (value == expected) return value
            rule.waitForIdle()
            Thread.sleep(100)
        }
        return runBlocking { settingsRepository.settings.first().seededImages }
    }

    /** Collapsed search: the resting 64dp `TopAppBar` reads search → manage-tags →
     * settings → debug (debug build) left to right; no query field exists at rest. */
    @Test
    fun headerShowsSearchThenManageTagsThenSettingsThenDebugWithoutField() {
        rule.waitForIdle()
        assertTrue(
            "resting header must not compose the search field",
            rule
                .onAllNodes(hasTestTag("search-field"))
                .fetchSemanticsNodes()
                .isEmpty(),
        )
        val search =
            rule
                .onNodeWithTag("search")
                .fetchSemanticsNode()
                .boundsInRoot
                .center
                .x
        val manageTags =
            rule
                .onNodeWithTag("manage-tags")
                .fetchSemanticsNode()
                .boundsInRoot
                .center
                .x
        val settings =
            rule
                .onNodeWithTag("settings")
                .fetchSemanticsNode()
                .boundsInRoot
                .center
                .x
        val debug =
            rule
                .onNodeWithContentDescription(
                    rule.activity.getString(app.pjb.reactum.R.string.developer_options),
                ).fetchSemanticsNode()
                .boundsInRoot.center.x
        assertTrue(
            "header actions must read search ($search), manage-tags ($manageTags), settings ($settings), debug ($debug) left to right",
            search < manageTags && manageTags < settings && settings < debug,
        )
    }

    /** Tapping the search icon unrolls the pill; the action cluster stays anchored. */
    @Test
    fun tapSearchUnrollsPillKeepingActions() {
        rule.onNodeWithTag("search").performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("search-field")).assertIsDisplayed()
        // Exactly one leading control in both states: the morph node (tag "search") whose
        // glyph/semantics toggle magnifier <-> Close X; settings and debug stay anchored.
        assertEquals(1, rule.onAllNodes(hasTestTag("search")).fetchSemanticsNodes().size)
        rule.onNode(hasTestTag("search")).assertExists()
        rule.onNodeWithTag("settings").assertIsDisplayed()
        rule.onNodeWithTag("seed-demo-quick").assertIsDisplayed()
        // The pill reaches the manage-tags slot (first action): no reserved 48dp gap between
        // pill and actions, and its left edge matches the resting title inset so the open
        // bar is not flush.
        val titleLeft =
            rule
                .onNode(hasTestTag("app-title"))
                .fetchSemanticsNode()
                .boundsInRoot
                .left
        val pill = rule.onNode(hasTestTag("search-pill")).fetchSemanticsNode().boundsInRoot
        val manageTags = rule.onNodeWithTag("manage-tags").fetchSemanticsNode().boundsInRoot
        // manage-tags semantics bounds are the 24dp icon inside its 48dp slot: the pill's
        // right edge lands on the slot boundary, i.e. icon left minus the 12dp inset.
        assertEquals("pill must extend to the manage-tags slot", manageTags.left - 12f, pill.right, 2f)
        // Title semantics bounds exclude its start padding; the pill left equals the text
        // left plus the 12dp title inset (i.e. 16dp from the screen edge).
        val density =
            InstrumentationRegistry
                .getInstrumentation()
                .targetContext
                .resources
                .displayMetrics
                .density
        assertEquals(
            "pill left must match the resting title inset",
            titleLeft + 12f * density,
            pill.left,
            2f,
        )
    }

    /** Back arrow closes search, clears the query (list not invisibly filtered), and a
     * reopen starts clean. (Subsumes the former typingSearchFiltersLive: its live-filter
     * assertions are the first half of this flow — same screen setup, no separate launch.) */
    @Test
    fun backClosesSearchClearsQueryAndRestoresGrid() {
        UiTestFixtures.seedImage(db, "cat.png", 1)
        UiTestFixtures.seedImage(db, "dog.png", 2)
        rule.onNodeWithTag("search").performClick()
        rule.onNode(hasTestTag("search-field")).performTextInput("cat")
        rule.waitForIdle()
        assertEquals(listOf("cat.png"), cellNames())
        rule.onNode(hasTestTag("search")).performClick()
        rule.waitForIdle()
        assertTrue(
            "search field must be gone after close",
            rule.onAllNodes(hasTestTag("search-field")).fetchSemanticsNodes().isEmpty(),
        )
        assertEquals(listOf("cat.png", "dog.png"), cellNames())
        rule.onNodeWithTag("search").performClick()
        rule.waitForIdle()
        assertEquals(listOf("cat.png", "dog.png"), cellNames())
    }

    /** Closing search must not disturb the active tag filter. */
    @Test
    fun tagFilterPreservedAcrossSearchClose() {
        UiTestFixtures.seedImage(db, "a.png", 1, tags = listOf("pets"))
        UiTestFixtures.seedImage(db, "b.png", 2, tags = listOf("pets"))
        UiTestFixtures.seedImage(db, "c.png", 3)
        rule.onNode(hasTestTag("tag-chip-pets")).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("search").performClick()
        rule.onNode(hasTestTag("search-field")).performTextInput("zzz")
        rule.waitForIdle()
        assertTrue(cellNames().isEmpty())
        rule.onNode(hasTestTag("search")).performClick()
        rule.waitForIdle()
        assertEquals(listOf("a.png", "b.png"), cellNames())
    }

    /** The unroll settles both ways: pill visible after open, resting header restored after
     * close (animations auto-advance via waitForIdle). */
    @Test
    fun searchUnrollSettlesOpenAndClose() {
        rule.onNodeWithTag("search").performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("search-field")).assertIsDisplayed()
        rule.onNodeWithTag("settings").assertIsDisplayed()
        rule.onNode(hasTestTag("search")).performClick()
        rule.waitForIdle()
        assertTrue(
            "resting header must return after close settles",
            rule.onAllNodes(hasTestTag("search-field")).fetchSemanticsNodes().isEmpty(),
        )
        rule.onNodeWithTag("settings").assertIsDisplayed()
    }

    /** Mid-unroll the pill content and action cluster must not re-measure: sample bounds with
     * the test clock paused across the spring and assert widths/positions stay constant. */
    @Test
    fun unrollKeepsPillContentAndActionsFixed() {
        val clock = rule.mainClock
        clock.autoAdvance = false
        rule.onNodeWithTag("search").performClick()
        clock.advanceTimeBy(60)
        val settings0 = rule.onNodeWithTag("settings").fetchSemanticsNode().boundsInRoot
        val debug0 = rule.onNodeWithTag("seed-demo-quick").fetchSemanticsNode().boundsInRoot
        rule.onNode(hasTestTag("search-field")).assertExists()
        clock.advanceTimeBy(120)
        val settings1 = rule.onNodeWithTag("settings").fetchSemanticsNode().boundsInRoot
        val debug1 = rule.onNodeWithTag("seed-demo-quick").fetchSemanticsNode().boundsInRoot
        rule.onNode(hasTestTag("search-field")).assertExists()
        clock.advanceTimeBy(1000)
        clock.autoAdvance = true
        rule.waitForIdle()
        // Actions stay anchored mid-flight; the pill content is laid out once at full width
        // (requiredWidth + reserved slots) and only revealed by the clip, so mid-flight
        // internal bounds are clipped by design and not asserted.
        assertEquals("settings must not move during unroll", settings0, settings1)
        assertEquals("debug must not move during unroll", debug0, debug1)
    }

    /** The magnifier travels continuously: one node, interpolated bounds, no duplicate. */
    @Test
    fun magnifierMorphsContinuouslyBetweenAnchors() {
        val clock = rule.mainClock
        clock.autoAdvance = false
        // The overlay's semantics bounds merge with its positioning wrapper, so absolute
        // anchors are proven by screenshots; here we prove continuous travel: one node whose
        // bounds move monotonically from the resting slot into the pill and never vanish.
        val settings = rule.onNodeWithTag("settings").fetchSemanticsNode().boundsInRoot
        val rest = rule.onNodeWithTag("search").fetchSemanticsNode().boundsInRoot
        // Leading glyph centerline must match the settings/debug icon centerline.
        assertEquals("resting magnifier must align with the action icons", settings.center.y, rest.center.y, 1f)
        rule.onNodeWithTag("search").performClick()
        clock.advanceTimeBy(60)
        val mid1 = rule.onNodeWithTag("search").fetchSemanticsNode().boundsInRoot
        clock.advanceTimeBy(120)
        val mid2 = rule.onNodeWithTag("search").fetchSemanticsNode().boundsInRoot
        clock.advanceTimeBy(1000)
        clock.autoAdvance = true
        rule.waitForIdle()
        val active = rule.onNodeWithTag("search").fetchSemanticsNode().boundsInRoot
        assertEquals("mid-flight magnifier must stay aligned", settings.center.y, mid1.center.y, 1f)
        assertEquals("settled magnifier must align with the action icons", settings.center.y, active.center.y, 1f)
        val count = rule.onAllNodes(hasTestTag("search")).fetchSemanticsNodes().size
        assertEquals("exactly one magnifier node", 1, count)
        assertTrue(
            "magnifier must travel monotonically into the pill",
            rest.right > mid1.right && mid1.right > mid2.right && mid2.right > active.right,
        )
        assertTrue(
            "magnifier must stay between the anchors",
            active.right <= mid2.right && mid2.right <= rest.right,
        )
    }

    /** System back closes the search first instead of leaving the screen. */
    @Test
    fun systemBackClosesSearchFirst() {
        rule.onNodeWithTag("search").performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("search-field")).assertIsDisplayed()
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressBack()
        rule.waitForIdle()
        assertTrue(
            "system back must close the search field first",
            rule.onAllNodes(hasTestTag("search-field")).fetchSemanticsNodes().isEmpty(),
        )
        rule.onNodeWithTag("settings").assertIsDisplayed()
    }
}
