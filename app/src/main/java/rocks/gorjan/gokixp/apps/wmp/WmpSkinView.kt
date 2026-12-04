package rocks.gorjan.gokixp.apps.wmp

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.AttributeSet
import android.view.View
import rocks.gorjan.gokixp.R

/** Draws the player's screenshot at the size of its window. android:tag names the [WmpSkin]. */
class WmpSkinView(context: Context, attrs: AttributeSet) : View(context, attrs) {

    private val skin = WmpSkin.valueOf(tag as String)

    private val bitmap = BitmapFactory.decodeResource(
        resources,
        when (skin) {
            WmpSkin.XP -> R.drawable.wmp_xp_screen
            WmpSkin.VISTA -> R.drawable.wmp_vista_screen
            WmpSkin.WIN98 -> R.drawable.wmp_98_screen
        },
        BitmapFactory.Options().apply { inScaled = false }
    )

    private val normalScale = resources.displayMetrics.density * when (skin) {
        WmpSkin.XP, WmpSkin.VISTA -> 380f
        WmpSkin.WIN98 -> 282f
    } / skin.width

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val src = Rect()
    private val dst = Rect()

    override fun onDraw(canvas: Canvas) {
        val scale = minOf(normalScale, width.toFloat() / skin.width, height.toFloat() / skin.height)
        val rows = WmpSkin.spans(skin.height, intArrayOf(skin.growRow), scale, height)
        for (band in skin.bands) {
            val columns = WmpSkin.spans(skin.width, band.growColumns, scale, width)
            for (row in rows) {
                val top = maxOf(row.srcStart, band.top)
                val bottom = minOf(row.srcEnd, band.bottom)
                if (top >= bottom) continue
                val dstTop = row.at(top)
                val dstBottom = row.at(bottom)
                for (column in columns) {
                    src.set(column.srcStart, top, column.srcEnd, bottom)
                    dst.set(column.dstStart, dstTop, column.dstEnd, dstBottom)
                    canvas.drawBitmap(bitmap, src, dst, paint)
                }
            }
        }
    }

    private fun SkinSpan.at(pixel: Int): Int =
        dstStart + Math.round((pixel - srcStart).toFloat() * (dstEnd - dstStart) / (srcEnd - srcStart))
}
