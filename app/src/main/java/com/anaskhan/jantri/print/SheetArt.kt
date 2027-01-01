package com.anaskhan.jantri.print

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.anaskhan.jantri.R
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** Looks for a sheet. All hold the same days and times. */
enum class SheetLook(val label: String) { TASBIH("Tasbih"), ZEENA("Zeena"), ZAMEEN("Zameen"), KHAJOOR("Khajoor"), NAAM("Naam") }

/** The pictures one page is put together from. */
class Scene(private val images: Map<Int, Bitmap>, val earth: Bitmap? = null) { operator fun get(id: Int): Bitmap = images.getValue(id) }

/** A month of days with when sehri ends and iftar. Everything is placed in units: a page is 1200 wide and [tall] high. */
class SheetArt(private val art: PageArt) {
    private val left = Paint.Align.LEFT; private val right = Paint.Align.RIGHT
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val ashras = listOf("عشرۂ رحمت", "عشرۂ مغفرت", "عشرۂ نجات")

    fun draw(c: Canvas, r: TimeSheet, scene: Scene, tall: Float, look: SheetLook) {
        art.typeFrom = 0f
        when (look) {
            SheetLook.TASBIH -> tasbih(c, r, scene, tall)
            SheetLook.ZEENA -> zeena(c, r, scene, tall)
            SheetLook.ZAMEEN -> zameen(c, r, scene, tall)
            SheetLook.KHAJOOR -> khajoor(c, r, scene, tall)
            SheetLook.NAAM -> naam(c, r, scene, tall)
        }
    }

    // What the looks share.

    private val SheetRow.friday get() = date.dayOfWeek == DayOfWeek.FRIDAY
    private val SheetRow.day: String get() = if (friday) "Jumah" else date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
    private val SheetRow.tag get() = night ?: feast
    /** The name as it fits beside a weekday. */
    private val SheetRow.brief get() = when (val t = tag) { "Islamic new year" -> "New year"; "Day of Arafah" -> "Arafah"; "Shab-e-Meraj" -> "Meraj"; else -> t }
    private fun tens(r: TimeSheet) = listOf(r.rows.subList(0, 10), r.rows.subList(10, 20), r.rows.drop(20))

    private fun image(c: Canvas, b: Bitmap, x: Float, y: Float, w: Float, h: Float, from: Rect? = null) = c.drawBitmap(b, from, RectF(x, y, x + w, y + h), smooth)

    /** The title on the left and its Urdu on the right, each giving way a little when both are long. */
    private fun title(c: Canvas, r: TimeSheet, y: Float, size: Float, color: Int, face: Typeface, urdu: Float, urduColor: Int, urduY: Float = y) {
        val wide = art.write(c, r.urdu, 1144f, urduY, urdu, urduColor, art.nastaliq, right, 520f)
        art.write(c, r.title, 56f, y, size, color, face, left, 1088f - wide - 44f)
    }

    private fun crescent(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        val moon = Path().apply { addCircle(x, y, r, Path.Direction.CW) }
        moon.op(Path().apply { addCircle(x + r * 0.5f, y - r * 0.15f, r * 0.86f, Path.Direction.CW) }, Path.Op.DIFFERENCE); c.drawPath(moon, art.fill(color))
    }

    /** The name of a feast, or of a night with a crescent before it, ending at [x]. */
    private fun tag(c: Canvas, d: SheetRow, x: Float, y: Float, size: Float, color: Int, face: Typeface, room: Float, name: String = d.tag!!) {
        val moon = if (d.night != null) size * 1.15f else 0f
        val wide = art.write(c, name, x, y, size, color, face, right, room - moon)
        if (d.night != null) crescent(c, x - wide - size * 0.62f, y, size * 0.42f, color)
    }

    private fun last(r: TimeSheet) = if (r.nights > 0) "Look for Laylat al-Qadr on the ${if (r.nights == 5) "five " else ""}marked nights. Each begins at iftar. (Sahih al-Bukhari 2017)" else "Islamic dates follow the moon and may move by a day."
    private fun english(r: TimeSheet) = "${r.line.english} (${r.line.source})"

