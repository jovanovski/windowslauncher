package rocks.gorjan.gokixp.apps.explorer

/**
 * Icons chosen for folders in the explorer live in the same per-theme "key:value;key:value"
 * map as the icons chosen for apps, under a key that no package name can have. That keeps
 * the backup of the map and the sweep of unused imported images working without changes.
 *
 * The map is split on ':' and ';', so those are escaped in the path.
 */
object FolderIconKeys {
    private const val PREFIX = "dir|"

    fun keyFor(path: String): String =
        PREFIX + path.replace("%", "%25").replace(":", "%3A").replace(";", "%3B")

    private fun pathOf(key: String): String? =
        if (key.startsWith(PREFIX)) {
            key.removePrefix(PREFIX).replace("%3A", ":").replace("%3B", ";").replace("%25", "%")
        } else null

    private fun isAtOrUnder(path: String, root: String) = path == root || path.startsWith("$root/")

    private fun parse(stored: String): MutableList<Pair<String, String>> =
        stored.split(";").mapNotNull { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) parts[0] to parts[1] else null
        }.toMutableList()

    private fun join(entries: List<Pair<String, String>>) = entries.joinToString(";") { "${it.first}:${it.second}" }

    /** Points the entries of [from] and of everything under it at [to], the way a rename or a move does. */
    fun move(stored: String, from: String, to: String): String {
        val (moving, staying) = parse(stored).partition { (key, _) -> pathOf(key)?.let { isAtOrUnder(it, from) } == true }
        // Whatever the destination held before is replaced by what arrived
        val kept = staying.filterNot { (key, _) -> pathOf(key)?.let { isAtOrUnder(it, to) } == true }
        val arrived = moving.map { (key, value) -> keyFor(to + pathOf(key)!!.removePrefix(from)) to value }
        return join(kept + arrived)
    }

    /** Drops the entries of [path] and of everything under it. */
    fun remove(stored: String, path: String): String =
        join(parse(stored).filterNot { (key, _) -> pathOf(key)?.let { isAtOrUnder(it, path) } == true })
}
