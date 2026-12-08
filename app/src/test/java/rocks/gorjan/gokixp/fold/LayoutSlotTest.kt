package rocks.gorjan.gokixp.fold

import org.junit.Assert.assertEquals
import org.junit.Test

class LayoutSlotTest {

    @Test
    fun `a tablet that does not fold stays on the cover slots`() {
        assertEquals(LayoutSlot.COVER_PORTRAIT, LayoutSlot.of(false, 800, false))
        assertEquals(LayoutSlot.COVER_LANDSCAPE, LayoutSlot.of(false, 800, true))
    }

    @Test
    fun `a foldable switches to the inner slots at 600dp`() {
        assertEquals(LayoutSlot.COVER_PORTRAIT, LayoutSlot.of(true, 599, false))
        assertEquals(LayoutSlot.INNER_PORTRAIT, LayoutSlot.of(true, 600, false))
    }

    @Test
    fun `landscape picks the landscape slot of its screen`() {
        assertEquals(LayoutSlot.COVER_LANDSCAPE, LayoutSlot.of(true, 380, true))
        assertEquals(LayoutSlot.INNER_LANDSCAPE, LayoutSlot.of(true, 700, true))
    }

    @Test
    fun `the cover screen keeps the bare key so existing data stays valid`() {
        assertEquals("agent_x", profileKey("agent_x", ScreenProfile.COVER))
        assertEquals("agent_x@INNER", profileKey("agent_x", ScreenProfile.INNER))
    }

    @Test
    fun `clampInto pulls a view back inside the area`() {
        assertEquals(Pair(900f, 1800f), clampInto(900f, 2100f, 200, 200, 1800, 2000))
        assertEquals(Pair(0f, 10f), clampInto(-5f, 10f, 50, 50, 100, 100))
    }

    @Test
    fun `clampInto puts a view wider than the area at zero`() {
        assertEquals(0f, clampInto(10f, 10f, 300, 50, 100, 100).first, 0f)
    }
}