    /** The hadith and the closing line, standing on the foot of the page. */
    private fun words(c: Canvas, r: TimeSheet, arabic: Float, english: Float, last: Float, color: Int, arabicColor: Int, lastColor: Int, plain: Typeface, strong: Typeface, size: Float = 23f) {
        art.write(c, r.line.arabic, 600f, arabic, 36f, arabicColor, art.quran, room = 1080f)
        art.write(c, english(r), 600f, english, size, color, plain, room = 1080f); art.write(c, last(r), 600f, last, 19f, lastColor, strong, room = 1080f)
    }

    // Tasbih: three strands hang from one cord, a stone bead for each day.

    private fun tasbih(c: Canvas, r: TimeSheet, scene: Scene, tall: Float) {
        c.drawColor(0xFFFFFCF6.toInt())
        title(c, r, 112f, 102f, DEEP, art.alegreya, 46f, CORD, 104f)
        art.write(c, r.span, 58f, 208f, 25f, DEEP, art.hankenMedium, left, 540f); art.write(c, r.place, 1144f, 208f, 25f, DEEP, art.hankenMedium, right, 540f)
        val lists = tens(r); val most = lists.maxOf { it.size }
        // The names of nights and feasts stand beside every date on a sheet, or under the times of every one.
        fun named(d: SheetRow, size: Float) = art.measure(d.tag!!, size * 0.9f, art.hankenBold) + if (d.night != null) size * 0.9f * 1.15f else 0f
        val first = 398f; val step = min(112f, (tall - first - 166f) / (most + 1.42f)); val k = step / 109f
        val aside = r.rows.all { d -> val size = 21f * max(k, 0.92f); d.tag == null || 66f + art.measure(d.day, size, if (d.friday) art.hankenBold else art.hankenMedium) + size * 0.34f + art.measure(d.beside, size, art.hankenMedium) + 14f + named(d, size) <= 300f }
        lists.forEachIndexed { n, days ->
            val x = STRANDS[n]; val tx = x + 66f; val stone = STONES[n]; val strand = scene[STRAND[n]]
            // The strand holds eleven beads: as many as the days need, then its tassel.
            val px = strand.width / STRAND_WIDE; val w = STRAND_WIDE * k; val x0 = x - STRAND_LEFT * k
            fun piece(from: Float, to: Float, at: Float) = image(c, strand, x0, at, w, (to - from) * k, Rect(0, Math.round(from * px), strand.width, Math.round(to * px)))
            val top = first - STRAND_TOP * k; val cut = STRAND_TOP + days.size * 109f; val knot = STRAND_TOP - (first - KNOT) / k
            piece(knot, cut, KNOT); piece(STRAND_TOP + 11 * 109f, STRAND_TALL, top + cut * k)
            art.write(c, "Sehri ends", tx, first - 10f, 18f, BLUE, art.hankenBold, left); art.write(c, "Iftar", tx + 134f * k, first - 10f, 18f, RUST, art.hankenBold, left)
            days.forEachIndexed { i, d ->
                val y = first + (i + 0.5f) * step; val big = 42f * k
                art.write(c, d.number.toString(), x + 1f, y + 2.5f, 35f * k, 0x8C000000.toInt(), art.hankenBold); art.write(c, d.number.toString(), x, y + 0.5f, 35f * k, Color.WHITE, art.hankenBold)
                val small = 21f * max(k, 0.92f); val up = y - 27f * k; var at = tx
                at += art.write(c, d.day, at, up, small, if (d.friday) GREEN else DEEP, if (d.friday) art.hankenBold else art.hankenMedium, left) + small * 0.34f
                at += art.write(c, d.beside, at, up, small, DEEP, art.hankenMedium, left)
                art.write(c, d.sehri, tx, y + 13f * k, big, BLUE, art.hankenMedium, left); val end = tx + 134f * k + art.write(c, d.iftar, tx + 134f * k, y + 13f * k, big, RUST, art.hankenMedium, left)
                d.tag?.let { t ->
                    val edge = x + 300f; val size = small * 0.9f; val need = named(d, small)
                    if (aside) tag(c, d, edge, up, size, stone, art.hankenBold, need + 1f)
                    else tag(c, d, tx + need, y + 47.5f * k, size, stone, art.hankenBold, edge - tx)
                }
            }
            if (r.ramadan) art.write(c, ashras[n], tx, first + days.size * step + 92f * k, 30f, stone, art.nastaliq, left)
        }
        // The cord and its knots lie over the strands.
        image(c, scene[R.drawable.print_cord], 0f, 235f, 1200f, 200f)
        words(c, r, tall - 130f, tall - 80f, tall - 47f, DEEP, DEEP, STONES[2], art.hanken, art.hankenMedium)
    }

