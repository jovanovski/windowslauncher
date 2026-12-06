package rocks.gorjan.gokixp.apps.wmp

/** [srcStart] until [srcEnd] of the screenshot is drawn from [dstStart] until [dstEnd] on the screen. */
data class SkinSpan(val srcStart: Int, val srcEnd: Int, val dstStart: Int, val dstEnd: Int)

/**
 * How a player's screenshot grows with its window. All of it keeps its size except single plain
 * rows and columns, which are repeated to fill the extra room. The buttons and the curves between
 * them sit at different places from top to bottom, so every [Band] has its own columns.
 *
 * Everything is in pixels of the screenshot.
 */
enum class WmpSkin(val width: Int, val height: Int, val growRow: Int, val bands: List<Band>) {
    XP(
        665, 417, 298, listOf(
            Band(0, 313, 270),      // title curve, task pane, video
            Band(313, 369, 323),    // bar below the video, seek bar
            Band(369, 417, 497)     // transport buttons
        )
    ),
    VISTA(
        665, 451, 218, listOf(
            Band(0, 35, 201, 302, 396, 497, 607),   // the tabs spread out
            Band(35, 386, 208),
            Band(386, 396, 296),
            Band(396, 451, 81, 571)                 // the transport buttons stay in the middle
        )
    ),
    WIN98(
        318, 417, 66, listOf(
            Band(0, 23, 125),
            Band(23, 229, 30),
            Band(229, 247, 125),
            Band(247, 281, 217),    // the volume stays on the right
            Band(281, 417, 125)
        )
    );

    /** The rows from [top] until [bottom] grow at [growColumns], each by the same amount. */
    class Band(val top: Int, val bottom: Int, vararg val growColumns: Int)

    companion object {
        /**
         * Lays [length] source pixels out over [target] screen pixels at [scale]. The pixels at
         * [growAt] take up whatever the scaled length leaves.
         */
        fun spans(length: Int, growAt: IntArray, scale: Float, target: Int): List<SkinSpan> {
            val extra = (target - length * scale).coerceAtLeast(0f)
            val spans = mutableListOf<SkinSpan>()
            var src = 0
            var dst = 0
            fun add(srcEnd: Int, grown: Float) {
                if (srcEnd <= src) return
                val dstEnd = if (srcEnd == length) target else Math.round(srcEnd * scale + grown)
                spans += SkinSpan(src, srcEnd, dst, dstEnd)
                src = srcEnd
                dst = dstEnd
            }
            growAt.forEachIndexed { i, pixel ->
                add(pixel, extra * i / growAt.size)
                add(pixel + 1, extra * (i + 1) / growAt.size)
            }
            add(length, extra)
            return spans
        }
    }
}
