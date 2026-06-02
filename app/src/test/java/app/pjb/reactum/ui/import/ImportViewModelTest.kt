// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.ui.import

import android.content.Context
import android.net.Uri
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.lib.data.store.ImageFileStore
import app.pjb.reactum.lib.data.prefs.AppPrefs
import app.pjb.reactum.ui.mapping.toUiModel
import io.mockk.coEvery
import io.mockk.coVerify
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
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse
import kotlin.test.assertNull
import app.pjb.reactum.lib.data.entity.SmartTag

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ImportViewModelTest : KoinTest {

    private val testDispatcher = StandardTestDispatcher()
    private val mockRepository: ImageRepository = mockk()
    private val mockFileStore: ImageFileStore = mockk()
    private val mockPrefs: AppPrefs = mockk()
    private val mockContext: Context = mockk()

    private val testModule = module {
        single { mockRepository }
        single { mockFileStore }
        single { mockPrefs }
        single { mockContext }
    }

    @Before
    fun setUp() {
        startKoin { modules(testModule) }
        Dispatchers.setMain(testDispatcher)
        coEvery { mockRepository.observeTags() } returns flowOf(emptyList())
        every { mockRepository.observeTagsWithSmart() } returns
            flowOf(listOf(SmartTag.ALL.tag, SmartTag.GIFS.tag))
        coEvery { mockRepository.getTags() } returns emptyList()
        every { mockPrefs.defaultTagId } returns flowOf(null)
        every { mockContext.contentResolver } returns mockk()
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @After
    fun tearDown() {
        stopKoin()
        Dispatchers.resetMain()
    }

    private fun createViewModel(uris: List<String>): ImportViewModel {
        return ImportViewModel(
            context = mockContext,
            repository = mockRepository,
            fileStore = mockFileStore,
            prefs = mockPrefs,
            uris = uris,
        )
    }

    @Test
    fun `init populates items from uris`() {
        val uris = listOf("content://uri1", "content://uri2")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(2, viewModel.items.value.size)
        assertEquals("content://uri1", viewModel.items.value[0].uri)
        assertEquals("content://uri2", viewModel.items.value[1].uri)
    }

    @Test
    fun `init creates items with empty tag ids`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(emptySet<Long>(), viewModel.items.value[0].tagIds)
    }

    @Test
    fun `updateDisplayName updates the item at given index`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.updateDisplayName(0, "New Name")
        assertEquals("New Name", viewModel.items.value[0].displayName)
    }

    @Test
    fun `updateDisplayName does nothing for out of bounds index`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.updateDisplayName(5, "New Name")
        assertTrue(viewModel.items.value[0].displayName.startsWith("image_"))
    }

    @Test
    fun `updateTagIds updates the item at given index`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.updateTagIds(0, setOf(1L, 2L))
        assertEquals(setOf(1L, 2L), viewModel.items.value[0].tagIds)
    }

    @Test
    fun `setSameTagsForAll toggles the flag`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(false, viewModel.sameTagsForAll.value)
        viewModel.setSameTagsForAll(true)
        assertEquals(true, viewModel.sameTagsForAll.value)
    }

    @Test
    fun `getEffectiveTagIds returns item tag ids when sameTagsForAll is false`() {
        val uris = listOf("content://uri1", "content://uri2")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.updateTagIds(0, setOf(10L))
        viewModel.updateTagIds(1, setOf(20L))

        assertEquals(setOf(10L), viewModel.getEffectiveTagIds(0))
        assertEquals(setOf(20L), viewModel.getEffectiveTagIds(1))
    }

    @Test
    fun `getEffectiveTagIds returns first item tag ids when sameTagsForAll is true`() {
        val uris = listOf("content://uri1", "content://uri2")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.setSameTagsForAll(true)
        viewModel.updateTagIds(0, setOf(10L, 20L))
        viewModel.updateTagIds(1, setOf(99L))

        assertEquals(setOf(10L, 20L), viewModel.getEffectiveTagIds(0))
        assertEquals(setOf(10L, 20L), viewModel.getEffectiveTagIds(1))
    }

    @Test
    fun `save delegates to repository for each item`() = runTest(testDispatcher) {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"
        coEvery { mockRepository.import(any(), any(), any()) } returns Unit

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.updateDisplayName(0, "My Photo")
        viewModel.save()
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { mockRepository.import(any(), displayName = "My Photo", tagIds = setOf(SmartTag.ID_ALL)) }
    }

    @Test
    fun `save applies same tags to all items when sameTagsForAll is true`() = runTest(testDispatcher) {
        val uris = listOf("content://uri1", "content://uri2")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"
        coEvery { mockRepository.import(any(), any(), any()) } returns Unit

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.setSameTagsForAll(true)
        viewModel.updateTagIds(0, setOf(100L))
        viewModel.updateDisplayName(0, "Photo1")
        viewModel.updateDisplayName(1, "Photo2")
        viewModel.save()
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { mockRepository.import(any(), displayName = "Photo1", tagIds = setOf(100L, SmartTag.ID_ALL)) }
        coVerify { mockRepository.import(any(), displayName = "Photo2", tagIds = setOf(100L, SmartTag.ID_ALL)) }
    }

    @Test
    fun `replaceImage updates item URI and sets imageReplaced to true`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.replaceImage(0, "content://new")
        assertEquals("content://new", viewModel.items.value[0].uri)
        assertTrue(viewModel.items.value[0].imageReplaced)
    }

    @Test
    fun `replaceImage does nothing for out of bounds index`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        val originalUri = viewModel.items.value[0].uri
        viewModel.replaceImage(99, "content://x")
        assertEquals(originalUri, viewModel.items.value[0].uri)
        assertFalse(viewModel.items.value[0].imageReplaced)
    }

    @Test
    fun `getSmartTagSuggestions returns ALL for jpeg`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        val suggestions = viewModel.getSmartTagSuggestions(0)
        assertEquals(setOf(SmartTag.ID_ALL), suggestions)
    }

    @Test
    fun `getSmartTagSuggestions returns ALL and GIFS for gif`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/gif"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        val suggestions = viewModel.getSmartTagSuggestions(0)
        assertEquals(setOf(SmartTag.ID_ALL, SmartTag.ID_GIFS), suggestions)
    }

    @Test
    fun `getSmartTagSuggestions returns ALL and GIFS for video`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "video/mp4"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        val suggestions = viewModel.getSmartTagSuggestions(0)
        assertTrue(suggestions.contains(SmartTag.ID_ALL))
        assertTrue(suggestions.contains(SmartTag.ID_GIFS))
    }

    @Test
    fun `save merges smart tag suggestions with user tagIds`() = runTest(testDispatcher) {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/gif"
        coEvery { mockRepository.import(any(), any(), any()) } returns Unit

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.updateTagIds(0, setOf(5L))
        viewModel.updateDisplayName(0, "Gif Photo")
        viewModel.save()
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { mockRepository.import(any(), displayName = "Gif Photo", tagIds = setOf(5L, SmartTag.ID_ALL, SmartTag.ID_GIFS)) }
    }

    @Test
    fun `save with sameTagsForAll uses item 0 user tagIds plus each item own smart suggestions`() = runTest(testDispatcher) {
        val uris = listOf("content://uri1", "content://uri2")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"
        coEvery { mockRepository.import(any(), any(), any()) } returns Unit

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.setSameTagsForAll(true)
        viewModel.updateTagIds(0, setOf(5L))
        viewModel.updateDisplayName(0, "Photo1")
        viewModel.updateDisplayName(1, "Photo2")

        viewModel.save()
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { mockRepository.import(any(), displayName = "Photo1", tagIds = setOf(5L, SmartTag.ID_ALL)) }
        coVerify { mockRepository.import(any(), displayName = "Photo2", tagIds = setOf(5L, SmartTag.ID_ALL)) }
    }

    @Test
    fun `tagsWithSmart initial value contains smart tags`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        // Initial value should be the smart tags (default for SharingStarted.Lazily)
        val initialTags = viewModel.tagsWithSmart.value
        assertEquals(2, initialTags.size)
        assertEquals(-1L, initialTags[0].id)
        assertEquals("All", initialTags[0].name)
        assertEquals("smart", initialTags[0].type)
        assertEquals(-2L, initialTags[1].id)
        assertEquals("GIFs", initialTags[1].name)
        assertEquals("smart", initialTags[1].type)
    }

    @Test
    fun `tagsWithSmart smart tags have isSmart=true in UI model`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        val uiModels = viewModel.tagsWithSmart.value.map { it.toUiModel() }
        assertTrue(uiModels[0].isSmart)
        assertTrue(uiModels[1].isSmart)
    }

    @Test
    fun `save applies individual tags when sameTagsForAll is false`() = runTest(testDispatcher) {
        val uris = listOf("content://uri1", "content://uri2")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"
        coEvery { mockRepository.import(any(), any(), any()) } returns Unit

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.updateTagIds(0, setOf(100L))
        viewModel.updateTagIds(1, setOf(200L))
        viewModel.updateDisplayName(0, "Photo1")
        viewModel.updateDisplayName(1, "Photo2")
        viewModel.save()
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { mockRepository.import(any(), displayName = "Photo1", tagIds = setOf(100L, SmartTag.ID_ALL)) }
        coVerify { mockRepository.import(any(), displayName = "Photo2", tagIds = setOf(200L, SmartTag.ID_ALL)) }
    }

    @Test
    fun `reset replaces items with new uris and resets sameTagsForAll`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        // Mutate state
        viewModel.updateDisplayName(0, "Mutated Name")
        viewModel.updateTagIds(0, setOf(99L))
        viewModel.setSameTagsForAll(true)

        // Reset with new URIs
        viewModel.reset(listOf("content://new1", "content://new2"))
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(2, viewModel.items.value.size)
        assertEquals("content://new1", viewModel.items.value[0].uri)
        assertEquals("content://new2", viewModel.items.value[1].uri)
        assertEquals(emptySet<Long>(), viewModel.items.value[0].tagIds)
        assertEquals(emptySet<Long>(), viewModel.items.value[1].tagIds)
        assertEquals(false, viewModel.sameTagsForAll.value)
    }

    @Test
    fun `reset with empty uris yields a single blank placeholder item`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = createViewModel(uris)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.reset(emptyList())
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(1, viewModel.items.value.size)
        val item = viewModel.items.value[0]
        assertEquals("", item.uri)
        assertEquals("", item.displayName)
        assertEquals(emptySet<Long>(), item.tagIds)
        assertEquals(false, viewModel.sameTagsForAll.value)
    }
}
