package rocks.gorjan.gokixp.fold

import android.graphics.drawable.ColorDrawable
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import rocks.gorjan.gokixp.DesktopIcon
import rocks.gorjan.gokixp.cell
import rocks.gorjan.gokixp.pageIn
import rocks.gorjan.gokixp.readSlotFields
import rocks.gorjan.gokixp.setCell
import rocks.gorjan.gokixp.setPageIn
import rocks.gorjan.gokixp.slotFields

class IconSlotJsonTest {

    private fun icon() = DesktopIcon("Notepad", "pkg", ColorDrawable(), 0f, 0f, id = "id")

    private fun viaJson(fields: Map<String, Any?>): Map<String, Any> {
        val json = Gson().toJson(fields)
        return Gson().fromJson(json, object : TypeToken<Map<String, Any>>() {}.type)
    }

    @Test
    fun `old data without inner fields loads as empty cells on the first desktop`() {
        val old = viaJson(mapOf("portraitGridIndex" to 3, "landscapeGridIndex" to 5, "portraitPage" to 1))
        val icon = icon()
        icon.readSlotFields(old)
        assertEquals(3, icon.cell(LayoutSlot.COVER_PORTRAIT))
        assertEquals(5, icon.cell(LayoutSlot.COVER_LANDSCAPE))
        assertEquals(1, icon.pageIn(LayoutSlot.COVER_PORTRAIT))
        assertEquals(0, icon.pageIn(LayoutSlot.COVER_LANDSCAPE))
        assertNull(icon.cell(LayoutSlot.INNER_PORTRAIT))
        assertNull(icon.cell(LayoutSlot.INNER_LANDSCAPE))
        assertEquals(0, icon.pageIn(LayoutSlot.INNER_PORTRAIT))
        assertEquals(0, icon.pageIn(LayoutSlot.INNER_LANDSCAPE))
    }

    @Test
    fun `every slot round-trips through json`() {
        val saved = icon()
        for ((i, slot) in LayoutSlot.values().withIndex()) {
            saved.setCell(slot, 10 + i)
            saved.setPageIn(slot, 1 + i)
        }
        val loaded = icon()
        loaded.readSlotFields(viaJson(saved.slotFields()))
        for (slot in LayoutSlot.values()) {
            assertEquals(saved.cell(slot), loaded.cell(slot))
            assertEquals(saved.pageIn(slot), loaded.pageIn(slot))
        }
    }

    @Test
    fun `negative pages become the first desktop`() {
        val icon = icon()
        icon.readSlotFields(viaJson(mapOf("portraitPage" to -2, "innerPortraitPage" to -1)))
        assertEquals(0, icon.pageIn(LayoutSlot.COVER_PORTRAIT))
        assertEquals(0, icon.pageIn(LayoutSlot.INNER_PORTRAIT))
    }
}
