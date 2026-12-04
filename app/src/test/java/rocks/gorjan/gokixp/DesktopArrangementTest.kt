package rocks.gorjan.gokixp

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DesktopArrangementTest {

    private fun restored(current: String, remembered: String) =
        JsonParser.parseString(DesktopArrangement.restore(current, remembered)).asJsonArray.map { it.asJsonObject }

    @Test
    fun `icons go back to their remembered cells and keep everything else`() {
        val icon = restored(
            """[{"id":"a","name":"New name","portraitGridIndex":0,"portraitPage":1}]""",
            """[{"id":"a","name":"Old name","portraitGridIndex":8,"portraitPage":0}]"""
        ).single()
        assertEquals(8, icon["portraitGridIndex"].asInt)
        assertEquals(0, icon["portraitPage"].asInt)
        assertEquals("New name", icon["name"].asString)
    }

    @Test
    fun `removed icons stay away and new ones have no cell yet`() {
        val icons = restored(
            """[{"id":"new","portraitGridIndex":3}]""",
            """[{"id":"gone","portraitGridIndex":3}]"""
        )
        assertEquals("new", icons.single()["id"].asString)
        assertFalse(icons.single().has("portraitGridIndex"))
    }

    @Test
    fun `an icon put into a folder since stays in it`() {
        val icon = restored(
            """[{"id":"a","parentFolderId":"f","portraitGridIndex":1}]""",
            """[{"id":"a","portraitGridIndex":5}]"""
        ).single()
        assertEquals("f", icon["parentFolderId"].asString)
        assertFalse(icon.has("portraitGridIndex"))
    }
}
