// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.ui.library

import app.pjb.reactum.lib.data.entity.Image
import app.pjb.reactum.lib.data.entity.ImageWithTags
import app.pjb.reactum.lib.data.entity.SmartTag
import app.pjb.reactum.lib.data.entity.Tag
import app.pjb.reactum.source.api.ViewMode
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.lib.data.prefs.AppPrefs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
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
class LibraryViewModelBusinessLogicTest : KoinTest {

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
                    id = 1L, fileName = "a.jpg", displayName = "A",
                    importedAt = System.currentTimeMillis(), sortOrder = 0,
                    width = 100, height = 100, mimeType = "image/jpeg",
                ), emptyList(),
            ),
            ImageWithTags(
                Image(
                    id = 2L, fileName = "b.jpg", displayName = "B",
                    importedAt = System.currentTimeMillis(), sortOrder = 1,
                    width = 100, height = 100, mimeType = "image/jpeg",
                ), emptyList(),
            ),
            ImageWithTags(
                Image(
                    id = 3L, fileName = "c.jpg", displayName = "C",
                    importedAt = System.currentTimeMillis(), sortOrder = 2,
                    width = 100, height = 100, mimeType = "image/jpeg",
                ), emptyList(),
            ),
        )

        coEvery { mockRepository.observeAll() } returns flowOf(images)
        coEvery { mockRepository.observeTagsWithSmart() } returns flowOf(emptyList())
        every { mockPrefs.viewMode } returns flowOf(ViewMode.Grid)
        every { mockPrefs.lastTagFilter } returns flowOf(emptySet())
        every { mockPrefs.defaultTagId } returns flowOf(null)
        coEvery { mockPrefs.setViewMode(any()) } returns Unit
        coEvery { mockPrefs.setLastTagFilter(any()) } returns Unit

        testDispatcher.scheduler.advanceUntilIdle()
    }

    @After
    fun tearDown() {
        stopKoin()
        Dispatchers.resetMain()
    }

    @Test
    fun `images are filtered by selected tag ids`() = runTest(testDispatcher) {
        val tagA = Tag(id = 100L, name = "vacation")
        val imagesWithTags = listOf(
            ImageWithTags(
                Image(
                    id = 1L, fileName = "a.jpg", displayName = "A",
                    importedAt = System.currentTimeMillis(), sortOrder = 0,
                    width = 100, height = 100, mimeType = "image/jpeg",
                ), listOf(tagA),
            ),
            ImageWithTags(
                Image(
                    id = 2L, fileName = "b.jpg", displayName = "B",
                    importedAt = System.currentTimeMillis(), sortOrder = 1,
                    width = 100, height = 100, mimeType = "image/jpeg",
                ), emptyList(),
            ),
            ImageWithTags(
                Image(
                    id = 3L, fileName = "c.jpg", displayName = "C",
                    importedAt = System.currentTimeMillis(), sortOrder = 2,
                    width = 100, height = 100, mimeType = "image/jpeg",
                ), listOf(tagA),
            ),
        )

        coEvery { mockRepository.observeAll() } returns flowOf(imagesWithTags)
        every { mockPrefs.lastTagFilter } returns flowOf(setOf(100L))
        testDispatcher.scheduler.advanceUntilIdle()

        val viewModel = get<LibraryViewModel>()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, viewModel.images.value.size)
        assertEquals(1L, viewModel.images.value[0].image.id)
        assertEquals(3L, viewModel.images.value[1].image.id)
    }

    @Test
    fun `images are not filtered when no tag ids selected`() = runTest(testDispatcher) {
        val images = listOf(
            ImageWithTags(
                Image(
                    id = 1L, fileName = "a.jpg", displayName = "A",
                    importedAt = System.currentTimeMillis(), sortOrder = 0,
                    width = 100, height = 100, mimeType = "image/jpeg",
                ), emptyList(),
            ),
            ImageWithTags(
                Image(
                    id = 2L, fileName = "b.jpg", displayName = "B",
                    importedAt = System.currentTimeMillis(), sortOrder = 1,
                    width = 100, height = 100, mimeType = "image/jpeg",
                ), emptyList(),
            ),
        )

        coEvery { mockRepository.observeAll() } returns flowOf(images)
        every { mockPrefs.lastTagFilter } returns flowOf(emptySet())
        testDispatcher.scheduler.advanceUntilIdle()

        val viewModel = get<LibraryViewModel>()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, viewModel.images.value.size)
    }

    @Test
    fun `selecting All smart tag shows all images`() = runTest(testDispatcher) {
        val images = listOf(
            ImageWithTags(
                Image(
                    id = 1L, fileName = "a.jpg", displayName = "A",
                    importedAt = System.currentTimeMillis(), sortOrder = 0,
                    width = 100, height = 100, mimeType = "image/jpeg",
                ), emptyList(),
            ),
            ImageWithTags(
                Image(
                    id = 2L, fileName = "b.gif", displayName = "B",
                    importedAt = System.currentTimeMillis(), sortOrder = 1,
                    width = 100, height = 100, mimeType = "image/gif",
                ), emptyList(),
            ),
        )

        coEvery { mockRepository.observeAll() } returns flowOf(images)
        every { mockPrefs.lastTagFilter } returns flowOf(setOf(SmartTag.ID_ALL))
        testDispatcher.scheduler.advanceUntilIdle()

        val viewModel = get<LibraryViewModel>()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, viewModel.images.value.size)
    }

    @Test
    fun `selecting GIFs smart tag filters to gif mimeType only`() = runTest(testDispatcher) {
        val images = listOf(
            ImageWithTags(
                Image(
                    id = 1L, fileName = "a.jpg", displayName = "A",
                    importedAt = System.currentTimeMillis(), sortOrder = 0,
                    width = 100, height = 100, mimeType = "image/jpeg",
                ), emptyList(),
            ),
            ImageWithTags(
                Image(
                    id = 2L, fileName = "b.gif", displayName = "B",
                    importedAt = System.currentTimeMillis(), sortOrder = 1,
                    width = 100, height = 100, mimeType = "image/gif",
                ), emptyList(),
            ),
            ImageWithTags(
                Image(
                    id = 3L, fileName = "c.gif", displayName = "C",
                    importedAt = System.currentTimeMillis(), sortOrder = 2,
                    width = 100, height = 100, mimeType = "image/gif",
                ), emptyList(),
            ),
        )

        coEvery { mockRepository.observeAll() } returns flowOf(images)
        every { mockPrefs.lastTagFilter } returns flowOf(setOf(SmartTag.ID_GIFS))
        testDispatcher.scheduler.advanceUntilIdle()

        val viewModel = get<LibraryViewModel>()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, viewModel.images.value.size)
        assertEquals(2L, viewModel.images.value[0].image.id)
        assertEquals(3L, viewModel.images.value[1].image.id)
    }

    @Test
    fun `user tag filter still works alongside smart tags`() = runTest(testDispatcher) {
        val tagA = Tag(id = 100L, name = "vacation")
        val imagesWithTags = listOf(
            ImageWithTags(
                Image(
                    id = 1L, fileName = "a.jpg", displayName = "A",
                    importedAt = System.currentTimeMillis(), sortOrder = 0,
                    width = 100, height = 100, mimeType = "image/jpeg",
                ), listOf(tagA),
            ),
            ImageWithTags(
                Image(
                    id = 2L, fileName = "b.jpg", displayName = "B",
                    importedAt = System.currentTimeMillis(), sortOrder = 1,
                    width = 100, height = 100, mimeType = "image/jpeg",
                ), emptyList(),
            ),
        )

        coEvery { mockRepository.observeAll() } returns flowOf(imagesWithTags)
        every { mockPrefs.lastTagFilter } returns flowOf(setOf(100L))
        testDispatcher.scheduler.advanceUntilIdle()

        val viewModel = get<LibraryViewModel>()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, viewModel.images.value.size)
        assertEquals(1L, viewModel.images.value[0].image.id)
    }

    @Test
    fun `setViewMode saves to prefs`() = runTest(testDispatcher) {
        val viewModel = get<LibraryViewModel>()
        viewModel.setViewMode(ViewMode.List)
        testDispatcher.scheduler.advanceUntilIdle()
        coVerify { mockPrefs.setViewMode(ViewMode.List) }
    }

    @Test
    fun `setSelectedTags saves to prefs`() = runTest(testDispatcher) {
        val viewModel = get<LibraryViewModel>()
        viewModel.setSelectedTags(setOf(1L, 2L))
        testDispatcher.scheduler.advanceUntilIdle()
        coVerify { mockPrefs.setLastTagFilter(setOf(1L, 2L)) }
    }

    @Test
    fun `reorder calls repository with correct indices`() = runTest(testDispatcher) {
        coEvery { mockRepository.reorder(any(), any()) } returns Unit

        val viewModel = get<LibraryViewModel>()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.reorder(0, 2)
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { mockRepository.reorder(1L, 2) }
    }

    @Test
    fun `reorder does nothing when from index is out of bounds`() = runTest(testDispatcher) {
        coEvery { mockRepository.reorder(any(), any()) } returns Unit

        val viewModel = get<LibraryViewModel>()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.reorder(10, 2)
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify(exactly = 0) { mockRepository.reorder(any(), any()) }
    }

    @Test
    fun `reorder does nothing when to index is out of bounds`() = runTest(testDispatcher) {
        coEvery { mockRepository.reorder(any(), any()) } returns Unit

        val viewModel = get<LibraryViewModel>()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.reorder(0, 10)
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify(exactly = 0) { mockRepository.reorder(any(), any()) }
    }

    @Test
    fun `bulkDelete deletes images and removes from selection`() = runTest(testDispatcher) {
        coEvery { mockRepository.bulkDelete(any()) } returns Unit

        val viewModel = get<LibraryViewModel>()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.selection.value.onToggle(1L)
        viewModel.selection.value.onToggle(2L)
        assertEquals(setOf(1L, 2L), viewModel.selection.value.selectedIds)

        viewModel.bulkDelete(setOf(1L, 2L))
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { mockRepository.bulkDelete(setOf(1L, 2L)) }
        assertEquals(emptySet<Long>(), viewModel.selection.value.selectedIds)
    }

    @Test
    fun `bulkDelete with empty selection does nothing`() = runTest(testDispatcher) {
        coEvery { mockRepository.bulkDelete(any()) } returns Unit

        val viewModel = get<LibraryViewModel>()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.bulkDelete(setOf(1L, 2L))
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify(exactly = 0) { mockRepository.bulkDelete(any()) }
    }

    @Test
    fun `bulkAddTag adds tag to selected images`() = runTest(testDispatcher) {
        coEvery { mockRepository.bulkAddTag(any(), any()) } returns Unit

        val viewModel = get<LibraryViewModel>()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.selection.value.onToggle(1L)
        viewModel.selection.value.onToggle(2L)

        viewModel.bulkAddTag(100L)
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { mockRepository.bulkAddTag(setOf(1L, 2L), 100L) }
    }

    @Test
    fun `bulkAddTag with empty selection does nothing`() = runTest(testDispatcher) {
        coEvery { mockRepository.bulkAddTag(any(), any()) } returns Unit

        val viewModel = get<LibraryViewModel>()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.bulkAddTag(100L)
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify(exactly = 0) { mockRepository.bulkAddTag(any(), any()) }
    }

    @Test
    fun `toggleSelection adds and removes ids correctly`() = runTest(testDispatcher) {
        val viewModel = get<LibraryViewModel>()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.selection.value.onToggle(1L)
        assertEquals(setOf(1L), viewModel.selection.value.selectedIds)

        viewModel.selection.value.onToggle(2L)
        assertEquals(setOf(1L, 2L), viewModel.selection.value.selectedIds)

        viewModel.selection.value.onToggle(1L)
        assertEquals(setOf(2L), viewModel.selection.value.selectedIds)

        viewModel.selection.value.onToggle(2L)
        assertEquals(emptySet<Long>(), viewModel.selection.value.selectedIds)
    }
}