    // Zeena: a flight of steps in the evening sun, one for each day. Fridays are red, and a ball rests on the days and nights people wait for.

    private fun zeena(c: Canvas, r: TimeSheet, scene: Scene, tall: Float) {
        val plain = scene[R.drawable.print_steps]; val red = scene[R.drawable.print_steps_red]; val px = plain.width / 1200f
        val top = 215f; val foot = 172f; val step = (tall - top - foot) / STEPS; val k = step / STEP; val end = top + STEPS * step
        // The flight is drawn for the wall sheet. On other papers only the steps themselves grow lower.
        fun strip(b: Bitmap, x0: Float, x1: Float, y0: Float, y1: Float) { val at = top + (y0 - top) * k
            image(c, b, x0, at, x1 - x0, (y1 - y0) * k, Rect(Math.round(x0 * px), Math.round(y0 * px), Math.round(x1 * px), Math.round(y1 * px))) }
        image(c, plain, 0f, 0f, 1200f, top + 0.5f, Rect(0, 0, plain.width, Math.round(top * px)))
        strip(plain, 0f, 1200f, top, top + STEPS * STEP)
        image(c, plain, 0f, end - 0.5f, 1200f, tall - end + 0.5f, Rect(0, Math.round((top + STEPS * STEP) * px), plain.width, plain.height))
        r.rows.forEachIndexed { i, d -> if (d.friday) {
            strip(red, 0f, wide(i), top + i * STEP, top + (i + 1) * STEP)
            // The end of its tread, seen behind the narrower steps above.
            if (i > 0) strip(red, wide(i - 1), wide(i), top + max(0f, i * STEP - TREAD - i * (STEP - RISE)), top + i * STEP)
        } }
        title(c, r, 80f, 88f, BARK, art.outfitBold, 42f, BARK, 84f)
        art.write(c, r.span, 1144f, 148f, 23f, BARK, art.outfitMedium, right, 560f); art.write(c, r.place, 1144f, 180f, 23f, BARK, art.outfitMedium, right, if (r.span.isEmpty()) 560f else 300f)
        val rise = RISE * k; val big = rise * 0.83f; val small = rise * 0.64f
        fun mid(i: Int) = top + (i + 1) * step - rise / 2
        for ((x, t) in listOf(104f to "Day", 486f to "Sehri ends", 608f to "Iftar")) art.write(c, t, x, top - 20f, 20f, BARK, art.outfitBold, right)
        r.rows.forEachIndexed { i, d ->
            val y = mid(i); val on = if (d.friday) 0xFFFFF3E2.toInt() else BARK
            art.write(c, d.number.toString(), 104f, y, big, on, art.outfitBold, right)
            art.write(c, d.day, 134f, y, small, on, if (d.friday) art.outfitBold else art.outfitMedium, left); art.write(c, d.beside, 362f, y, small, on, art.outfitMedium, right, 138f)
            art.write(c, d.sehri, 486f, y, big, if (d.friday) on else 0xFF1F4A7C.toInt(), art.outfitBold, right); art.write(c, d.iftar, 608f, y, big, if (d.friday) on else 0xFF9A3417.toInt(), art.outfitBold, right)
            d.tag?.let { t ->
                val b = scene[if (d.night != null) R.drawable.print_ball_night else R.drawable.print_ball_feast]; val w = BALL * k; val x = wide(i) - 45f
                image(c, b, x - w * 0.5f, top + (i + 1) * step - w * 0.66f, w, w * b.height / b.width)
                art.write(c, t, x - 27f * k, y - 1f, small * 0.9f, if (d.friday) on else if (d.night != null) 0xFF1B3F78.toInt() else 0xFF7A4A08.toInt(), art.outfitBold, right, x - 27f * k - 622f)
            }
        }
        words(c, r, tall - 118f, tall - 72f, tall - 42f, BARK, BARK, 0xFF1B3F78.toInt(), art.outfit, art.outfitMedium, 22f)
    }

