package rocks.gorjan.gokixp

import org.junit.Assert.assertEquals
import org.junit.Test

class UiScaleTest {

    @Test
    fun `values outside 50 to 150 are clamped`() {
        assertEquals(50, UiScale.clamp(-20))
        assertEquals(50, UiScale.clamp(0))
        assertEquals(150, UiScale.clamp(400))
        assertEquals(150, UiScale.clamp(Int.MAX_VALUE))
    }

    @Test
    fun `values snap to steps of 5 and valid ones stay`() {
        for (p in 50..150 step 5) assertEquals(p, UiScale.clamp(p))
        assertEquals(100, UiScale.clamp(101))
        assertEquals(105, UiScale.clamp(103))
    }

    @Test
    fun `100 percent leaves the device density alone`() {
        for (dpi in listOf(120, 240, 420, 440, 560)) assertEquals(dpi, UiScale.densityDpi(dpi, 100))
    }

    @Test
    fun `density follows the percentage from the device base`() {
        assertEquals(210, UiScale.densityDpi(420, 50))
        assertEquals(630, UiScale.densityDpi(420, 150))
        assertEquals(660, UiScale.densityDpi(440, 150))
    }

    @Test
    fun `a bad stored value cannot produce an extreme density`() {
        assertEquals(UiScale.densityDpi(420, 150), UiScale.densityDpi(420, 9999))
        assertEquals(UiScale.densityDpi(420, 50), UiScale.densityDpi(420, -5))
    }

    @Test
    fun `an enlarged window is shrunk to the screen`() {
        assertEquals(1080f / 1417f, UiScale.fit(1417, 1000, 1080, 2000, 1.5f), 0.001f)
        assertEquals(1f, UiScale.fit(900, 1000, 1080, 2000, 1.5f), 0f)
    }

    @Test
    fun `a window is never shrunk below its normal size`() {
        assertEquals(1f, UiScale.fit(1200, 1000, 1080, 2000, 1f), 0f)
        assertEquals(0.8f, UiScale.fit(2000, 1000, 1080, 2000, 1.25f), 0.001f)
    }
}
