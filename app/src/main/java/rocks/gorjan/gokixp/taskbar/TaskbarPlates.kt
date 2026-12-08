package rocks.gorjan.gokixp.taskbar

/**
 * Sizes for the taskbar buttons when there is room for a title on each of them, as on the
 * inner screen of a foldable.
 */
object TaskbarPlates {
    const val MAX_PLATE_DP = 160
    // Below this a plate has no room left for any of its title
    const val MIN_PLATE_DP = 60

    /**
     * Equal width per plate, never above [maxPx]. [gapPx] is the margin around each plate.
     * A result under the minimum means the plates do not fit.
     */
    fun plateWidthPx(availablePx: Int, count: Int, maxPx: Int, gapPx: Int): Int {
        if (count <= 0) return maxPx
        return (availablePx / count - gapPx).coerceAtMost(maxPx)
    }

    /** What the taskbar has room for, and whether a chevron has to list the rest. */
    data class Shown(val windows: Int, val apps: Int, val overflow: Boolean)

    /**
     * How many programs fit when each takes [eachPx]. Windows go first, then apps. When not
     * everything fits the chevron needs its [chevronPx] too, which can leave room for nothing
     * else: then the chevron lists all of them.
     */
    fun fit(availablePx: Int, windows: Int, apps: Int, eachPx: Int, chevronPx: Int): Shown {
        if (eachPx <= 0 || (windows + apps) * eachPx <= availablePx) return Shown(windows, apps, false)
        val room = ((availablePx - chevronPx) / eachPx).coerceAtLeast(0)
        val shownWindows = minOf(windows, room)
        return Shown(shownWindows, minOf(apps, room - shownWindows), true)
    }
}

/**
 * The Android apps started from the launcher most recently, in the order they first got a
 * plate. The launcher is never told when an app exits, so the list cannot follow what is
 * really running: it holds at most [limit] apps, and the one that has gone longest without
 * being started or brought back makes room for a new one.
 */
class RunningApps(private val limit: Int = MAX_APPS) {
    private val running = mutableListOf<String>()
    private val lastUsed = mutableMapOf<String, Long>()
    private var clock = 0L

    val packages: List<String> get() = running.toList()

    /** Returns false when the plates are the same as before: the app had one and keeps its place. */
    fun launched(packageName: String): Boolean {
        lastUsed[packageName] = ++clock
        if (packageName in running) return false
        running.add(packageName)
        while (running.size > limit) close(running.minBy { lastUsed.getValue(it) })
        return true
    }

    fun close(packageName: String) {
        running.remove(packageName)
        lastUsed.remove(packageName)
    }

    companion object {
        const val MAX_APPS = 6
    }
}
