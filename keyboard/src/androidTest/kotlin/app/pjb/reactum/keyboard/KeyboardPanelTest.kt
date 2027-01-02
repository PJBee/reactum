package app.pjb.reactum.keyboard

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.core.ImageMeta
import app.pjb.reactum.keyboardui.FieldState
import app.pjb.reactum.keyboardui.KEYBOARD_HEIGHT_STEP_DEFAULT
import app.pjb.reactum.keyboardui.KEYBOARD_HEIGHT_STEP_MAX
import app.pjb.reactum.keyboardui.KEYBOARD_HEIGHT_STEP_MIN
import app.pjb.reactum.keyboardui.keyboardGridHeightDp
import app.pjb.reactum.keyboardui.keyboardSurfaceHeight
import app.pjb.reactum.keyboardui.keyboardTileSizeCapped
import app.pjb.reactum.keyboardui.openTileLabelFontSizeSp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import app.pjb.reactum.keyboardui.KeyboardPanel as KeyboardSurface

/** Expressive IME surface contracts: chip filtering, grid order, disabled/empty/loading states. */
class KeyboardPanelTest {
    /** Scroll distance (px) far past any content width; the scroll range clamps it to the end. */
    private val scrollPastEndPx = 100_000f

    internal class HostScenarioRule : TestRule {
        var scenario: androidx.test.core.app.ActivityScenario<TestHostActivity>? = null

        override fun apply(
            base: Statement,
            description: Description,
        ): Statement =
            object : Statement() {
                override fun evaluate() {
                    scenario =
                        androidx.test.core.app.ActivityScenario.launch(
                            Intent()
                                .setClassName(
                                    InstrumentationRegistry.getInstrumentation().targetContext.packageName,
                                    TestHostActivity::class.java.name,
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    try {
                        base.evaluate()
                    } finally {
                        scenario?.close()
                        scenario = null
                    }
                }
            }
    }

    @get:Rule
    internal val hostRule = HostScenarioRule()

    @get:Rule
    internal val rule =
        AndroidComposeTestRule<HostScenarioRule, TestHostActivity>(hostRule) { r ->
            var activity: TestHostActivity? = null
            r.scenario!!.onActivity { activity = it }
            checkNotNull(activity)
        }

    private fun meta(
        id: String,
        name: String,
        tags: List<String> = emptyList(),
        smartTags: Set<String> = emptySet(),
    ) = ImageMeta(
        refId = id,
        sourceId = "library",
        name = name,
        mimeType = "image/png",
        tags = tags,
        smartTags = smartTags,
    )

