package rocks.gorjan.gokixp.winui.dialog

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.util.AttributeSet
import android.view.View

/**
 * One well of colour, as in the Color dialog's grid of basic colours: a sunken field with the
 * colour filling it, and a black ring round the outside when it is the one picked.
 *
 * The ring is drawn inside the view's own bounds, so give each swatch two design pixels more
 * each way than the well itself.
 */
class WinColorSwatch @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var color: Int = Color.BLACK
        set(value) {
            field = value
            invalidate()
        }

    override fun setSelected(selected: Boolean) {
        super.setSelected(selected)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val unit = winUnit()
        val skin = winSkin()
        val e = WinEdges(canvas, unit)
        val w = width.toFloat()
        val h = height.toFloat()
        val ring = e.px(2)

        if (isSelected) e.outline(0f, 0f, w, h, skin.windowText, ring / 2f)

        canvas.save()
        canvas.translate(ring, ring)
        skin.field(e, w - ring * 2, h - ring * 2, true)
        canvas.restore()

        val inset = ring + e.px(2)
        e.fill(inset, inset, w - inset, h - inset, color)
    }
}
