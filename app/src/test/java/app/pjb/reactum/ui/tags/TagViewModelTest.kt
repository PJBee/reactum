// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.ui.tags

import app.pjb.reactum.lib.compose.model.TagUiModel
import app.pjb.reactum.lib.data.entity.Tag
import app.pjb.reactum.lib.data.entity.TagWithCount
import app.pjb.reactum.lib.data.repository.ImageRepository
import io.mockk.coEvery
import io.mockk.coVerify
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
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.get
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class TagViewModelTest : KoinTest {

    private val testDispatcher = StandardTestDispatcher()
    private val mockRepository: ImageRepository = mockk()

    private val testModule = module {
        single { mockRepository }
        viewModel { TagViewModel(get()) }
    }

    @Before
    fun setUp() {
        startKoin { modules(testModule) }
        Dispatchers.setMain(testDispatcher)
        coEvery { mockRepository.observeTagsWithImageCount() } returns flowOf(emptyList())
        coEvery { mockRepository.observeAll() } returns flowOf(emptyList())
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @After
    fun tearDown() {
        stopKoin()
        Dispatchers.resetMain()
    }

    @Test
    fun `tags flow is empty initially`() {
        val viewModel = get<TagViewModel>()
        assertEquals(emptyList<TagUiModel>(), viewModel.tags.value)
    }

    @Test
    fun `tags flow emits repository tags with counts`() = runTest(testDispatcher) {
        val tagsWithCount = listOf(
            TagWithCount(Tag(id = 1L, name = "vacation"), imageCount = 5),
            TagWithCount(Tag(id = 2L, name = "family"), imageCount = 3),
        )
        coEvery { mockRepository.observeTagsWithImageCount() } returns flowOf(tagsWithCount)
        testDispatcher.scheduler.advanceUntilIdle()

        val viewModel = get<TagViewModel>()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, viewModel.tags.value.size)
        assertEquals("vacation", viewModel.tags.value[0].name)
        assertEquals(5, viewModel.tags.value[0].imageCount)
        assertEquals(3, viewModel.tags.value[1].imageCount)
    }

    @Test
    fun `tag with zero images has imageCount zero`() = runTest(testDispatcher) {
        val tagsWithCount = listOf(
            TagWithCount(Tag(id = 1L, name = "empty-tag"), imageCount = 0),
        )
        coEvery { mockRepository.observeTagsWithImageCount() } returns flowOf(tagsWithCount)
        testDispatcher.scheduler.advanceUntilIdle()

        val viewModel = get<TagViewModel>()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(0, viewModel.tags.value[0].imageCount)
    }

    @Test
    fun `tag with multiple images has correct count`() = runTest(testDispatcher) {
        val tagsWithCount = listOf(
            TagWithCount(Tag(id = 1L, name = "photos"), imageCount = 42),
        )
        coEvery { mockRepository.observeTagsWithImageCount() } returns flowOf(tagsWithCount)
        testDispatcher.scheduler.advanceUntilIdle()

        val viewModel = get<TagViewModel>()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(42, viewModel.tags.value[0].imageCount)
    }

    @Test
    fun `create calls repository insertTag`() = runTest(testDispatcher) {
        coEvery { mockRepository.insertTag(any()) } returns 42L

        val viewModel = get<TagViewModel>()
        val result = viewModel.create("new-tag")
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(42L, result)
        coVerify { mockRepository.insertTag("new-tag") }
    }

    @Test
    fun `rename calls repository renameTag`() = runTest(testDispatcher) {
        coEvery { mockRepository.renameTag(any(), any()) } returns Unit

        val viewModel = get<TagViewModel>()
        viewModel.rename(1L, "updated-name")
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { mockRepository.renameTag(1L, "updated-name") }
    }

    @Test
    fun `rename does nothing for negative tag ID`() = runTest(testDispatcher) {
        coEvery { mockRepository.renameTag(any(), any()) } returns Unit

        val viewModel = get<TagViewModel>()
        viewModel.rename(-1L, "updated-name")
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify(exactly = 0) { mockRepository.renameTag(any(), any()) }
    }

    @Test
    fun `delete calls repository deleteTag`() = runTest(testDispatcher) {
        coEvery { mockRepository.deleteTag(any()) } returns Unit

        val viewModel = get<TagViewModel>()
        viewModel.delete(1L)
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { mockRepository.deleteTag(1L) }
    }

    @Test
    fun `delete does nothing for negative tag ID`() = runTest(testDispatcher) {
        coEvery { mockRepository.deleteTag(any()) } returns Unit

        val viewModel = get<TagViewModel>()
        viewModel.delete(-1L)
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify(exactly = 0) { mockRepository.deleteTag(any()) }
    }
}
