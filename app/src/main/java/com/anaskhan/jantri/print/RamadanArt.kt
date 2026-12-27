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

/** Three ways to lay out the thirty fasts. */
enum class FastLayout(val label: String) { TILES("Tiles"), WEEKS("Calendar"), LIST("List") }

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
        val bottom = tall - 112f
        when (layout) { FastLayout.TILES -> tiles(c, r, y + 76f, bottom); FastLayout.WEEKS -> weeks(c, r, y + 82f, bottom); FastLayout.LIST -> list(c, r, y + 82f, bottom) }
        key(c, tall - 86f)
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
        val head = 106f; val gap = 10f; val apart = 20f; val part = (bottom - top - 2 * apart) / 3; val h = (part - head - gap) / 2; val w = (1120f - 4 * gap) / 5
        Ashras.all.forEachIndexed { n, a ->
            val y = top + n * (part + apart); val ten = tens[n]; val days = r.rows.filter { it.day in a.days }
            tenHead(c, a, ten, y, head)
            days.forEachIndexed { i, d -> tile(c, d, ten, RectF(40f + (i % 5) * (w + gap), y + head + (i / 5) * (h + gap), 40f + (i % 5) * (w + gap) + w, y + head + (i / 5) * (h + gap) + h)) }
        }
    }

    private fun which(a: Ashra) = when (a.days.first) { 1 -> "First 10 fasts"; 11 -> "Middle 10 fasts"; else -> "Last 10 fasts" }

    /** An Islamic night comes before its day, so the 21st night begins at the iftar of the 20th fast. */
    private fun nightAfter(d: FastRow) = if (Ashras.oddNight(d.day + 1)) d.day + 1 else null
    private fun nightTag(c: Canvas, night: Int, x: Float, y: Float, size: Float) {
        val text = "Night $night"; val wide = art.measure(text, size, art.bold); val all = wide + size * 1.25f; val left = x - all / 2
        c.drawRoundRect(left - size * 0.5f, y - size * 0.72f, left + all + size * 0.5f, y + size * 0.72f, size * 0.35f, size * 0.35f, art.fill(NIGHT))
        crescent(c, left + size * 0.45f, y, size * 0.45f, 0xFFFFE08A.toInt()); art.write(c, text, left + size * 1.25f, y, size, Color.WHITE, art.bold, Paint.Align.LEFT)
    }

    private fun tenHead(c: Canvas, a: Ashra, ten: Ten, y: Float, h: Float) {
        val name = art.write(c, a.name.substringBefore(" from"), 40f, y + 30f, 44f, ten.color, art.bold, Paint.Align.LEFT)
        art.write(c, PrintData.airy(ten.urdu), 40f + name + 22f, y + 28f, 34f, ten.color, art.nastaliq, Paint.Align.LEFT)
        art.write(c, which(a), 40f, y + 70f, 23f, 0xFF3C3C3C.toInt(), art.medium, Paint.Align.LEFT)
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
        val date = d.date.format(SHORT); val size = 23f; val end = b.right - 12f
        if (friday) {
            val wide = art.write(c, date, end, line, size, Color.WHITE, art.medium, Paint.Align.RIGHT); val tag = art.measure("Jumah", 21f, art.bold) + 14f; val x = end - wide - 7f
            c.drawRoundRect(x - tag, line - 14f, x, line + 14f, 6f, 6f, art.fill(Color.WHITE)); art.write(c, "Jumah", x - tag / 2, line, 21f, GREEN, art.bold)
        } else art.write(c, d.date.format(DAY), end, line, size, Color.WHITE, art.medium, Paint.Align.RIGHT, b.width() - number - 60f)
        val night = nightAfter(d); val body = h - bar - 22f; val big = min(48f, body * 0.52f)
        for ((x, name, time, color) in listOf(Side(b.left + b.width() * 0.26f, "Sehri ends", d.sehri, BLUE), Side(b.left + b.width() * 0.74f, "Iftar", d.iftar, BROWN))) {
            art.write(c, name, x, b.top + bar + body * 0.24f, 21f, 0xFF3C3C3C.toInt(), art.medium); art.write(c, time, x, b.top + bar + body * 0.64f, big, color, art.bold)
        }
        c.drawRect(b.centerX() - 0.8f, b.top + bar + body * 0.2f, b.centerX() + 0.8f, b.top + bar + body * 0.84f, art.fill(0xFFCFCFCF.toInt()))
        if (night != null) nightTag(c, night, b.left + b.width() * 0.71f, b.bottom - 17f, 17f)
    }
    private data class Side(val x: Float, val name: String, val time: String, val color: Int)

    // An ordinary calendar: weekdays across, one box a day, coloured by its ten.

    private fun weeks(c: Canvas, r: PrintRamadan, top: Float, bottom: Float) {
        val gap = 7f; val w = (1120f - 6 * gap) / 7; val names = 46f; val days = 38f; val duas = 186f
        Ashras.all.forEachIndexed { n, a ->
            val x = 40f + n * (1120f + gap) / 3; val wide = (1120f - 2 * gap) / 3
            c.drawRoundRect(x, top, x + wide, top + names, 10f, 10f, art.fill(tens[n].color)); art.write(c, "${which(a)}: ${a.name.substringBefore(" from")}", x + wide / 2, top + names / 2, 25f, Color.WHITE, art.bold)
        }
        val first = r.rows.first().date.dayOfWeek.value - 1; val lines = (first + r.rows.size + 6) / 7
        val y0 = top + names + days + 8f; val h = (bottom - duas - y0 - (lines - 1) * gap) / lines
        for (i in 0..6) { val day = DayOfWeek.of(i + 1); art.write(c, if (day == DayOfWeek.FRIDAY) "Jumah" else day.getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH), 40f + i * (w + gap) + w / 2, y0 - days / 2 - 2f, 25f, if (day == DayOfWeek.FRIDAY) GREEN else INK, art.bold) }
        r.rows.forEachIndexed { i, d ->
            val at = first + i; val ten = tens[(d.day - 1) / 10]; val x = 40f + (at % 7) * (w + gap); val y = y0 + (at / 7) * (h + gap); val b = RectF(x, y, x + w, y + h); val bar = min(50f, h * 0.24f)
            c.save(); c.clipPath(Path().apply { addRoundRect(b, 10f, 10f, Path.Direction.CW) }); c.drawRect(b, art.fill(Color.WHITE).apply { alpha = 238 }); c.drawRect(x, y, x + w, y + bar, art.fill(ten.color)); c.restore()
            art.write(c, d.day.toString(), x + 11f, y + bar / 2, bar * 0.82f, Color.WHITE, art.bold, Paint.Align.LEFT); art.write(c, d.date.format(SHORT), x + w - 10f, y + bar / 2, 22f, Color.WHITE, art.medium, Paint.Align.RIGHT)
            val night = nightAfter(d); val body = h - bar - 30f; val big = min(44f, body * 0.31f)
            for ((k, side) in listOf(Side(0.14f, "Sehri ends", d.sehri, BLUE), Side(0.6f, "Iftar", d.iftar, BROWN)).withIndex()) {
                val t = y + bar + body * (0.06f + 0.46f * k); art.write(c, side.name, x + w / 2, t + body * 0.09f, min(19f, body * 0.13f), 0xFF3C3C3C.toInt(), art.medium); art.write(c, side.time, x + w / 2, t + body * 0.3f, big, side.color, art.bold)
            }
            if (night != null) nightTag(c, night, x + w / 2, b.bottom - 20f, 18f)
        }
        duasBelow(c, bottom - duas + 14f)
    }

    // Three plain lists side by side, one for each ten.

    private fun list(c: Canvas, r: PrintRamadan, top: Float, bottom: Float) {
        val gap = 14f; val w = (1120f - 2 * gap) / 3; val head = 62f; val names = 36f; val duas = 186f; val h = (bottom - duas - top - head - names) / 10
        Ashras.all.forEachIndexed { n, a ->
            val x = 40f + n * (w + gap); val ten = tens[n]; val b = RectF(x, top, x + w, bottom - duas)
            c.save(); c.clipPath(Path().apply { addRoundRect(b, 12f, 12f, Path.Direction.CW) }); c.drawRect(b, art.fill(Color.WHITE).apply { alpha = 240 }); c.drawRect(x, top, x + w, top + head, art.fill(ten.color)); c.restore()
            art.write(c, "${which(a)}: ${a.name.substringBefore(" from")}", x + w / 2, top + head / 2, 26f, Color.WHITE, art.bold)
            val sehri = x + w * 0.57f; val iftar = x + w * 0.85f
            art.write(c, "Fast", x + 30f, top + head + names / 2 + 2f, 19f, 0xFF3C3C3C.toInt(), art.medium); art.write(c, "Sehri ends", sehri, top + head + names / 2 + 2f, 19f, BLUE, art.bold); art.write(c, "Iftar", iftar, top + head + names / 2 + 2f, 19f, BROWN, art.bold)
            r.rows.filter { it.day in a.days }.forEachIndexed { i, d ->
                val y = top + head + names + i * h; val mid = y + h / 2; val friday = d.date.dayOfWeek == DayOfWeek.FRIDAY; val night = nightAfter(d)
                if (i % 2 == 0) c.drawRect(x, y, x + w, y + h, art.fill(ten.tint))
                art.write(c, d.day.toString(), x + 30f, mid, min(42f, h * 0.46f), ten.color, art.bold)
                art.write(c, d.date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH).let { if (friday) "Jumah" else it }, x + 64f, mid - h * 0.16f, 22f, if (friday) GREEN else INK, if (friday) art.bold else art.medium, Paint.Align.LEFT)
                art.write(c, d.date.format(SHORT), x + 64f, mid + h * 0.17f, 20f, 0xFF3C3C3C.toInt(), art.medium, Paint.Align.LEFT)
                art.write(c, d.sehri, sehri, mid, min(40f, h * 0.44f), BLUE, art.bold); art.write(c, d.iftar, iftar, if (night != null) mid - h * 0.15f else mid, min(40f, h * 0.44f), BROWN, art.bold)
                if (night != null) nightTag(c, night, x + w * 0.82f, mid + h * 0.27f, 16f)
            }
        }
        duasBelow(c, bottom - duas + 14f)
    }

    private fun duasBelow(c: Canvas, y: Float) {
        val each = 1120f / 3
        tens.forEachIndexed { i, t ->
            val d = duaOf(t.dua); val mid = 40f + each * (i + 0.5f); val room = each - 12f
            var down = y; for (l in wrap(d.arabic, 30f, art.quran, room)) { art.write(c, l, mid, down + 20f, 30f, t.color, art.quran, room = room); down += 41f }
            down += 6f; for (l in wrap(d.translation, 18f, art.regular, room)) { art.write(c, l, mid, down + 9f, 18f, INK, art.regular, room = room); down += 21f }
            art.write(c, d.source.substringBefore(","), mid, down + 9f, 16f, 0xFF3C3C3C.toInt(), art.regular)
        }
    }

    private fun crescent(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        val moon = Path().apply { addCircle(x, y, r, Path.Direction.CW) }
        moon.op(Path().apply { addCircle(x + r * 0.5f, y - r * 0.15f, r * 0.86f, Path.Direction.CW) }, Path.Op.DIFFERENCE); c.drawPath(moon, art.fill(color))
    }

    private fun key(c: Canvas, y: Float) {
        art.write(c, "Stop eating by the sehri time. Open your fast at the iftar time.", 40f, y, 25f, INK, art.bold, Paint.Align.LEFT, 1120f)
        crescent(c, 51f, y + 34f, 11f, NIGHT)
        art.write(c, "Special night, starting at that iftar. One of these may be Laylat al-Qadr, so pray more. (Sahih al-Bukhari 2017)", 74f, y + 34f, 22f, INK, art.medium, Paint.Align.LEFT, 1086f)
        art.write(c, "Ramadan can start a day earlier or later, when the new moon is seen.", 40f, y + 64f, 19f, 0xFF3C3C3C.toInt(), art.medium, Paint.Align.LEFT, 1120f)
    }

    private fun wrap(text: String, size: Float, face: Typeface, room: Float): List<String> {
        val out = ArrayList<String>()
        // Lines of about the same length look better than one full line and a leftover word.
        val many = kotlin.math.ceil(art.measure(text, size, face) / room).toInt(); val most = if (many < 2) room else min(room, art.measure(text, size, face) / many * 1.12f)
        for (w in text.split(" ")) { val now = out.lastOrNull(); if (now != null && art.measure("$now $w", size, face) <= most) out[out.lastIndex] = "$now $w" else out += w }
        return out
    }

    private companion object {
        const val NIGHT = 0xFF3A2C6B.toInt()
        val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
        val SHORT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
        val LONG: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)
    }
}
