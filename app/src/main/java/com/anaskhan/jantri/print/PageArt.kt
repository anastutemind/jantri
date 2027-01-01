package com.anaskhan.jantri.print

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.anaskhan.jantri.R
import kotlin.math.max
import kotlin.math.min

/** Writes on a page 1200 units wide; the canvas decides how large that is printed. */
class PageArt(context: Context) {
    private val context0 = context.applicationContext ?: context
    private fun font(id: Int) = lazy { ResourcesCompat.getFont(context0, id) ?: Typeface.DEFAULT }
    internal val nastaliq by font(R.font.nastaliq)
    internal val quran by font(R.font.indopak)
    internal val alegreya by font(R.font.alegreya_medium)
    internal val hankenLight by font(R.font.hanken_light)
    internal val hanken by font(R.font.hanken_regular)
    internal val hankenMedium by font(R.font.hanken_medium)
    internal val hankenBold by font(R.font.hanken_bold)
    internal val outfitLight by font(R.font.outfit_light)
    internal val outfit by font(R.font.outfit_regular)
    internal val outfitMedium by font(R.font.outfit_medium)
    internal val outfitBold by font(R.font.outfit_semibold)

    /** Where type takes over from a photograph, in units. Above it a page is stored as a picture, below it as type. */
    var typeFrom = 0f; internal set
    /** The same tools for a page drawn at the same time as this one. */
    fun another() = PageArt(context0)

    internal fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    // Figures as tall as capitals, all of one width: easier to scan than the text face's own.
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { fontFeatureSettings = "'lnum', 'tnum'" }
    private val box = Rect()
    internal fun measure(text: String, size: Float, face: Typeface): Float { pen.typeface = face; pen.textSize = size; pen.textAlign = Paint.Align.LEFT; return pen.measureText(text) }

    /** Every line and the room it took, kept only when a test asks, to prove that none touch. */
    internal class Written(val text: String, val box: RectF, /** How far it was shrunk to fit. */ val fit: Float)
    internal var written: MutableList<Written>? = null

    /** Writes a line around its middle, smaller if it would not fit, and says how wide it came out. */
    internal fun write(c: Canvas, text: String, x: Float, y: Float, size: Float, color: Int, face: Typeface, align: Paint.Align = Paint.Align.CENTER, room: Float = Float.MAX_VALUE): Float {
        if (text.isEmpty()) return 0f
        val wide = measure(text, size, face); val k = min(1f, room / wide)
        pen.textSize = size * k; pen.color = color; pen.textAlign = align
        // Letters sit on the middle of a capital; joined scripts on the middle of what is written.
        val plain = face !== nastaliq && face !== quran
        pen.getTextBounds(if (plain) "H0" else text, 0, if (plain) 2 else text.length, box)
        c.drawText(text, x, y - box.exactCenterY(), pen)
        written?.let { list ->
            val base = y - box.exactCenterY(); val left = when (align) { Paint.Align.LEFT -> x; Paint.Align.RIGHT -> x - wide * k; else -> x - wide * k / 2 }
            pen.getTextBounds(text, 0, text.length, box)
            list += Written(text, RectF(left + max(0f, box.left.toFloat()), base + box.top, left + min(wide * k, box.right.toFloat()), base + box.bottom), k)
        }
        return wide * k
    }

    companion object { const val WIDE = 1200f }
}
