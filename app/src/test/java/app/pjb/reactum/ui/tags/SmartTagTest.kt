// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.ui.tags

import app.pjb.reactum.lib.data.entity.SmartTag
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class SmartTagTest {

    @Test
    fun `SmartTag IDs have correct negative values`() {
        assertEquals(-1L, SmartTag.ID_ALL)
        assertEquals(-2L, SmartTag.ID_GIFS)
    }

    @Test
    fun `SmartTag names are correct`() {
        assertEquals("All", SmartTag.ALL.tag.name)
        assertEquals("GIFs", SmartTag.GIFS.tag.name)
    }

    @Test
    fun `SmartTag type is smart`() {
        assertEquals("smart", SmartTag.ALL.tag.type)
        assertEquals("smart", SmartTag.GIFS.tag.type)
    }

    @Test
    fun `SmartTag type constant equals tag type`() {
        assertEquals("smart", SmartTag.TYPE)
        assertEquals(SmartTag.TYPE, SmartTag.ALL.tag.type)
        assertEquals(SmartTag.TYPE, SmartTag.GIFS.tag.type)
    }

    @Test
    fun `ALL matches returns true for any mime type`() {
        assertTrue(SmartTag.ALL.matches("image/jpeg"))
        assertTrue(SmartTag.ALL.matches("video/mp4"))
    }

    @Test
    fun `ALL matches returns true for null mime type`() {
        assertTrue(SmartTag.ALL.matches(null))
    }

    @Test
    fun `GIFS matches returns true for image gif`() {
        assertTrue(SmartTag.GIFS.matches("image/gif"))
    }

    @Test
    fun `GIFS matches returns true for video mime types`() {
        assertTrue(SmartTag.GIFS.matches("video/mp4"))
    }

    @Test
    fun `GIFS matches returns false for image jpeg`() {
        assertFalse(SmartTag.GIFS.matches("image/jpeg"))
    }

    @Test
    fun `GIFS matches returns false for null`() {
        assertFalse(SmartTag.GIFS.matches(null))
    }
}
