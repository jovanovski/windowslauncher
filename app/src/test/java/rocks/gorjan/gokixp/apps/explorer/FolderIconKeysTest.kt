package rocks.gorjan.gokixp.apps.explorer

import org.junit.Assert.assertEquals
import org.junit.Test

class FolderIconKeysTest {
    private fun key(path: String) = FolderIconKeys.keyFor(path)
    private fun stored(vararg entries: Pair<String, String>) = entries.joinToString(";") { "${it.first}:${it.second}" }

    @Test
    fun `a key never contains the separators of the map`() {
        val k = key("/a:b;c%d")
        assertEquals(false, k.contains(":") || k.contains(";"))
    }

    @Test
    fun `move carries the folder and its subfolders`() {
        val before = stored(key("/a/Pic") to "x.png", key("/a/Pic/sub") to "y.png", "com.app" to "z.png")
        val after = stored(key("/a/New") to "x.png", key("/a/New/sub") to "y.png", "com.app" to "z.png")
        assertEquals(
            after.split(";").toSet(),
            FolderIconKeys.move(before, "/a/Pic", "/a/New").split(";").toSet()
        )
    }

    @Test
    fun `move does not touch a folder that only shares the name prefix`() {
        val before = stored(key("/a/Pictures") to "x.png")
        assertEquals(before, FolderIconKeys.move(before, "/a/Pic", "/a/New"))
    }

    @Test
    fun `move replaces what the destination held`() {
        val before = stored(key("/a/Old") to "x.png", key("/a/New/gone") to "y.png")
        assertEquals(stored(key("/a/New") to "x.png"), FolderIconKeys.move(before, "/a/Old", "/a/New"))
    }

    @Test
    fun `remove drops the folder and its subfolders only`() {
        val before = stored(key("/a/Pic") to "x.png", key("/a/Pic/sub") to "y.png", key("/a/Pictures") to "z.png", "com.app" to "w.png")
        assertEquals(
            stored(key("/a/Pictures") to "z.png", "com.app" to "w.png"),
            FolderIconKeys.remove(before, "/a/Pic")
        )
    }

    @Test
    fun `paths with separators survive a move`() {
        val before = stored(key("/a/x:y;z") to "i.png")
        assertEquals(stored(key("/b/x:y;z") to "i.png"), FolderIconKeys.move(before, "/a", "/b"))
    }

    @Test
    fun `an empty map stays empty`() {
        assertEquals("", FolderIconKeys.move("", "/a", "/b"))
        assertEquals("", FolderIconKeys.remove("", "/a"))
    }
}
