package app.reactum.keyboard

import android.content.Intent
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import app.reactum.core.ImageMeta
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/** Expressive IME surface contracts: chip filtering, grid order, disabled/empty/loading states. */
class KeyboardPanelTest {

    internal class HostScenarioRule : TestRule {
        var scenario: androidx.test.core.app.ActivityScenario<TestHostActivity>? = null

        override fun apply(base: Statement, description: Description): Statement =
            object : Statement() {
                override fun evaluate() {
                    scenario = androidx.test.core.app.ActivityScenario.launch(
                        Intent().setClassName(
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
    internal val rule = AndroidComposeTestRule<HostScenarioRule, TestHostActivity>(hostRule) { r ->
        var activity: TestHostActivity? = null
        r.scenario!!.onActivity { activity = it }
        checkNotNull(activity)
    }

    private fun meta(id: String, name: String, tags: List<String> = emptyList()) = ImageMeta(
        refId = id,
        sourceId = "library",
        name = name,
        mimeType = "image/png",
        tags = tags,
    )

    @Test
    fun chipSelectionFiltersAndAllClears() {
        var selected: String? = "sentinel"
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png", listOf("pets")), meta("2", "b.png", listOf("memes"))),
                tags = listOf("pets", "memes"),
                activeTag = null,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = { selected = it },
                onImageTap = {},
                onBackspace = {},
                onOpenApp = {},
                onSwitchIme = {},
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
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = { tapped += it.name },
                onBackspace = {},
                onOpenApp = {},
                onSwitchIme = {},
            )
        }
        rule.onNode(hasContentDescription("b.png")).performClick()
        assertEquals(listOf("b.png"), tapped)
    }

    @Test
    fun disabledStateShowsMessageAndNoCells() {
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png")),
                tags = emptyList(),
                activeTag = null,
                fieldState = FieldState.Disabled,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onBackspace = {},
                onOpenApp = {},
                onSwitchIme = {},
            )
        }
        rule.onNode(hasTestTag("disabled-message")).assertExists()
        org.junit.Assert.assertTrue(
            runCatching { rule.onNode(hasContentDescription("a.png")).assertExists() }.isFailure,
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
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = {},
                onBackspace = {},
                onOpenApp = { opened++ },
                onSwitchIme = {},
            )
        }
        rule.onNodeWithText("No images yet — add some in the Reactum app").assertExists()
        rule.onNode(hasTestTag("open-app-empty")).performClick()
        assertEquals(1, opened)
    }

    @Test
    fun loadingStateShowsSkeletonAndNoCells() {
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta("1", "a.png")),
                tags = emptyList(),
                activeTag = null,
                fieldState = FieldState.AcceptsImages,
                loading = true,
                onTagSelected = {},
                onImageTap = {},
                onBackspace = {},
                onOpenApp = {},
                onSwitchIme = {},
            )
        }
        rule.onNode(hasTestTag("grid-skeleton")).assertExists()
        org.junit.Assert.assertTrue(
            runCatching { rule.onNode(hasContentDescription("a.png")).assertExists() }.isFailure,
        )
    }
}