    private fun wide(i: Int) = 835f + 331f * i / (STEPS - 1)

    // Three plain lists on white paper, for the two looks with a picture above them.

    private class Ink(val text: Int, val number: Int, val sehri: Int, val iftar: Int, val special: Int, val line: Int, val jumah: Int, val jumahRow: Int)

    private fun lists(c: Canvas, r: TimeSheet, y0: Float, h: Float, ink: Ink, size: Float, strong: Typeface, medium: Typeface) {
        val gap = 24f; val w = (1088f - 2 * gap) / 3; val name = 54f
        fun face(d: SheetRow) = if (d.friday) strong else medium
        // A 24-hour clock's times are a figure longer.
        var big = if (r.rows.any { it.sehri.length > 4 || it.iftar.length > 4 }) size * 0.84f else size * 0.96f; var clock: Float; var last: Float; var room: Float; var date: Float; var small: Float
        while (true) {
            clock = r.rows.maxOf { art.measure(it.sehri, big, strong) }; last = r.rows.maxOf { art.measure(it.iftar, big, strong) }
            // Every date on the sheet keeps one size, small enough to stand clear of its sehri time.
            room = w - 6f - last - 23f - clock - name - 14f
            date = 18f * (room / r.rows.maxOf { maxOf(art.measure(it.day, 18f, face(it)), art.measure(it.beside, 18f, medium)) }).coerceAtMost(1f)
            // A feast or a night is named beside its weekday, so the times of every row stay on one line.
            small = r.rows.filter { it.tag != null }.minOfOrNull { (room - 16f - art.measure(it.day, date, face(it))) * 10f / art.measure(it.brief!!, 10f, strong) }?.coerceAtMost(16f) ?: 16f
            if (small >= 13.5f || big < size * 0.66f) break
            big *= 0.98f
        }
        tens(r).forEachIndexed { n, days ->
            val x = 56f + n * (w + gap); val end = x + w - 6f; val sehri = end - last - 23f
            if (r.ramadan) art.write(c, ashras[n], end, y0 - 62f, 27f, ink.line, art.nastaliq, right)
            art.write(c, "Day", x + 6f, y0 - 20f, 18f, ink.text, strong, left); art.write(c, "Sehri ends", sehri, y0 - 20f, 18f, ink.sehri, strong, right); art.write(c, "Iftar", end, y0 - 20f, 18f, ink.iftar, strong, right)
            c.drawRect(x, y0 - 1f, x + w, y0 + 1f, art.fill(ink.line))
            days.forEachIndexed { i, d ->
                val top = y0 + i * h; val mid = top + h / 2 + 0.5f
                if (d.friday) c.drawRect(x, top + 1f, x + w, top + h, art.fill(ink.jumahRow))
                c.drawRect(x, top + h - 0.5f, x + w, top + h + 0.5f, art.fill(0xFFD9DDE0.toInt()))
                art.write(c, d.number.toString(), x + 21f, mid, big, ink.number, strong)
                val on = if (d.friday) ink.jumah else ink.text
                art.write(c, d.day, x + name, mid - h * 0.21f, date, on, face(d), left); art.write(c, d.beside, x + name, mid + h * 0.21f, date, on, medium, left)
                d.brief?.let { art.write(c, it, x + name + room, mid - h * 0.21f, small, ink.special, strong, right) }
                art.write(c, d.sehri, sehri, mid, big, ink.sehri, strong, right); art.write(c, d.iftar, end, mid, big, ink.iftar, strong, right)
            }
        }
    }

