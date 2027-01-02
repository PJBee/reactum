package app.pjb.reactum.ui.settings

import android.net.Uri
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.pjb.reactum.BuildConfig
import app.pjb.reactum.MainActivity
import app.pjb.reactum.R
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.data.prefs.ShareInMode
import app.pjb.reactum.data.prefs.ThemeMode
import app.pjb.reactum.data.seed.DebugSeeder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private lateinit var settingsRepository: SettingsRepository
    private lateinit var libraryRepository: LibraryRepository

    @Before
    fun setUp() {
        UiTestFixtures.ensureReady()
        // Settings tests use the APP's real DataStore + Koin graph (persistence is the contract).
        UiTestFixtures.restoreAppKoin()
        val koin =
            org.koin.core.context.GlobalContext
                .get()
        settingsRepository = koin.get()
        libraryRepository = koin.get()
        // The switch is OFF by default: start from a clean library state. (Wallpaper
        // colors likewise reset: an interrupted earlier run can leave it ON.)
        // Preview drawer state resets too: a prior class can leave it expanded (the sheet
        // is hosted on this screen now).
        runBlocking {
            settingsRepository.setSeededImages(false)
            settingsRepository.setWallpaperColors(false)
            settingsRepository.setPreviewExpanded(false)
            DebugSeeder.remove(UiTestFixtures.context, libraryRepository)
        }
        rule.activityRule.scenario.recreate()
    }

    @After
    fun tearDown() {
        UiTestFixtures.resetHooks()
        // Self-hygiene: never leave demo rows or a stale flag for later classes.
        runBlocking {
            settingsRepository.setSeededImages(false)
            DebugSeeder.remove(UiTestFixtures.context, libraryRepository)
        }
        UiTestFixtures.restoreAppKoin()
    }

    @Test
    fun seedDemoSwitchSeedsOnToggleAndRemovesOnToggleOff() {
        UiTestFixtures.openSettings(rule)
        rule.onNodeWithText("Seed demo images").assertExists()
        // Fresh store: the switch starts OFF.
        assertEquals(false, pollSeedDemo(false))
        assertEquals(emptySet<String>(), demoNames())
        // Toggle ON → the switch persists ON and the demo images + tags appear.
        tapSeedSwitch()
        rule.waitForIdle()
        assertEquals(true, pollSeedDemo(true))
        rule.waitUntil(timeoutMillis = 5_000) { demoNames().isNotEmpty() }
        assertTrue(demoNames().containsAll(DebugSeeder.displayNames))
        val doge =
            runBlocking {
                libraryRepository
                    .observeLibrary()
                    .first()
                    .first { it.image.name == "Doge" }
            }
        assertEquals(true, doge.tags.containsAll(listOf("Meme", "Classic")))
        // Toggle OFF → the switch persists OFF and exactly the demo rows are removed.
        tapSeedSwitch()
        rule.waitForIdle()
        assertEquals(false, pollSeedDemo(false))
        rule.waitUntil(timeoutMillis = 5_000) { demoNames().isEmpty() }
    }

    @Test
    fun seedDemoStatePersistsAcrossRecreation() {
        UiTestFixtures.openSettings(rule)
        tapSeedSwitch()
        rule.waitForIdle()
        assertEquals(true, pollSeedDemo(true))
        // Recreate: the switch must come back ON from the persisted flag. Nav state
        // survives recreation, so the settings screen (not the library) is restored —
        // no gear to re-open settings through.
        rule.activityRule.scenario.recreate()
        assertEquals(
            ToggleableState.On,
            rule
                .onNode(hasTestTag("seed-demo-switch"))
                .fetchSemanticsNode()
                .config[SemanticsProperties.ToggleableState],
        )
        // Clean up: leave the switch OFF and the demo rows gone for later classes.
        runBlocking { libraryRepository.delete(demoIds()) }
        runBlocking {
            settingsRepository.setSeededImages(false)
            DebugSeeder.remove(UiTestFixtures.context, libraryRepository)
        }
    }

    @Test
    fun themeChangePersistsToDataStore() {
        UiTestFixtures.openSettings(rule)
        rule.onNode(hasTestTag("theme-dark")).performClick()
        rule.waitForIdle()
        assertEquals(ThemeMode.DARK, pollTheme())
        // Connected ToggleButton group reports selection via ToggleableState.
        val toggle =
            rule
                .onNode(hasTestTag("theme-dark"))
                .fetchSemanticsNode()
                .config[SemanticsProperties.ToggleableState]
        assertEquals(ToggleableState.On, toggle)
    }

    /** Brand palette task: the Wallpaper colors switch flips the persisted Material You opt-in. */
    @Test
    fun wallpaperColorsSwitchTogglesAndPersists() {
        UiTestFixtures.openSettings(rule)
        val toggle = rule.onNode(hasTestTag("wallpaper-colors-switch"))
        assertEquals(ToggleableState.Off, toggle.fetchSemanticsNode().config[SemanticsProperties.ToggleableState])
        toggle.performClick()
        rule.waitForIdle()
        assertEquals(true, pollWallpaperColors(true))
        assertEquals(ToggleableState.On, toggle.fetchSemanticsNode().config[SemanticsProperties.ToggleableState])
        toggle.performClick()
        rule.waitForIdle()
        assertEquals(false, pollWallpaperColors(false))
    }

    /** Library backup pair: export + import cells exist side by side (one card). */
    @Test
    fun backupRowsExist() {
        UiTestFixtures.openSettings(rule)
        val export = rule.onNode(hasTestTag("export-library-row"))
        val import = rule.onNode(hasTestTag("import-backup-row"))
        export.assertExists()
        import.assertExists()
        // Paired layout: shared vertical band, no horizontal overlap — side by side.
        val exportBounds = export.fetchSemanticsNode().boundsInRoot
        val importBounds = import.fetchSemanticsNode().boundsInRoot
        assertTrue(exportBounds.center.y >= importBounds.top && exportBounds.center.y <= importBounds.bottom)
        assertTrue(importBounds.center.y >= exportBounds.top && importBounds.center.y <= exportBounds.bottom)
        assertTrue(exportBounds.right <= importBounds.left + 1f)
    }

    @Test
    fun shareModeRoundTrips() {
        UiTestFixtures.openSettings(rule)
        // Indicator lives inside the row's semantics subtree — find it unmerged.
        rule.onNode(hasTestTag("share-indicator"), useUnmergedTree = true).assertExists()
        rule.onNode(hasTestTag("share-row")).performClick()
        rule.waitForIdle()
        // The morphed dialog container shows BOTH modes: tagged option rows + descriptions.
        // Match by tag: the share row's merged subtree also carries the current mode's
        // label, so plain-text matchers are ambiguous while the dialog is open.
        rule.onNode(hasTestTag("share-dialog")).assertExists()
        rule.onNode(hasTestTag("share-quick")).assertExists()
        rule.onNode(hasTestTag("share-review")).assertExists()
        rule
            .onNodeWithText(UiTestFixtures.context.getString(R.string.share_quick_supporting))
            .assertExists()
        rule
            .onNodeWithText(UiTestFixtures.context.getString(R.string.share_review_supporting))
            .assertExists()
        rule.onNode(hasTestTag("share-review")).performClick()
        rule.waitForIdle()
        assertEquals(ShareInMode.REVIEW, pollShare())
        // Select-to-apply-and-close: dialog container and window gone, indicator moved.
        rule.onNode(hasTestTag("share-dialog")).assertDoesNotExist()
        rule.onNode(hasTestTag("share-review")).assertDoesNotExist()
        rule.onNode(hasTestTag("share-indicator"), useUnmergedTree = true).assertExists()
        rule.onNode(hasTestTag("share-row")).performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("share-quick")).performClick()
        rule.waitForIdle()
        assertEquals(ShareInMode.QUICK, pollShare())
    }

    /**
     * Geometric morph evidence: the first frame of the morph rect branch must sit
     * on the row card the dialog grew from (boundsInRoot overlap) — the morph is
     * layout-driven, so the tagged node's bounds track the animation. The clock
     * is frozen and stepped until the morph rect branch appears, so the sample is
     * deterministic regardless of the list layout above the row.
     */
    @Test
    fun shareDialogMorphsFromRowCardBounds() {
        UiTestFixtures.openSettings(rule)
        val cardBounds =
            rule
                .onNode(hasTestTag("share-row"))
                .fetchSemanticsNode()
                .boundsInRoot
        rule.mainClock.autoAdvance = false
        rule.onNode(hasTestTag("share-row")).performClick()
        // The surface first renders as the invisible pre-measurement centered
        // slab; step the frozen clock until the morph rect branch is laid out.
        // The first morph frame is t=0 — exactly the card rect it grew from —
        // so the two rects must intersect there. Time-based sampling is too
        // fragile: the slab→morph gap and the morph travel distance both move
        // with the settings list above the row.
        val dialogNodes = rule.onAllNodes(hasTestTag("share-dialog"))
        var prev: Rect? = null
        var morphBounds: Rect? = null
        var step = 0
        while (morphBounds == null && step < 30) {
            rule.mainClock.advanceTimeBy(10)
            val next = dialogNodes.fetchSemanticsNodes().firstOrNull()?.boundsInRoot
            if (next == null) {
                // Not composed yet (the frozen clock runs no frames on its own).
                step++
                continue
            }
            val p = prev
            if (p != null && next != p) {
                // First frame whose rect moved off the baseline: the morph rect
                // branch just laid out (t≈0, still on the card).
                morphBounds = next
            } else {
                prev = next
            }
            step++
        }
        val firstMorph = checkNotNull(morphBounds) { "morph rect branch never laid out" }
        rule.mainClock.autoAdvance = true
        assertTrue(
            "first morph frame $firstMorph must sit on the card it grew from $cardBounds",
            firstMorph.overlaps(cardBounds),
        )
        // Settle, then dismiss through a selection to leave a clean store.
        rule.waitForIdle()
        rule.onNode(hasTestTag("share-review")).performClick()
        rule.waitForIdle()
        assertEquals(ShareInMode.REVIEW, pollShare())
    }

    /** Feature A: the grid-columns row selects an option and persists it to DataStore. */
    @Test
    fun gridColumnsRowSelectsAndPersists() {
        UiTestFixtures.openSettings(rule)
        // Grid columns live in the Appearance section (2026-12-27 reorder); the
        // connected group must be visible without scrolling for the clicks below.
        rule.onNodeWithText("Appearance").assertExists()
        // Full option set visible (guide §1: connected ToggleButton group, 2–5 columns).
        listOf(2, 3, 4, 5).forEach { columns ->
            rule.onNode(hasTestTag("grid-columns-$columns")).assertExists()
        }
        rule.onNode(hasTestTag("grid-columns-3")).performClick()
        rule.waitForIdle()
        assertEquals(3, pollGridColumns(3))
        // Connected ToggleButton group reports selection via ToggleableState.
        val toggle =
            rule
                .onNode(hasTestTag("grid-columns-3"))
                .fetchSemanticsNode()
                .config[SemanticsProperties.ToggleableState]
        assertEquals(ToggleableState.On, toggle)
        // Restore the default so later classes see a clean store.
        rule.onNode(hasTestTag("grid-columns-3")).performClick()
        rule.waitForIdle()
        assertEquals(3, pollGridColumns(3))
    }

    /** Rows control (TODO item 1): connected 1/2 group in the Keyboard section; selecting
     *  2 persists and reports radio/toggle selection; restoring 1 keeps the store clean. */
    @Test
    fun rowsToggleSelectsAndPersists() {
        UiTestFixtures.openSettings(rule)
        rule.onNodeWithText("Keyboard").assertExists()
        val toggles = rule.onAllNodesWithTag("keyboard-rows-toggle")
        assertEquals(2, toggles.fetchSemanticsNodes().size)
        toggles[1].performClick()
        rule.waitForIdle()
        assertEquals(2, pollKeyboardRows(2))
        assertEquals(
            ToggleableState.On,
            toggles[1].fetchSemanticsNode().config[SemanticsProperties.ToggleableState],
        )
        toggles[0].performClick()
        rule.waitForIdle()
        assertEquals(1, pollKeyboardRows(1))
    }

    /**
     * The Rows connected group must split its buttons by ButtonGroupDefaults.
     * ConnectedSpaceBetween (2dp hairline seam) like the Theme/Grid groups —
     * an oversized gap (the old 8dp) breaks the connected-pill silhouette
     * (owner bug report 2027-01-02).
     */
    @Test
    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    fun rowsConnectedGroupUsesConnectedSpaceBetween() {
        UiTestFixtures.openSettings(rule)
        val toggles = rule.onAllNodesWithTag("keyboard-rows-toggle")
        toggles[0].performScrollTo()
        rule.waitForIdle()
        val first = toggles[0].fetchSemanticsNode().boundsInRoot
        val second = toggles[1].fetchSemanticsNode().boundsInRoot
        val density = UiTestFixtures.context.resources.displayMetrics.density
        // The buttons fill their 48dp touch slots (widthIn), so the node gap
        // IS the seam: ConnectedSpaceBetween (2dp) in px, ±1px slack for
        // layout rounding (same tolerance as backupRowsExist). The old 8dp
        // gap (24px @ density 3) fails this.
        val expectedPx = ButtonGroupDefaults.ConnectedSpaceBetween.value * density
        val gapPx = second.left - first.right
        assertTrue(
            "Rows group seam must be the connected default " +
                "(expected ~$expectedPx px, was $gapPx px)",
            gapPx <= expectedPx + 1f && gapPx >= expectedPx - 1f,
        )
    }

    @Test
    fun aboutFooterGithubLinkOpensRepo() {
        var data: Uri? = null
        SettingsScreenHooks.intentSink = { data = it.data }
        UiTestFixtures.openSettings(rule)
        // Centered page footer at the bottom: GitHub link over version, no section
        // header or app-name row (the old About card is gone).
        rule.onNodeWithText("PJBee/Reactum").assertExists()
        rule
            .onNodeWithText(
                UiTestFixtures.context.getString(R.string.about_version, BuildConfig.VERSION_NAME),
            ).assertExists()
        rule.onNode(hasTestTag("about-version")).assertExists()
        // The link sits at the bottom of the scrollable column; performClick injects a
        // touch at the node's layout position, which no-ops when the node reports no
        // laid-out bounds. Invoke the registered click action instead (same pattern as
        // the bulk-delete confirm): the intent contract is what this test pins.
        rule
            .onNode(hasTestTag("about-github"))
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("https://github.com/PJBee/reactum", data?.toString())
    }

    /**
     * Scrolls the seed switch into view, then taps through the registered click action
     * instead of an injected touch: the seed toggle raises a bottom snackbar, and a
     * just-toggled row can sit under the snackbar band, where the injected tap is
     * swallowed (verified 2026-12-27 when the Keyboard section sat above Developer and
     * pushed the switch to the bottom — and again on the re-order back above it). The
     * semantics action is deterministic; the production layout stays clean.
     */
    private fun tapSeedSwitch() {
        rule
            .onNode(hasTestTag("seed-demo-switch"))
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
    }

    /** Polls the persisted wallpaper-colors flag until it reaches [expected] (DataStore write is async). */
    private fun pollWallpaperColors(expected: Boolean): Boolean {
        repeat(50) {
            val value = runBlocking { settingsRepository.settings.first().wallpaperColors }
            if (value == expected) return value
            rule.waitForIdle()
            Thread.sleep(100)
        }
        return runBlocking { settingsRepository.settings.first().wallpaperColors }
    }

    private fun pollTheme(): ThemeMode {
        repeat(50) {
            val value = runBlocking { settingsRepository.settings.first().theme }
            if (value == ThemeMode.DARK) return value
            rule.waitForIdle()
            Thread.sleep(100)
        }
        return runBlocking { settingsRepository.settings.first().theme }
    }

    private fun pollKeyboardRows(expected: Int): Int {
        repeat(50) {
            val value = runBlocking { settingsRepository.settings.first().keyboardRows }
            if (value == expected) return value
            rule.waitForIdle()
            Thread.sleep(100)
        }
        return runBlocking { settingsRepository.settings.first().keyboardRows }
    }

    private fun pollGridColumns(expected: Int): Int {
        repeat(50) {
            val value = runBlocking { settingsRepository.settings.first().gridColumns }
            if (value == expected) return value
            rule.waitForIdle()
            Thread.sleep(100)
        }
        return runBlocking { settingsRepository.settings.first().gridColumns }
    }

    private fun pollShare(): ShareInMode {
        repeat(50) {
            val value = runBlocking { settingsRepository.settings.first().shareInMode }
            if (value == ShareInMode.REVIEW) return value
            rule.waitForIdle()
            Thread.sleep(100)
        }
        return runBlocking { settingsRepository.settings.first().shareInMode }
    }

    /** Polls the persisted seed-demo flag until it reaches [expected] (DataStore write is async). */
    private fun pollSeedDemo(expected: Boolean): Boolean {
        repeat(50) {
            val value = runBlocking { settingsRepository.settings.first().seededImages }
            if (value == expected) return value
            rule.waitForIdle()
            Thread.sleep(100)
        }
        return runBlocking { settingsRepository.settings.first().seededImages }
    }

    /** Current demo-image display names in the library (the seeder's manifest names). */
    private fun demoNames(): Set<String> =
        runBlocking {
            libraryRepository
                .observeLibrary()
                .first()
                .map { it.image.name }
                .filter { it in DebugSeeder.displayNames }
                .toSet()
        }

    /** Row ids of the demo images currently in the library. */
    private fun demoIds(): List<Long> =
        runBlocking {
            libraryRepository
                .observeLibrary()
                .first()
                .filter { it.image.name in DebugSeeder.displayNames }
                .map { it.image.id }
        }
}
