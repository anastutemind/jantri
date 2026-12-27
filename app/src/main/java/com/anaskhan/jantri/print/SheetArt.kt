package com.anaskhan.jantri.print

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Dua
import com.anaskhan.jantri.core.Duas
import com.anaskhan.jantri.print.PageArt.Companion.BLUE
import com.anaskhan.jantri.print.PageArt.Companion.BROWN
import com.anaskhan.jantri.print.PageArt.Companion.GREEN
import com.anaskhan.jantri.print.PageArt.Companion.INK
import com.anaskhan.jantri.print.PageArt.Companion.ink
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** Looks for a sheet. All hold the same three lists. */
enum class SheetLook(val label: String) { CLASSIC("Classic"), EMERALD("Emerald"), ARCHES("Arches") }

/** A month of days in three lists of ten, each with when sehri ends and iftar. In Ramadan the lists are its three ashras. */
class SheetArt(private val art: PageArt) {
    private class Ten(val color: Int, val tint: Int, val urdu: String, val dua: String)
    private val tens = listOf(
        Ten(0xFF0B6B4F.toInt(), 0xFFE7F2EC.toInt(), "عشرۂ رحمت", "rabbighfir"),
        Ten(0xFF1F4E8C.toInt(), 0xFFE8EFF8.toInt(), "عشرۂ مغفرت", "good"),
        Ten(0xFF8A4B08.toInt(), 0xFFFBF1DE.toInt(), "عشرۂ نجات", "qadr"),
    )

    /** Short enough to be read from across a room. */
    private val forMercy = Dua("rabbighfir", "Asking for forgiveness and mercy", "Any time", "رَبِّ اغْفِرْ وَارْحَمْ وَأَنْتَ خَيْرُ الرَّاحِمِينَ", "Rabbighfir warham wa anta khayrur-rahimin",
        "My Lord, forgive and have mercy, for You are the best of the merciful.", com.anaskhan.jantri.core.Grade.QURAN, "Surah al-Mu’minun 23:118")
    private fun duaOf(id: String) = if (id == forMercy.id) forMercy else Duas.of(id)

    fun draw(c: Canvas, r: TimeSheet, scene: Scene, tall: Float, look: SheetLook) {
        val foot = 74f; val duas = if (r.ramadan) 190f else 166f; val dates = r.under; val urdu = r.urdu; val many = max(10, r.rows.size - 20)
        val row = min(92f, (tall * 0.76f - 74f - 190f - 122f) / many); val top = tall - foot - duas - many * row - 122f
        art.typeFrom = top - when (look) { SheetLook.CLASSIC -> 132f; SheetLook.EMERALD -> 216f; SheetLook.ARCHES -> 84f }
        when (look) {
            SheetLook.CLASSIC -> {
                photo(c, scene, tall, Color.WHITE, top - 190f, floatArrayOf(0f, 0f, 0.86f, 0.9f), 190f)
                val y = top - 74f
                val title = art.write(c, r.title, 40f, y, 82f, ink(scene.hue), art.royal(R.font.royal_decorative), Paint.Align.LEFT, 680f)
                art.write(c, urdu, 1152f, y - 16f, 42f, GREEN, art.nastaliq, Paint.Align.RIGHT, 400f); art.write(c, dates, 1156f, y + 40f, 22f, INK, art.medium, Paint.Align.RIGHT, 1156f - 40f - title - 26f)
                lists(c, r, top, row, many, look, tens.map { it.color }, Color.WHITE); words(c, r, tall - foot - duas, tens.map { it.color }, INK)
                last(c, r, tall - foot / 2 - 8f, INK, NIGHT)
            }
            SheetLook.EMERALD -> {
                photo(c, scene, tall, DEEP, top - 250f, floatArrayOf(0f, 0f, 0.8f, 0.93f), 170f)
                art.write(c, urdu, 600f, top - 178f, 42f, CREAM, art.nastaliq, room = 1000f)
                art.write(c, r.title.uppercase(Locale.ENGLISH), 600f, top - 98f, 88f, GOLD, art.royal(R.font.royal_cinzel), room = 1080f); art.write(c, dates, 600f, top - 30f, 23f, CREAM, art.medium)
                lists(c, r, top, row, many, look, List(3) { GOLD }, CREAM); words(c, r, tall - foot - duas, List(3) { GOLD }, CREAM)
                last(c, r, tall - foot / 2 - 8f, CREAM, GOLD)
            }
            SheetLook.ARCHES -> {
                photo(c, scene, tall, IVORY, top - 60f, floatArrayOf(0f, 0f, 0.1f, 1f), min(300f, top - 200f))
                // The title keeps to the sky, on a wash of its own: light on a bright photograph, dark on a dark one.
                val sky = scene.dim(0.5f); val wash = if (sky) 0x10182E else 0xFFFAF0
                c.drawRect(-40f, -40f, 1240f, 350f, Paint().apply { shader = LinearGradient(0f, 0f, 0f, 350f, intArrayOf(((if (sky) 0xB0 else 0xDC) shl 24) or wash, ((if (sky) 0x90 else 0xCC) shl 24) or wash, wash), floatArrayOf(0f, 0.66f, 1f), Shader.TileMode.CLAMP) })
                art.write(c, r.title, 760f, 80f, 98f, if (sky) 0xFFFFE2A6.toInt() else ink(scene.hue), art.royal(R.font.royal_berkshire), room = 740f); art.write(c, urdu, 760f, 176f, 34f, if (sky) CREAM else GREEN, art.nastaliq, room = 700f); art.write(c, dates, 760f, 226f, 22f, if (sky) CREAM else INK, art.medium)
                lists(c, r, top, row, many, look, tens.map { it.color }, 0xFFFFFDF8.toInt()); words(c, r, tall - foot - duas, tens.map { it.color }, INK)
                last(c, r, tall - foot / 2 - 8f, INK, NIGHT)
            }
        }
    }