    // Zameen: the Earth as the sun leaves it at the sheet's first iftar.

    private fun zameen(c: Canvas, r: TimeSheet, scene: Scene, tall: Float) {
        val h = 51.5f; val y0 = earthFoot(r, tall); c.drawColor(Color.WHITE)
        val photo = scene.earth!!; image(c, photo, 0f, 0f, 1200f, 1200f * photo.height / photo.width); art.typeFrom = 1200f * photo.height / photo.width
        val (x, y) = PrintEarth.spot(r, y0); val first = r.rows.first()
        c.drawCircle(x, y, 7f, art.fill(Color.WHITE).apply { style = Paint.Style.STROKE; strokeWidth = 3f }); c.drawRect(x + 12f, y - 1f, x + 74f, y + 1f, art.fill(Color.WHITE))
        art.write(c, if (r.place.first().isLetter()) r.place.substringBefore(",") else r.place, x + 84f, y - 12f, 23f, Color.WHITE, art.hankenBold, left, 1100f - x - 84f)
        art.write(c, "Iftar on ${first.date.dayOfMonth} ${first.date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}, ${first.iftar}", x + 84f, y + 15f, 20f, Color.WHITE, art.hankenMedium, left)
        val line = y0 - (if (r.ramadan) 130f else 84f); title(c, r, line - 48f, 96f, 0xFF14181F.toInt(), art.hankenLight, 44f, 0xFF14181F.toInt(), line - 56f)
        art.write(c, r.span, 58f, line + 22f, 21f, SLATE, art.hankenMedium, left, 540f); art.write(c, r.place, 1144f, line + 22f, 21f, SLATE, art.hankenMedium, right, 540f)
        lists(c, r, y0, h, Ink(0xFF2A303A.toInt(), 0xFF14181F.toInt(), 0xFF1C55A0.toInt(), 0xFFB4430F.toInt(), 0xFF8A5A00.toInt(), 0xFF14181F.toInt(), GREEN, 0xFFE6F1EC.toInt()), 31f, art.hankenBold, art.hankenMedium)
        art.write(c, english(r), 600f, tall - 80f, 24f, 0xFF2A303A.toInt(), art.hanken, room = 1080f); art.write(c, last(r), 600f, tall - 44f, 19f, 0xFF8A5A00.toInt(), art.hankenMedium, room = 1080f)
    }

    // Khajoor: a date palm's leaf and its shadow over a calendar of weeks, where every Friday stands in one column.

