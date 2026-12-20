package app.reactum.pickerui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.reactum.core.ImageMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PickerPanelTest {

    @get:Rule
    val rule = createComposeRule()

    private fun meta(name: String, tags: List<String> = emptyList()) = ImageMeta(
        refId = name,
        sourceId = "local",
        name = name,
        mimeType = "image/png",
        tags = tags,
    )

    @Test
    fun rendersOneCellPerImage() {
        rule.setContent {
            PickerPanel(
                images = listOf(meta("a.png"), meta("b.png")),
                tags = emptyList(),
                activeTag = null,
                enabled = true,
                disabledMessage = "disabled",
                onTagSelected = {},
                onImageTap = {},
            )
        }
        rule.onNodeWithContentDescription("a.png").assertIsDisplayed()
        rule.onNodeWithContentDescription("b.png").assertIsDisplayed()
    }

    @Test
    fun tappingCellInvokesOnImageTapWithThatMeta() {
        var tapped: ImageMeta? = null
        rule.setContent {
            PickerPanel(
                images = listOf(meta("a.png")),
                tags = emptyList(),
                activeTag = null,
                enabled = true,
                disabledMessage = "disabled",
                onTagSelected = {},
                onImageTap = { tapped = it },
            )
        }
        rule.onNodeWithContentDescription("a.png").performClick()
        assertEquals("a.png", tapped?.name)
    }

    @Test
    fun selectingTagChipInvokesOnTagSelectedWithTag() {
        var selected: String? = "sentinel"
        rule.setContent {
            PickerPanel(
                images = emptyList(),
                tags = listOf("pets"),
                activeTag = null,
                enabled = true,
                disabledMessage = "disabled",
                onTagSelected = { selected = it },
                onImageTap = {},
            )
        }
        rule.onNodeWithText("pets").performClick()
        assertEquals("pets", selected)
    }

    @Test
    fun allChipInvokesOnTagSelectedWithNull() {
        var selected: String? = "pets"
        rule.setContent {
            PickerPanel(
                images = emptyList(),
                tags = listOf("pets"),
                activeTag = "pets",
                enabled = true,
                disabledMessage = "disabled",
                onTagSelected = { selected = it },
                onImageTap = {},
            )
        }
        rule.onNodeWithText("All").performClick()
        assertNull(selected)
    }

    @Test
    fun disabledShowsMessageAndCellsDoNotInvokeOnImageTap() {
        var taps = 0
        rule.setContent {
            PickerPanel(
                images = listOf(meta("a.png")),
                tags = emptyList(),
                activeTag = null,
                enabled = false,
                disabledMessage = "Images can't be inserted here",
                onTagSelected = {},
                onImageTap = { taps++ },
            )
        }
        rule.onNodeWithText("Images can't be inserted here").assertIsDisplayed()
        rule.onNodeWithContentDescription("a.png").performClick()
        assertEquals(0, taps)
    }
}