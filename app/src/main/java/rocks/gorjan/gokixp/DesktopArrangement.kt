package rocks.gorjan.gokixp

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * The desktop holds fewer icons at a larger UI size, so the ones without room move to another
 * desktop. Every size therefore keeps its own arrangement, and going back to a size puts the
 * icons back where they were.
 */
object DesktopArrangement {

    /** Set on a saved icon that has to be given a free cell when it is next loaded. */
    const val NEEDS_CELL = "needsCell"

    /**
     * The icons of [current] in the cells they have in [remembered]; both are the saved icon list.
     * Icons that were added or moved to another folder since have no cell there. They are marked
     * with [NEEDS_CELL] so the desktop gives them a free one instead of the cell their old x/y
     * falls in, which belongs to another size and may be taken.
     */
    fun restore(current: String, remembered: String): String {
        val places = JsonParser.parseString(remembered).asJsonArray.map { it.asJsonObject }.associateBy { it["id"].asString }
        val icons = JsonParser.parseString(current).asJsonArray
        for (element in icons) {
            val icon = element.asJsonObject
            val place = places[icon["id"].asString]?.takeIf { it.folder() == icon.folder() }
            icon.keySet().filter(::isPlace).forEach { icon.remove(it) }
            place?.entrySet()?.filter { isPlace(it.key) }?.forEach { icon.add(it.key, it.value) }
            if (icon.folder() == null && icon.keySet().none { it.endsWith("GridIndex") }) icon.addProperty(NEEDS_CELL, true)
        }
        return GsonBuilder().create().toJson(icons)
    }

    private fun isPlace(key: String) = key.endsWith("GridIndex") || key.endsWith("Page")

    private fun JsonObject.folder(): String? = get("parentFolderId")?.takeUnless { it.isJsonNull }?.asString
}
