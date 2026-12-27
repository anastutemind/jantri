package com.anaskhan.jantri.print

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.anaskhan.jantri.R
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** A photograph with its strongest colour, dark enough for type. */
class Scene(val image: Bitmap, val hue: Int, /** Which part shows when it is cropped: 0 the top, 1 the bottom. */ val focus: Float = 0.45f, /** How far down the mosque stands. */ val eye: Float = 0.3f)

/** Draws a page 1200 units wide; the canvas decides how large that is printed. */
class PageArt(context: Context) {
    private fun font(id: Int) = ResourcesCompat.getFont(context0, id) ?: Typeface.DEFAULT
    private val context0 = context.applicationContext ?: context
    internal val regular = font(R.font.alegreya_regular)
    internal val medium = font(R.font.alegreya_medium)
    internal val bold = font(R.font.alegreya_bold)
    internal val nastaliq = font(R.font.nastaliq)
    internal val quran = font(R.font.indopak)
    /** A title face, read only when a page asks for it. */
    internal fun royal(id: Int): Typeface = font(id)

    /** Where type takes over from the photograph, in units. Above it a page is stored as a picture, below it as type. */
    var typeFrom = 0f; internal set
    /** The same tools for a page drawn at the same time as this one. */
    fun another() = PageArt(context0)

    internal fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    // Figures as tall as capitals, all of one width: easier to scan than the text face's own.
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { fontFeatureSettings = "'lnum', 'tnum'" }
    private val box = Rect()
    internal fun measure(text: String, size: Float, face: Typeface): Float { pen.typeface = face; pen.textSize = size; pen.textAlign = Paint.Align.LEFT; return pen.measureText(text) }

    /** Every line and the room it took, kept only when a test asks, to prove that none touch. */
    internal class Written(val text: String, val box: RectF)
    internal var written: MutableList<Written>? = null

    /** Writes a line around its middle, smaller if it would not fit, and says how wide it came out. */
    internal fun write(c: Canvas, text: String, x: Float, y: Float, size: Float, color: Int, face: Typeface, align: Paint.Align = Paint.Align.CENTER, room: Float = Float.MAX_VALUE): Float {
        val wide = measure(text, size, face); val k = min(1f, room / wide)
        pen.textSize = size * k; pen.color = color; pen.textAlign = align
        // Letters sit on the middle of a capital; joined scripts on the middle of what is written.
        val plain = face !== nastaliq && face !== quran
        pen.getTextBounds(if (plain) "H0" else text, 0, if (plain) 2 else text.length, box)
        c.drawText(text, x, y - box.exactCenterY(), pen)
        written?.let { list ->
            val base = y - box.exactCenterY(); val left = when (align) { Paint.Align.LEFT -> x; Paint.Align.RIGHT -> x - wide * k; else -> x - wide * k / 2 }
            pen.getTextBounds(text, 0, text.length, box);
            list += Written(text, RectF(left + max(0f, box.left.toFloat()), base + box.top, left + min(wide * k, box.right.toFloat()), base + box.bottom))
        }
        return wide * k
    }

    companion object {
        const val WIDE = 1200f
        internal const val INK = 0xFF1A1A1A.toInt()
        internal const val QUIET = 0xFF555555.toInt()
        internal const val GREEN = 0xFF0B6B4F.toInt()
        internal const val BLUE = 0xFF1F4E8C.toInt()
        internal const val BROWN = 0xFFA04A12.toInt()

        internal fun mix(a: Int, b: Int, k: Float): Int { fun one(s: Int) = Math.round((a shr s and 255) * (1 - k) + (b shr s and 255) * k)
            return Color.rgb(one(16), one(8), one(0)) }
        internal fun ink(hue: Int) = mix(hue, 0xFF141414.toInt(), 0.15f)
        /** The strongest colour of a picture, darkened until white paper carries it as type. */
        fun strongest(b: Bitmap): Int {
            val s = Bitmap.createScaledBitmap(b, 32, 32, true); val sum = Array(12) { FloatArray(4) }; val hsv = FloatArray(3)
            for (y in 0 until 32) for (x in 0 until 32) {
                val p = s.getPixel(x, y); Color.colorToHSV(p, hsv); val w = hsv[1].pow(1.5f) * hsv[2] + 0.002f; val at = sum[(hsv[0] / 30).toInt().coerceIn(0, 11)]
                at[0] += Color.red(p) * w; at[1] += Color.green(p) * w; at[2] += Color.blue(p) * w; at[3] += w
            }
            val best = sum.maxBy { it[3] }; Color.colorToHSV(Color.rgb((best[0] / best[3]).toInt(), (best[1] / best[3]).toInt(), (best[2] / best[3]).toInt()), hsv)
            hsv[1] = (hsv[1] * 1.25f).coerceIn(0.35f, 0.85f); hsv[2] = 0.42f
            return Color.HSVToColor(hsv)
        }
    }
}
