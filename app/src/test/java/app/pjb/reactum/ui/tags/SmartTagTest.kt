package app.pjb.reactum.ui.tags

import app.pjb.reactum.lib.data.entity.SmartTag
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SmartTagTest {

    @Test
    fun `SmartTag IDs have correct negative values`() {
        assertEquals(-1L, SmartTag.ID_ALL)
        assertEquals(-2L, SmartTag.ID_GIFS)
    }

    @Test
    fun `SmartTag names are correct`() {
        assertEquals("All", SmartTag.ALL.name)
        assertEquals("GIFs", SmartTag.GIFS.name)
    }

    @Test
    fun `SmartTag type is smart`() {
        assertEquals("smart", SmartTag.ALL.type)
        assertEquals("smart", SmartTag.GIFS.type)
    }

    @Test
    fun `SmartTag type constant equals tag type`() {
        assertEquals("smart", SmartTag.TYPE)
        assertEquals(SmartTag.TYPE, SmartTag.ALL.type)
        assertEquals(SmartTag.TYPE, SmartTag.GIFS.type)
    }
}
