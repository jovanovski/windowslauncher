package rocks.gorjan.gokixp.taskbar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskbarPlatesTest {

    @Test
    fun `a plate never grows past the maximum`() {
        assertEquals(400, TaskbarPlates.plateWidthPx(1000, 2, 400, 10))
        assertEquals(400, TaskbarPlates.plateWidthPx(1000, 0, 400, 10))
    }

    @Test
    fun `plates share the room equally`() {
        assertEquals(240, TaskbarPlates.plateWidthPx(1000, 4, 400, 10))
    }

    @Test
    fun `everything is shown while it fits`() {
        assertEquals(TaskbarPlates.Shown(2, 3, false), TaskbarPlates.fit(1000, 2, 3, 160, 40))
    }

    @Test
    fun `the oldest apps make room for the chevron`() {
        assertEquals(TaskbarPlates.Shown(2, 1, true), TaskbarPlates.fit(600, 2, 3, 160, 40))
    }

    @Test
    fun `windows go behind the chevron only when there is no room for them`() {
        assertEquals(TaskbarPlates.Shown(1, 0, true), TaskbarPlates.fit(300, 3, 2, 160, 40))
        assertEquals(TaskbarPlates.Shown(0, 0, true), TaskbarPlates.fit(115, 1, 3, 115, 42))
    }

    @Test
    fun `one program on a narrow taskbar needs no chevron`() {
        assertEquals(TaskbarPlates.Shown(1, 0, false), TaskbarPlates.fit(115, 1, 0, 115, 42))
    }

    @Test
    fun `an app launched twice keeps its place`() {
        val apps = RunningApps()
        assertTrue(apps.launched("a"))
        assertTrue(apps.launched("b"))
        assertFalse(apps.launched("a"))
        assertEquals(listOf("a", "b"), apps.packages)
    }

    @Test
    fun `the app unused the longest makes room for a new one`() {
        val apps = RunningApps(limit = 3)
        apps.launched("a")
        apps.launched("b")
        apps.launched("c")
        // Brought back from its plate: no longer the one unused the longest
        assertFalse(apps.launched("a"))
        assertTrue(apps.launched("d"))
        assertEquals(listOf("a", "c", "d"), apps.packages)
    }

    @Test
    fun `the list never holds more than its limit`() {
        val apps = RunningApps()
        repeat(40) { apps.launched("app$it") }
        assertEquals(RunningApps.MAX_APPS, apps.packages.size)
        assertEquals("app39", apps.packages.last())
    }

    @Test
    fun `closing removes only that app`() {
        val apps = RunningApps()
        apps.launched("a")
        apps.launched("b")
        apps.close("a")
        assertEquals(listOf("b"), apps.packages)
    }
}
