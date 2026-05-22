package app.pjb.reactum.ui.screens

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.runtime.CompositionLocalProvider
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.lib.data.prefs.AppPrefs
import app.pjb.reactum.ui.library.LibraryViewModel
import app.pjb.reactum.ui.tags.TagViewModel
import app.pjb.reactum.lib.compose.theme.ReactumTheme
import io.mockk.mockk
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.robolectric.annotation.Config
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class LibraryFabTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val mockRepository: ImageRepository = mockk()
    private val mockPrefs: AppPrefs = mockk()

    private val testModule = module {
        single { LibraryViewModel(mockRepository, mockPrefs) }
        single { TagViewModel(mockRepository) }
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
    fun fabButton_isDisplayedInEmptyState() {
        composeRule.setContent {
            ReactumTheme {
                LibraryScreen(
                    onNavigateToImport = {},
                    onNavigateToImageDetail = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Open menu").assertExists()
    }

    @Test
    fun fabButton_isDisplayedInImageState() {
        composeRule.setContent {
            ReactumTheme {
                LibraryScreen(
                    onNavigateToImport = {},
                    onNavigateToImageDetail = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Open menu").assertExists()
    }

    @Test
    fun fabMenuTogglesOnExpand() {
        composeRule.setContent {
            ReactumTheme {
                LibraryScreen(
                    onNavigateToImport = {},
                    onNavigateToImageDetail = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Open menu").performClick()

        composeRule.onNodeWithContentDescription("Close menu").assertExists()
    }

    @Test
    fun fabMenuItems_areVisibleWhenExpanded() {
        composeRule.setContent {
            ReactumTheme {
                LibraryScreen(
                    onNavigateToImport = {},
                    onNavigateToImageDetail = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Open menu").performClick()

        composeRule.onNodeWithText("Select").assertExists()
        composeRule.onNodeWithText("Import").assertExists()
    }

    @Test
    fun fabMenuCollapsesOnItemClick() {
        composeRule.setContent {
            ReactumTheme {
                LibraryScreen(
                    onNavigateToImport = {},
                    onNavigateToImageDetail = {},
                    onSelect = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Open menu").performClick()
        composeRule.onNodeWithText("Select").performClick()

        composeRule.onNodeWithContentDescription("Open menu").assertExists()
    }
}
