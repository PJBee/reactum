package app.pjb.reactum.keyboard

import android.content.Intent
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.core.ImageMeta
import app.pjb.reactum.keyboardui.FieldState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/** Spec §6 automation: Disabled state shows the message and cells never fire insertion. */
class KeyboardSmokeTest {
    // createComposeRule() resolves through the MAIN package and trips the intent/process
    // check; launch the debug-only host explicitly in the same process instead.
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

    private val meta =
        ImageMeta(
            refId = "1",
            sourceId = "library",
            name = "seed.png",
            mimeType = "image/png",
            tags = emptyList(),
        )

    @Test
    fun disabledStateShowsMessageAndCellsDoNotFire() {
        var taps = 0
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.Disabled,
                loading = false,
                onTagSelected = {},
                onImageTap = { taps++ },
                onBackspace = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        rule.onNode(hasTestTag("disabled-message")).assertExists()
        // Disabled state renders no cells at all — nothing can fire insertion.
        org.junit.Assert.assertTrue(
            runCatching { rule.onNode(hasContentDescription("seed.png")).assertExists() }.isFailure,
        )
        assertEquals("disabled cells must not fire insertion", 0, taps)
    }

    @Test
    fun enabledStateTapsFireInsertion() {
        var taps = 0
        rule.setContent {
            KeyboardPanel(
                images = listOf(meta),
                tags = emptyList(),
                activeTag = null,
                gridColumns = 4,
                fieldState = FieldState.AcceptsImages,
                loading = false,
                onTagSelected = {},
                onImageTap = { taps++ },
                onBackspace = {},
                onOpenApp = {},
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        rule.onNode(hasContentDescription("seed.png")).performClick()
        assertEquals(1, taps)
    }

    @Test
    fun emptyStateShowsMessageAndOpenApp() {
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
                onBackspace = {},
                onOpenApp = { opened++ },
                onPreviousKeyboard = {},
                onShowImePicker = {},
            )
        }
        rule.onNode(hasTestTag("open-app-empty")).performClick()
        assertEquals(1, opened)
    }
}
