package rocks.gorjan.gokixp.fold

enum class ScreenProfile { COVER, INNER }

/**
 * Which screen of the device the launcher is on and how it is held. Everything that is saved
 * per screen (icon cells, floating widget positions) is keyed by this, so folding never
 * overwrites what was arranged on the other screen. Devices that do not fold only ever use
 * the two COVER slots.
 */
enum class LayoutSlot(val profile: ScreenProfile, val landscape: Boolean) {
    COVER_PORTRAIT(ScreenProfile.COVER, false),
    COVER_LANDSCAPE(ScreenProfile.COVER, true),
    INNER_PORTRAIT(ScreenProfile.INNER, false),
    INNER_LANDSCAPE(ScreenProfile.INNER, true);

    companion object {
        const val INNER_MIN_SMALLEST_WIDTH_DP = 600

        fun of(isFoldable: Boolean, smallestWidthDp: Int, isLandscape: Boolean): LayoutSlot {
            val inner = isFoldable && smallestWidthDp >= INNER_MIN_SMALLEST_WIDTH_DP
            return when {
                inner && isLandscape -> INNER_LANDSCAPE
                inner -> INNER_PORTRAIT
                isLandscape -> COVER_LANDSCAPE
                else -> COVER_PORTRAIT
            }
        }
    }
}

/** Pref key for a per-screen value. The cover screen keeps the bare key so existing data stays valid. */
fun profileKey(base: String, profile: ScreenProfile): String =
    if (profile == ScreenProfile.COVER) base else "$base@${profile.name}"

/** Keeps a view of viewW x viewH fully inside 0..areaW, 0..areaH. A view larger than the area sits at 0. */
fun clampInto(x: Float, y: Float, viewW: Int, viewH: Int, areaW: Int, areaH: Int): Pair<Float, Float> {
    val maxX = (areaW - viewW).coerceAtLeast(0).toFloat()
    val maxY = (areaH - viewH).coerceAtLeast(0).toFloat()
    return Pair(x.coerceIn(0f, maxX), y.coerceIn(0f, maxY))
}
