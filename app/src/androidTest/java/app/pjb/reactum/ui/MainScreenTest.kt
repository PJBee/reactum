package app.pjb.reactum.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.atomic.AtomicReference
import app.pjb.reactum.ui.screens.MainScreen
import app.pjb.reactum.ui.library.LibraryViewModel
import app.pjb.reactum.ui.tags.TagViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class MainScreenTest : KoinTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val mockLibraryViewModel: LibraryViewModel = mockk()
    private val mockTagViewModel: TagViewModel = mockk()

    private val testModule = module {
        single { mockLibraryViewModel }
        single { mockTagViewModel }
    }

    @Before
    fun setUp() {
        startKoin { modules(testModule) }
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun bottom_nav_shows_library_tags_and_settings_items() {
        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithText("Library").assertExists()
        composeRule.onNodeWithText("Tags").assertExists()
        composeRule.onNodeWithText("Settings").assertExists()
    }

    @Test
    fun library_tab_is_selected_by_default() {
        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithText("Library").assertIsSelected()
    }

    @Test
    fun checkbox_is_present_on_library_tab() {
        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithContentDescription("Select").assertExists()
    }

    @Test
    fun checkbox_not_present_on_other_tabs() {
        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithText("Tags").performClick()
        composeRule.onNodeWithContentDescription("Select").assertDoesNotExist()

        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithContentDescription("Select").assertDoesNotExist()
    }

    @Test
    fun fab_is_present_on_library_tab() {
        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithContentDescription("Add").assertExists()
    }

    @Test
    fun fab_not_present_on_other_tabs() {
        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithText("Tags").performClick()
        composeRule.onNodeWithContentDescription("Add tag").assertExists()

        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithContentDescription("Add").assertDoesNotExist()
    }

    @Test
    fun empty_library_import_button_triggers_navigation() {
        val capturedUris = AtomicReference<List<String>>()
        composeRule.setContent {
            MainScreen(
                onNavigateToImport = { uris -> capturedUris.set(uris) },
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithText("Import").performClick()

        val result = capturedUris.get()
        if (result == null) {
            throw AssertionError("onNavigateToImport was not called when Import button was clicked")
        }
    }

    @Test
    fun fab_import_button_triggers_navigation() {
        val capturedUris = AtomicReference<List<String>>()
        composeRule.setContent {
            MainScreen(
                onNavigateToImport = { uris -> capturedUris.set(uris) },
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithContentDescription("Add").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Import").performClick()

        val result = capturedUris.get()
        if (result == null) {
            throw AssertionError("onNavigateToImport was not called when FAB Import item was clicked")
        }
    }

    @Test
    fun `tags_tab_FAB_opens_create_dialog`() {
        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithText("Tags").performClick()
        composeRule.onNodeWithContentDescription("Add tag").performClick()

        composeRule.onNodeWithText("New Tag").assertIsDisplayed()
    }

    @Test
    fun `tags_tab_create_dialog_confirm_invokes_repository`() {
        coEvery { mockTagViewModel.createAsync("new-tag") } returns Unit

        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithText("Tags").performClick()
        composeRule.onNodeWithContentDescription("Add tag").performClick()
        composeRule.onNodeWithText("Tag name").performTextInput("new-tag")
        composeRule.onNodeWithText("Create").performClick()

        coVerify { mockTagViewModel.createAsync("new-tag") }
    }

    @Test
    fun `tags_tab_create_dialog_cancel_does_not_invoke_repository`() {
        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithText("Tags").performClick()
        composeRule.onNodeWithContentDescription("Add tag").performClick()
        composeRule.onNodeWithText("Cancel").performClick()

        coVerify(exactly = 0) { mockTagViewModel.createAsync("new-tag") }
    }
}
