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

/** How a photograph gives way to the page. */
enum class Join(val label: String) { MIST("Mist"), WAVES("Waves"), TORN("Torn paper"), SOFT("Soft wave"), HILLS("Paper hills"), SHEETS("Two torn sheets") }

/** A photograph with its strongest colour, dark enough for type. */
class Scene(val image: Bitmap, val hue: Int, /** Which part shows when it is cropped: 0 the top, 1 the bottom. */ val focus: Float = 0.45f, /** How far down the mosque stands. */ val eye: Float = 0.3f)

/** Draws a page 1200 units wide; the canvas decides how large that is printed. */
class PageArt(context: Context, private val urdu: Boolean, private val times: Boolean) {
    private fun font(id: Int) = ResourcesCompat.getFont(context0, id) ?: Typeface.DEFAULT
    private val context0 = context.applicationContext ?: context
    internal val regular = font(R.font.alegreya_regular)
    internal val medium = font(R.font.alegreya_medium)
    internal val bold = font(R.font.alegreya_bold)
    internal val nastaliq = font(R.font.nastaliq)
    internal val quran = font(R.font.indopak)
    /** A title face, read only when a page asks for it. */
    internal fun royal(id: Int): Typeface = font(id)

    /** Where the photograph ends, in units: from here on greys are black ink alone. */
    var datesFrom = 0f; internal set

    fun month(c: Canvas, m: PrintMonth, scene: Scene, join: Join, tall: Float) {
        c.drawColor(Color.WHITE)
        val cut = tall * 0.44f
        val top = join(c, scene, join, cut, tall)
        datesFrom = top
        val roomy = tall > 1750
        var y = top + if (roomy) 58f else 50f
        write(c, m.title, 60f, y, 112f, ink(scene.hue), bold, Paint.Align.LEFT, 640f)
        write(c, m.month.year.toString(), 1140f, y - 26f, 62f, INK, medium, Paint.Align.RIGHT)
        hijri(c, m.hijri, 1140f, y + 40f, 440f)
        y += if (roomy) 82f else 74f
        y = saying(c, m.line, y + 16f, scene.hue)
        val foot = 62f
        grid(c, m, RectF(40f, y + 12f, 1160f, tall - foot - 8f))
        footer(c, tall - foot / 2 - 8f, m.place, m.method, times)
    }

    /** The Hijri months of the page, in Urdu or English. */
    private fun hijri(c: Canvas, runs: List<Pair<Int, Int>>, x: Float, y: Float, room: Float) {
        val years = runs.map { it.first }.distinct()
        if (urdu) {
            val text = if (years.size == 1) runs.joinToString(" – ") { PrintData.airy(PrintData.URDU[it.second - 1]) } + " " + PrintData.urduDigits(years[0])
            else runs.joinToString(" – ") { PrintData.airy(PrintData.URDU[it.second - 1]) + " " + PrintData.urduDigits(it.first) }
            write(c, text, x, y, 34f, GREEN, nastaliq, Paint.Align.RIGHT, room)
        } else write(c, runs.mapIndexed { i, r -> com.anaskhan.jantri.core.HijriCalendar.names[r.second - 1] + if (i == runs.lastIndex || runs[i + 1].first != r.first) " ${r.first}" else "" }.joinToString(" – "), x, y, 34f, GREEN, medium, Paint.Align.RIGHT, room)
    }

    /** The hadith of the page: Arabic first, its meaning, and where it is from. */
    private fun saying(c: Canvas, l: Line, y: Float, hue: Int): Float {
        write(c, l.arabic, 600f, y + 34f, 48f, ink(hue), quran, Paint.Align.CENTER, 1080f)
        write(c, l.english, 600f, y + 94f, 29f, INK, regular, Paint.Align.CENTER, 1080f)
        write(c, l.source, 600f, y + 121f, 20f, QUIET, regular, Paint.Align.CENTER)
        return y + 132f
    }

