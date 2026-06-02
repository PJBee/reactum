// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.source.api

import android.net.Uri
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ImageSourceRegistryTest {

    @Test
    fun `get returns null when no sources registered`() {
        val registry = ImageSourceRegistry()
        assertNull(registry.get("local"))
    }

    @Test
    fun `register adds source and get retrieves it`() {
        val registry = ImageSourceRegistry()
        val source = object : ImageSource {
            override val id = "test"
            override val displayName = "Test Source"
            override val iconRes: Int? = null
            override val capabilities: Set<Capability> = emptySet()
            override suspend fun search(query: String, page: Int): SourceResult = SourceResult(emptyList())
            override suspend fun materialize(item: SourceImage): Uri = Uri.parse("file://test")
        }
        registry.register(source)

        val retrieved = registry.get("test")
        assertNotNull(retrieved)
        assertEquals("test", retrieved.id)
        assertEquals("Test Source", retrieved.displayName)
    }

    @Test
    fun `register adds multiple sources`() {
        val registry = ImageSourceRegistry()
        registry.register(createTestSource("a", "Source A"))
        registry.register(createTestSource("b", "Source B"))

        assertEquals(2, registry.sources.value.size)
        assertNotNull(registry.get("a"))
        assertNotNull(registry.get("b"))
        assertNull(registry.get("c"))
    }

    @Test
    fun `sources flow is empty initially`() = runBlocking {
        val registry = ImageSourceRegistry()
        assertEquals(0, registry.sources.value.size)
    }

    @Test
    fun `sources flow updates after register`() = runBlocking {
        val registry = ImageSourceRegistry()
        registry.register(createTestSource("x", "X"))
        assertEquals(1, registry.sources.value.size)
        assertEquals("x", registry.sources.value[0].id)
    }

    @Test
    fun `get returns null for non-existent id`() {
        val registry = ImageSourceRegistry()
        registry.register(createTestSource("exists", "Exists"))
        assertNull(registry.get("does-not-exist"))
    }

    private fun createTestSource(id: String, displayName: String): ImageSource = object : ImageSource {
        override val id = id
        override val displayName = displayName
        override val iconRes: Int? = null
        override val capabilities: Set<Capability> = emptySet()
        override suspend fun search(query: String, page: Int): SourceResult = SourceResult(emptyList())
        override suspend fun materialize(item: SourceImage): Uri = Uri.parse("file://test")
    }
}
