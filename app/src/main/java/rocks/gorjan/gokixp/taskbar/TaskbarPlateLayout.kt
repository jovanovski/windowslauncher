package rocks.gorjan.gokixp.taskbar

import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import rocks.gorjan.gokixp.ContextMenuItem
import rocks.gorjan.gokixp.MainActivity
import rocks.gorjan.gokixp.R
import rocks.gorjan.gokixp.fold.FoldState
import rocks.gorjan.gokixp.fold.ScreenProfile
import rocks.gorjan.gokixp.theme.AppTheme
import rocks.gorjan.gokixp.winui.WinMenuPopup
import rocks.gorjan.gokixp.winui.WinUi
import java.util.Collections
import java.util.WeakHashMap

/**
 * The taskbar buttons of the XP, Classic and Vista themes. On the inner screen of a foldable
 * there is room for what the real taskbar showed: a plate per open program with its icon and
 * title, Android apps started from the launcher included. On the cover screen the same
 * programs are there as the theme's compact icon squares. Windows 3.1 and 7 have their own
 * ideas of a taskbar and are not touched.
 */
class TaskbarPlateLayout(private val activity: MainActivity) {

    private class AppPlate(val packageName: String)

    /** Tags the chevron that lists the programs there is no room for. */
    private object Overflow

    /** What a button looked like before it became a plate, so the cover screen can have it back. */
    private class Compact(
        val rootWidth: Int,
        val rootBackground: Drawable?,
        val holderPadding: IntArray,
        val holderGravity: Int,
        val textVisibility: Int,
        val textParams: ViewGroup.LayoutParams,
        val glassWidth: Int?,
        val glassBackground: Drawable?
    )

    private var container: LinearLayout? = null
    private var busy = false
    private var lastWidth = -1
    private val compact = WeakHashMap<View, Compact>()

    // Window buttons taken off the bar for want of room; their windows are listed behind the chevron
    private val putAway: MutableSet<View> = Collections.newSetFromMap(WeakHashMap())
    private var overflowMenu: WinMenuPopup? = null

    private val hierarchyListener = object : ViewGroup.OnHierarchyChangeListener {
        override fun onChildViewAdded(parent: View?, child: View?) = relayout()
        override fun onChildViewRemoved(parent: View?, child: View?) = relayout()
    }

    private val layoutListener = View.OnLayoutChangeListener { v, left, _, right, _, _, _, _, _ ->
        if (right - left != lastWidth) {
            lastWidth = right - left
            relayout()
        }
    }

    private fun usesPlates(theme: AppTheme) =
        theme is AppTheme.WindowsXP || theme is AppTheme.WindowsClassic || theme is AppTheme.WindowsVista

    /** Call after the taskbar layout is inflated or swapped. */
    fun attach(container: LinearLayout) {
        this.container?.let {
            it.setOnHierarchyChangeListener(null)
            it.removeOnLayoutChangeListener(layoutListener)
        }
        this.container = null
        if (!usesPlates(activity.themeManager.getSelectedTheme())) return

        this.container = container
        lastWidth = container.width
        container.setOnHierarchyChangeListener(hierarchyListener)
        container.addOnLayoutChangeListener(layoutListener)
        relayout()
    }

    /** Re-sizes every button in the container: plates on the inner screen, compact buttons on the cover. */
    fun relayout() {
        val c = container ?: return
        if (busy) return
        // The tray's collapse arrow hangs over the end of this strip; a plate under it looks cut off.
        val arrow = activity.findViewById<View>(R.id.system_tray_toggle)
        val underArrow = if (arrow != null && arrow.visibility == View.VISIBLE && arrow.width > 0) {
            // Never more than the arrow itself: mid-fold it can still be where the other screen had it.
            (c.right - arrow.left).coerceIn(0, arrow.width)
        } else 0
        val available = c.width - c.paddingLeft - c.paddingRight - underArrow
        if (available <= 0) return
        busy = true
        try {
            val inner = FoldState.slot(activity).profile == ScreenProfile.INNER
            // A phone with one screen keeps the taskbar it has always had
            if (!inner && !FoldState.isFoldable(activity)) {
                restoreCompact(c)
                return
            }
            val chevron = syncPrograms(c, inner, available)
            if (inner) {
                layoutPlates(c, available - chevron)
            } else {
                restoreCompact(c)
            }
        } finally {
            busy = false
        }
    }