    private fun grid(c: Canvas, m: PrintMonth, b: RectF) {
        val head = 46f; val w = b.width() / 7; val h = (b.height() - head) / m.rows
        for (i in 0..6) {
            val d = m.days[i].date.dayOfWeek
            write(c, d.getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH), b.left + w * (i + 0.5f), b.top + head / 2 - 2, 30f, dayInk(d), bold)
        }
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD9D9D9.toInt(); strokeWidth = 1.2f }
        val names = m.days.any { it.inside && it.names.isNotEmpty() }
        // The same places in every square, whatever falls on a day, so rows and columns stay straight.
        val room = h - 10f; val parts = 0.8f + (if (names) 0.4f else 0f) + (if (times) 0.5f else 0f)
        val big = min(76f, room / parts); val free = room - big * parts; val number = 6f + free * 0.35f + big * 0.4f
        m.days.forEachIndexed { i, d ->
            val x = b.left + (i % 7 + 0.5f) * w; val top = b.top + head + (i / 7) * h
            if (i % 7 == 0) c.drawLine(b.left, top, b.right, top, rule)
            if (!d.inside) return@forEachIndexed
            if (d.fasting) c.drawRect(b.left + (i % 7) * w, top + 1f, b.left + (i % 7 + 1) * w, top + h, FAST)
            write(c, d.date.dayOfMonth.toString(), x - w * 0.2f, top + number, big, dayInk(d.date.dayOfWeek), bold, room = w * 0.5f)
            hijriDay(c, d, x + w * 0.24f, top + number, big * 0.52f, w * 0.48f)
            if (names) d.names.firstOrNull()?.let { write(c, it, x, top + number + big * 0.6f, min(23f, max(16f, big * 0.34f)), RED, bold, Paint.Align.CENTER, w - 8f) }
            if (times) pair(c, d.sehri, d.iftar, x, top + h - 5f - free * 0.25f - big * 0.2f, min(29f, max(18f, big * 0.42f)), w - 10f)
        }
        c.drawLine(b.left, b.bottom, b.right, b.bottom, rule)
    }

    /** The day a month begins has its name on a filled label; its last day is ringed. */
    private fun hijriDay(c: Canvas, d: PrintDay, x: Float, y: Float, size: Float, room: Float) {
        val number = if (urdu) PrintData.urduDigits(d.hijri) else d.hijri.toString()
        val face = if (urdu) nastaliq else bold
        val text = if (d.starts == 0) number else if (urdu) "$number ${PrintData.airy(PrintData.URDU[d.starts - 1])}" else "$number ${com.anaskhan.jantri.core.HijriCalendar.names[d.starts - 1]}"
        val z = if (d.starts > 0) size * 0.72f else size
        val wide = measure(text, z, face); val tall = size * 1.2f
        if (d.starts > 0) { val w = min(room, wide + size * 0.9f); c.drawRoundRect(x - w / 2, y - tall / 2, x + w / 2, y + tall / 2, tall / 2, tall / 2, fill(GREEN)); write(c, text, x, y, z, Color.WHITE, face, Paint.Align.CENTER, w - size * 0.7f); return }
        if (d.ends) { val w = max(tall, wide + size * 0.5f); c.drawRoundRect(x - w / 2, y - tall / 2, x + w / 2, y + tall / 2, tall / 2, tall / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f; color = GREEN }) }
        write(c, text, x, y, z, GREEN, face)
    }

    /** When sehri ends, in blue, and iftar, in brown. */
    private fun pair(c: Canvas, a: String, b: String, x: Float, y: Float, size: Float, room: Float) {
        val gap = size * 0.55f; val wa = measure(a, size, medium); val wb = measure(b, size, medium); val all = wa + gap + wb; val k = min(1f, room / all); val left = x - all * k / 2
        write(c, a, left, y, size * k, BLUE, medium, Paint.Align.LEFT); write(c, b, left + (wa + gap) * k, y, size * k, BROWN, medium, Paint.Align.LEFT)
    }

    private fun footer(c: Canvas, y: Float, place: String, method: String, key: Boolean) {
        var x = 40f
        if (key) for ((color, text) in listOf(BLUE to "Sehri ends", BROWN to "Iftar")) { c.drawCircle(x + 9f, y, 9f, fill(color)); x += 26f; x += write(c, text, x, y, 23f, INK, medium, Paint.Align.LEFT) + 28f }
        write(c, "Times for $place. ${method.substringBefore(" (")} method. Islamic dates follow the moon and may move by a day.", 1160f, y, 20f, QUIET, regular, Paint.Align.RIGHT, 1160f - x)
    }

    // The photograph and its edge. Returns where the page may begin.

    internal fun join(c: Canvas, s: Scene, join: Join, cut: Float, tall: Float): Float {
        photo(c, s, cut + 70f)
        val hue = ink(s.hue)
        when (join) {
            Join.MIST -> {
                val stops = FloatArray(13) { it / 12f }; val colors = IntArray(13) { val k = it / 12f; ((k * k * (3 - 2 * k) * 255).toInt() shl 24) or 0xFFFFFF }
                c.drawRect(-40f, cut - 330f, 1240f, cut + 71f, Paint().apply { shader = LinearGradient(0f, cut - 330f, 0f, cut + 30f, colors, stops, Shader.TileMode.CLAMP) })
                return cut + 6f
            }
            Join.WAVES -> {
                fun wave(lift: Float, high: Float, turn: Float) = below(tall) { x -> cut + 28 - lift + high * sin(x / 1200 * 4.4f + turn) + high * 0.3f * sin(x / 1200 * 9 + turn * 2) }
                c.drawPath(wave(96f, 52f, 0.4f), fill(hue).apply { alpha = 128 }); c.drawPath(wave(54f, 46f, 1.1f), fill(hue).apply { alpha = 184 })
                c.drawPath(wave(8f, 40f, 1.9f), cast(Color.WHITE, 18f, -5f, 64)); return cut + 72f
            }
            Join.TORN -> { torn(c, tall, Color.WHITE, 3f) { cut + 20 }; return cut + 62f }
            Join.SHEETS -> {
                torn(c, tall, mix(hue, Color.WHITE, 0.5f), 11f) { x -> cut - 78 + 20 * sin(x / 1200 * 3.4f + 0.5f) }
                torn(c, tall, Color.WHITE, 23f) { x -> cut + 22 + 18 * sin(x / 1200 * 2.7f + 3) }; return cut + 72f
            }
            Join.SOFT -> {
                for (i in 0 until 44) {
                    val k = i / 43f
                    c.drawPath(below(tall) { x -> cut - 216 + k * 214 + (92 - 44 * k) * sin(x / 1200 * 4.6f + 0.5f + k * 0.5f) + 14 * sin(x / 1200 * 10 + k) }, fill(Color.WHITE).apply { alpha = if (i == 43) 255 else ((0.02f + k * k * 0.36f) * 255).toInt() })
                }
                return cut + 58f
            }
            Join.HILLS -> {
                val high = floatArrayOf(70f, 58f, 52f, 40f, 30f); val turn = floatArrayOf(0.2f, 2.3f, 4.2f, 5.6f, 1.5f)
                for (n in 0..4) c.drawPath(below(tall) { x -> cut - 150 + n * 42 + high[n] * sin(x / 1200 * (3.6f + n * 0.5f) + turn[n]) + high[n] * 0.34f * sin(x / 1200 * 7.4f + turn[n] * 1.7f) }, cast(if (n == 4) Color.WHITE else mix(hue, Color.WHITE, 0.06f + n / 4f * 0.88f), 20f, -6f, 76))
                return cut + 62f
            }
        }
    }

    private fun photo(c: Canvas, s: Scene, to: Float) {
        val b = RectF(-40f, -40f, 1240f, to); val k = max(b.width() / s.image.width, b.height() / s.image.height); val w = b.width() / k; val h = b.height() / k
        val from = Rect(((s.image.width - w) / 2).toInt(), ((s.image.height - h) * s.focus).toInt(), ((s.image.width + w) / 2).toInt(), ((s.image.height - h) * s.focus + h).toInt())
        c.drawBitmap(s.image, from, b, Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG))
    }

    /** A sheet torn along a line: its rough pale core, then its face. */
    private fun torn(c: Canvas, tall: Float, face: Int, seed: Float, at: (Float) -> Float) {
        fun tear(s: Float, lift: Float, deep: Float) = below(tall, 3f) { x -> at(x) - lift + (rough(x / 95 + s) - 0.5f) * deep + (hash(Math.round(x / 3) + s * 9) - 0.5f) * 7 }
        c.drawPath(tear(seed, 24f, 74f), cast(Color.WHITE, 30f, -8f, 128)); c.drawPath(tear(seed + 0.35f, 0f, 70f), cast(face, 5f, -2f, 72))
    }

    private inline fun below(tall: Float, step: Float = 8f, edge: (Float) -> Float): Path {
        val p = Path(); p.moveTo(-40f, tall + 80); var x = -40f
        while (x <= 1240f) { p.lineTo(x, edge(x)); x += step }
        p.lineTo(1240f, edge(1240f)); p.lineTo(1240f, tall + 80); p.close(); return p
    }

    internal fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    internal fun cast(color: Int, blur: Float, down: Float, strength: Int) = fill(color).apply { setShadowLayer(blur, 0f, down, strength shl 24) }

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
        internal const val RED = 0xFFC21F2C.toInt()
        internal const val BLUE = 0xFF1F4E8C.toInt()
        internal const val BROWN = 0xFFA04A12.toInt()
        private val FAST = Paint().apply { color = 0xFFEFF6F1.toInt() }
        private val STRIPE = Paint().apply { color = 0xFFF5F5F2.toInt() }
        private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
        private fun dayInk(d: DayOfWeek) = when (d) { DayOfWeek.FRIDAY -> GREEN; DayOfWeek.SUNDAY -> RED; else -> INK }

        internal fun mix(a: Int, b: Int, k: Float): Int { fun one(s: Int) = Math.round((a shr s and 255) * (1 - k) + (b shr s and 255) * k)
            return Color.rgb(one(16), one(8), one(0)) }
        internal fun ink(hue: Int) = mix(hue, 0xFF141414.toInt(), 0.15f)
        private fun hash(n: Float): Float { val v = sin(n * 127.1) * 43758.5453; return (v - floor(v)).toFloat() }
        /** Smooth chance, the same every time, so a page printed in strips still meets. */
        private fun drift(x: Float): Float { val i = floor(x); val f = x - i; val k = f * f * (3 - 2 * f); return hash(i) * (1 - k) + hash(i + 1) * k }
        private fun rough(x: Float) = drift(x) * 0.55f + drift(x * 2.7f + 40) * 0.28f + drift(x * 7.1f + 90) * 0.17f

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
