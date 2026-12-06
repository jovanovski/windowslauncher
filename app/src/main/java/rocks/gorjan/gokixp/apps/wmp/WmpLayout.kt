package rocks.gorjan.gokixp.apps.wmp

import android.content.Context
import android.util.AttributeSet
import android.widget.RelativeLayout

/**
 * The player's window. android:minWidth and android:minHeight are the size of its picture. On a
 * screen too small for that, everything shrinks together, so the controls stay on their picture.
 */
class WmpLayout(context: Context, attrs: AttributeSet) : RelativeLayout(context, attrs) {

    init {
        pivotX = 0f
        pivotY = 0f
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        var fit = minOf(width.toFloat() / minimumWidth, height.toFloat() / minimumHeight)
        // A pixel lost to rounding is no reason to scale
        if (fit <= 0f || fit > 0.99f) fit = 1f
        scaleX = fit
        scaleY = fit
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(Math.round(width / fit), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(Math.round(height / fit), MeasureSpec.EXACTLY)
        )
    }
}
