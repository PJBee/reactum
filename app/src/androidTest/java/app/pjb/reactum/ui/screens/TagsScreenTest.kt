package app.pjb.reactum.ui.screens

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import app.pjb.reactum.lib.data.entity.Tag
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.lib.data.prefs.AppPrefs
import app.pjb.reactum.ui.library.LibraryViewModel
import app.pjb.reactum.ui.tags.TagViewModel
import app.pjb.reactum.lib.compose.theme.AppTheme
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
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
class TagsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val mockRepository: ImageRepository = mockk(relaxed = true)
    private val mockPrefs: AppPrefs = mockk()

    private val testModule = module {
        single { LibraryViewModel(mockRepository, mockPrefs) }
        single { TagViewModel(mockRepository) }
    }

    @Before
    fun setUp() {
        startKoin { modules(testModule) }
        coEvery { mockRepository.observeTags() } returns flowOf(emptyList())
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun `TagsScreen displays smart tag chips`() {
        composeRule.setContent {
            AppTheme {
                TagsScreen()
            }
        }

        composeRule.onNodeWithText("All").assertIsDisplayed()
        composeRule.onNodeWithText("GIFs").assertIsDisplayed()
    }

    @Test
    fun `TagsScreen displays user tags`() {
        coEvery { mockRepository.observeTags() } returns flowOf(
            listOf(Tag(id = 1L, name = "foo", type = "user"))
        )

        composeRule.setContent {
            AppTheme {
                TagsScreen()
            }
        }

        composeRule.onNodeWithText("foo").assertIsDisplayed()
    }

    @Test
    fun `TagsScreen trailing delete removes tag`() {
        coEvery { mockRepository.deleteTag(1L) } returns Unit

        composeRule.setContent {
            AppTheme {
                TagsScreen()
            }
        }

        composeRule.onNodeWithContentDescription("Delete tag foo").performClick()

        coVerify { mockRepository.deleteTag(1L) }
    }

    @Test
    fun `TagsScreen renders no TopAppBar of its own`() {
        composeRule.setContent { AppTheme { TagsScreen() } }
        composeRule.onNodeWithText("All").assertIsDisplayed()
        composeRule.onNodeWithText("Tags").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Add tag").assertDoesNotExist()
    }
}
