package rocks.gorjan.gokixp.apps.wmp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WmpSkinTest {

    @Test
    fun `at its normal size nothing is stretched`() {
        for (span in WmpSkin.spans(100, intArrayOf(40), 2f, 200)) {
            assertEquals(2 * span.srcStart, span.dstStart)
            assertEquals(2 * span.srcEnd, span.dstEnd)
        }
    }

    @Test
    fun `only the growing pixel takes the extra room`() {
        assertEquals(
            listOf(SkinSpan(0, 40, 0, 80), SkinSpan(40, 41, 80, 132), SkinSpan(41, 100, 132, 250)),
            WmpSkin.spans(100, intArrayOf(40), 2f, 250)
        )
    }

    @Test
    fun `several growing pixels share the extra room`() {
        val spans = WmpSkin.spans(100, intArrayOf(20, 80), 1f, 160)
        assertEquals(listOf(20, 31, 59, 31, 19), spans.map { it.dstEnd - it.dstStart })
    }

    @Test
    fun `the bands of every skin cover it without gaps`() {
        for (skin in WmpSkin.entries) {
            assertEquals(0, skin.bands.first().top)
            assertEquals(skin.height, skin.bands.last().bottom)
            skin.bands.zipWithNext { a, b -> assertEquals(a.bottom, b.top) }
            assertTrue(skin.growRow in 0 until skin.height)
            for (band in skin.bands) assertTrue(band.growColumns.all { it in 0 until skin.width })
        }
    }
}