    /** An Android app was started from the launcher. */
    fun appLaunched(packageName: String) {
        if (!runningApps.launched(packageName)) return
        relayout()
    }

    /** The app is gone from the phone: its plate goes with it. */
    fun appRemoved(packageName: String) {
        runningApps.close(packageName)
        relayout()
    }

    // ——— Android app plates ———

    /**
     * Puts on the taskbar as many programs as it has room for: windows before apps, the newest
     * apps before older ones. When that is not all of them, the chevron at the end lists the
     * rest, as a toolbar's did. The cover screen of a foldable shows the same programs as the
     * inner one, as the theme's compact buttons. Returns the width the chevron takes.
     */
    private fun syncPrograms(c: LinearLayout, inner: Boolean, available: Int): Int {
        // What the menu lists is about to change under it
        overflowMenu?.dismiss()
        // Windows put behind the chevron last time get another go at the room there is now
        putAway.forEach { it.visibility = View.VISIBLE }
        putAway.clear()

        val density = activity.resources.displayMetrics.density
        val children = (0 until c.childCount).map { c.getChildAt(it) }
        // The window in front keeps its button the longest
        val windows = children
            .filter { it.tag !is AppPlate && it.tag !is Overflow && it.visibility != View.GONE }
            .sortedByDescending { it.isActivated }
        val apps = runningApps.packages
        val sample = windows.firstOrNull() ?: children.firstOrNull { it.tag is AppPlate }
        val width = if (inner) {
            (TaskbarPlates.MIN_PLATE_DP * density).toInt()
        } else {
            sample?.let { compact[it]?.rootWidth ?: it.layoutParams.width }?.takeIf { it > 0 }
                ?: (COMPACT_BUTTON_DP * density).toInt()
        }
        val chevronWidth = (CHEVRON_DP * density).toInt()
        val shown = TaskbarPlates.fit(
            available, windows.size, apps.size, width + gapOf(listOfNotNull(sample)), chevronWidth
        )

        val hiddenWindows = windows.drop(shown.windows)
        hiddenWindows.forEach {
            it.visibility = View.GONE
            putAway.add(it)
        }
        val wanted = apps.takeLast(shown.apps)
        val hiddenApps = apps.dropLast(shown.apps)

        for (i in c.childCount - 1 downTo 0) {
            val plate = c.getChildAt(i).tag as? AppPlate ?: continue
            if (plate.packageName !in wanted) c.removeViewAt(i)
        }
        val present = (0 until c.childCount).mapNotNull { (c.getChildAt(it).tag as? AppPlate)?.packageName }
        for (pkg in wanted) {
            if (pkg in present) continue
            val plate = createAppPlate(c, pkg)
            if (plate == null) {
                // Uninstalled while we were not looking
                runningApps.close(pkg)
                continue
            }
            c.addView(plate)
        }

        val existing = (0 until c.childCount).map { c.getChildAt(it) }.firstOrNull { it.tag is Overflow }
        if (!shown.overflow) {
            existing?.let { c.removeView(it) }
            return 0
        }
        val chevron = existing ?: createChevron()
        // Always the last thing on the strip, whatever was added since
        if (chevron.parent == null) {
            c.addView(chevron)
        } else if (c.indexOfChild(chevron) != c.childCount - 1) {
            c.removeView(chevron)
            c.addView(chevron)
        }
        chevron.setOnClickListener { showOverflow(it, hiddenWindows, hiddenApps) }
        return chevronWidth
    }

