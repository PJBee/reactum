// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.source.local

import android.content.Context
import android.net.Uri
import app.pjb.reactum.lib.data.entity.Image
import app.pjb.reactum.lib.data.entity.ImageWithTags
import app.pjb.reactum.lib.data.entity.Tag
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.lib.data.store.ImageFileStore
import app.pjb.reactum.source.api.Capability
import app.pjb.reactum.source.api.SourceImage
import app.pjb.reactum.source.api.SourceResult
import io.mockk.*
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("unused")
@RunWith(RobolectricTestRunner::class)
class LocalLibrarySourceTest {

    private val mockRepo: ImageRepository = mockk()
    private val mockFileStore: ImageFileStore = mockk()
    private val mockContext: Context = mockk()
    private lateinit var source: LocalLibrarySource

    @Before
    fun setUp() {
        mockkStatic(Uri::class)
        every { Uri.parse(any<String>()) } answers { Uri.Builder().scheme("content").authority("mock.provider").path(nextPath()).build() }
        source = LocalLibrarySource(mockRepo, mockFileStore)
    }

    @After
    fun tearDown() {
        // Release the static Uri stub so it doesn't leak into other tests in the suite.
        unmockkStatic(Uri::class)
    }

    private var pathIndex = 0
    private fun nextPath(): String = "path-$pathIndex++"

    @Test
    fun `source has correct id`() {
        assertEquals("local", source.id)
    }

    @Test
    fun `source has correct display name`() {
        assertEquals("Library", source.displayName)
    }

    @Test
    fun `source has null icon res`() {
        assertNull(source.iconRes)
    }

    @Test
    fun `source has browse and show_tag_filter capabilities`() {
        assertEquals(setOf(Capability.BROWSE, Capability.SHOW_TAG_FILTER), source.capabilities)
    }

    @Test
    fun `browse delegates to search with empty query`() = runBlocking {
        val images = listOf(
            ImageWithTags(
                Image(id = 1L, fileName = "a.jpg", displayName = "A", importedAt = 0L, sortOrder = 0,
                    width = 100, height = 100, mimeType = "image/jpeg"),
                emptyList(),
            ),
        )
        coEvery { mockRepo.observeAll() } returns flowOf(images)
        coEvery { mockFileStore.providerUriFor(any()) } returns Uri.parse("content://provider/a.jpg")

        val result = source.browse(0)

        assertNotNull(result)
        assertEquals(1, result.items.size)
        assertEquals("a.jpg", result.items[0].remoteId)
        coVerify { mockRepo.observeAll() }
    }

    @Test
    fun `search returns all images when query is blank`() = runBlocking {
        val images = listOf(
            ImageWithTags(
                Image(id = 1L, fileName = "a.jpg", displayName = "Alpha", importedAt = 0L, sortOrder = 0,
                    width = 100, height = 100, mimeType = "image/jpeg"),
                emptyList(),
            ),
            ImageWithTags(
                Image(id = 2L, fileName = "b.jpg", displayName = "Beta", importedAt = 0L, sortOrder = 1,
                    width = 100, height = 100, mimeType = "image/jpeg"),
                emptyList(),
            ),
        )
        coEvery { mockRepo.observeAll() } returns flowOf(images)
        coEvery { mockFileStore.providerUriFor(any()) } returns Uri.parse("content://provider/file.jpg")

        val result = source.search("", 0)

        assertEquals(2, result.items.size)
        assertNull(result.nextPage)
    }

    @Test
    fun `search filters images by display name case insensitive`() = runBlocking {
        val images = listOf(
            ImageWithTags(
                Image(id = 1L, fileName = "a.jpg", displayName = "Vacation Photo", importedAt = 0L, sortOrder = 0,
                    width = 100, height = 100, mimeType = "image/jpeg"),
                emptyList(),
            ),
            ImageWithTags(
                Image(id = 2L, fileName = "b.jpg", displayName = "Birthday", importedAt = 0L, sortOrder = 1,
                    width = 100, height = 100, mimeType = "image/jpeg"),
                emptyList(),
            ),
        )
        coEvery { mockRepo.observeAll() } returns flowOf(images)
        coEvery { mockFileStore.providerUriFor(any()) } returns Uri.parse("content://provider/file.jpg")

        val result = source.search("vacation", 0)

        assertEquals(1, result.items.size)
        assertEquals("a.jpg", result.items[0].remoteId)
    }

    @Test
    fun `search filters images by tag name case insensitive`() = runBlocking {
        val tag = Tag(id = 1L, name = "Family")
        val images = listOf(
            ImageWithTags(
                Image(id = 1L, fileName = "a.jpg", displayName = "Photo", importedAt = 0L, sortOrder = 0,
                    width = 100, height = 100, mimeType = "image/jpeg"),
                listOf(tag),
            ),
            ImageWithTags(
                Image(id = 2L, fileName = "b.jpg", displayName = "Other", importedAt = 0L, sortOrder = 1,
                    width = 100, height = 100, mimeType = "image/jpeg"),
                emptyList(),
            ),
        )
        coEvery { mockRepo.observeAll() } returns flowOf(images)
        coEvery { mockFileStore.providerUriFor(any()) } returns Uri.parse("content://provider/file.jpg")

        val result = source.search("family", 0)

        assertEquals(1, result.items.size)
        assertEquals("a.jpg", result.items[0].remoteId)
    }

    @Test
    fun `search returns empty list when no matches`() = runBlocking {
        val images = listOf(
            ImageWithTags(
                Image(id = 1L, fileName = "a.jpg", displayName = "Alpha", importedAt = 0L, sortOrder = 0,
                    width = 100, height = 100, mimeType = "image/jpeg"),
                emptyList(),
            ),
        )
        coEvery { mockRepo.observeAll() } returns flowOf(images)
        coEvery { mockFileStore.providerUriFor(any()) } returns Uri.parse("content://provider/file.jpg")

        val result = source.search("nonexistent", 0)

        assertEquals(0, result.items.size)
    }

    @Test
    fun `materialize returns provider uri for source image`() = runBlocking {
        val expectedUri = Uri.parse("content://app.pjb.reactum.fileprovider/images/abc-123.jpg")
        coEvery { mockFileStore.providerUriFor("abc-123.jpg") } returns expectedUri

        val item = SourceImage(
            sourceId = "local",
            remoteId = "abc-123.jpg",
            previewUri = Uri.parse("preview://test"),
            mimeType = "image/jpeg",
            attribution = "Test",
        )

        val result = source.materialize(item)

        assertEquals(expectedUri, result)
        coVerify { mockFileStore.providerUriFor("abc-123.jpg") }
    }
}
