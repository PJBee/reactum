// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.ui.library

import app.pjb.reactum.lib.data.entity.Image
import app.pjb.reactum.lib.data.entity.ImageWithTags
import app.pjb.reactum.source.api.ViewMode
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.lib.data.prefs.AppPrefs
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.get
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class LibraryViewModelTest : KoinTest {

    private val testDispatcher = StandardTestDispatcher()

    private val mockRepository: ImageRepository = mockk()
    private val mockPrefs: AppPrefs = mockk()

    private val testModule = module {
        single { mockRepository }
        single { mockPrefs }
        single { LibraryViewModel(get(), get()) }
    }

    @Before
    fun setUp() {
        startKoin { modules(testModule) }
        Dispatchers.setMain(testDispatcher)

        val images = listOf(
            ImageWithTags(
                Image(
                    id = 1L,
                    fileName = "test.jpg",
                    displayName = "Test",
                    importedAt = System.currentTimeMillis(),
                    sortOrder = 0,
                    width = 100,
                    height = 100,
                    mimeType = "image/jpeg",
                ),
                emptyList(),
            ),
        )

        coEvery { mockRepository.observeAll() } returns flowOf(images)
        coEvery { mockRepository.observeTagsWithSmart() } returns flowOf(emptyList())
        every { mockPrefs.viewMode } returns flowOf(ViewMode.Grid)
        every { mockPrefs.lastTagFilter } returns flowOf(emptySet())
        every { mockPrefs.defaultTagId } returns flowOf(null)

        testDispatcher.scheduler.advanceUntilIdle()
    }

    @After
    fun tearDown() {
        stopKoin()
        Dispatchers.resetMain()
    }

    @Test
    fun `viewMode flows from prefs`() {
        val viewModel = get<LibraryViewModel>()
        assertEquals(ViewMode.Grid, viewModel.viewMode.value)
    }

    @Test
    fun `selectedTagIds flows from prefs`() {
        val viewModel = get<LibraryViewModel>()
        assertEquals(emptySet<Long>(), viewModel.selectedTagIds.value)
    }

    @Test
    fun `tags are empty when no tags in repository`() {
        val viewModel = get<LibraryViewModel>()
        assertTrue(viewModel.tags.value.isEmpty())
    }

    @Test
    fun `selection state has empty selectedIds initially`() {
        val viewModel = get<LibraryViewModel>()
        assertEquals(emptySet<Long>(), viewModel.selection.value.selectedIds)
    }
}
