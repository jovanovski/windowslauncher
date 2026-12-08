package rocks.gorjan.gokixp

import android.content.Context
import kotlin.math.roundToInt

/**
 * The "UI size" setting: how much bigger or smaller everything is drawn, as a percentage of the
 * device's own density. The stored value can come from a restored backup, so it is always read
 * through [clamp].
 */
object UiScale {
    const val MIN_PERCENT = 50
    const val MAX_PERCENT = 150
    const val STEP_PERCENT = 5
    const val DEFAULT_PERCENT = 100

    /** Pulls any stored value into 50..150 and onto the slider's steps of 5. */
    fun clamp(percent: Int): Int {
        val inRange = percent.coerceIn(MIN_PERCENT, MAX_PERCENT)
        return MIN_PERCENT + ((inRange - MIN_PERCENT + STEP_PERCENT / 2) / STEP_PERCENT) * STEP_PERCENT
    }

    /** [baseDpi] must be the device's own density, never one that already has this scale applied. */
    fun densityDpi(baseDpi: Int, percent: Int): Int =
        (baseDpi * clamp(percent) / 100f).roundToInt().coerceAtLeast(1)

    /** How much larger than normal [context] draws, 1 for a normal or smaller size. */
    fun enlargement(context: Context): Float =
        (context.resources.displayMetrics.density / context.applicationContext.resources.displayMetrics.density)
            .coerceAtLeast(1f)

    /**
     * What to scale a [width] x [height] window by so it fits in the room there is. Only ever takes
     * back what the [enlargement] added, so nothing is drawn smaller than at 100%.
     */
    fun fit(width: Int, height: Int, roomWidth: Int, roomHeight: Int, enlargement: Float): Float {
        if (width <= 0 || height <= 0 || roomWidth <= 0 || roomHeight <= 0) return 1f
        return minOf(1f, roomWidth.toFloat() / width, roomHeight.toFloat() / height).coerceAtLeast(1f / enlargement)
    }
}