    /** Smart chips (name in the images' smartTags) carry the decorative sparkle (AutoAwesome)
     * identity icon (testTag "smart-icon"; the chip tag lives on the outer node, the icon tag
     * on the merged selectable node — so containment, not a combined matcher, proves
     * placement); manual chips stay icon-free. */
    @Test
    fun smartChipShowsSparkleIconAndManualChipDoesNot() {
        rule.setContent {
            KeyboardPanel(
                images =
                    listOf(
                        meta("1", "a.gif", listOf("GIF"), smartTags = setOf("GIF")),
                        meta("2", "b.png", listOf("pets")),
                    ),
                tags = listOf("GIF", "pets"),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        val icon = rule.onNode(matcher = hasTestTag("smart-icon"), useUnmergedTree = true).fetchSemanticsNode()
        val smartChip = rule.onNode(hasTestTag("smart-tag-chip-GIF")).fetchSemanticsNode().boundsInRoot
        assertTrue("sparkle icon must sit inside the smart chip", smartChip.contains(icon.boundsInRoot.center))
        val manualChip = rule.onNode(hasTestTag("tag-chip-pets")).fetchSemanticsNode().boundsInRoot
        assertFalse("manual chip must not carry the sparkle icon", manualChip.contains(icon.boundsInRoot.center))
    }

    @Test
    fun chipSelectionFiltersAndAllClears() {
        var selected: String? = "sentinel"
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png", listOf("pets")), meta("2", "b.png", listOf("memes"))),
                tags = listOf("pets", "memes"),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = { selected = it },
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        rule.onNode(hasTestTag("tag-chip-pets")).performClick()
        assertEquals("pets", selected)
        rule.onNodeWithText("All").performClick()
        assertEquals(null, selected)
    }

    @Test
    fun gridOrderFollowsListOrderAndTapsFire() {
        val tapped = mutableListOf<String>()
        val images = listOf(meta("1", "a.png"), meta("2", "b.png"), meta("3", "c.png"))
        rule.setContent {
            KeyboardPanel(
                images = images,
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = { tapped += it.name },
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        rule.onNode(hasContentDescription("b.png")).performClick()
        assertEquals(listOf("b.png"), tapped)
    }

    /** The image strip's soft fade shows only where content hides AHEAD (parity with the
     * chip viewport): at rest the end fade shows; at the scroll end it hides — the leading
     * edge never fades (owner report 2026-12-31). */
    @Test
    fun imageRowFadeOnlyAtScrollableEnd() {
        rule.setContent {
            KeyboardPanel(
                images = (1..30).map { meta("$it", "img$it.png") },
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        assertEquals(
            "end fade must show while content hides ahead",
            1,
            rule.onAllNodes(hasTestTag("grid-fade-end")).fetchSemanticsNodes().size,
        )
        rule.onNode(hasTestTag("image-row")).performScrollToIndex(29)
        rule.waitForIdle()
        assertTrue(
            "end fade must hide at the scroll end",
            rule.onAllNodes(hasTestTag("grid-fade-end")).fetchSemanticsNodes().isEmpty(),
        )
    }

    /** A strip that fits its viewport carries no edge fade (nothing hides ahead). */
    @Test
    fun imageRowHasNoFadeWhenItFits() {
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png"), meta("2", "b.png")),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        assertTrue(
            "no end fade when the strip fits",
            rule.onAllNodes(hasTestTag("grid-fade-end")).fetchSemanticsNodes().isEmpty(),
        )
    }

    /** Full-bleed strip (2026-12-31): the viewport spans the physical edge (no panel
     * gutter), the resting inset comes from contentPadding, and the last tile rests
     * inset at scroll end. */
    @Test
    fun imageStripIsFullBleedWithContentPadding() {
        val density =
            InstrumentationRegistry
                .getInstrumentation()
                .targetContext
                .resources
                .displayMetrics
                .density
        val inset = 8f * density
        val many = (1..24).map { meta("$it", "$it.png") }
        rule.setContent {
            KeyboardPanel(
                images = many,
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        val row = rule.onNode(hasTestTag("image-row")).fetchSemanticsNode().boundsInRoot
        // Full-bleed: the strip viewport starts at the physical edge — no panel gutter.
        assertEquals(0f, row.left, 1f)
        val first = rule.onNodeWithContentDescription("1.png").fetchSemanticsNode().boundsInRoot
        assertEquals("first tile rests at the contentPadding inset", inset, first.left, 1f)
        rule.onNode(hasTestTag("image-row")).performScrollToIndex(24)
        val last = rule.onNode(hasTestTag("open-app-tile")).fetchSemanticsNode().boundsInRoot
        assertEquals("last tile rests inset at scroll end", row.right - inset, last.right, 1f)
    }

    /** The chip viewport's fade follows the same trailing-only rule as the image strip
     * (owner report 2026-12-31): at rest-start the end fade shows, at the scroll end it
     * hides, none when the chips fit the viewport. */
    @Test
    fun chipRowFadeOnlyAtScrollableEnd() {
        val tags = (1..30).map { "t$it" }
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png")),
                tags = tags,
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        assertEquals(
            "end fade must show while chips hide ahead",
            1,
            rule.onAllNodes(hasTestTag("tag-fade-end")).fetchSemanticsNodes().size,
        )
        // performScrollToNode only makes the node VISIBLE — for the last chip that can
        // stop one chip-width short of max scroll; push past the end (the scroll range
        // clamps it) so the forward flag clears and the end fade must hide.
        rule
            .onNode(hasTestTag("tag-chip-row"))
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(scrollPastEndPx, 0f) }
        rule.waitForIdle()
        assertTrue(
            "end fade must hide at the scroll end",
            rule.onAllNodes(hasTestTag("tag-fade-end")).fetchSemanticsNodes().isEmpty(),
        )
    }

    /** A chip set that fits its viewport carries no edge fade (nothing hides ahead). */
    @Test
    fun chipRowHasNoFadeWhenItFits() {
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png")),
                tags = listOf("pets", "memes"),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        assertTrue(
            "no end fade when the chips fit",
            rule.onAllNodes(hasTestTag("tag-fade-end")).fetchSemanticsNodes().isEmpty(),
        )
    }

    /** RTL mirrors the fade: the trailing (end) fade rides the LEFT edge — alignment mirrors,
     * and the gradient colors follow the resolved layout direction (Brush.horizontalGradient
     * alone is absolute left-to-right). */
    @Test
    fun chipRowFadeMirrorsInRtl() {
        val tags = (1..30).map { "t$it" }
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KeyboardPanel(
                    images = listOf(meta("1", "a.png")),
                    tags = tags,
                    activeTag = null,
                    gridColumns = 4,
                    fieldState = FieldState.AcceptsImages,
                    loading = false,
                    onTagSelected = {},
                    onImageTap = {},
                    onOpenApp = {},
                    onPreviousKeyboard = {},
                    onShowImePicker = {},
                )
            }
        }
        val row = rule.onNode(hasTestTag("tag-chip-row")).fetchSemanticsNode().boundsInRoot
        val endFade = rule.onNode(hasTestTag("tag-fade-end")).fetchSemanticsNode().boundsInRoot
        assertTrue(
            "RTL end (trailing) fade must sit on the row's left half",
            endFade.center.x < row.center.x,
        )
    }

    @Test
    fun disabledStateShowsMessageAndNoCells() {
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png")),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.Disabled,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        rule.onNode(hasTestTag("disabled-message")).assertExists()
        org.junit.Assert.assertTrue(
            runCatching { rule.onNode(hasContentDescription("a.png")).assertExists() }.isFailure,
        )
    }

    /** The disabled message must sit centered (h+v) in its grid-slot area, not top-left. */
    @Test
    fun disabledMessageIsCenteredInTheGridSlot() {
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png")),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.Disabled,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        val slot = rule.onNode(hasTestTag("disabled-slot")).fetchSemanticsNode().boundsInRoot
        val message = rule.onNode(hasTestTag("disabled-message")).fetchSemanticsNode().boundsInRoot
        assertEquals(
            "disabled message not centered horizontally: slot=$slot message=$message",
            ((slot.left + slot.right) / 2f),
            ((message.left + message.right) / 2f),
            2f,
        )
        assertEquals(
            "disabled message not centered vertically: slot=$slot message=$message",
            ((slot.top + slot.bottom) / 2f),
            ((message.top + message.bottom) / 2f),
            2f,
        )
    }

    @Test
    fun emptyStateShowsMessageAndLabeledOpenApp() {
        var opened = 0
        rule.setContent {
            KeyboardPanel(
                images = emptyList(),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = { opened++ },
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        rule.onNodeWithText("No images yet — add some in the Reactum app").assertExists()
        rule.onNode(hasTestTag("open-app-empty")).performClick()
        assertEquals(1, opened)
    }

    /** "Previous keyboard" action button (TODO item 5): tap switches to the previous IME,
     * long-press opens the system picker — one node carries both actions for TalkBack,
     * labelled "Previous keyboard". */
    @Test
    fun previousKeyboardButtonTapLongPressAndA11y() {
        var taps = 0
        var picks = 0
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png")),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = { taps++ },
                onShowImePicker = { picks++ },
            )
        }
        val button = rule.onNode(hasTestTag("action-previous-keyboard"))
        button.performClick()
        assertEquals(1, taps)
        // Physical long-press opens the picker and must not also fire the tap.
        button.performTouchInput { longClick() }
        assertEquals(1, picks)
        assertEquals("long-press must not also fire the tap", 1, taps)
        // TalkBack path: both actions live on the same node, plus the label.
        val config = button.fetchSemanticsNode().config
        assertTrue(config.contains(SemanticsActions.OnClick))
        assertTrue(config.contains(SemanticsActions.OnLongClick))
        rule.onNodeWithContentDescription("Previous keyboard").assertExists()
    }

    /** TODO item 4: the Open Reactum tile rides the END of the strip (LTR) / mirrors to the
     * start in RTL, taps open the app (never insert), and only renders with >=1 image. */
    @Test
    fun openAppTileEndsStripAndOpensApp() {
        var taps = 0
        var opens = 0
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png"), meta("2", "b.png")),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = { taps++ },
                onOpenApp = { opens++ },
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        val tile = rule.onNode(hasTestTag("open-app-tile")).fetchSemanticsNode().boundsInRoot
        val firstImage = rule.onNode(hasContentDescription("a.png")).fetchSemanticsNode().boundsInRoot
        assertTrue("tile must sit after the images in LTR", tile.center.x > firstImage.center.x)
        rule.onNode(hasTestTag("open-app-tile")).performClick()
        assertEquals(1, opens)
        assertEquals("tapping the tile must not insert", 0, taps)
    }

    /**
     * TODO item 4 (fix 2027-01-02): the Open Reactum tile content scales with the
     * derived tile side. At every Short..Tall step the mark is a square inside the
     * tile, the label sits below it and follows the shared font-size helper (11sp
     * labelSmall floor at Short, larger at Tall); at Tall the mark must fill ≥45% of
     * the tile instead of the old fixed 24dp Icon (~15% of a 161dp tile).
     */
    @Test
    fun openAppTileContentScalesWithKeyboardStep() {
        val configuration =
            InstrumentationRegistry
                .getInstrumentation()
                .targetContext.resources.configuration
        var step by mutableStateOf(KEYBOARD_HEIGHT_STEP_MIN)
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png")),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                keyboardHeightStep = step,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        var shortFont = 0f
        var tallFont = 0f
        var shortRatio = 0f
        var tallRatio = 0f
        for (s in KEYBOARD_HEIGHT_STEP_MIN..KEYBOARD_HEIGHT_STEP_MAX) {
            step = s
            rule.waitForIdle()
            val tile = rule.onNode(hasTestTag("open-app-tile")).fetchSemanticsNode().boundsInRoot
            val mark =
                rule
                    .onNode(hasTestTag("open-app-mark"), useUnmergedTree = true)
                    .fetchSemanticsNode()
                    .boundsInRoot
            // Unmerged tree: the clickable tile merges the Text child into its own node,
            // whose bounds are the whole tile — the label bounds must come from the Text.
            val label = rule.onNodeWithText("Open Reactum", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val tileSize =
                keyboardTileSizeCapped(
                    s,
                    configuration.screenWidthDp.toFloat(),
                    configuration.screenHeightDp.toFloat(),
                )
            // Mark is a square strictly inside the tile; label is below it, inside too.
            assertTrue(
                "mark must stay square at step $s: $mark",
                kotlin.math.abs(mark.width - mark.height) <= 1f,
            )
            assertTrue(
                "mark must start inside the tile at step $s: $mark vs $tile",
                mark.left >= tile.left - 1f && mark.top >= tile.top - 1f,
            )
            assertTrue(
                "mark must end inside the tile at step $s: $mark vs $tile",
                mark.right <= tile.right + 1f && mark.bottom <= tile.bottom + 1f,
            )
            assertTrue("label must sit below the mark at step $s: $mark vs $label", mark.bottom <= label.top + 1f)
            assertTrue(
                "label must sit inside the tile at step $s: $label vs $tile",
                label.left >= tile.left - 1f && label.right <= tile.right + 1f && label.bottom <= tile.bottom + 1f,
            )
            // Label font size follows the shared helper (sp is unscaled by density/fontScale).
            val textLayouts = mutableListOf<TextLayoutResult>()
            rule
                .onNodeWithText(
                    "Open Reactum",
                    useUnmergedTree = true,
                ).performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
                    it(textLayouts)
                }
            org.junit.Assert.assertEquals(
                "label font must follow the shared helper at step $s",
                openTileLabelFontSizeSp(tileSize.value),
                textLayouts
                    .single()
                    .layoutInput.style.fontSize.value,
                0.1f,
            )
            val ratio = mark.width / tile.width
            if (s == KEYBOARD_HEIGHT_STEP_MIN) {
                shortFont = openTileLabelFontSizeSp(tileSize.value)
                shortRatio = ratio
            }
            if (s == KEYBOARD_HEIGHT_STEP_MAX) {
                tallFont = openTileLabelFontSizeSp(tileSize.value)
                tallRatio = ratio
            }
        }
        assertTrue("Tall label must be larger than Short: $shortFont → $tallFont", tallFont > shortFont)
        assertTrue("Tall mark must fill ≥45% of the tile: ${tallRatio * 100}%", tallRatio >= 0.45f)
        assertTrue("mark must grow relative to the tile: Short $shortRatio vs Tall $tallRatio", tallRatio > shortRatio)
    }

    /** RTL: the tile mirrors to the start (left of the images). */
    @Test
    fun openAppTileMirrorsToStartInRtl() {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KeyboardPanel(
                    images = listOf(meta("1", "a.png"), meta("2", "b.png")),
                    tags = emptyList(),
                    activeTag = null,
                    gridColumns = 4,
                    fieldState = FieldState.AcceptsImages,
                    loading = false,
                    onTagSelected = {},
                    onImageTap = {},
                    onOpenApp = {},
                    onPreviousKeyboard = {},
                    onShowImePicker = {},
                )
            }
        }
        val tile = rule.onNode(hasTestTag("open-app-tile")).fetchSemanticsNode().boundsInRoot
        val firstImage = rule.onNode(hasContentDescription("a.png")).fetchSemanticsNode().boundsInRoot
        assertTrue("tile must mirror to the start in RTL", tile.center.x < firstImage.center.x)
    }

    /** Filtered-to-one result still renders the tile (and no empty-state CTA). */
    @Test
    fun openAppTileSurvivesTagFilter() {
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png", listOf("GIF"))),
                tags = listOf("GIF"),
                activeTag = "GIF",
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        rule.onNode(hasTestTag("open-app-tile")).assertExists()
        rule.onNode(hasTestTag("open-app-empty")).assertDoesNotExist()
    }

    /** Empty library: empty-state CTA, no tile. */
    @Test
    fun openAppTileAbsentWhenEmpty() {
        rule.setContent {
            KeyboardPanel(
                images = emptyList(),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        rule.onNode(hasTestTag("open-app-tile")).assertDoesNotExist()
        rule.onNode(hasTestTag("open-app-empty")).assertExists()
    }

    /** Loading shows the skeleton only; the tile is absent. */
    @Test
    fun openAppTileAbsentWhenLoading() {
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png")),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = true,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        rule.onNode(hasTestTag("open-app-tile")).assertDoesNotExist()
        rule.onNode(hasTestTag("grid-skeleton")).assertExists()
    }

    /** Disabled stays inert: no tile. */
    @Test
    fun openAppTileAbsentWhenDisabled() {
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png")),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.Disabled,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        rule.onNode(hasTestTag("open-app-tile")).assertDoesNotExist()
        rule.onNode(hasTestTag("disabled-slot")).assertExists()
    }

    /** TODO item 5: the left action-row seat is hide-keyboard (tap only, "Hide keyboard"
     * label); the old open-app action button is gone from the row. */
    @Test
    fun hideKeyboardActionButtonReplacesOpenAppSeat() {
        var hides = 0
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png")),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onHideKeyboard = { hides++ },
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        rule.onNode(hasTestTag("action-hide-keyboard")).performClick()
        assertEquals(1, hides)
        rule.onNodeWithContentDescription("Hide keyboard").assertExists()
        rule.onNode(hasTestTag("action-open-app")).assertDoesNotExist()
    }

    /** Bar geometry: span between the edge buttons (left button's right .. right button's left). */
    private fun barBounds(): Pair<Float, Float> {
        val left =
            rule
                .onNode(hasTestTag("action-hide-keyboard"))
                .fetchSemanticsNode()
                .boundsInRoot.right
        val right =
            rule
                .onNode(hasTestTag("action-previous-keyboard"))
                .fetchSemanticsNode()
                .boundsInRoot.left
        return left to right
    }

    /** Chips that fit are centered in the bar (Box contentAlignment). */
    @Test
    fun chipsCenteredWhenTheyFit() {
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png")),
                tags = listOf("a"),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        // Whole chip Row ([All, a]) centered: midpoint of first..last chip vs bar center.
        val first = rule.onNodeWithText("All").fetchSemanticsNode().boundsInRoot
        val last = rule.onNode(hasTestTag("tag-chip-a")).fetchSemanticsNode().boundsInRoot
        val rowCenter = (first.left + last.right) / 2
        val (left, right) = barBounds()
        assertEquals((left + right) / 2, rowCenter, 12f)
    }

    /** Overflow fills the bar and starts left (scrollable Row wins over centering). */
    @Test
    fun chipsLeftAlignedWhenOverflow() {
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png")),
                tags = (1..40).map { "tag$it" },
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        val all = rule.onNodeWithText("All").fetchSemanticsNode().boundsInRoot
        val (left, right) = barBounds()
        // Left-aligned: first chip sits at the bar edge (within the row's 8dp padding),
        // and the last chip extends past the bar — the Row filled and scrolls.
        org.junit.Assert.assertTrue(
            "first chip should start at the bar's left edge, got delta ${all.left - left}",
            all.left - left < 40f,
        )
        // Overflow fills the bar: row width == bar width (vs wrap+center when it fits).
        val row = rule.onNode(hasTestTag("tag-chip-row")).fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue(
            "overflow row should fill the bar, got ${row.width} vs ${right - left}",
            row.width >= right - left - 64f, // slack for the row's 8dp side paddings
        )
    }

    @Test
    fun loadingStateShowsSkeletonAndNoCells() {
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png")),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = true,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        rule.onNode(hasTestTag("grid-skeleton")).assertExists()
        org.junit.Assert.assertTrue(
            runCatching { rule.onNode(hasContentDescription("a.png")).assertExists() }.isFailure,
        )
    }

    /** Even image count: the Open tile (sequence item N) lands alone in a NEW column,
     *  top cell; the two images stack column-major (same x, top/bottom). */
    @Test
    fun twoRowEvenCountPutsOpenTileAloneInNewColumn() {
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png"), meta("2", "b.png")),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                rows = 2,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        val first = rule.onNodeWithContentDescription("a.png").fetchSemanticsNode().boundsInRoot
        val second = rule.onNodeWithContentDescription("b.png").fetchSemanticsNode().boundsInRoot
        val open = rule.onNode(hasTestTag("open-app-tile")).fetchSemanticsNode().boundsInRoot
        val density =
            InstrumentationRegistry
                .getInstrumentation()
                .targetContext
                .resources
                .displayMetrics
                .density
        assertEquals("column-major: first column shares x", first.left, second.left, 1f)
        assertTrue("column-major: second image below first", second.top > first.top)
        assertEquals(
            "even count: Open tile alone in a new column",
            second.right + 4f * density,
            open.left,
            2f,
        )
        assertEquals("Open tile sits at the top of its column", open.top, first.top, 1f)
    }

    /** Odd image count: the Open tile is the bottom cell of the last (partial) column. */
    @Test
    fun twoRowOddCountPutsOpenTileBottomOfLastColumn() {
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png"), meta("2", "b.png"), meta("3", "c.png")),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                rows = 2,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        val third = rule.onNodeWithContentDescription("c.png").fetchSemanticsNode().boundsInRoot
        val open = rule.onNode(hasTestTag("open-app-tile")).fetchSemanticsNode().boundsInRoot
        assertEquals("column-major: Open shares the last column x", third.left, open.left, 1f)
        assertTrue("odd count: Open below the last image", open.top > third.top)
    }

    /** Two-row slot height: rendered grid equals the shared slot-height helper
     *  (rows × tile + 4dp gap) — the formula the content-height and cap derive from. */
    @Test
    fun twoRowSlotHeightMatchesSharedHelper() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val density = target.resources.displayMetrics.density
        val configuration = target.resources.configuration
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png"), meta("2", "b.png")),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                rows = 2,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        val tile =
            keyboardTileSizeCapped(
                KEYBOARD_HEIGHT_STEP_DEFAULT,
                configuration.screenWidthDp.toFloat(),
                configuration.screenHeightDp.toFloat(),
                2,
            ).value
        val expected = keyboardGridHeightDp(tile, 2) * density
        val row = rule.onNode(hasTestTag("image-row")).fetchSemanticsNode().boundsInRoot
        assertEquals(
            "two-row grid drifted from the slot helper: row=$row expected=${expected}px",
            expected,
            row.height,
            2f,
        )
    }

    /** Tall step, two rows: the strip exceeds the legacy fixed 320dp grid cap, which
     *  used to clamp the slot and squash the bottom row (owner bug 2027-01-01). Both
     *  rows must render the same tile height at every step — the slot helper, not a
     *  fixed cap, is the bound. */
    @Test
    fun twoRowTallStepTilesRenderEqualHeight() {
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png"), meta("2", "b.png")),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                rows = 2,
                keyboardHeightStep = 3,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        val first = rule.onNodeWithContentDescription("a.png").fetchSemanticsNode().boundsInRoot
        val second = rule.onNodeWithContentDescription("b.png").fetchSemanticsNode().boundsInRoot
        assertEquals(
            "both rows render the same tile height at Tall step",
            first.height,
            second.height,
            1f,
        )
    }

    /** Loading skeleton reserves the two-row slot area (owner spec: loading shows two rows). */
    @Test
    fun twoRowSkeletonReservesTwoRows() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val density = target.resources.displayMetrics.density
        val configuration = target.resources.configuration
        rule.setContent {
            KeyboardPanel(
                images = emptyList(),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                rows = 2,
                fieldState = FieldState.AcceptsImages,
                loading = true,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        val tile =
            keyboardTileSizeCapped(
                KEYBOARD_HEIGHT_STEP_DEFAULT,
                configuration.screenWidthDp.toFloat(),
                configuration.screenHeightDp.toFloat(),
                2,
            ).value
        val expected = keyboardGridHeightDp(tile, 2) * density
        val skeleton = rule.onNode(hasTestTag("grid-skeleton")).fetchSemanticsNode().boundsInRoot
        assertEquals(
            "two-row skeleton drifted from the slot helper: skeleton=$skeleton expected=${expected}px",
            expected,
            skeleton.height,
            2f,
        )
    }

    /** Disabled state reserves the two-row slot (owner spec: disabled/empty slots keep height). */
    @Test
    fun twoRowDisabledSlotReservesTwoRows() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val density = target.resources.displayMetrics.density
        val configuration = target.resources.configuration
        rule.setContent {
            KeyboardPanel(
                images = emptyList(),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                rows = 2,
                fieldState = FieldState.Disabled,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        val tile =
            keyboardTileSizeCapped(
                KEYBOARD_HEIGHT_STEP_DEFAULT,
                configuration.screenWidthDp.toFloat(),
                configuration.screenHeightDp.toFloat(),
                2,
            ).value
        val expected = keyboardGridHeightDp(tile, 2) * density
        val slot = rule.onNode(hasTestTag("disabled-slot")).fetchSemanticsNode().boundsInRoot
        assertEquals(
            "two-row disabled slot drifted: slot=$slot expected=${expected}px",
            expected,
            slot.height,
            2f,
        )
    }

    /**
     * Drift guard (rendered side), parameterized over the keyboard-size step
     * s ∈ [KEYBOARD_HEIGHT_STEP_MIN, KEYBOARD_HEIGHT_STEP_MAX] (2026-12-27 decision): the
     * SHARED surface with the IME's content arguments must render at exactly
     * [keyboardSurfaceHeight] for EVERY step. Deliberately NOT the
     * app.pjb.reactum.keyboard.KeyboardPanel wrapper: it adds navigationBarInset = true,
     * host chrome (the IME window pads under the system nav bar; the app preview anchors
     * above it) that is not part of the keyboard's content height — measured at 48dp on
     * this emulator's nav bar. The wrap-content probe Box measures the panel's own height.
     * Paired with :app's PreviewPanelTest (previewPanelHeightEqualsRealKeyboardHeight): an
     * IME surface change that does not move the derived formula fails here instead of
     * silently mismatching the app preview.
     */
    @Test
    fun renderedSurfaceHeightMatchesKeyboardHeightConstant() {
        val target =
            InstrumentationRegistry
                .getInstrumentation()
                .targetContext
        val density = target.resources.displayMetrics.density
        val configuration = target.resources.configuration
        var step by mutableStateOf(KEYBOARD_HEIGHT_STEP_DEFAULT)
        rule.setContent {
            Box(modifier = Modifier.semantics { testTag = "surface-height-probe" }) {
                KeyboardSurface(
                    images = listOf(meta("1", "a.png")),
                    tags = emptyList(),
                    activeTag = null,
                    gridColumns = 4,
                    keyboardHeightStep = step,
                    fieldState = FieldState.AcceptsImages,
                    loading = false,
                    imageUri = { Uri.EMPTY },
                    onTagSelected = {},
                    onImageTap = {},
                    onOpenApp = {},
                    onPreviousKeyboard = {},
                    onShowImePicker = {},
                )
            }
        }
        for (s in KEYBOARD_HEIGHT_STEP_MIN..KEYBOARD_HEIGHT_STEP_MAX) {
            step = s
            rule.waitForIdle()
            // The formula's largest term first (named cause): the chips box dominates the
            // bottom row at every step — a chip-height change fails here instead of only
            // via the total.
            val chipsRow = rule.onNode(hasTestTag("tag-chip-row")).fetchSemanticsNode().boundsInRoot
            assertEquals(
                "chips box drifted from 56dp (CHIPS_BOX_HEIGHT) at step $s: ${chipsRow.height}px",
                56f * density,
                chipsRow.height,
                2f,
            )
            // The wrap-content probe Box measures exactly the panel's height (no
            // production tag needed — the probe wraps the surface and nothing else).
            // No clamp fires on emulator portrait at any step; the expected value is
            // still taken through the capped formula (same source of truth as the panel).
            val expected =
                keyboardSurfaceHeight(
                    s,
                    configuration.screenWidthDp.toFloat(),
                    configuration.screenHeightDp.toFloat(),
                )
            val probe = rule.onNode(hasTestTag("surface-height-probe")).fetchSemanticsNode().boundsInRoot
            org.junit.Assert.assertEquals(
                "rendered IME surface drifted at step $s: probe=$probe expected=${expected.value * density}px",
                expected.value * density,
                probe.height,
                2f,
            )
        }
    }

    /** Harness probe: a plain wrap-content Box in this host must measure its 24dp content,
     *  not the window — proves any stretch is the host's, not the panel's. */
    @Test
    fun probeBoxWrapsContentInHost() {
        rule.setContent {
            Box(modifier = Modifier.semantics { testTag = "wrap-probe" }) {
                Box(Modifier.size(24.dp))
            }
        }
        // Density-derived expectation (sibling pattern from renderedSurfaceHeightMatchesKeyboardHeightConstant):
        // the 24dp content box must measure 24f * density px on ANY emulator, not only a 3x one.
        val density =
            InstrumentationRegistry
                .getInstrumentation()
                .targetContext.resources.displayMetrics.density
        val probe = rule.onNode(hasTestTag("wrap-probe")).fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertEquals(24f * density, probe.height, 2f)
    }
}