    private fun khajoor(c: Canvas, r: TimeSheet, scene: Scene, tall: Float) {
        val skip = r.rows.first().date.dayOfWeek.value % 7; val weeks = (skip + r.rows.size + 6) / 7; val foot = 174f
        val h = min(150f, (tall - foot - 770f) / weeks); val k = h / 150f; val y0 = tall - foot - weeks * h; val w = 1096f / 7; val x0 = 52f
        c.drawColor(0xFFFFFEF7.toInt())
        // The leaf comes down from the top edge, so on a fuller page it only hangs a little higher.
        val leaf = scene[R.drawable.print_palm]; val high = 1200f * leaf.height / leaf.width; image(c, leaf, 0f, min(0f, y0 - 858f), 1200f, high)
        title(c, r, y0 - 206f, 98f, 0xFF2B2418.toInt(), art.alegreya, 44f, LEAF, y0 - 198f)
        art.write(c, r.span, 58f, y0 - 116f, 24f, 0xFF2B2418.toInt(), art.hankenMedium, left, 540f); art.write(c, r.place, 1144f, y0 - 116f, 24f, 0xFF2B2418.toInt(), art.hankenMedium, right, 540f)
        c.drawRoundRect(x0 + 5 * w, y0 - 46f, x0 + 6 * w, y0 + weeks * h, 6f, 6f, art.fill(0xFFE8EEDB.toInt()))
        listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Jumah", "Sat").forEachIndexed { i, d -> art.write(c, d, x0 + i * w + 12f, y0 - 22f, 22f, if (i == 5) LEAF else 0xFF4D4434.toInt(), art.hankenBold, left) }
        for (i in 0..weeks) c.drawRect(x0, y0 + i * h - (if (i == 0) 1f else 0.5f), x0 + 1096f, y0 + i * h + (if (i == 0) 1f else 0.5f), art.fill(if (i == 0) 0xFF4D4434.toInt() else 0xFFD5CBB6.toInt()))
        val big = 34f * max(k, 0.86f)
        fun sehri(at: Int) = y0 + at / 7 * h + 88f * k
        fun iftar(at: Int) = y0 + at / 7 * h + 124f * k
        // Dates with a long month name take two lines, and then every date on the sheet does.
        val oneLine = r.rows.all { art.measure(it.beside, 18f, art.hankenMedium) + art.measure(it.number.toString(), 40f * max(k, 0.86f), art.hankenBold) <= w - 52f }
        r.rows.forEachIndexed { i, d ->
            val at = skip + i; val x = x0 + at % 7 * w + 12f; val y = y0 + at / 7 * h; val end = x + w - 24f
            val wide = art.write(c, d.number.toString(), x, y + 28f * k, 40f * max(k, 0.86f), if (d.friday) LEAF else 0xFF2B2418.toInt(), art.hankenBold, left)
            val room = end - x - wide - 10f
            if (oneLine) art.write(c, d.beside, end, y + 28f * k, 18f, 0xFF5A5040.toInt(), art.hankenMedium, right)
            else { art.write(c, d.beside.substringBefore(" "), end, y + 18f * k, 16f, 0xFF5A5040.toInt(), art.hankenMedium, right); art.write(c, d.beside.substringAfter(" "), end, y + 38f * k, 16f, 0xFF5A5040.toInt(), art.hankenMedium, right, room) }
            art.write(c, d.sehri, x, sehri(at), big, BLUE, art.hankenBold, left); art.write(c, d.iftar, x, iftar(at), big, RUST, art.hankenBold, left)
            (if (oneLine) d.tag else d.brief)?.let { t -> val room2 = end - x; val need = min(room2, art.measure(t, 17f, art.hankenBold) + if (d.night != null) 20f else 0f); tag(c, d, x + need, y + 59.5f * k, 17f, RUST, art.hankenBold, need + 0.5f, t) }
        }
        // What the two times are, in the first empty day. A month that fills every week says it beside its first times.
        val free = if (skip > 0) 0 else if (r.rows.size < weeks * 7) r.rows.size else -1
        if (free >= 0) { val x = x0 + free % 7 * w + 12f; art.write(c, "Sehri ends", x, sehri(free), 20f, BLUE, art.hankenBold, left); art.write(c, "Iftar", x, iftar(free), 20f, RUST, art.hankenBold, left) }
        else { val x = x0 + w - 12f; art.write(c, "Sehri", x, sehri(0), 16f, BLUE, art.hankenBold, right); art.write(c, "Iftar", x, iftar(0), 16f, RUST, art.hankenBold, right) }
        words(c, r, tall - 118f, tall - 72f, tall - 42f, 0xFF2B2418.toInt(), 0xFF2B2418.toInt(), RUST, art.hanken, art.hankenMedium, 22f)
    }

    // Naam: the month's own name, in glazed green clay with gold dots.

