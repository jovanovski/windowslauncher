package rocks.gorjan.gokixp.widgets

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import rocks.gorjan.gokixp.AppRestore

/**
 * Stands where a widget was on the phone a backup came from, until it can be put back.
 *
 * A widget is a grant from Android to this one install, and does not survive a reinstall:
 * what does is which app's widget it was, where it sat and how big it was. This holds that
 * place. A tap brings the widget back into exactly this spot - or, while its app is not
 * installed, opens the app's Play Store page.
 */
@SuppressLint("ViewConstructor")
class WidgetPlaceholderView(
    context: Context,
    val entry: SavedDesktopWidget,
) : FrameLayout(context) {

    var onTap: ((WidgetPlaceholderView) -> Unit)? = null
    var onLongPress: ((WidgetPlaceholderView, Float, Float) -> Unit)? = null

    /** Which desktop it is on, and how far it is drawn from it; as DesktopWidgetView. */
    var page = entry.page

    var pageShift = 0f
        set(value) {
            val pageX = x
            field = value
            x = pageX
        }

    override fun getX(): Float = super.getX() - pageShift

    override fun setX(x: Float) {
        super.setX(x + pageShift)
    }

    val packageName: String = entry.provider?.substringBefore("/").orEmpty()

    private val density = resources.displayMetrics.density
    private val title = TextView(context)
    private val hint = TextView(context)

    init {
        background = GradientDrawable().apply {
            setColor(Color.argb(110, 0, 0, 0))
            cornerRadius = 8 * density
            setStroke((1.5f * density).toInt(), Color.argb(200, 255, 255, 255), 6 * density, 4 * density)
        }

        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            val pad = (8 * density).toInt()
            setPadding(pad, pad, pad, pad)
        }
        if (packageName.isNotEmpty()) {
            column.addView(ImageView(context).apply {
                setImageDrawable(AppRestore.placeholderIcon(context, packageName).also { it.alpha = 255 })
            }, LinearLayout.LayoutParams((32 * density).toInt(), (32 * density).toInt()).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            })
        }
        listOf(title, hint).forEach {
            it.setTextColor(Color.WHITE)
            it.gravity = Gravity.CENTER
            it.setShadowLayer(2f, 1f, 1f, Color.BLACK)
            column.addView(it)
        }
        title.textSize = 13f
        hint.textSize = 11f
        addView(column, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        refresh()
        isClickable = true
    }

    /** Says what a tap will do, which changes once the app is installed. */
    fun refresh() {
        val name = entry.label
            ?: AppRestore.cachedLabel(context, packageName)
            ?: packageName.ifEmpty { "Widget" }
        title.text = "$name widget"
        hint.text = if (packageName.isNotEmpty() && AppRestore.isInstalled(context, packageName)) {
            "Tap to put it back"
        } else {
            "Tap to install the app"
        }
    }

    // A plain tap or a hold, without the edit mode a real widget has
    private var downX = 0f
    private var downY = 0f
    private var held = false
    private val hold = Runnable {
        held = true
        val location = IntArray(2)
        getLocationOnScreen(location)
        onLongPress?.invoke(this, location[0] + downX, location[1] + downY)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                held = false
                postDelayed(hold, ViewConfiguration.getLongPressTimeout().toLong())
            }
            MotionEvent.ACTION_MOVE -> {
                if (Math.abs(event.x - downX) > slop || Math.abs(event.y - downY) > slop) removeCallbacks(hold)
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(hold)
                if (!held && Math.abs(event.x - downX) <= slop && Math.abs(event.y - downY) <= slop) {
                    performClick()
                    onTap?.invoke(this)
                }
            }
            MotionEvent.ACTION_CANCEL -> removeCallbacks(hold)
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
