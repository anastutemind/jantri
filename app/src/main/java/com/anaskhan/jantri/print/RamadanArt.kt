package com.anaskhan.jantri.print

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.anaskhan.jantri.core.Ashra
import com.anaskhan.jantri.core.Ashras
import com.anaskhan.jantri.core.Dua
import com.anaskhan.jantri.core.Duas
import com.anaskhan.jantri.print.PageArt.Companion.BLUE
import com.anaskhan.jantri.print.PageArt.Companion.BROWN
import com.anaskhan.jantri.print.PageArt.Companion.GREEN
import com.anaskhan.jantri.print.PageArt.Companion.INK
import com.anaskhan.jantri.print.PageArt.Companion.ink
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.min

/** Two ways to lay out the thirty fasts. */
enum class FastLayout(val label: String) { TILES("Tiles"), ROWS("Rows") }

/** The Ramadan sheet: thirty fasts in their three tens, each with its times. */
class RamadanArt(private val art: PageArt) {
    private class Ten(val color: Int, val tint: Int, val urdu: String, val dua: String)
    private val tens = listOf(
        Ten(0xFF0B6B4F.toInt(), 0xFFE7F2EC.toInt(), "رحمت", "rabbighfir"),
        Ten(0xFF1F4E8C.toInt(), 0xFFE8EFF8.toInt(), "مغفرت", "good"),
        Ten(0xFF8A4B08.toInt(), 0xFFFBF1DE.toInt(), "نجات", "qadr"),
    )

    /** Short enough to be read from across a room. */
    private val forMercy = Dua("rabbighfir", "Asking for forgiveness and mercy", "Any time", "رَبِّ اغْفِرْ وَارْحَمْ وَأَنْتَ خَيْرُ الرَّاحِمِينَ", "Rabbighfir warham wa anta khayrur-rahimin",
        "My Lord, forgive and have mercy, for You are the best of the merciful.", com.anaskhan.jantri.core.Grade.QURAN, "Surah al-Mu’minun 23:118")
    private fun duaOf(id: String) = if (id == forMercy.id) forMercy else Duas.of(id)

    fun draw(c: Canvas, r: PrintRamadan, scene: Scene, tall: Float, layout: FastLayout) {
        c.drawColor(Color.WHITE)
        behind(c, scene, tall)
        // Black type on a photograph would lose its halo if greys changed ink half way, so the whole page keeps the full mix.
        art.datesFrom = Float.MAX_VALUE
        val y = tall * 0.155f
        art.write(c, "Ramadan ${r.year}", 48f, y, 92f, ink(scene.hue), art.bold, Paint.Align.LEFT, 620f)
        art.write(c, PrintData.airy("رمضان المبارک") + " " + PrintData.urduDigits(r.year), 1152f, y - 10f, 46f, GREEN, art.nastaliq, Paint.Align.RIGHT, 430f)
        val from = r.rows.first().date; val to = r.rows.last().date
        art.write(c, "${from.format(LONG)} to ${to.format(LONG)} ${to.year}, ${r.place}", 1152f, y + 44f, 23f, INK, art.medium, Paint.Align.RIGHT, 560f)
        val bottom = tall - 74f
        if (layout == FastLayout.TILES) tiles(c, r, y + 76f, bottom) else rows(c, r, y + 80f, bottom)
        key(c, r, tall - 50f, layout == FastLayout.ROWS)
    }