    /** The photograph behind the page, its mosque around [eye], going over into the page's own colour from [end]. */
    private fun photo(c: Canvas, s: Scene, tall: Float, page: Int, end: Float, veil: FloatArray, eye: Float) {
        c.drawColor(page)
        val high = 1280f * s.image.height / s.image.width; val y = max(eye - high * s.eye, end + 110f - high).coerceAtMost(-40f)
        c.drawBitmap(s.image, null, RectF(-40f, y, 1240f, y + high), Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG))
        val stops = floatArrayOf(0f, end * 0.72f, end + 70f, y + high - 6f, tall).map { it / tall }.toFloatArray(); val solid = 0xFFFFFF and page
        val a = floatArrayOf(veil[0], veil[1], veil[2], 1f, 1f); if (veil[3] < 1f) a[2] = veil[3]
        c.drawRect(-40f, -40f, 1240f, tall + 40f, Paint().apply { shader = LinearGradient(0f, 0f, 0f, tall, IntArray(5) { ((a[it] * 255).toInt() shl 24) or solid }, stops, Shader.TileMode.CLAMP) })
    }

    /** A crescent and the name of the night that begins here. */
    private fun nightTag(c: Canvas, night: String, x: Float, y: Float, size: Float, room: Float) {
        val moon = size * 1.25f; val wide = min(room - moon, art.measure(night, size, art.bold)); val left = x - (moon + wide) / 2; val gold = 0xFFFFD98A.toInt()
        crescent(c, left + size * 0.45f, y, size * 0.5f, gold); art.write(c, night, left + moon, y, size, gold, art.bold, Paint.Align.LEFT, wide + 0.5f)
    }

    /** A card with straight sides, or one that rises to the point of a mosque's arch. */
    private fun card(x: Float, top: Float, w: Float, end: Float, arch: Boolean) = Path().apply {
        if (!arch) { addRoundRect(RectF(x, top, x + w, end), 12f, 12f, Path.Direction.CW); return@apply }
        val spring = top + 86f; val peak = top - 74f
        moveTo(x, end - 12f); lineTo(x, spring)
        cubicTo(x, spring - 84f, x + w * 0.3f, spring - 96f, x + w / 2, peak); cubicTo(x + w * 0.7f, spring - 96f, x + w, spring - 84f, x + w, spring)
        lineTo(x + w, end - 12f); quadTo(x + w, end, x + w - 12f, end); lineTo(x + 12f, end); quadTo(x, end, x, end - 12f); close()
    }

    // Three plain lists side by side, one for each ten.

    private fun lists(c: Canvas, r: TimeSheet, top: Float, h: Float, many: Int, look: SheetLook, heads: List<Int>, paper: Int) {
        val gap = 14f; val w = (1120f - 2 * gap) / 3; val head = 86f; val names = 36f; val green = look == SheetLook.EMERALD; val arch = look == SheetLook.ARCHES
        tens.forEachIndexed { n, ten ->
            val days = if (n < 2) r.rows.subList(n * 10, n * 10 + 10) else r.rows.drop(20)
            val x = 40f + n * (w + gap); val end = top + head + names + many * h; val shape = card(x, top, w, end, arch); val own = if (green) 0xFF0B5A43.toInt() else ten.color
            c.save(); c.clipPath(shape); c.drawColor(paper); c.drawRect(x, top - 90f, x + w, top + head, art.fill(if (green) 0xFF063B2D.toInt() else ten.color))
            days.forEachIndexed { i, d ->
                val y = top + head + names + i * h; val friday = d.date.dayOfWeek == DayOfWeek.FRIDAY; val night = d.night != null
                if (i % 2 == 0) c.drawRect(x, y, x + w, y + h, art.fill(if (green) 0xFFF3E9D0.toInt() else ten.tint))
                if (d.feast != null) c.drawRect(x, y, x + w, y + h, art.fill(FEAST))
                // Jumah is a green row and a special night a dark one. A Friday that ends in a special night is green by day and dark from there.
                if (night) c.drawRect(if (friday) x + w * 0.43f else x, y, x + w, y + h, art.fill(NIGHT))
                if (friday) c.drawRect(x, y, if (night || d.feast != null) x + w * 0.43f else x + w, y + h, art.fill(JUMAH))
            }
            c.restore()
            if (green || arch) c.drawPath(shape, art.fill(if (green) GOLD else ten.color).apply { style = Paint.Style.STROKE; strokeWidth = 3f })
            val ink = if (green) GOLD else Color.WHITE; val mid0 = top + head / 2 + if (arch) 4f else 0f
            if (r.ramadan) art.write(c, PrintData.airy(ten.urdu).replace(" ", " \u2009\u2009"), x + w / 2, mid0, 40f, ink, art.nastaliq, room = w - 40f)
            else art.write(c, "${days.first().number} to ${days.last().number}", x + w / 2, mid0, 42f, ink, art.bold)
            val sehri = x + w * 0.57f; val iftar = x + w * 0.85f; val label = top + head + names / 2 + 2f
            art.write(c, if (r.ramadan) "Fast" else "Day", x + 32f, label, 19f, 0xFF3C3C3C.toInt(), art.medium); art.write(c, "Sehri ends", sehri, label, 19f, BLUE, art.bold); art.write(c, "Iftar", iftar, label, 19f, BROWN, art.bold)
            days.forEachIndexed { i, d ->
                val mid = top + head + names + (i + 0.5f) * h; val friday = d.date.dayOfWeek == DayOfWeek.FRIDAY; val night = d.night; val big = min(41f, h * 0.46f); val dark = night != null && !friday
                art.write(c, d.number.toString(), x + 32f, mid, big, if (dark) Color.WHITE else if (friday) GREEN else own, art.bold)
                if (friday) {
                    val tag = art.measure("Jumah", 20f, art.bold) + 14f; val at = mid - h * 0.17f
                    c.drawRoundRect(x + 62f, at - 14f, x + 62f + tag, at + 14f, 6f, 6f, art.fill(GREEN)); art.write(c, "Jumah", x + 62f + tag / 2, at, 20f, Color.WHITE, art.bold)
                } else art.write(c, d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), x + 66f, mid - h * 0.16f, 22f, if (dark) CREAM else INK, art.medium, Paint.Align.LEFT)
                art.write(c, d.beside, x + 66f, mid + h * 0.2f, 20f, if (dark) CREAM else 0xFF3C3C3C.toInt(), art.medium, Paint.Align.LEFT, 92f)
                // A name takes the foot of the row, so the times move up a little to make room.
                val up = if (night != null || d.feast != null) h * 0.15f else 0f; val small = min(18f, h * 0.22f)
                art.write(c, d.sehri, sehri, if (d.feast != null) mid - up else mid, big, if (night != null) Color.WHITE else BLUE, art.bold)
                art.write(c, d.iftar, iftar, mid - up, big, if (night != null) 0xFFFFD98A.toInt() else BROWN, art.bold)
                if (night != null) nightTag(c, night, x + w * 0.825f, mid + h * 0.27f, small, w * 0.29f)
                else if (d.feast != null) art.write(c, d.feast, x + w * 0.71f, mid + h * 0.28f, small, 0xFF7A3E00.toInt(), art.bold, room = w * 0.54f)
            }
        }
    }

    /** Under the lists: a dua for each ashra, or one hadith for the month. */
    private fun words(c: Canvas, r: TimeSheet, y: Float, colors: List<Int>, text: Int) {
        if (r.ramadan) return duas(c, y, colors, text)
        art.write(c, r.line.arabic, 600f, y + 48f, 46f, colors[0], art.quran, room = 1080f)
        art.write(c, r.line.english, 600f, y + 112f, 29f, text, art.regular, room = 1080f)
        art.write(c, r.line.source, 600f, y + 142f, 19f, text, art.regular)
    }

    private fun duas(c: Canvas, y: Float, colors: List<Int>, text: Int) {
        val each = 1120f / 3
        tens.forEachIndexed { i, t ->
            val d = duaOf(t.dua); val mid = 40f + each * (i + 0.5f); val room = each - 12f
            var down = y + 14f; for (l in wrap(d.arabic, 28f, art.quran, room)) { art.write(c, l, mid, down + 22f, 28f, colors[i], art.quran, room = room); down += 51f }
            down += 6f; for (l in wrap(d.translation, 18f, art.regular, room)) { art.write(c, l, mid, down + 9f, 18f, text, art.regular, room = room); down += 21f }
            art.write(c, d.source.substringBefore(","), mid, down + 9f, 16f, text, art.regular)
        }
    }

    private fun last(c: Canvas, r: TimeSheet, y: Float, text: Int, moon: Int) {
        if (!r.ramadan) { art.write(c, "Islamic dates follow the moon and may move by a day.", 600f, y, 21f, text, art.regular); return }
        val line = "Look for Laylat al-Qadr on these five nights. Each begins at iftar. (Sahih al-Bukhari 2017)"; val wide = min(1060f, art.measure(line, 25f, art.medium)); val x = 600f - (wide + 34f) / 2
        crescent(c, x + 11f, y, 12f, moon); art.write(c, line, x + 34f, y, 25f, text, art.medium, Paint.Align.LEFT, 1060f)
    }

    private fun crescent(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        val moon = Path().apply { addCircle(x, y, r, Path.Direction.CW) }
        moon.op(Path().apply { addCircle(x + r * 0.5f, y - r * 0.15f, r * 0.86f, Path.Direction.CW) }, Path.Op.DIFFERENCE); c.drawPath(moon, art.fill(color))
    }

    private fun wrap(text: String, size: Float, face: Typeface, room: Float): List<String> {
        val out = ArrayList<String>()
        // Lines of about the same length look better than one full line and a leftover word.
        val many = kotlin.math.ceil(art.measure(text, size, face) / room).toInt(); val most = if (many < 2) room else min(room, art.measure(text, size, face) / many * 1.12f)
        for (w in text.split(" ")) { val now = out.lastOrNull(); if (now != null && art.measure("$now $w", size, face) <= most) out[out.lastIndex] = "$now $w" else out += w }
        return out
    }

    /** Whether the part of the photograph behind the title is dark. */
    private fun Scene.dim(limit: Float): Boolean {
        val high = 1280f * image.height / image.width; val from = ((high * eye - 300f).coerceAtLeast(40f) / high * image.height).toInt(); val rows = image.height * 260 / high.toInt(); var sum = 0f; var n = 0
        for (y in from until min(image.height, from + rows) step 24) for (x in image.width / 3 until image.width step 24) { val p = image.getPixel(x, y); sum += (Color.red(p) * 0.3f + Color.green(p) * 0.59f + Color.blue(p) * 0.11f) / 255f; n++ }
        return n > 0 && sum / n < limit
    }

    private companion object {
        const val NIGHT = 0xFF1E2A5E.toInt(); const val JUMAH = 0xFFBFE3CF.toInt(); const val FEAST = 0xFFFFDF9E.toInt()
        const val GOLD = 0xFFE6C173.toInt(); const val CREAM = 0xFFFFF8E7.toInt(); const val IVORY = 0xFFFFFAF0.toInt(); const val DEEP = 0xFF05382B.toInt()
    }
}