    private fun createChevron(): View {
        val density = activity.resources.displayMetrics.density
        return ImageView(activity).apply {
            tag = Overflow
            setImageResource(R.drawable.taskbar_overflow_chevron)
            scaleType = ImageView.ScaleType.CENTER
            // The colour of the clock beside it: white on the blue and glass bars, black on grey
            activity.findViewById<TextView>(R.id.clock_time)?.let {
                imageTintList = ColorStateList.valueOf(it.currentTextColor)
            }
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_pressed), ColorDrawable(0x33FFFFFF))
            }
            contentDescription = "More programs"
            isClickable = true
            layoutParams = LinearLayout.LayoutParams(
                (CHEVRON_DP * density).toInt(), ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }

    /** The menu behind the chevron: every program that has no button right now. */
    private fun showOverflow(anchor: View, windows: List<View>, apps: List<String>) {
        val pm = activity.packageManager
        val items = mutableListOf<ContextMenuItem>()
        for (button in windows) {
            val title = button.findViewById<TextView>(R.id.taskbar_button_text)?.text?.toString()
            val icon = button.findViewById<ImageView>(R.id.taskbar_button_icon)?.drawable
            items.add(ContextMenuItem(
                title = title?.takeIf { it.isNotEmpty() } ?: "Program",
                // The button's own click: restore, focus or minimise, as if it were on the bar
                action = { button.performClick() },
                icon = icon?.constantState?.newDrawable()?.mutate() ?: icon
            ))
        }
        // Newest first, the order they would have on the bar read from its end
        for (pkg in apps.asReversed()) {
            try {
                items.add(ContextMenuItem(
                    title = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString(),
                    action = { bringBack(pkg) },
                    icon = pm.getApplicationIcon(pkg)
                ))
            } catch (e: PackageManager.NameNotFoundException) {
                runningApps.close(pkg)
            }
        }
        if (items.isEmpty()) return
        // The shell's own menu, with the programs' icons down its side, opening upward off the bar
        overflowMenu?.dismiss()
        overflowMenu = WinMenuPopup(WinUi(activity)).also { menu ->
            menu.onPicked = { menu.dismiss() }
            menu.show(anchor, items, above = true, onDismiss = {
                if (overflowMenu === menu) overflowMenu = null
            })
        }
    }

    /** The app is not ours to focus or minimise: starting it again brings it back. */
    private fun bringBack(packageName: String) {
        val intent = activity.packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            activity.startActivity(intent)
        } else {
            appRemoved(packageName)
        }
    }

    private fun createAppPlate(c: LinearLayout, packageName: String): View? {
        val pm = activity.packageManager
        val icon: Drawable
        val label: String
        try {
            icon = pm.getApplicationIcon(packageName)
            label = pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            return null
        }
        val layout = activity.themeManager.getTaskbarButtonLayoutRes(activity.themeManager.getSelectedTheme())
        val button = LayoutInflater.from(activity).inflate(layout, c, false)
        button.tag = AppPlate(packageName)
        button.findViewById<ImageView>(R.id.taskbar_button_icon).setImageDrawable(icon)
        button.findViewById<TextView>(R.id.taskbar_button_text).text = label
        // The background is shared between buttons, so recolour a copy
        activity.themeManager.getActivePlus95()?.let { plus95 ->
            button.background = button.background?.mutate()?.also { tintSolids(it, plus95.menuColor) }
        }

        button.setOnClickListener { bringBack(packageName) }
        button.setOnLongClickListener { view ->
            view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            val location = IntArray(2)
            view.getLocationOnScreen(location)
            val items = listOf(ContextMenuItem("Close", action = { appRemoved(packageName) }))
            activity.showTaskbarPlateMenu(items, location[0].toFloat(), location[1].toFloat())
            true
        }
        return button
    }

    // ——— Plates ———

    private fun shownButtons(c: LinearLayout): List<View> =
        (0 until c.childCount).map { c.getChildAt(it) }
            .filter { it.visibility != View.GONE && it.tag !is Overflow }

    private fun gapOf(buttons: List<View>): Int {
        val lp = buttons.firstOrNull()?.layoutParams as? ViewGroup.MarginLayoutParams ?: return 0
        return lp.leftMargin + lp.rightMargin
    }

    private fun layoutPlates(c: LinearLayout, available: Int) {
        val buttons = shownButtons(c)
        if (buttons.isEmpty()) return
        val density = activity.resources.displayMetrics.density
        val width = TaskbarPlates.plateWidthPx(
            available, buttons.size, (TaskbarPlates.MAX_PLATE_DP * density).toInt(), gapOf(buttons)
        ).coerceAtLeast((TaskbarPlates.MIN_PLATE_DP * density).toInt())
        for (button in buttons) makePlate(button, width)
    }

    private fun makePlate(button: View, width: Int) {
        val text = button.findViewById<TextView>(R.id.taskbar_button_text) ?: return
        val holder = text.parent as? LinearLayout ?: return
        val density = activity.resources.displayMetrics.density
        val theme = activity.themeManager.getSelectedTheme()
        // Vista keeps its glass in a sibling of the row that holds icon and title
        val glass = (button as? ViewGroup)?.takeIf { it !== holder }?.getChildAt(0) as? ImageView

        if (button !in compact) {
            compact[button] = Compact(
                button.layoutParams.width, button.background,
                intArrayOf(holder.paddingLeft, holder.paddingTop, holder.paddingRight, holder.paddingBottom),
                holder.gravity, text.visibility, text.layoutParams,
                glass?.layoutParams?.width, glass?.background
            )
            when (theme) {
                is AppTheme.WindowsXP ->
                    button.background = ContextCompat.getDrawable(activity, R.drawable.taskbar_plate_xp_background)
                is AppTheme.WindowsClassic -> button.background = classicPlateBackground(button.background)
                is AppTheme.WindowsVista -> glass?.let { vistaPlateGlass(it) }
                else -> {}
            }
        }

        button.layoutParams = button.layoutParams.apply { this.width = width }
        glass?.let { it.layoutParams = it.layoutParams.apply { this.width = ViewGroup.LayoutParams.MATCH_PARENT } }

        val pad = (6 * density).toInt()
        holder.setPadding(pad, holder.paddingTop, pad, holder.paddingBottom)
        holder.gravity = Gravity.START or Gravity.CENTER_VERTICAL

        // Same face as the clock beside the plates
        activity.findViewById<TextView>(R.id.clock_time)?.let {
            text.typeface = it.typeface
            text.setTextColor(it.currentTextColor)
            text.setTextSize(TypedValue.COMPLEX_UNIT_PX, it.textSize)
        }
        text.isSingleLine = true
        text.maxLines = 1
        text.ellipsize = TextUtils.TruncateAt.END
        text.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        text.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = (4 * density).toInt()
        }
        text.visibility = View.VISIBLE
    }

    private fun restoreCompact(c: LinearLayout) {
        for (i in 0 until c.childCount) {
            val button = c.getChildAt(i)
            val original = compact.remove(button) ?: continue
            val text = button.findViewById<TextView>(R.id.taskbar_button_text) ?: continue
            val holder = text.parent as? LinearLayout ?: continue
            val glass = (button as? ViewGroup)?.takeIf { it !== holder }?.getChildAt(0) as? ImageView

            button.background = original.rootBackground
            button.layoutParams = button.layoutParams.apply { width = original.rootWidth }
            glass?.let {
                it.background = original.glassBackground
                it.isDuplicateParentStateEnabled = false
                it.layoutParams = it.layoutParams.apply { width = original.glassWidth ?: width }
            }
            val p = original.holderPadding
            holder.setPadding(p[0], p[1], p[2], p[3])
            holder.gravity = original.holderGravity
            text.layoutParams = original.textParams
            text.visibility = original.textVisibility
        }
    }

    // ——— Look of the active plate ———

    /** The raised Classic button as it was, and the sunken one while its window has focus. */
    private fun classicPlateBackground(raised: Drawable?): Drawable? {
        val sunken = ContextCompat.getDrawable(activity, R.drawable.win98_start_menu_border_inverted)?.mutate()
        activity.themeManager.getActivePlus95()?.let { tintSolids(sunken, it.menuColor) }
        return StateListDrawable().apply {
            if (sunken != null) addState(intArrayOf(android.R.attr.state_activated), sunken)
            raised?.let { addState(intArrayOf(), it) }
        }
    }

    /** Vista's glass, darkened while the window has focus. */
    private fun vistaPlateGlass(glass: ImageView) {
        val raised = glass.background ?: return
        val dark = LayerDrawable(arrayOf(
            ContextCompat.getDrawable(activity, R.drawable.taskbar_vista)!!.mutate(),
            ColorDrawable(0x66000000)
        ))
        glass.background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_activated), dark)
            addState(intArrayOf(), raised)
        }
        // The glass is not the view that gets activated
        glass.isDuplicateParentStateEnabled = true
    }

    /** Same recolour the window buttons get under a Plus! theme (see WindowsDialog). */
    private fun tintSolids(d: Drawable?, color: Int) {
        when (d) {
            is LayerDrawable ->
                for (i in 0 until d.numberOfLayers) (d.getDrawable(i) as? GradientDrawable)?.setColor(color)
            is GradientDrawable -> d.setColor(color)
            is ColorDrawable -> d.color = color
        }
    }

    companion object {
        // Outlives the activity: a theme change recreates it, and the plates are meant to stay
        private val runningApps = RunningApps()

        // The width the themes' button layouts give a compact button
        private const val COMPACT_BUTTON_DP = 40

        // Room for the two small arrows and a touch either side
        private const val CHEVRON_DP = 20
    }
}
