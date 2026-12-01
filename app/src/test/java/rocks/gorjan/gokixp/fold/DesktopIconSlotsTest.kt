package rocks.gorjan.gokixp.fold

import android.graphics.drawable.ColorDrawable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import rocks.gorjan.gokixp.DesktopIcon
import rocks.gorjan.gokixp.cell
import rocks.gorjan.gokixp.clearCells
import rocks.gorjan.gokixp.pageIn
import rocks.gorjan.gokixp.setCell
import rocks.gorjan.gokixp.setPageEverywhere
import rocks.gorjan.gokixp.setPageIn

class DesktopIconSlotsTest {

    private fun icon() = DesktopIcon("Notepad", "pkg", ColorDrawable(), 0f, 0f, id = "id")

    @Test
    fun `setting a cell touches only its own slot`() {
        for (slot in LayoutSlot.values()) {
            val icon = icon()
            icon.setCell(slot, 7)
            for (other in LayoutSlot.values()) {
                assertEquals(if (other == slot) 7 else null, icon.cell(other))
            }
        }
    }

    @Test
    fun `setting a page touches only its own slot`() {
        for (slot in LayoutSlot.values()) {
            val icon = icon()
            icon.setPageIn(slot, 3)
            for (other in LayoutSlot.values()) {
                assertEquals(if (other == slot) 3 else 0, icon.pageIn(other))
            }
        }
    }

    @Test
    fun `cover slots use the original fields`() {
        val icon = icon()
        icon.setCell(LayoutSlot.COVER_PORTRAIT, 4)
        icon.setCell(LayoutSlot.COVER_LANDSCAPE, 5)
        icon.setPageIn(LayoutSlot.COVER_PORTRAIT, 1)
        icon.setPageIn(LayoutSlot.COVER_LANDSCAPE, 2)
        assertEquals(4, icon.portraitGridIndex)
        assertEquals(5, icon.landscapeGridIndex)
        assertEquals(1, icon.portraitPage)
        assertEquals(2, icon.landscapePage)
    }

    @Test
    fun `clearCells empties all four slots`() {
        val icon = icon()
        for (slot in LayoutSlot.values()) icon.setCell(slot, 1)
        icon.clearCells()
        for (slot in LayoutSlot.values()) assertNull(icon.cell(slot))
    }

    @Test
    fun `setPageEverywhere sets all four pages`() {
        val icon = icon()
        icon.setPageEverywhere(2)
        for (slot in LayoutSlot.values()) assertEquals(2, icon.pageIn(slot))
    }
}
