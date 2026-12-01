package rocks.gorjan.gokixp

import android.graphics.drawable.Drawable
import rocks.gorjan.gokixp.fold.LayoutSlot

enum class IconType {
    APP,
    FOLDER,
    RECYCLE_BIN,
    MY_COMPUTER,
    BRIEFCASE,
    URL_SHORTCUT
}

data class DesktopIcon(
    val name: String,
    val packageName: String,
    var icon: Drawable,
    var x: Float,  // Deprecated: Used only for migration from old system
    var y: Float,  // Deprecated: Used only for migration from old system
    val id: String = "${packageName}_${System.currentTimeMillis()}",
    val type: IconType = IconType.APP,
    var parentFolderId: String? = null,  // ID of parent folder, null if on desktop
    var portraitGridIndex: Int? = null,   // Grid index for portrait orientation (0, 1, 2, 3...)
    var landscapeGridIndex: Int? = null,   // Grid index for landscape orientation (0, 1, 2, 3...)
    var targetUrl: String? = null,   // For URL_SHORTCUT icons: the web address to open on tap
    // Which desktop (home screen) it sits on, per orientation like the grid index: they only
    // differ when a desktop that is full in one orientation has no room for it in the other
    var portraitPage: Int = 0,
    var landscapePage: Int = 0,
    // The inner screen of a foldable has its own cells and desktops, so unfolding never
    // rearranges what was set up on the cover screen
    var innerPortraitGridIndex: Int? = null,
    var innerLandscapeGridIndex: Int? = null,
    var innerPortraitPage: Int = 0,
    var innerLandscapePage: Int = 0
)

fun DesktopIcon.cell(slot: LayoutSlot): Int? = when (slot) {
    LayoutSlot.COVER_PORTRAIT -> portraitGridIndex
    LayoutSlot.COVER_LANDSCAPE -> landscapeGridIndex
    LayoutSlot.INNER_PORTRAIT -> innerPortraitGridIndex
    LayoutSlot.INNER_LANDSCAPE -> innerLandscapeGridIndex
}

fun DesktopIcon.setCell(slot: LayoutSlot, index: Int?) {
    when (slot) {
        LayoutSlot.COVER_PORTRAIT -> portraitGridIndex = index
        LayoutSlot.COVER_LANDSCAPE -> landscapeGridIndex = index
        LayoutSlot.INNER_PORTRAIT -> innerPortraitGridIndex = index
        LayoutSlot.INNER_LANDSCAPE -> innerLandscapeGridIndex = index
    }
}

fun DesktopIcon.pageIn(slot: LayoutSlot): Int = when (slot) {
    LayoutSlot.COVER_PORTRAIT -> portraitPage
    LayoutSlot.COVER_LANDSCAPE -> landscapePage
    LayoutSlot.INNER_PORTRAIT -> innerPortraitPage
    LayoutSlot.INNER_LANDSCAPE -> innerLandscapePage
}

fun DesktopIcon.setPageIn(slot: LayoutSlot, page: Int) {
    when (slot) {
        LayoutSlot.COVER_PORTRAIT -> portraitPage = page
        LayoutSlot.COVER_LANDSCAPE -> landscapePage = page
        LayoutSlot.INNER_PORTRAIT -> innerPortraitPage = page
        LayoutSlot.INNER_LANDSCAPE -> innerLandscapePage = page
    }
}

fun DesktopIcon.clearCells() {
    for (slot in LayoutSlot.entries) setCell(slot, null)
}

fun DesktopIcon.setPageEverywhere(page: Int) {
    for (slot in LayoutSlot.entries) setPageIn(slot, page)
}

// The grid cell and desktop of every slot as saved in the icon list. Cover keeps the names it
// always had, so an old backup reads back unchanged and a new one still loads on an old build.
fun DesktopIcon.slotFields(): Map<String, Any?> = mapOf(
    "portraitGridIndex" to portraitGridIndex,
    "landscapeGridIndex" to landscapeGridIndex,
    "portraitPage" to portraitPage,
    "landscapePage" to landscapePage,
    "innerPortraitGridIndex" to innerPortraitGridIndex,
    "innerLandscapeGridIndex" to innerLandscapeGridIndex,
    "innerPortraitPage" to innerPortraitPage,
    "innerLandscapePage" to innerLandscapePage
)

// Gson reads every number back as a Double. Missing fields (data saved before there were
// slots or several desktops) leave the cell empty and the page on the first desktop.
fun DesktopIcon.readSlotFields(data: Map<String, Any>) {
    fun cellOf(key: String) = (data[key] as? Double)?.toInt()
    fun pageOf(key: String) = (cellOf(key) ?: 0).coerceAtLeast(0)
    portraitGridIndex = cellOf("portraitGridIndex")
    landscapeGridIndex = cellOf("landscapeGridIndex")
    portraitPage = pageOf("portraitPage")
    landscapePage = pageOf("landscapePage")
    innerPortraitGridIndex = cellOf("innerPortraitGridIndex")
    innerLandscapeGridIndex = cellOf("innerLandscapeGridIndex")
    innerPortraitPage = pageOf("innerPortraitPage")
    innerLandscapePage = pageOf("innerLandscapePage")
}
