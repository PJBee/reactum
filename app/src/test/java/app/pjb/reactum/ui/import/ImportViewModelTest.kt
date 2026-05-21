package app.pjb.reactum.ui.import

import android.content.Context
import android.net.Uri
import app.pjb.reactum.lib.data.entity.Tag
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.lib.data.store.ImageFileStore
import app.pjb.reactum.lib.data.prefs.AppPrefs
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
import org.koin.test.get
import org.robolectric.RobolectricTestRunner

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

    @Test
    fun `init populates items from uris`() {
        val uris = listOf("content://uri1", "content://uri2")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = get<ImportViewModel>(extraArgs = mapOf("uris" to uris))
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(2, viewModel.items.size)
        assertEquals("content://uri1", viewModel.items[0].uri)
        assertEquals("content://uri2", viewModel.items[1].uri)
    }

    @Test
    fun `init creates items with empty tag ids`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = get<ImportViewModel>(extraArgs = mapOf("uris" to uris))
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(emptySet<Long>(), viewModel.items[0].tagIds)
    }

    @Test
    fun `updateDisplayName updates the item at given index`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = get<ImportViewModel>(extraArgs = mapOf("uris" to uris))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.updateDisplayName(0, "New Name")
        assertEquals("New Name", viewModel.items[0].displayName)
    }

    @Test
    fun `updateDisplayName does nothing for out of bounds index`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = get<ImportViewModel>(extraArgs = mapOf("uris" to uris))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.updateDisplayName(5, "New Name")
        assertEquals("image_", viewModel.items[0].displayName.substring(0, 6))
    }

    @Test
    fun `updateTagIds updates the item at given index`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = get<ImportViewModel>(extraArgs = mapOf("uris" to uris))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.updateTagIds(0, setOf(1L, 2L))
        assertEquals(setOf(1L, 2L), viewModel.items[0].tagIds)
    }

    @Test
    fun `setSameTagsForAll toggles the flag`() {
        val uris = listOf("content://uri1")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = get<ImportViewModel>(extraArgs = mapOf("uris" to uris))
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(false, viewModel.sameTagsForAll.value)
        viewModel.setSameTagsForAll(true)
        assertEquals(true, viewModel.sameTagsForAll.value)
    }

    @Test
    fun `getEffectiveTagIds returns item tag ids when sameTagsForAll is false`() {
        val uris = listOf("content://uri1", "content://uri2")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"

        val viewModel = get<ImportViewModel>(extraArgs = mapOf("uris" to uris))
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

        val viewModel = get<ImportViewModel>(extraArgs = mapOf("uris" to uris))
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

        val viewModel = get<ImportViewModel>(extraArgs = mapOf("uris" to uris))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.updateDisplayName(0, "My Photo")
        viewModel.save()
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { mockRepository.import(uri = any(), displayName = "My Photo", tagIds = emptySet()) }
    }

    @Test
    fun `save applies same tags to all items when sameTagsForAll is true`() = runTest(testDispatcher) {
        val uris = listOf("content://uri1", "content://uri2")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"
        coEvery { mockRepository.import(any(), any(), any()) } returns Unit

        val viewModel = get<ImportViewModel>(extraArgs = mapOf("uris" to uris))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.setSameTagsForAll(true)
        viewModel.updateTagIds(0, setOf(100L))
        viewModel.updateDisplayName(0, "Photo1")
        viewModel.updateDisplayName(1, "Photo2")
        viewModel.save()
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { mockRepository.import(any(), displayName = "Photo1", tagIds = setOf(100L)) }
        coVerify { mockRepository.import(any(), displayName = "Photo2", tagIds = setOf(100L)) }
    }

    @Test
    fun `save applies individual tags when sameTagsForAll is false`() = runTest(testDispatcher) {
        val uris = listOf("content://uri1", "content://uri2")
        every { mockContext.contentResolver.getType(any<Uri>()) } returns "image/jpeg"
        coEvery { mockRepository.import(any(), any(), any()) } returns Unit

        val viewModel = get<ImportViewModel>(extraArgs = mapOf("uris" to uris))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.updateTagIds(0, setOf(100L))
        viewModel.updateTagIds(1, setOf(200L))
        viewModel.updateDisplayName(0, "Photo1")
        viewModel.updateDisplayName(1, "Photo2")
        viewModel.save()
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify { mockRepository.import(any(), displayName = "Photo1", tagIds = setOf(100L)) }
        coVerify { mockRepository.import(any(), displayName = "Photo2", tagIds = setOf(200L)) }
    }
}
