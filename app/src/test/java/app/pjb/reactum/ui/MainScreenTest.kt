// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.pjb.reactum.lib.data.prefs.AppPrefs
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.lib.data.store.ImageFileStore
import app.pjb.reactum.source.api.ThemeMode
import app.pjb.reactum.source.api.ViewMode
import androidx.test.core.app.ApplicationProvider
import app.pjb.reactum.ui.screens.MainScreen
import app.pjb.reactum.ui.import.ImportViewModel
import app.pjb.reactum.ui.library.LibraryViewModel
import app.pjb.reactum.ui.tags.TagViewModel
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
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

    // Real ViewModels backed by mocks so MainScreen's hosted screens render with
    // empty content; the tag-create flow is verified through the repository.
    private val mockRepository: ImageRepository = mockk(relaxed = true)
    private val mockPrefs: AppPrefs = mockk(relaxed = true)

    private val testModule = module {
        single { mockPrefs }
        single<ImageFileStore> { mockk(relaxed = true) }
        single { LibraryViewModel(mockRepository, mockPrefs) }
        single { TagViewModel(mockRepository) }
        single {
            ImportViewModel(
                ApplicationProvider.getApplicationContext(),
                mockRepository,
                get(),
                mockPrefs,
                emptyList(),
            )
        }
    }

    @Before
    fun setUp() {
        startKoin { modules(testModule) }
        every { mockRepository.observeAll() } returns flowOf(emptyList())
        every { mockRepository.observeTagsWithSmart() } returns flowOf(emptyList())
        every { mockRepository.observeTagsWithImageCount() } returns flowOf(emptyList())
        every { mockPrefs.themeMode } returns flowOf(ThemeMode.System)
        every { mockPrefs.viewMode } returns flowOf(ViewMode.Grid)
        every { mockPrefs.lastTagFilter } returns flowOf(emptySet())
        every { mockPrefs.defaultTagId } returns flowOf(null)
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    private fun setMainScreen() {
        composeRule.setContent {
            MainScreen(onNavigateToImageDetail = {})
        }
    }

    @Test
    fun bottom_nav_shows_library_tags_and_settings_items() {
        setMainScreen()

        composeRule.onNodeWithText("Library").assertExists()
        composeRule.onNodeWithText("Tags").assertExists()
        composeRule.onNodeWithText("Settings").assertExists()
    }

    @Test
    fun library_tab_is_selected_by_default() {
        setMainScreen()

        composeRule.onNodeWithText("Library").assertIsSelected()
    }

    @Test
    fun fab_is_present_on_library_tab() {
        setMainScreen()

        // On the Library tab the FAB imports (content description "Import").
        composeRule.onNodeWithContentDescription("Import").assertExists()
    }

    @Test
    fun fab_action_differs_per_tab_and_is_absent_on_settings() {
        setMainScreen()

        // Tags tab exposes the "Add tag" FAB.
        composeRule.onNodeWithText("Tags").performClick()
        composeRule.onNodeWithContentDescription("Add tag").assertExists()

        // Settings tab has no primary FAB action.
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithContentDescription("Add tag").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Import").assertDoesNotExist()
    }

    @Test
    fun library_fab_enters_import_mode() {
        setMainScreen()

        // Import is now an inline mode rather than a navigation target: tapping the
        // Library FAB switches the screen into the import flow, which surfaces a
        // "Back" navigation icon in the top bar.
        composeRule.onNodeWithContentDescription("Import").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Back").assertExists()
    }

    @Test
    fun import_mode_back_returns_to_library() {
        setMainScreen()

        composeRule.onNodeWithContentDescription("Import").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()

        // Back leaves import mode, so the import top-bar affordance is gone and the
        // Library tab is shown again.
        composeRule.onNodeWithContentDescription("Back").assertDoesNotExist()
        composeRule.onNodeWithText("Library").assertIsSelected()
    }

    @Test
    fun tags_tab_FAB_opens_create_dialog() {
        setMainScreen()

        composeRule.onNodeWithText("Tags").performClick()
        composeRule.onNodeWithContentDescription("Add tag").performClick()

        composeRule.onNodeWithText("New Tag").assertIsDisplayed()
    }

    @Test
    fun tags_tab_create_dialog_confirm_invokes_repository() {
        setMainScreen()

        composeRule.onNodeWithText("Tags").performClick()
        composeRule.onNodeWithContentDescription("Add tag").performClick()
        composeRule.onNodeWithText("Tag name").performTextInput("new-tag")
        composeRule.onNodeWithText("Create").performClick()
        composeRule.waitForIdle()

        coVerify { mockRepository.insertTag("new-tag", any()) }
    }

    @Test
    fun tags_tab_create_dialog_cancel_does_not_invoke_repository() {
        setMainScreen()

        composeRule.onNodeWithText("Tags").performClick()
        composeRule.onNodeWithContentDescription("Add tag").performClick()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()

        coVerify(exactly = 0) { mockRepository.insertTag(any(), any()) }
    }
}