    private fun naam(c: Canvas, r: TimeSheet, scene: Scene, tall: Float) {
        val lists = tens(r).maxOf { it.size }; val foot = 196f; val h = min(57f, (tall - foot - 850f) / lists); val y0 = tall - foot - lists * h
        c.drawColor(0xFFFEFCF9.toInt())
        val name = scene[NAMES[(if (r.english) 12 else 0) + r.month - 1]]; val room = y0 - 196f; val k = min(1f, room / 620f); val high = 1200f * k * name.height / name.width
        image(c, name, 600f - 600f * k, (room - high) / 2 + 8f, 1200f * k, high)
        val wide = art.write(c, r.span, 1144f, y0 - 160f, 25f, 0xFF16231E.toInt(), art.outfitMedium, right, 430f)
        art.write(c, r.title, 56f, y0 - 138f, 84f, 0xFF16231E.toInt(), art.outfitLight, left, 1088f - wide - 44f); art.write(c, r.place, 1144f, y0 - 124f, 25f, 0xFF16231E.toInt(), art.outfit, right, max(wide, 300f))
        lists(c, r, y0, h, Ink(0xFF2C3B35.toInt(), CLAY, 0xFF1C4F86.toInt(), 0xFFA4580C.toInt(), 0xFF8F6512.toInt(), CLAY, CLAY, 0xFFE7F1EC.toInt()), 33f, art.outfitBold, art.outfit)
        words(c, r, tall - 136f, tall - 82f, tall - 46f, 0xFF16231E.toInt(), CLAY, 0xFF8F6512.toInt(), art.outfit, art.outfitMedium)
    }

    companion object {
        private const val STEPS = 31; private const val STEP = 46.8f; private const val RISE = 37.5f; private const val TREAD = 31f; private const val BALL = 88f
        private const val STRAND_WIDE = 214f; private const val STRAND_LEFT = 62f; private const val STRAND_TOP = 60f; private const val KNOT = 353f; private const val STRAND_TALL = 60f + 11 * 109f + 160f
        private val STRANDS = floatArrayOf(98f, 462f, 826f)
        private val STRAND = intArrayOf(R.drawable.print_strand_1, R.drawable.print_strand_2, R.drawable.print_strand_3)
        private val STONES = intArrayOf(0xFF0B5C42.toInt(), 0xFF1B3F8C.toInt(), 0xFF9A3D0D.toInt())
        private const val DEEP = 0xFF2A1D14.toInt(); private const val CORD = 0xFF8E3B2C.toInt(); private const val BLUE = 0xFF1F4A86.toInt(); private const val RUST = 0xFFA23C10.toInt(); private const val GREEN = 0xFF0B6B4F.toInt()
        private const val BARK = 0xFF35190C.toInt(); private const val SLATE = 0xFF444B57.toInt(); private const val LEAF = 0xFF35641F.toInt(); private const val CLAY = 0xFF0E5A45.toInt()
        private val NAMES = intArrayOf(
            R.drawable.print_name_h01, R.drawable.print_name_h02, R.drawable.print_name_h03, R.drawable.print_name_h04, R.drawable.print_name_h05, R.drawable.print_name_h06,
            R.drawable.print_name_h07, R.drawable.print_name_h08, R.drawable.print_name_h09, R.drawable.print_name_h10, R.drawable.print_name_h11, R.drawable.print_name_h12,
            R.drawable.print_name_e01, R.drawable.print_name_e02, R.drawable.print_name_e03, R.drawable.print_name_e04, R.drawable.print_name_e05, R.drawable.print_name_e06,
            R.drawable.print_name_e07, R.drawable.print_name_e08, R.drawable.print_name_e09, R.drawable.print_name_e10, R.drawable.print_name_e11, R.drawable.print_name_e12,
        )

        /** Where Zameen's lists begin, which also says how high the Earth hangs. */
        internal fun earthFoot(r: TimeSheet, tall: Float) = tall - 152f - max(10, r.rows.size - 20) * 51.5f

        /** The pictures a look is made from. */
        internal fun images(look: SheetLook, r: TimeSheet): IntArray = when (look) {
            SheetLook.TASBIH -> STRAND + R.drawable.print_cord
            SheetLook.ZEENA -> intArrayOf(R.drawable.print_steps, R.drawable.print_steps_red, R.drawable.print_ball_night, R.drawable.print_ball_feast)
            SheetLook.ZAMEEN -> intArrayOf()
            SheetLook.KHAJOOR -> intArrayOf(R.drawable.print_palm)
            SheetLook.NAAM -> intArrayOf(NAMES[(if (r.english) 12 else 0) + r.month - 1])
        }
    }
}
