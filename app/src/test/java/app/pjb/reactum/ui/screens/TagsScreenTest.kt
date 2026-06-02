// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.ui.screens

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import app.pjb.reactum.lib.data.entity.Tag
import app.pjb.reactum.lib.data.entity.TagWithCount
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.ui.tags.TagViewModel
import app.pjb.reactum.lib.compose.theme.AppTheme
import io.mockk.coVerify
import io.mockk.every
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

    private val testModule = module {
        single { TagViewModel(mockRepository) }
    }

    @Before
    fun setUp() {
        startKoin { modules(testModule) }
        // TagViewModel derives user tags from observeTagsWithImageCount() and smart
        // tags from observeAll(); both must emit so the screen renders content.
        every { mockRepository.observeAll() } returns flowOf(emptyList())
        every { mockRepository.observeTagsWithImageCount() } returns flowOf(emptyList())
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun TagsScreen_displays_smart_tag_chips() {
        composeRule.setContent {
            AppTheme {
                TagsScreen()
            }
        }

        // Smart chips render as "<name> (<count>)", e.g. "All (0)".
        composeRule.onNodeWithText("All", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("GIFs", substring = true).assertIsDisplayed()
    }

    @Test
    fun TagsScreen_displays_user_tags() {
        every { mockRepository.observeTagsWithImageCount() } returns flowOf(
            listOf(TagWithCount(Tag(id = 1L, name = "foo", type = "user"), imageCount = 0))
        )

        composeRule.setContent {
            AppTheme {
                TagsScreen()
            }
        }

        composeRule.onNodeWithText("foo").assertIsDisplayed()
    }

    @Test
    fun TagsScreen_trailing_delete_removes_tag() {
        every { mockRepository.observeTagsWithImageCount() } returns flowOf(
            listOf(TagWithCount(Tag(id = 1L, name = "foo", type = "user"), imageCount = 0))
        )

        composeRule.setContent {
            AppTheme {
                TagsScreen()
            }
        }

        // The trash button opens a confirmation dialog; confirming deletes the tag.
        composeRule.onNodeWithContentDescription("Delete tag foo").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()

        coVerify { mockRepository.deleteTag(1L) }
    }

    @Test
    fun TagsScreen_hosts_no_fab_of_its_own() {
        // The "Add tag" FAB belongs to MainScreen's scaffold, not TagsScreen itself.
        composeRule.setContent { AppTheme { TagsScreen() } }
        composeRule.onNodeWithText("All", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Add tag").assertDoesNotExist()
    }
}