    /** The whole photograph behind the page: clear at the top, then under a veil that leaves only its colours beneath the times. */
    private fun behind(c: Canvas, s: Scene, tall: Float) {
        val high = 1280f * s.image.height / s.image.width
        c.drawBitmap(s.image, null, RectF(-40f, -40f, 1240f, high - 40f), Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG))
        val stops = floatArrayOf(0f, 0.07f, 0.13f, 0.18f, 0.24f, 0.66f, 0.74f, 1f); val veil = floatArrayOf(0f, 0f, 0.42f, 0.78f, 0.84f, 0.9f, 1f, 1f)
        val end = high - 40f
        // Its last lines must be gone before the picture is.
        val at = FloatArray(8) { min(stops[it] * tall, if (it >= 6) end - 4f + it else Float.MAX_VALUE) / tall }
        c.drawRect(-40f, -40f, 1240f, tall + 40f, Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, 0f, tall, IntArray(8) { ((veil[it] * 255).toInt() shl 24) or 0xFFFFFF }, at, android.graphics.Shader.TileMode.CLAMP) })
    }

    // One tile a day, five to a line, each ten under its own name and dua.

    private fun tiles(c: Canvas, r: PrintRamadan, top: Float, bottom: Float) {
        val head = 106f; val salah = 42f; val gap = 10f; val apart = 20f; val part = (bottom - top - 2 * apart) / 3; val h = (part - head - salah - gap) / 2; val w = (1120f - 4 * gap) / 5
        Ashras.all.forEachIndexed { n, a ->
            val y = top + n * (part + apart); val ten = tens[n]; val days = r.rows.filter { it.day in a.days }
            tenHead(c, a, ten, y, head)
            days.forEachIndexed { i, d -> tile(c, d, ten, RectF(40f + (i % 5) * (w + gap), y + head + (i / 5) * (h + gap), 40f + (i % 5) * (w + gap) + w, y + head + (i / 5) * (h + gap) + h)) }
            salahOf(c, days, ten, y + part - salah / 2 + 4f)
        }
    }

    /** The other prayers move only a few minutes in ten days, so one line serves them all. */
    private fun salahOf(c: Canvas, days: List<FastRow>, ten: Ten, y: Float) {
        fun span(of: (FastRow) -> String) = of(days.first()).let { a -> of(days.last()).let { b -> if (a == b) a else "$a to $b" } }
        val each = listOf("Fajr" to span { it.fajr }, "Zuhr" to span { it.dhuhr }, "Asr" to span { it.asr }, "Isha" to span { it.isha })
        each.forEachIndexed { i, (n, t) ->
            val x = 40f + 280f * i; val name = art.write(c, n, x, y, 25f, ten.color, art.bold, Paint.Align.LEFT); art.write(c, t, x + name + 12f, y, 25f, INK, art.medium, Paint.Align.LEFT)
        }
    }

    private fun tenHead(c: Canvas, a: Ashra, ten: Ten, y: Float, h: Float) {
        val name = art.write(c, a.name.substringBefore(" from"), 40f, y + 30f, 44f, ten.color, art.bold, Paint.Align.LEFT)
        art.write(c, PrintData.airy(ten.urdu), 40f + name + 22f, y + 28f, 34f, ten.color, art.nastaliq, Paint.Align.LEFT)
        art.write(c, "Fasts ${a.days.first} to ${a.days.last}", 40f, y + 70f, 23f, 0xFF3C3C3C.toInt(), art.medium, Paint.Align.LEFT)
        dua(c, duaOf(ten.dua), 1160f, y, h - 8f, 800f, ten.color)
    }

    /** A dua set against the right: the Arabic on as many lines as it needs, then its meaning and source. */
    private fun dua(c: Canvas, d: Dua, right: Float, y: Float, h: Float, room: Float, color: Int) {
        val long = d.arabic.length > 110; val size = if (long) 25f else 36f
        val lines = wrap(d.arabic, size, art.quran, room); val step = size * 1.42f
        val mean = "${d.translation} ${d.source.substringBefore(",")}"; val small = if (long) 16f else 20f; val below = wrap(mean, small, art.regular, room)
        val all = lines.size * step + below.size * small * 1.2f; var at = y + (h - all) / 2
        for (l in lines) { art.write(c, l, right, at + step / 2, size, color, art.quran, Paint.Align.RIGHT, room); at += step }
        for (l in below) { art.write(c, l, right, at + small * 0.6f, small, INK, art.regular, Paint.Align.RIGHT, room); at += small * 1.2f }
    }

    /** The fast and its date on the ten's own colour, then the two times that matter, large and named. */
    private fun tile(c: Canvas, d: FastRow, ten: Ten, b: RectF) {
        val h = b.height(); val bar = min(50f, h * 0.36f); val line = b.top + bar / 2; val friday = d.date.dayOfWeek == DayOfWeek.FRIDAY
        c.save(); c.clipPath(Path().apply { addRoundRect(b, 10f, 10f, Path.Direction.CW) })
        c.drawRect(b, art.fill(Color.WHITE).apply { alpha = 236 }); c.drawRect(b.left, b.top, b.right, b.top + bar, art.fill(ten.color)); c.restore()
        val number = art.write(c, d.day.toString(), b.left + 14f, line, bar * 0.8f, Color.WHITE, art.bold, Paint.Align.LEFT)
        if (Ashras.oddNight(d.day)) crescent(c, b.left + 14f + number + 20f, line, bar * 0.23f, 0xFFFFE08A.toInt())
        val date = d.date.format(SHORT); val size = 23f; val end = b.right - 12f
        if (friday) {
            val wide = art.write(c, date, end, line, size, Color.WHITE, art.medium, Paint.Align.RIGHT); val tag = art.measure("Jumah", 21f, art.bold) + 14f; val x = end - wide - 7f
            c.drawRoundRect(x - tag, line - 14f, x, line + 14f, 6f, 6f, art.fill(Color.WHITE)); art.write(c, "Jumah", x - tag / 2, line, 21f, GREEN, art.bold)
        } else art.write(c, d.date.format(DAY), end, line, size, Color.WHITE, art.medium, Paint.Align.RIGHT, b.width() - number - 60f)
        val body = h - bar; val big = min(45f, body * 0.5f)
        for ((x, name, time, color) in listOf(Side(b.left + b.width() * 0.26f, "Sehri ends", d.sehri, BLUE), Side(b.left + b.width() * 0.74f, "Iftar", d.iftar, BROWN))) {
            art.write(c, name, x, b.top + bar + body * 0.24f, 21f, 0xFF3C3C3C.toInt(), art.medium); art.write(c, time, x, b.top + bar + body * 0.64f, big, color, art.bold)
        }
        c.drawRect(b.centerX() - 0.8f, b.top + bar + body * 0.2f, b.centerX() + 0.8f, b.bottom - body * 0.16f, art.fill(0xFFCFCFCF.toInt()))
    }
    private data class Side(val x: Float, val name: String, val time: String, val color: Int)

    // One row a day, with the tens as bands and three duas below.

    private fun rows(c: Canvas, r: PrintRamadan, top: Float, bottom: Float) {
        val duas = 164f; val head = 34f; val left = 84f; val right = 1160f; val h = (bottom - duas - top - head) / r.rows.size; val w = right - left
        val at = listOf("Fast" to 0.045f, "Date" to 0.2f, "Sehri ends" to 0.41f, "Iftar" to 0.56f, "Fajr" to 0.69f, "Zuhr" to 0.78f, "Asr" to 0.87f, "Isha" to 0.955f)
        at.forEachIndexed { i, (n, x) -> art.write(c, n, left + w * x, top + head / 2 - 2, 23f, when (i) { 2 -> BLUE; 3 -> BROWN; else -> INK }, art.bold) }
        val line = Paint().apply { color = Color.WHITE; strokeWidth = 2f }
        Ashras.all.forEachIndexed { n, a ->
            val days = r.rows.filter { it.day in a.days }; val y = top + head + (a.days.first - 1) * h; val end = y + days.size * h
            c.drawRect(40f, y, right, end - 3f, art.fill(tens[n].tint).apply { alpha = 238 }); c.drawRect(40f, y, 76f, end - 3f, art.fill(tens[n].color))
            c.save(); c.rotate(-90f, 58f, (y + end) / 2); art.write(c, a.name.substringBefore(" from"), 58f, (y + end) / 2, 27f, Color.WHITE, art.bold); c.restore()
        }
        r.rows.forEachIndexed { i, d ->
            val y = top + head + i * h; val mid = y + h / 2 - 1f; val ten = tens[(d.day - 1) / 10]; val friday = d.date.dayOfWeek == DayOfWeek.FRIDAY
            if (i % 10 > 0) c.drawLine(76f, y - 1f, right, y - 1f, line)
            art.write(c, d.day.toString(), left + w * 0.045f, mid, min(31f, h * 0.88f), ten.color, art.bold)
            if (Ashras.oddNight(d.day)) crescent(c, left + w * 0.085f, mid, h * 0.24f, ten.color)
            dayName(c, d, left + w * 0.3f, mid, min(23f, h * 0.68f), friday)
            art.write(c, d.sehri, left + w * 0.41f, mid, min(31f, h * 0.88f), BLUE, art.bold); art.write(c, d.iftar, left + w * 0.56f, mid, min(31f, h * 0.88f), BROWN, art.bold)
            listOf(d.fajr, d.dhuhr, d.asr, d.isha).forEachIndexed { k, t -> art.write(c, t, left + w * at[4 + k].second, mid, min(22f, h * 0.65f), INK, art.medium) }
        }
        val y = bottom - duas + 12f; val each = 1120f / 3
        tens.forEachIndexed { i, t ->
            val d = duaOf(t.dua); val mid = 40f + each * (i + 0.5f); val room = each - 28f; val long = d.arabic.length > 110; val size = if (long) 21f else 31f
            var down = y; for (l in wrap(d.arabic, size, art.quran, room)) { art.write(c, l, mid, down + size * 0.75f, size, t.color, art.quran, room = room); down += size * 1.4f }
            down += 5f; for (l in wrap(if (long) d.title else d.translation, 17f, art.regular, room)) { art.write(c, l, mid, down + 10f, 17f, INK, art.regular, room = room); down += 20f }
            art.write(c, d.source.substringBefore(","), mid, down + 10f, 16f, 0xFF3C3C3C.toInt(), art.regular)
        }
    }

    /** "Mon 8 Feb", with Friday on a filled green label as Jumah. */
    private fun dayName(c: Canvas, d: FastRow, right: Float, y: Float, size: Float, friday: Boolean) {
        if (!friday) { art.write(c, d.date.format(DAY), right, y, size, INK, art.medium, Paint.Align.RIGHT); return }
        val date = d.date.format(SHORT); val wide = art.write(c, date, right, y, size, GREEN, art.bold, Paint.Align.RIGHT); val tag = art.measure("Jumah", size, art.bold) + size * 0.8f; val x = right - wide - 8f
        c.drawRoundRect(x - tag, y - size * 0.62f, x, y + size * 0.62f, size * 0.3f, size * 0.3f, art.fill(GREEN)); art.write(c, "Jumah", x - tag / 2, y, size, Color.WHITE, art.bold)
    }

    private fun crescent(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        val moon = Path().apply { addCircle(x, y, r, Path.Direction.CW) }
        moon.op(Path().apply { addCircle(x + r * 0.5f, y - r * 0.15f, r * 0.86f, Path.Direction.CW) }, Path.Op.DIFFERENCE); c.drawPath(moon, art.fill(color))
    }

    private fun key(c: Canvas, r: PrintRamadan, y: Float, colours: Boolean) {
        var x = 40f
        if (colours) for ((color, t) in listOf(BLUE to "Sehri ends", BROWN to "Iftar")) { c.drawCircle(x + 8f, y, 8f, art.fill(color)); x += 23f; x += art.write(c, t, x, y, 20f, INK, art.medium, Paint.Align.LEFT) + 20f }
        crescent(c, x + 9f, y, 9f, tens[2].color); x += 26f
        x += art.write(c, "Odd night, from iftar the evening before. Look for Laylat al-Qadr in these (Sahih al-Bukhari 2017)", x, y, 20f, INK, art.medium, Paint.Align.LEFT, 1160f - x)
        art.write(c, "Times by the ${r.method.substringBefore(" (")} method. The first day follows the moon. Stop eating at the sehri time. The names of the three ashras are traditional.", 40f, y + 26f, 17f, 0xFF3C3C3C.toInt(), art.regular, Paint.Align.LEFT, 1120f)
    }

    private fun wrap(text: String, size: Float, face: Typeface, room: Float): List<String> {
        val out = ArrayList<String>()
        // Lines of about the same length look better than one full line and a leftover word.
        val many = kotlin.math.ceil(art.measure(text, size, face) / room).toInt(); val most = if (many < 2) room else min(room, art.measure(text, size, face) / many * 1.12f)
        for (w in text.split(" ")) { val now = out.lastOrNull(); if (now != null && art.measure("$now $w", size, face) <= most) out[out.lastIndex] = "$now $w" else out += w }
        return out
    }

    private companion object {
        val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
        val SHORT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
        val LONG: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)
    }
}
