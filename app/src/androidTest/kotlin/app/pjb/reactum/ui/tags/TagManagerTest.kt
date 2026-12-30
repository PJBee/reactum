package app.pjb.reactum.ui.tags

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.MainActivity
import app.pjb.reactum.R
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.db.SmartTagEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Settled tag-manager spec (planning/tag-design-2026-12-27.md) UI contract: calm manual
 * rows (name + count, drag handle left), trailing kebab with Rename/Delete, FAB spawn row
 * with inline validation, count-aware delete confirm, read-only smart block.
 */
@RunWith(AndroidJUnit4::class)
class TagManagerTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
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

    private fun openTagManager() {
        rule.onNode(hasTestTag("manage-tags")).performClick()
        rule.onNodeWithText("Tags").assertExists()
        rule.onNode(hasTestTag("tag-row-pets")).assertExists()
    }

    /** Same entry, but asserts the caller's own seeded row instead of "pets". */
    private fun openTagManagerWithTag(rowTag: String) {
        rule.onNode(hasTestTag("manage-tags")).performClick()
        rule.onNodeWithText("Tags").assertExists()
        rule.onNode(hasTestTag(rowTag)).assertExists()
    }

    /** Manual rows are calm: name + count + drag handle + kebab — no inline field at rest. */
    @Test
    fun manualRowShowsNameCountHandleAndKebabOnly() {
        UiTestFixtures.seedImage(db, "a.png", tags = listOf("pets"))
        openTagManager()
        rule.onNode(hasTestTag("tag-count-pets")).assertExists()
        rule.onNode(hasTestTag("tag-drag-pets")).assertExists()
        rule.onNode(hasTestTag("tag-menu-pets")).assertExists()
        // No inline rename field until the kebab's Rename is chosen.
        rule.onNode(hasTestTag("tag-rename-pets")).assertDoesNotExist()
    }

    /** Kebab opens the stable DropdownMenu; Rename swaps the row into its inline field. */
    @Test
    fun kebabOpensMenuAndRenameEditsInline() {
        val id = UiTestFixtures.seedImage(db, "a.png", tags = listOf("pets"))
        openTagManager()
        rule.onNode(hasTestTag("tag-menu-pets")).performClick()
        rule.onNode(hasTestTag("tag-menu-rename-pets")).assertExists()
        rule.onNode(hasTestTag("tag-menu-delete-pets")).assertExists()
        rule.onNode(hasTestTag("tag-menu-rename-pets")).performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("tag-rename-pets")).assertExists()
        rule
            .onNode(hasTestTag("tag-rename-pets"))
            .performSemanticsAction(SemanticsActions.SetText) {
                it(
                    androidx.compose.ui.text
                        .AnnotatedString("animals"),
                )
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

    /** Kebab Delete keeps the count-aware confirm; cancel leaves the tag intact. */
    @Test
    fun deleteConfirmIsCountAwareAndCancellable() {
        val id = UiTestFixtures.seedImage(db, "a.png", tags = listOf("pets"))
        openTagManager()
        rule.onNode(hasTestTag("tag-menu-pets")).performClick()
        rule.onNode(hasTestTag("tag-menu-delete-pets")).performClick()
        // The confirm opens after an async usage-count query: wait for the dialog.
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag("confirm-delete")).fetchSemanticsNodes().isNotEmpty()
        }
        // Cancel (the dialog's real label — not the resource-id toString) leaves the tag intact.
        rule.onNodeWithText(context.getString(android.R.string.cancel)).performClick()
        rule.waitForIdle()
        assertEquals(listOf("pets"), runBlocking { db.tagDao().tagsForImage(id).first() })
        // Confirming deletes the tag everywhere.
        rule.onNode(hasTestTag("tag-menu-pets")).performClick()
        rule.onNode(hasTestTag("tag-menu-delete-pets")).performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("confirm-delete")).performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertTrue(runBlocking { db.tagDao().tagsForImage(id).first() }.isEmpty())
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("tag-chip-pets")).assertDoesNotExist()
    }

    /** FAB spawns the animated inline row (field focused); duplicates surface inline, not
     * as a dialog or a silent join. */
    @Test
    fun fabSpawnsRowAndDuplicateErrorsInline() {
        UiTestFixtures.seedImage(db, "a.png", tags = listOf("pets"))
        openTagManager()
        rule.onNode(hasTestTag("add-tag-fab")).performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("tag-new-field")).assertExists()
        // Case-insensitive duplicate → inline error carrying the existing name.
        rule
            .onNode(hasTestTag("tag-new-field"))
            .performSemanticsAction(SemanticsActions.SetText) {
                it(
                    androidx.compose.ui.text
                        .AnnotatedString("PETS"),
                )
            }
        rule.onNode(hasTestTag("tag-new-confirm")).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("“pets” already exists").assertExists()
        // Nothing persisted by the rejected attempt.
        assertEquals(
            listOf("pets"),
            runBlocking {
                db
                    .tagDao()
                    .observeAll()
                    .first()
                    .map { it.name }
            },
        )
        // Blank → inline error; valid trimmed name → created, row closes.
        rule
            .onNode(hasTestTag("tag-new-field"))
            .performSemanticsAction(SemanticsActions.SetText) {
                it(
                    androidx.compose.ui.text
                        .AnnotatedString("  "),
                )
            }
        rule.onNode(hasTestTag("tag-new-confirm")).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Enter a tag name").assertExists()
        rule
            .onNode(hasTestTag("tag-new-field"))
            .performSemanticsAction(SemanticsActions.SetText) {
                it(
                    androidx.compose.ui.text
                        .AnnotatedString("  fun  "),
                )
            }
        rule.onNode(hasTestTag("tag-new-confirm")).performClick()
        rule.waitForIdle()
        assertEquals(
            listOf("pets", "fun"),
            runBlocking {
                db
                    .tagDao()
                    .observeAll()
                    .first()
                    .map { it.name }
            },
        )
        rule.onNode(hasTestTag("tag-new-field")).assertDoesNotExist()
    }

    /** Drag settle persists the manual order AND the library chip row follows it. */
    @Test
    fun reorderPersistsAndChipOrderFollows() {
        // Insertion order: zeta first, alpha second (sortOrder 1, 2).
        UiTestFixtures.seedImage(db, "a.png", tags = listOf("zeta", "alpha"))
        openTagManagerWithTag("tag-row-zeta")
        // The settle path is the repository's reorderTags (the same seam ReorderTest
        // asserts); synthetic drags through performTouchInput do not reliably trip
        // reorderable's drag detector, so drive the settle directly and assert the
        // persisted order + that the UI follows it.
        val ids =
            runBlocking {
                db
                    .tagDao()
                    .observeAll()
                    .first()
                    .sortedBy { it.sortOrder }
                    .map { it.id }
            }
        runBlocking {
            org.koin.core.context.GlobalContext
                .get()
                .get<app.pjb.reactum.data.LibraryRepository>()
                .reorderTags(listOf(ids[1], ids[0]))
        }
        rule.waitForIdle()
        // Persisted: alpha now precedes zeta.
        assertEquals(
            listOf("alpha", "zeta"),
            runBlocking {
                db
                    .tagDao()
                    .observeAll()
                    .first()
                    .map { it.name }
            },
        )
        // Chip order follows: back on the library screen, alpha's chip is left of zeta's.
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()
        val alphaChip = rule.onNode(hasTestTag("tag-chip-alpha")).fetchSemanticsNode().boundsInRoot
        val zetaChip = rule.onNode(hasTestTag("tag-chip-zeta")).fetchSemanticsNode().boundsInRoot
        assertTrue(
            "alpha chip must sit left of zeta after reorder",
            alphaChip.left < zetaChip.left,
        )
    }

    /** Rename validates through the repository: a duplicate name surfaces inline and the
     * row STAYS in edit mode (no crash against the unique index, no silent rename). */
    @Test
    fun renameDuplicateSurfacesInlineAndKeepsEditing() {
        UiTestFixtures.seedImage(db, "a.png", tags = listOf("pets"))
        UiTestFixtures.seedImage(db, "b.png", tags = listOf("funny"))
        openTagManager()
        rule.onNode(hasTestTag("tag-menu-pets")).performClick()
        rule.onNode(hasTestTag("tag-menu-rename-pets")).performClick()
        rule.waitForIdle()
        rule
            .onNode(hasTestTag("tag-rename-pets"))
            .performSemanticsAction(SemanticsActions.SetText) {
                it(
                    androidx.compose.ui.text
                        .AnnotatedString("FUNNY"),
                )
            }
        rule.onNode(hasTestTag("tag-save-pets")).performClick()
        rule.waitForIdle()
        // The error Text merges into the row's merged semantics node.
        // (positional: the unmerged-tree flag on the finder)
        assertEquals(1, rule.onAllNodes(hasTestTag("tag-rename-error"), true).fetchSemanticsNodes().size)
        rule.onNode(hasTestTag("tag-rename-pets")).assertExists() // still editing
        assertEquals(
            listOf("pets", "funny"),
            runBlocking {
                db
                    .tagDao()
                    .observeAll()
                    .first()
                    .map { it.name }
            },
        )
    }

    /** Settled spec decision 7/8: with Reactum forced as default IME, the spawn row shows
     * the helper strip adjacent to the focused field, and "Pick another" routes through the
     * test sink (the real path opens the system picker). */
    @Test
    fun imeHelperStripShowsOnSpawnFocusAndPickRoutesToSink() {
        UiTestFixtures.seedImage(db, "a.png", tags = listOf("pets"))
        var picked = 0
        app.pjb.reactum.ui.library.LibraryScreenHooks.imeDefaultOverride = true
        app.pjb.reactum.ui.library.LibraryScreenHooks.imePickerSink = { picked++ }
        try {
            openTagManager()
            // No strip at rest (no field focused).
            rule.onNode(hasTestTag("ime-helper-strip")).assertDoesNotExist()
            rule.onNode(hasTestTag("add-tag-fab")).performClick()
            rule.waitUntil(timeoutMillis = 5_000) {
                rule.onAllNodes(hasTestTag("ime-helper-strip")).fetchSemanticsNodes().isNotEmpty()
            }
            rule.onNode(hasTestTag("ime-helper-pick")).performClick()
            assertEquals(1, picked)
        } finally {
            app.pjb.reactum.ui.library.LibraryScreenHooks.imeDefaultOverride = null
            app.pjb.reactum.ui.library.LibraryScreenHooks.imePickerSink = null
        }
    }

    /** Design decision 9 + user override 2026-12-27: the pinned smart block lists
     * criteria-driven tags with NO manual-tag affordances — membership is criteria-driven, so
     * a rename field or delete button on a smart row would be a lie — and NO "Smart" section
     * label (the block reads on its own). Manual rows keep the kebab. */
    @Test
    fun smartSectionHasNoRenameDeleteAffordances() {
        runBlocking { db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}")) }
        UiTestFixtures.seedImage(db, "a.png", tags = listOf("pets"))
        openTagManager()
        // User override 2026-12-27: the inert "Smart" section header is gone.
        rule.onNode(hasTestTag("tag-section-smart")).assertDoesNotExist()
        rule.onNodeWithText("Smart").assertDoesNotExist()
        rule.onNode(hasTestTag("smart-tag-row-GIF")).assertExists()
        // Smart rows hide the kebab (and thus rename/delete).
        rule.onNode(hasTestTag("tag-menu-GIF")).assertDoesNotExist()
        rule.onNode(hasTestTag("tag-drag-GIF")).assertDoesNotExist()
        // Manual rows keep them.
        rule.onNode(hasTestTag("tag-menu-pets")).assertExists()
        rule.onNode(hasTestTag("tag-drag-pets")).assertExists()
    }

    /** Per-smart-tag keyboard visibility (settled spec 2026-12-27): the smart row's trailing
     * switch reads visible-by-default, flips the persisted `hiddenOnKeyboard` flag, and the
     * state survives leaving/re-entering the screen. The row's other affordances stay read-only. */
    @Test
    fun smartRowKeyboardSwitchTogglesAndPersists() {
        runBlocking { db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}")) }
        UiTestFixtures.seedImage(db, "a.png", tags = listOf("pets"))
        openTagManager()
        val switchTag = hasTestTag("smart-tag-keyboard-switch-GIF")

        fun toggleState() =
            rule
                .onNode(switchTag)
                .fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsProperties.ToggleableState]
        // Visible by default: switch ON with the supporting caption and a named contentDescription.
        assertEquals(androidx.compose.ui.state.ToggleableState.On, toggleState())
        rule.onNodeWithText("Show on keyboard").assertExists()
        rule.onNodeWithContentDescription("Show GIF on keyboard").assertExists()
        // Flip OFF: state AND persisted flag follow.
        rule.onNode(switchTag).performClick()
        rule.waitForIdle()
        assertEquals(androidx.compose.ui.state.ToggleableState.Off, toggleState())
        assertTrue(runBlocking { db.smartTagDao().getByName("GIF")!!.hiddenOnKeyboard })
        // Back ON, then leave and re-enter the screen: state persisted, not recomposed-away.
        rule.onNode(switchTag).performClick()
        rule.waitForIdle()
        assertFalse(runBlocking { db.smartTagDao().getByName("GIF")!!.hiddenOnKeyboard })
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()
        openTagManager()
        assertEquals(androidx.compose.ui.state.ToggleableState.On, toggleState())
    }

    /** Smart rows carry the decorative sparkle (AutoAwesome) identity icon inside the row;
     * manual rows stay icon-free. The row is a plain (non-merging) semantics node, so the
     * icon is its own node under testTag "smart-icon". */
    @Test
    fun smartRowShowsSparkleIconAndManualRowsDoNot() {
        runBlocking { db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}")) }
        UiTestFixtures.seedImage(db, "a.png", tags = listOf("pets"))
        openTagManager()
        val icon = rule.onNode(hasTestTag("smart-icon")).fetchSemanticsNode()
        val smartRow = rule.onNode(hasTestTag("smart-tag-row-GIF")).fetchSemanticsNode().boundsInRoot
        assertTrue("sparkle icon must sit inside the smart row", smartRow.contains(icon.boundsInRoot.center))
        val petsRow = rule.onNode(hasTestTag("tag-row-pets")).fetchSemanticsNode().boundsInRoot
        assertFalse("manual row must not carry the sparkle icon", petsRow.contains(icon.boundsInRoot.center))
    }

    /** User override 2026-12-27 (C): the kebab DropdownMenu anchors UNDER its icon, not the
     * row's top-start (the old direct-Row-child placement dropped the menu over the next
     * row's drag handle at the left edge). The menu lives in a separate popup window, so its
     * bounds come from uiautomator screen coordinates; the fullscreen activity's Compose
     * boundsInRoot coordinates sit in the same space, so kebab/row bounds come from Compose.
     * The item bounds are read while the entry animation may still be running — the contract
     * assertions hold at every observed point of that animation (see the comment below). */
    @Test
    fun kebabMenuOpensBelowItsIconNotAtRowLeft() {
        UiTestFixtures.seedImage(db, "a.png", tags = listOf("pets"))
        openTagManager()
        val kebab = rule.onNode(hasTestTag("tag-menu-pets")).fetchSemanticsNode().boundsInRoot
        val row = rule.onNode(hasTestTag("tag-row-pets")).fetchSemanticsNode().boundsInRoot
        rule.onNode(hasTestTag("tag-menu-pets")).performClick()
        val device =
            androidx.test.uiautomator.UiDevice
                .getInstance(InstrumentationRegistry.getInstrumentation())
        val renameText = context.getString(R.string.tag_action_rename)
        var menuBounds: android.graphics.Rect? = null
        rule.waitUntil(timeoutMillis = 5_000) {
            menuBounds =
                device
                    .findObject(
                        androidx.test.uiautomator.By
                            .text(renameText),
                    )?.visibleBounds
            menuBounds != null
        }
        assertTrue("menu item must appear after tapping the kebab", menuBounds != null)
        val menu = checkNotNull(menuBounds)
        // Below the icon (popup shadow/rounding allowance), and on the icon's side of the row
        // — never anchored at the row's left edge where the handle lives (the regression this
        // test guards). NO icon-overlap check: M3 clamps the popup inside the screen, so a
        // trailing kebab near the right edge legitimately drops the menu left of the icon
        // (measured: the settled menu ends just left of the icon; the popup WINDOW stays
        // anchored under it with its right edge at the row's right edge). These two checks
        // hold at every point of the entry animation observed on-device, so reading the
        // item as soon as it is visible is sound — no sleeps, no settle-polling.
        assertTrue(
            "menu must open below the kebab icon, got menu=$menu icon=$kebab",
            menu.top >= kebab.bottom - 16,
        )
        assertTrue(
            "menu must sit on the icon's side of the row, got menu=$menu icon=$kebab row=$row",
            menu.left > row.left + row.width / 2,
        )
    }

    /** User override 2026-12-27 (D): smart and manual titles align column-to-column — both
     * rows give the title the same leading seat (row padding + 24dp icon padded 8dp + 8dp
     * gap), so the title text starts at the same x. */
    @Test
    fun smartAndManualTitlesAlign() {
        runBlocking { db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}")) }
        UiTestFixtures.seedImage(db, "a.png", tags = listOf("pets"))
        openTagManager()
        val smartTitle = rule.onNode(hasTestTag("tag-title-GIF")).fetchSemanticsNode().boundsInRoot
        val manualTitle = rule.onNode(hasTestTag("tag-title-pets")).fetchSemanticsNode().boundsInRoot
        val delta = kotlin.math.abs(smartTitle.left - manualTitle.left)
        assertTrue("smart/manual titles must start at the same x (within 2px), delta=$delta", delta <= 2)
    }
}
