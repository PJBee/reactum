// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.navigation

import androidx.compose.ui.test.junit4.v2.createComposeRule
import app.pjb.reactum.lib.data.prefs.AppPrefs
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.lib.data.store.ImageFileStore
import app.pjb.reactum.source.api.ThemeMode
import app.pjb.reactum.source.api.ViewMode
import app.pjb.reactum.ui.library.LibraryViewModel
import app.pjb.reactum.ui.tags.TagViewModel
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
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class AppNavHostTest : KoinTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val mockRepository: ImageRepository = mockk(relaxed = true)
    private val mockPrefs: AppPrefs = mockk(relaxed = true)

    private val testModule = module {
        single { mockPrefs }
        single<ImageFileStore> { mockk(relaxed = true) }
        single { LibraryViewModel(mockRepository, mockPrefs) }
        single { TagViewModel(mockRepository) }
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

    @Test
    fun appNavHost_doesNotCrashOnStartup() {
        composeRule.setContent {
            AppNavHost()
        }
        // If we reach here without exception, the test passes.
    }
}
