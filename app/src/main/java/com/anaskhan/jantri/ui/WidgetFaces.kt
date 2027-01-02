package com.anaskhan.jantri.ui

import android.content.res.Resources
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.AvoidTime
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.Overhead
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.notify.WidgetDay
import com.anaskhan.jantri.ui.Live.At
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val EDGE = 18f
/** White words on land and sea stand on a dark mist in both themes. */
private val GROUND = androidx.compose.ui.graphics.Shadow(Color(0xE6050C1E), Offset(0f, 1f), 11f)
/** Words on the red step. */
private val CREAM = Color(0xFFFFF6EC)

/** The widgets that show the day: the next prayer, the five, today, and all of it. Each design tells the day in its own way. */
internal class WidgetFaces(res: Resources, s: Settings, skin: Skin, measurer: TextMeasurer, still: LocalDateTime? = null) : WidgetPaint(res, s, skin, measurer, still) {

// ---- The five prayers

/** All five prayers on a strip. With more height the day stands over them, and with still more they stand in a list. */
fun DrawScope.prayers(d: WidgetDay) {
    sheet(300f, 50f) { W, H ->
        val tall = H >= 124; ground(if (skin.design == Design.ZAMEEN && !tall) 0.45f else 0f); val top = if (tall) 42f else 0f; val at = d.at
        val (next, _) = d.prayer; val five = WidgetDay.five.map { m -> if (d.past(d.of(Mark.ISHA)) || m != next.mark) d.of(m) else next }
        if (tall) { val p = d.s.placeName.substringBefore(','); say(d.date, EDGE, 28f, 15.5f, skin.ink, true, max = W * 0.6f); say(p, W - EDGE, 28f, 13f, skin.soft, at = At.RIGHT, max = W * 0.32f); rule(EDGE, W - EDGE, top - 1) }
        if (H - top >= 130) {
            // With room to spare the five stand under each other, each beside its own stone, ball or weight.
            val row = (H - top - 14) / 5; val size = (row * 0.54f).coerceAtMost(23f); val own = skin.design == Design.TASBIH || skin.design == Design.SAAHUL; val left = if (own) 22f + row * 0.86f else 22f
            five.forEachIndexed { i, m ->
                val y = top + 7 + row * i; val on = m.mark == next.mark; val base = y + row / 2 + size * 0.35f; val ink = if (on) skin.onKey else skin.ink
                if (on) drawRoundRect(skin.key, Offset(9f.d, (y + 1).d), Size((W - 18).d, (row - 2).d), CornerRadius(((row - 2) / 2).coerceAtMost(14f).d))
                if (own && on) drawCircle(skin.sheet, (row * 0.39f).d, Offset((16 + row * 0.43f).d, (y + row / 2).d))
                if (own) thing(m.mark, Offset((16 + row * 0.43f).d, (y + row / 2).d), (row * 0.36f).d, at, hang = false)
                say(m.mark.label, left, base, size, ink, on); say(d.full(m.minute), W - 22, base, size, ink, true, At.RIGHT)
            }; return@sheet
        }
        val room = H - top; val cell = (W - 16) / 5; fun x(i: Int) = 8 + cell * (i + 0.5f)
        val objects = room >= 72 && skin.design in listOf(Design.TASBIH, Design.ZEENA, Design.SAAHUL); val k = (room / 84f).coerceIn(if (objects) 0.8f else 1f, 1.15f)
        // The words keep to the foot, and what the design has for each time stands over them.
        val low = if (objects) H - (room - 72 * k.coerceAtMost(1f)) * 0.30f - 10 * k else top + room / 2 + 13.5f; val name = low - 18 * k; val size = if (objects) 17 * k else 18f
        if (objects) when (skin.design) {
            Design.TASBIH -> {
                val y = top + (name - 11 * k - top) / 2 + 1; val cord = decode(res, R.drawable.bead_cord); val r = { on: Boolean -> ((name - 11 * k - top) / 2 * (if (on) 0.80f else 0.64f)).coerceAtMost(if (on) 20f else 16f) }
                decode(res, R.drawable.shade_stone)?.let { im -> five.forEachIndexed { i, m -> shadow(im, Offset(x(i).d, y.d), (r(m.mark == next.mark) * 9.565f).d, if (dark) 0.85f else 0.42f) } }
                cord?.let { val unit = 34f; val twist = 0.1848f * unit; var q = -twist; while (q < W + twist) { put(it, Offset((q + twist / 2).d, y.d), (0.1215f * unit).d, twist.d + 1.5f, turn = 90f); q += twist } }
                five.forEachIndexed { i, m -> decode(res, stones[m.mark.ordinal])?.let { put(it, Offset(x(i).d, y.d), (r(m.mark == next.mark) * 3.043f).d, turn = 90f) } }
            }
            Design.SAAHUL -> {
                val rail = top + 5; val deep = name - 13 * k; val h = ((deep - rail) * 0.64f).coerceAtMost(36f); shelf(rail, W)
                five.forEach { m -> val i = five.indexOf(m); val up = height((m.minute - d.minute).mod(1440)); hung(clay(), clay(m.mark, dark), Offset(x(i).d, rail.d), Offset(x(i).d, (deep - (deep - rail - h - 3) * up).d), h.d, dark) }
            }
            else -> {
                // One ledge runs under the ball, and the next prayer is the red block in it. The ball gets there when its time comes.
                val y = name - 15 * k; val n = five.indexOf(five.first { it.mark == next.mark }); step(-1f, y, W + 2, H - y + 1)
                step(x(n) - cell / 2 + 2, y, cell - 4, H - y + 1, red = true); val r = ((y - top) * 0.34f).coerceIn(7f, 15f)
                val before = five.lastOrNull { it.minute <= d.minute }?.minute ?: (d.of(Mark.ISHA).minute - 1440); val part = ((d.minute - before).toFloat() / (next.minute - before).coerceAtLeast(1)).coerceIn(0f, 1f)
                val to = x(n) - cell / 2; val from = if (n == 0) -cell * 0.1f + r else x(n - 1) - cell / 2 + r; ball((from + (to - r - from) * part).coerceAtLeast(r + 6), y, r)
            }
        }
        five.forEachIndexed { i, m ->
            val on = m.mark == next.mark; val block = objects && skin.design == Design.ZEENA; val half = minOf(30f, room / 2 - 5)
            if (on && !objects) drawRoundRect(skin.key, Offset((x(i) - cell / 2 + 2).d, (top + room / 2 - half).d), Size((cell - 4).d, (half * 2).d), CornerRadius(14f.d))
            val ink = if (!on) skin.ink else if (block) CREAM else if (objects) skin.accent else skin.onKey
            say(m.mark.label, x(i), name, 12.5f * k, if (on) ink else if (block) skin.ink else skin.soft, on, At.MIDDLE, cell - 8, plain = block || ink == skin.onKey); say(d.time(m.minute), x(i), low, size, ink, true, At.MIDDLE, cell - 13, plain = block || ink == skin.onKey)
        }
    }
}

// ---- The next prayer

/** The next prayer, large enough to read at a glance, under its own object, and how long to it. */
fun DrawScope.next(d: WidgetDay) {
    val (m, to) = d.prayer; val tiny = minOf(size.width, size.height) / density < 132
    if (tiny) sheet(118f, 100f) { W, H ->
        ground(); val y = H / 2
        say(m.mark.label, W / 2, y - 15, 22f, skin.accent, true, At.MIDDLE, W - 20); say(d.full(m.minute), W / 2, y + 10, 19f, skin.ink, true, At.MIDDLE, W - 20); small(to, W / 2, y + 33, 14.5f, skin.soft, At.MIDDLE); return@sheet
    } else sheet(166f, 166f, most = 1.2f) { W, H ->
        val mid = W / 2; val words = H - (H - 166) * 0.20f; val name = words - 60; val room = name - 20
        when (skin.design) {
            Design.ZAMEEN -> { sky(to = name - 18); val r = (room * 0.45f).coerceAtMost(68f); earth(d, mid, 5 + r + (room - 2 * r) * 0.4f, r, 0f, spot = 3.2f) }
            Design.ZEENA -> { ground(); val y = name - 24; step(-1f, y, W + 2, H - y + 1); ball(mid, y, (y * 0.30f).coerceAtMost(26f)) }
            Design.TASBIH -> { ground(); val r = (room * 0.325f).coerceAtMost(40f); bead(m.mark, mid, name - 20 - r * 1.35f, r) }
            Design.SAAYA -> { ground(); val r = (room * 0.45f).coerceAtMost(64f); face(d, mid, 8 + r + (room - 2 * r - 8) * 0.3f, r, m.mark) }
            Design.SAAHUL -> { ground(); shelf(7f, W); val h = (room * 0.68f).coerceAtMost(86f); hung(clay(), clay(m.mark, dark), Offset(mid.d, 7f.d), Offset(mid.d, (name - 22).d), h.d, dark) }
        }
        val lift = if (skin.design == Design.ZEENA) 2f else 0f
        say(m.mark.label, mid, name + lift, 21f, if (skin.design == Design.ZEENA && !dark) skin.key else skin.accent, true, At.MIDDLE, W - 20); say(d.full(m.minute), mid, words - 38 + lift, 18f, skin.ink, true, At.MIDDLE, W - 20); small(to, mid, words - 17, 13.5f, skin.soft, At.MIDDLE)
    }
}

// ---- The Hijri date

fun DrawScope.hijri(d: WidgetDay) {
    val number = d.date.substringBefore(' '); val month = d.date.substringAfter(' '); val tiny = minOf(size.width, size.height) / density < 132
    if (tiny) sheet(118f, 100f) { W, H -> ground(); val y = H / 2; big(number, W / 2, y + 2, 44f, skin.ink, At.MIDDLE); say(month.substringBeforeLast(' '), W / 2, y + 24, 16f, skin.accent, true, At.MIDDLE, W - 18); say(d.westShort, W / 2, y + 42, 12.5f, skin.ink, at = At.MIDDLE, max = W - 18); return@sheet }
    else sheet(166f, 166f, most = 1.25f) { W, H ->
        ground(); val y = (H - 166) / 2; val mid = W / 2
        big(number, mid, y + 76, if (skin.design == Design.TASBIH) 66f else 70f, skin.ink, At.MIDDLE); say(month, mid, y + 107, 19f, skin.accent, true, At.MIDDLE, W - 22)
        rule(mid - 59, mid + 59, y + 121); say(d.west, mid, y + 143, 13.5f, skin.ink, at = At.MIDDLE, max = W - 20)
    }
}

// ---- The Hijri month

/** A month of the Islamic year, each day with the other calendar's under it. */
fun DrawScope.month(d: WidgetDay) {
    sheet(330f, 300f, most = 1.3f) { W, H ->
        ground(); val m = d.month; val end = m.start.plusDays(m.days - 1L)
        fun brief(x: java.time.LocalDate) = x.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
        val span = if (m.start.month == end.month) "${brief(end)} ${end.year}" else if (m.start.year == end.year) "${brief(m.start)} to ${brief(end)} ${end.year}" else "${brief(m.start)} ${m.start.year} to ${brief(end)} ${end.year}"
        val side = wide(span, 12.5f); say("${m.name} ${m.year}", EDGE, 37f, 24f, skin.ink, true, max = W - 2 * EDGE - side - 12); say(span, W - EDGE, 36f, 12.5f, skin.soft, at = At.RIGHT)
        val x0 = 12f; val cell = (W - 24) / 7; val lead = m.start.dayOfWeek.value % 7; val rows = (lead + m.days + 6) / 7; val top = 68f; val row = (H - top - 40) / rows; val size = (row * 0.385f).coerceIn(15f, 21f); val under = (size * 0.58f).coerceIn(10.5f, 12f)
        fun x(i: Int) = x0 + cell * (i + 0.5f)
        (0..6).forEach { i -> say(DayOfWeek.of(if (i == 0) 7 else i).getDisplayName(TextStyle.SHORT, Locale.ENGLISH), x(i), 60f, 11.5f, if (i == 5) skin.accent else skin.soft, at = At.MIDDLE) }
        val keys = m.keyDays.map { it.hijriDay }.toSet(); val box = minOf(cell - 4, 42f); val high = (row - 3).coerceAtMost(46f)
        for (n in 1..m.days) {
            val q = lead + n - 1; val c = x(q % 7); val y = top + row * (q / 7) + row / 2; val day = m.start.plusDays(n - 1L); val on = day == d.running; val gone = day.isBefore(d.running); val at = Offset((c - box / 2).d, (y - high / 2).d)
            if (on) drawRoundRect(skin.key, at, Size(box.d, high.d), CornerRadius(13f.d)) else if (n in keys) drawRoundRect(skin.accent.copy(alpha = if (gone) 0.55f else 1f), at + Offset(0.6f.d, 0.6f.d), Size((box - 1.2f).d, (high - 1.2f).d), CornerRadius(12.4f.d), style = Stroke(1.3f.d))
            val ink = if (on) skin.onKey else if (q % 7 == 5) skin.accent.copy(alpha = if (gone) 0.66f else 1f) else if (gone) gone(skin) else skin.ink; val lift = (size + under) * 0.5f
            say("$n", c, y - lift + size * 0.90f, size, ink, true, At.MIDDLE); say(if (day.dayOfMonth == 1) "1 ${brief(day)}" else "${day.dayOfMonth}", c, y + lift - under * 0.06f, under, if (on) skin.onKey else if (gone) gone(skin) else skin.soft, at = At.MIDDLE, max = cell - 2)
        }
        d.feast?.let { (title, date, far) -> val y = H - 15; val right = "$date, $far"; say(title, EDGE, y, 13.5f, skin.accent, true, max = W - 2 * EDGE - wide(right, 12.5f) - 10); say(right, W - EDGE, y, 12.5f, skin.ink, at = At.RIGHT) }
    }
}

// ---- Today

/** The day by both calendars, the counter to whatever comes next, the fast and the makruh time. */
fun DrawScope.today(d: WidgetDay) {
    val w = size.width / density; val h = size.height / density; val next = d.next; val name = d.mark.label; val time = d.full(d.of(d.mark).minute); val label = next.label
    when {
        // A low strip: the counter and the time.
        h < 120 -> sheet(200f, 60f, most = 1.25f) { W, H ->
            ground(if (skin.design == Design.ZAMEEN) 0.55f else 0f); val y = H / 2
            say(label, EDGE, y - 11, 13.5f, skin.accent, true, max = W * 0.52f); val low = W < 262; count(next.at, EDGE - 1, y + (if (low) 18 else 21), if (low) 27f else 32f)
            val x = W - EDGE; if (low) { say("Sehri ${d.time(d.of(Mark.SEHRI).minute)}", x, y - 11, 12f, skin.ink, at = At.RIGHT, max = W * 0.32f); say("Iftar ${d.time(d.of(Mark.IFTAR).minute)}", x, y + 18, 12f, skin.ink, at = At.RIGHT, max = W * 0.32f) }
            else { say(d.date, x, y - 11, 13.5f, skin.ink, true, At.RIGHT, W * 0.44f); say("Sehri ends ${d.time(d.of(Mark.SEHRI).minute)}", x, y + 6, 12.5f, skin.ink, at = At.RIGHT, max = W * 0.44f); say("Iftar ${d.time(d.of(Mark.IFTAR).minute)}", x, y + 23, 12.5f, skin.ink, at = At.RIGHT, max = W * 0.44f) }
        }
        // Narrow: the same words under each other.
        w < 270 -> sheet(176f, 160f, most = 1.2f) { W, H ->
            ground(); val e = (H - 160) / 6; val X = W - EDGE
            say(d.date, EDGE, 30 + e, 15.5f, skin.ink, true, max = W - 2 * EDGE); say(label, EDGE, 55 + 2 * e, 13f, skin.accent, true, max = W - 2 * EDGE); count(next.at, EDGE - 1, 86 + 2.4f * e, 33f); rule(EDGE, X, 98 + 3 * e)
            listOf(Mark.SEHRI, Mark.IFTAR).forEachIndexed { i, m -> val y = 119 + 3.5f * e + i * (23 + e / 2); say(m.label, EDGE, y, 13.5f, skin.ink); say(d.time(d.of(m).minute), X, y, 14f, skin.ink, true, At.RIGHT) }
        }
        else -> sheet(330f, 160f, most = 1.3f) { W, H ->
            val e = H - 166; val X = W - EDGE
            val x = when (skin.design) { Design.TASBIH -> 82f; Design.ZAMEEN -> 118f; Design.ZEENA -> EDGE; Design.SAAYA -> 122f; Design.SAAHUL -> 104f }
            val head = 32 + e * 0.18f; val over = 60 + e * 0.34f; val figures = 97.5f + e * 0.42f; val line = 108 + e * 0.52f; val low = 128 + e * 0.66f; val last = 149 + e * 0.80f
            when (skin.design) {
                Design.TASBIH -> {
                    // What was, what is next and what comes after it, on their string.
                    ground(); val i = d.all.indexOf(d.of(d.mark)); val near = listOf(d.all.getOrNull(i - 1)?.mark ?: Mark.ISHA, d.mark, d.all.getOrNull(i + 1)?.mark ?: Mark.TAHAJJUD); val ys = listOf(H / 2 - 59 - e * 0.25f, H / 2, H / 2 + 59 + e * 0.25f); val rs = listOf(12f, 24f, 12f)
                    decode(res, R.drawable.shade_stone)?.let { im -> ys.zip(rs).forEach { (y, r) -> shadow(im, Offset(40f.d, y.d), (r * 9.565f).d, if (dark) 0.85f else 0.42f) } }
                    hang(Offset(40f.d, -6f.d), (H + 6).d, 36f.d, decode(res, R.drawable.bead_cord), null)
                    near.forEachIndexed { k, m -> gem(m, 40f, ys[k], rs[k], past = k == 0) }
                }
                Design.ZAMEEN -> { sky(left = 108f); val r = (H * 0.80f).coerceAtMost(145f); earth(d, 96 - r, H * 0.62f, r, -24f, spot = 4f, wide = 176f) }
                Design.ZEENA -> {
                    // The fast and the makruh time stand on the steps, the ball above them, and the red one is what is next.
                    ground(); val y = line - 2; val pitch = (H - y) / 2; step(-1f, y, W + 2, pitch, red = true); step(-1f, y + pitch, W + 2, pitch + 1); val r = 13f + (e * 0.06f).coerceIn(0f, 5f)
                    val i = d.all.indexOf(d.of(d.mark)); val from = d.all.getOrNull(i - 1)?.minute ?: (d.minute - 30); val part = ((d.minute - from).toFloat() / (d.of(d.mark).minute - from).coerceAtLeast(1)).coerceIn(0f, 1f); ball(W * 0.66f + (X - r - W * 0.66f) * part, y, r)
                }
                Design.SAAYA -> { ground(); face(d, 62f, H / 2, 48f, d.mark) }
                Design.SAAHUL -> {
                    ground(); shelf(7f, W); val order = d.all.filter { !it.mark.meal }.sortedBy { (it.minute - d.minute).mod(1440).let { n -> if (n == 0) 1440 else n } }.take(3); val t = 44f + (e * 0.1f).coerceIn(0f, 10f)
                    listOf(2, 0, 1).forEachIndexed { k, q -> order[q].let { m -> val up = height((m.minute - d.minute).mod(1440)); val cx = 24f + k * 28f; hung(clay(), clay(m.mark, dark), Offset(cx.d, 7f.d), Offset(cx.d, (H - 24 - (H - 24 - 7 - t - 8) * up).d), t.d, dark) } }
                }
            }
            val zeena = skin.design == Design.ZEENA; val west = if (wide(d.date, 17f, true) + wide(d.west, 12f) + 10 > X - x) d.westShort else d.west; val left = X - x - wide(west, 12f) - 10
            // A long month goes without its year before it gets hard to read.
            say(if (wide(d.date, 17f, true) > left * 1.12f) d.date.substringBeforeLast(' ') else d.date, x, head, 17f, skin.ink, true, max = left); say(west, X, head, 12f, skin.soft, at = At.RIGHT)
            val end = wide(time, 13.5f, true); say(label, x, over, 13.5f, skin.accent, true, max = X - x - end - 12); if (!zeena) say(time, X, over, 13.5f, skin.accent, true, At.RIGHT)
            val zee = if (zeena) 2f else 0f; count(next.at, x - 1, figures - zee, 38f); val z = d.ahead; val (k, v) = spoken(d, z)
            if (zeena) {
                say("$k $v".trim(), X, over, 12.5f, skin.red, at = At.RIGHT, max = X - x - wide(label, 13.5f, true) - 14)
                val y = line - 2; val pitch = (H - y) / 2; val a = y + pitch / 2 + 5.5f; val b = y + pitch * 1.5f + 5.5f
                say(name, x, a, 15.5f, CREAM, true, plain = true); say(time, X, a, 16f, CREAM, true, At.RIGHT, plain = true); pair(d, x, X, b, 13.5f)
            } else {
                rule(x, X, line); pair(d, x, X, low, 13.5f)
                say(k, x, last, 13.5f, skin.red, true); say(v, X, last, 13.5f, skin.red, true, At.RIGHT, max = X - x - wide(k, 13.5f, true) - 8)
            }
        }
    }
}

    /** The makruh time in words: the one that is on or the one to come. */
    private fun spoken(d: WidgetDay, z: AvoidTime?): Pair<String, String> = if (z == null) "No makruh time left" to "" else (if (z.holds(d.minute)) "Makruh now" else "Makruh next") to Moments.span(z, s)

    /** When the fast begins and ends, side by side between [x] and [X]. */
    private fun DrawScope.pair(d: WidgetDay, x: Float, X: Float, y: Float, z: Float, long: Boolean = false) {
        val a = d.of(Mark.SEHRI); val b = d.of(Mark.IFTAR); val say = { m: Moment -> if (long) d.full(m.minute) else d.time(m.minute) }
        val need = wide(a.mark.label, z) + wide(say(a), z + 0.5f, true) + wide(b.mark.label, z) + wide(say(b), z + 0.5f, true); val gap = ((X - x - need) / 4).coerceIn(5f, 14f); val k = ((X - x) / (need + gap * 4)).coerceAtMost(1f)
        val first = wide(a.mark.label, z * k); say(a.mark.label, x, y, z * k, skin.ink); say(say(a), x + first + gap, y, (z + 0.5f) * k, skin.ink, true)
        val end = wide(say(b), (z + 0.5f) * k, true); say(b.mark.label, X - end - gap, y, z * k, skin.ink, at = At.RIGHT); say(say(b), X, y, (z + 0.5f) * k, skin.ink, true, At.RIGHT)
    }

    // ---- All of it

    /** The whole day: both calendars, the Islamic week, every time, the counter to the next and the makruh times. */
    fun DrawScope.full(d: WidgetDay) = sheet(332f, 470f, most = 1.5f) { W, H ->
        when (skin.design) { Design.TASBIH -> string(d, W, H); Design.ZAMEEN -> globe(d, W, H); Design.ZEENA -> flight(d, W, H); Design.SAAYA -> plate(d, W, H); Design.SAAHUL -> row(d, W, H) }
    }

    /** The day by both calendars, and the Islamic days around it. */
    private fun DrawScope.head(d: WidgetDay, x: Float, X: Float) {
        val west = if (wide(d.date, 18f, true) + wide(d.west, 12.5f) + 12 > X - x) d.westShort else d.west; say(d.date, x, 31f, 18f, skin.ink, true, max = X - x - wide(west, 12.5f) - 12); say(west, X, 31f, 12.5f, skin.soft, at = At.RIGHT)
        val from = x - 6; val cell = (X + 6 - from) / 7; val y = 42f
        d.week.forEachIndexed { i, q ->
            val c = from + cell * (i + 0.5f); val on = i == 3; val w = minOf(cell - 2, 40f); if (on) drawRoundRect(skin.key, Offset((c - w / 2).d, y.d), Size(w.d, 48f.d), CornerRadius(13f.d))
            say(q.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), c, y + 13, 10.8f, if (on) skin.onKey else if (q.date.dayOfWeek == DayOfWeek.FRIDAY) skin.accent else skin.soft, at = At.MIDDLE)
            say("${q.hijri}", c, y + 29.5f, 16.5f, if (on) skin.onKey else skin.ink, true, At.MIDDLE); say("${q.date.dayOfMonth}", c, y + 42, 10.8f, if (on) skin.onKey else skin.soft, at = At.MIDDLE)
        }
    }

    /** The three makruh times in words, the first line standing on [y]. It is 38 high. */
    private fun DrawScope.held(d: WidgetDay, x: Float, X: Float, y: Float) {
        drawRoundRect(skin.red, Offset(x.d, (y - 9.3f).d), Size(10f.d, 10f.d), CornerRadius(2.5f.d)); say("Makruh ${d.dayName}".trim(), x + 17, y, 13f, skin.red, true)
        val each = (X - x - 18) / 3; listOf("After sunrise", "Midday", "Before sunset").forEachIndexed { i, name ->
            val z = d.makruh[i]; val on = z.holds(d.minute); val at = At.entries[i]; val c = when (i) { 0 -> x; 1 -> (x + X) / 2; else -> X }
            say(Moments.span(z, s), c, y + 21, 13f, if (on) skin.red else skin.ink, on, at, each); say(if (on) "Now" else name, c, y + 36.5f, 11.2f, if (on) skin.red else skin.soft, on, at, each)
        }
    }

    /** A card on a narrow home screen can be more than twice as high as it is wide. Then the counter is large, and the makruh times have a line each. */
    private fun long(H: Float) = H >= 680
    /** How much more the counter and the makruh times take then. */
    private val deep = 58f; private val lines = 46f

    /** The makruh times under each other, the first line standing on [y]. It is 84 high. */
    private fun DrawScope.heldLong(d: WidgetDay, x: Float, X: Float, y: Float) {
        drawRoundRect(skin.red, Offset(x.d, (y - 10f).d), Size(11f.d, 11f.d), CornerRadius(2.8f.d)); say("Makruh ${d.dayName}".trim(), x + 18, y, 14.5f, skin.red, true)
        listOf("After sunrise", "Midday", "Before sunset").forEachIndexed { i, name ->
            val z = d.makruh[i]; val on = z.holds(d.minute); val line = y + 25 + 24 * i; say(if (on) "$name, now" else name, x, line, 14.5f, if (on) skin.red else skin.soft, on); say(Moments.span(z, s), X, line, 14.5f, if (on) skin.red else skin.ink, true, At.RIGHT)
        }
    }

    /** The counter beside the name of what it runs to. */
    private fun DrawScope.counter(d: WidgetDay, x: Float, X: Float, y: Float, long: Boolean = false) {
        if (long) { say(d.next.label, x, y - 2, 16f, skin.accent, true, max = X - x - 90); say(d.full(d.of(d.mark).minute), X, y - 2, 16f, skin.accent, true, At.RIGHT); count(d.next.at, x - 3, y + 53, 62f) }
        else { say(d.next.label, x, y - 4, 13.5f, skin.accent, true, max = X - x - 128); count(d.next.at, X, y, 32f, At.RIGHT) }
    }

    /** Tasbih: the day on one string, read down. What has passed stands over the line that marks now. */
    private fun DrawScope.string(d: WidgetDay, W: Float, H: Float) {
        class Bit(val m: Moment?, val z: AvoidTime?, val large: Boolean, val past: Boolean, val gap: Float, val least: Float) { var y = 0f }
        ground(); val cx = 34f; val x = 70f; val X = W - EDGE; val gone = d.all.filter { d.past(it) }; val dusk = if (dark) 0.85f else 0.42f
        val coming = (d.all.filter { !d.past(it) }.map { Triple(it.minute, it as Moment?, null as AvoidTime?) } + d.makruh.filter { it.to > d.minute }.map { Triple(maxOf(it.from, d.minute + 1), null, it) }).let { all -> val first = d.all.first { !d.past(it) }; all.sortedWith(compareBy({ if (it.second === first) minOf(it.first, d.of(d.mark).minute) else it.first }, { if (it.third != null) 0 else 1 })) }
        // Each line knows how far it stands under the one before it, and how little of that it can do with.
        val rows = mutableListOf<Bit>(); gone.forEachIndexed { i, m -> rows += Bit(m, null, false, true, if (i == 0) 0f else 23f, if (i == 0) 0f else 20f) }; var before = 0
        coming.forEachIndexed { i, (_, m, z) ->
            val large = m != null && m.mark == d.mark; val (gap, least) = when { i == 0 && z != null -> 67f to 65f; i == 0 -> 86f to 82f; large -> 27f to 25f; before == 2 && z != null -> 40f to 33f; before == 2 -> 50f to 37f; z != null && before == 1 -> 19f to 18f; z != null -> 24f to 19f; before == 1 -> 26f to 20f; else -> 37f to 25f }
            rows += Bit(m, z, large, false, gap, least); before = if (large) 2 else if (z != null) 1 else 0
        }
        val start = if (gone.isEmpty()) 110f else 111f; val toNow = if (gone.isEmpty()) 0f else 22f; val foot = H - (if (rows.last().large) 37 else 31); val need = start + toNow + rows.sumOf { it.gap.toDouble() }.toFloat(); val low = start + toNow + rows.sumOf { it.least.toDouble() }.toFloat()
        // With room over, the lines move apart evenly; without it, they close up evenly.
        val less = if (need > foot) ((foot - low) / (need - low)).coerceIn(0f, 1f) else 1f; val free = (rows.size - 1 - coming.indices.count { it == 0 }).coerceAtLeast(1); val more = ((foot - need) / (free + 0.6f)).coerceIn(0f, 34f); val g = 1 + (more - 9).coerceAtLeast(0f) * 0.008f
        var y = start; var now = if (gone.isEmpty()) start else 0f; rows.forEachIndexed { i, b -> if (i == gone.size) { if (gone.isNotEmpty()) y += toNow + more * 0.3f; now = y }; y += b.least + (b.gap - b.least) * less + (if (i == 0 || i == gone.size) 0f else more); b.y = y }
        val tight = ((H - 31 - start) / 354f).coerceAtMost(1f)
        fun r(b: Bit) = g * if (b.large) 21.5f else if (b.past) 9.2f else 13f.coerceAtMost((rows.zipWithNext { p, q -> if (!q.past && !q.large && !p.large) q.y - p.y else 99f }.min() * 0.44f).coerceAtLeast(10f)) * tight
        rows.forEach { b -> if (b.z != null) decode(res, R.drawable.shade_clay)?.let { shadow(it, Offset(cx.d, b.y.d), 56f.d, dusk * 0.8f) } else decode(res, R.drawable.shade_stone)?.let { shadow(it, Offset(cx.d, b.y.d), (r(b) * 9.565f).d, dusk * if (b.past) 0.75f else 0.92f) } }
        // One small bead for every ten minutes still to go, five at most, over whatever comes next.
        val next = rows[gone.size]; val left = ((java.time.Duration.between(d.at.atZone(s.zone), d.next.at).seconds + 599) / 600).toInt().coerceIn(0, 5); val seat = next.y - if (next.z != null) 8f else r(next) * 1.34f; val seeds = (0 until left).map { seat - 9.5f * (it + 0.5f) }.filter { it - 5 > now + 7 }
        seeds.forEach { q -> decode(res, R.drawable.shade_seed)?.let { shadow(it, Offset(cx.d, q.d), 42f.d, dusk * 0.8f) } }
        // The line stops short of the cord on both sides.
        val word = maxOf(wide("Now ${d.time(d.at.hour * 60 + d.at.minute)}", 11.8f, true), wide("Now ${d.time(d.at.hour * 60 + d.at.minute + 30)}", 11.8f, true)) + 18
        drawRect(skin.accent, Offset(0f, (now - 0.8f).d), Size((cx - 7).d, 1.6f.d)); drawRect(skin.accent, Offset((cx + 7).d, (now - 0.8f).d), Size((X + 6 - word - cx - 5).d, 1.6f.d))
        hang(Offset(cx.d, (-6f).d), (H + 6).d, 34f.d, decode(res, R.drawable.bead_cord), null)
        seeds.forEach { q -> decode(res, R.drawable.bead_seed)?.let { put(it, Offset(cx.d, q.d), 9.6f.d) } }
        rows.forEach { b -> if (b.z != null) decode(res, R.drawable.bead_clay)?.let { put(it, Offset(cx.d, b.y.d), 17f.d) } }; rows.filter { it.m != null }.sortedBy { r(it) }.forEach { b -> gem(b.m!!.mark, cx, b.y, r(b), b.past) }
        drawRoundRect(skin.key, Offset((X + 6 - word).d, (now - 10.5f).d), Size(word.d, 21f.d), CornerRadius(10.5f.d)); clock(X + 6 - word / 2, now + 4.2f, 11.8f, skin.onKey)
        head(d, x, X); say(d.next.label, x, now + 24, 13f, skin.accent, true, max = X - x); count(d.next.at, x - 1, now + 54.5f, 33f)
        rows.forEach { b ->
            if (b.z != null) {
                val live = b.z.holds(d.minute); val name = if (live) "Makruh now" else "Makruh"; val span = Moments.span(b.z, s); say(name, x, b.y + 4.2f, 12f, skin.red, true); say(span, X, b.y + 4.2f, 12f, skin.red, true, At.RIGHT)
                drawLine(skin.red.copy(alpha = 0.7f), Offset((x + wide(name, 12f, true) + 6).d, b.y.d), Offset((X - wide(span, 12f, true) - 6).d, b.y.d), 0.9f.d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.6f.d, 2.6f.d)))
            } else b.m?.let { m ->
                val size = g * if (b.large) 21f else if (b.past) 13.2f else 15.5f; val ink = if (b.large) skin.accent else if (b.past) gone(skin) else skin.ink
                say(m.mark.label, x, b.y + size * 0.35f, size, ink, b.large); say(d.time(m.minute), X, b.y + size * 0.35f, size * 1.05f, ink, true, At.RIGHT)
            }
        }
    }

    /** Zameen: the Earth at this minute, and the times on a sheet before it. */
    private fun DrawScope.globe(d: WidgetDay, W: Float, H: Float) {
        sky(from = 130f); val top = H - 188; val r = W * 0.675f; val long = long(H); val arch = 158f + (H - 500).coerceIn(-30f, 60f) * 0.3f + if (long) deep - 8 else 0f; earth(d, W / 2 + 10, arch + r, r, 9f, 4.2f, you = ((top + 128) / 2 + 42 - arch - r) / r, name = true, high = H)
        head(d, EDGE, W - EDGE); counter(d, EDGE, W - EDGE, 122f, long)
        drawRoundRect(if (dark) Color(0xE6090E1A) else Color(0xF0FBFCFE), Offset(10f.d, top.d), Size((W - 20).d, (H - top - 10).d), CornerRadius(18f.d))
        fun cell(m: Moment, c: Float, y: Float, w: Float) {
            val on = m.mark == d.mark; val past = d.past(m); if (on) drawRoundRect(skin.key, Offset((c - w / 2 + 2).d, (y - 18).d), Size((w - 4).d, 44f.d), CornerRadius(12f.d))
            say(m.mark.label, c, y - 2.5f, 11.2f, if (on) skin.onKey else skin.soft.copy(alpha = if (past) 0.80f else 1f), at = At.MIDDLE, max = w - 6, plain = true); say(d.time(m.minute), c, y + 16, 16f, if (on) skin.onKey else if (past) gone(skin) else skin.ink, true, At.MIDDLE, w - 6, plain = true)
        }
        val a = (W - 28) / 5; d.all.take(5).forEachIndexed { i, m -> cell(m, 14 + a * (i + 0.5f), top + 27, a) }; val b = (W - 28) / 4; d.all.drop(5).forEachIndexed { i, m -> cell(m, 14 + b * (i + 0.5f), top + 77, b) }
        rule(24f, W - 24, top + 110); held(d, 24f, W - 24, top + 130)
    }

    /** Zeena: the day as stairs. The ball is on the time that is, and the next one is red. */
    private fun DrawScope.flight(d: WidgetDay, W: Float, H: Float) {
        ground(); val st = stairs(d.at, d.next.label, s); val im = decode(res, (if (dark) darkStairs else lightStairs)[st.now - 1]) ?: return; val px = im.width / 412f
        // The stairs keep their shape and stand against the right edge; to the left they run on, the picture turned over and over.
        val long = long(H); val room = ((H - 156 - 70 - 46 * STEPS - deep + 18 - lines) / 3).coerceAtLeast(0f); val top = 156f + if (long) deep - 18 + room else 0f; val pitch = ((H - top - 70) / STEPS).coerceAtMost(46f); val k = pitch / PITCH; val from = W - 408 * k; val deep = HEAD - TREAD * 1.1f
        fun wide(u0: Float, u1: Float) = ((u1 - u0) * k).d.roundToInt()
        fun strip(a: Float, b: Float, y0: Float, y1: Float) {
            fun piece(u0: Float, u1: Float, x0: Int, flip: Boolean) = withTransform({ if (flip) { translate(left = x0 * 2f + wide(u0, u1) + 2); scale(-1f, 1f, Offset.Zero) } }) {
                drawImage(im, IntOffset((u0 * px).roundToInt(), (a * px).roundToInt()), IntSize(((u1 - u0) * px).roundToInt(), ((b - a) * px).roundToInt()), IntOffset(x0, y0.d.roundToInt()), IntSize(wide(u0, u1) + 2, y1.d.roundToInt() - y0.d.roundToInt()), filterQuality = FilterQuality.Medium)
            }
            val start = from.d.roundToInt(); val more = generateSequence(start) { it - wide(4f, 164f) }.takeWhile { it > 0 }.count(); for (i in more downTo 1) piece(4f, 164f, start - i * wide(4f, 164f), i % 2 == 1); piece(4f, 412f, start, false)
        }
        val face = top - TREAD * 1.1f * k; strip(0f, deep, 0f, face); strip(deep, HEAD + PITCH * STEPS, face, top + pitch * STEPS); strip(HEAD + PITCH * STEPS, 892f, top + pitch * STEPS, H + 1)
        val edge = stepEdges(st.now); val left = edge[st.now - 1]; val rest = left + BALL + 3 + (edge[st.now] - left - 2 * BALL - 5) * st.along(d.at.hour * 60f + d.at.minute, d.at.toLocalDate()); val c = Offset((from + (rest - 4) * k).d, (top + pitch * st.now - SEAT * k).d)
        decode(res, R.drawable.zeena_cast)?.let { put(it, c, (BALL * CAST * k).d, alpha = if (dark) 0.66f else 0.55f) }; decode(res, if (dark) R.drawable.zeena_ball else R.drawable.zeena_ball_light)?.let { put(it, c, (BALL * 2.08f * k).d) }
        head(d, EDGE, W - EDGE); if (long) counter(d, EDGE, W - EDGE, 122f + room * 0.3f, true) else { say(d.next.label, EDGE, 109f, 13.5f, skin.accent, true, max = W - 2 * EDGE); count(d.next.at, EDGE - 1, 138f, 31f) }
        st.steps.forEachIndexed { i, q ->
            val on = i == st.next; val y = top + pitch * (i + 0.5f); val size = (pitch * 0.43f).coerceIn(13f, 17f) * if (on) 1.12f else 1f; val ink = if (on) CREAM else if (i < st.now) skin.ink.copy(alpha = 0.78f) else skin.ink; val X = minOf(from + (edge[i] - 4) * k - 12, W - EDGE)
            val t = d.time(q.m.minute); say(q.m.mark.label, EDGE, y + size * 0.35f, size, ink, on, max = X - EDGE - wide(t, size, true) - 8, plain = true); say(t, X, y + size * 0.35f, size * 1.04f, ink, true, At.RIGHT, plain = true)
        }
        if (long) heldLong(d, EDGE, W - EDGE, (top + pitch * STEPS + H - 73) / 2 + 4) else held(d, EDGE, W - EDGE, top + pitch * STEPS + 18)
    }

    /** Saaya: a pin on a stone dial. Its shadow points to now. */
    private fun DrawScope.plate(d: WidgetDay, W: Float, H: Float) {
        val long = long(H); ground(); head(d, EDGE, W - EDGE); counter(d, EDGE, W - EDGE, 122f, long); val foot = H - 104 - if (long) lines else 0f; val from = 134 + if (long) deep else 0f; val r = minOf(W / 2 - if (long) 24 else 34, (foot - from) / 2 / LEAN); val c = Offset((W / 2).d, (from + (foot - from) / 2).d); val m = d.at.hour * 60 + d.at.minute
        stone(c, r.d, skin, decode(res, if (dark) R.drawable.saaya_dial else R.drawable.saaya_dial_light), m.toFloat(), d.all, d.mark); val f = (r / 119f).coerceIn(0.9f, 1.2f); val small = 11.8f * f; val large = 16f * f
        val tags = d.all.filter { !it.mark.meal }.map { q ->
            val w = maxOf(wide(q.mark.label, small), wide(d.time(q.minute), large, true)) / 2; val h = (small + large) * 0.57f; val dir = dial(q.minute.toFloat(), 1f); var k = r * 0.86f
            fun out(sx: Int, sy: Int) = hypot(dir.x * k + sx * w, (dir.y * k + sy * h) / LEAN) > r * 0.835f
            while (k > r * 0.3f && (out(-1, -1) || out(-1, 1) || out(1, -1) || out(1, 1))) k -= r * 0.01f
            Name(q.mark, q.minute, Size(w, h), dir * k)
        }.also { settle(it, r * 0.84f, 4f, m) }
        fun at(o: Offset) = c + Offset(o.x.d, o.y.d)
        tags.forEach { t -> val mark = dial(t.minute.toFloat(), r * 0.862f); val near = Offset(mark.x.coerceIn(t.at.x - t.half.width - 2, t.at.x + t.half.width + 2), mark.y.coerceIn(t.at.y - t.half.height, t.at.y + t.half.height)); val gap = (mark - near).getDistance(); if (gap > 11) { val u = (mark - near) / gap; drawLine((if (t.mark == d.mark) skin.accent else skin.ink).copy(alpha = 0.5f), at(near + u * 2.5f), at(mark), 0.8f.d) } }
        pin(c, r.d, skin, m.toFloat(), decode(res, if (dark) R.drawable.saaya_pin else R.drawable.saaya_pin_light), decode(res, R.drawable.saaya_cast))
        tags.forEach { t -> val q = d.of(t.mark); val on = t.mark == d.mark; val ink = if (on) skin.accent else if (d.past(q)) skin.ink.copy(alpha = 0.74f) else skin.ink; val x = W / 2 + t.at.x; val y = c.y / 1f.d + t.at.y; say(t.mark.label, x, y - small * 0.18f, small, ink, on, At.MIDDLE); say(d.time(q.minute), x, y + large * 0.80f, large, ink, true, At.MIDDLE) }
        fast(d, W, H, long)
    }
    /** The fast and the makruh times at the foot of a card [H] high. */
    private fun DrawScope.fast(d: WidgetDay, W: Float, H: Float, long: Boolean) { val y = H - 84 - if (long) lines else 0f; pair(d, EDGE, W - EDGE, y, 14f, long = true); rule(EDGE, W - EDGE, y + 11.5f); if (long) heldLong(d, EDGE, W - EDGE, y + 35) else held(d, EDGE, W - EDGE, y + 32) }

    /** Saahul: every time hangs as high as it is far off. */
    private fun DrawScope.row(d: WidgetDay, W: Float, H: Float) {
        val long = long(H); ground(); head(d, EDGE, W - EDGE); counter(d, EDGE, W - EDGE, 122f, long); val rail = 137f + if (long) deep else 0f; val up0 = if (long) lines else 0f; shelf(rail, W); val all = d.all.filter { !it.mark.meal }; val cell = (W - 20) / 7; val words = H - 139 - up0; val low = words - 30; val h = if (long) 62f else minOf(50f, cell * 1.05f); fun x(i: Int) = 10 + cell * (i + 0.5f)
        all.forEachIndexed { i, m -> val up = height((m.minute - d.minute).let { if (it <= 0) it + 1440 else it }); hung(clay(), clay(m.mark, dark), Offset(x(i).d, rail.d), Offset(x(i).d, (low - (low - rail - h - 10) * up).d), h.d, dark) }
        all.forEachIndexed { i, m ->
            val on = m.mark == d.mark || (d.mark.meal && m.mark == (if (d.mark == Mark.SEHRI) Mark.FAJR else Mark.MAGHRIB)); val past = d.past(m); if (on) drawRoundRect(skin.key, Offset((x(i) - cell / 2 + 1).d, (words - 17).d), Size((cell - 2).d, 41f.d), CornerRadius(11f.d))
            say(m.mark.label, x(i), words - 2, 11.2f, if (on) skin.onKey else if (past) skin.soft.copy(alpha = 0.85f) else skin.soft, on, At.MIDDLE, cell - 6); say(d.time(m.minute), x(i), words + 16, 15.2f, if (on) skin.onKey else if (past) gone(skin) else skin.ink, true, At.MIDDLE, cell - 8)
        }
        rule(EDGE, W - EDGE, H - 105 - up0); fast(d, W, H, long)
    }

    // ---- What the designs are made of

    private fun DrawScope.rule(x: Float, X: Float, y: Float) = drawRect(skin.ink.copy(alpha = 0.18f), Offset(x.d, y.d), Size((X - x).d, 0.8f.d))
    private fun clay() = Clay(decode(res, if (dark) R.drawable.saahul_weight else R.drawable.saahul_weight_light), decode(res, R.drawable.saahul_cast))

    /** One stone, with its caps; [past] ones step back into the cloth. */
    private fun DrawScope.gem(m: Mark, x: Float, y: Float, r: Float, past: Boolean = false) { val im = decode(res, stones[m.ordinal]) ?: return; val q = (r * 3.043f).d; drawImage(im, dstOffset = IntOffset((x.d - q / 2).roundToInt(), (y.d - q / 2).roundToInt()), dstSize = IntSize(q.roundToInt(), q.roundToInt()), colorFilter = if (past) faded(1f, dark) else null, filterQuality = FilterQuality.Medium) }
    /** One stone let down from the top, small beads above it. */
    private fun DrawScope.bead(m: Mark, x: Float, y: Float, r: Float) {
        decode(res, R.drawable.shade_stone)?.let { shadow(it, Offset(x.d, y.d), (r * 9.565f).d, if (dark) 0.85f else 0.42f) }
        hang(Offset(x.d, (-4f).d), y.d, (r * 1.7f).d, decode(res, R.drawable.bead_cord), null); decode(res, R.drawable.bead_seed)?.let { b -> var q = y - r * 1.44f; while (q > -r * 0.3f) { put(b, Offset(x.d, q.d), (r * 0.41f).d); q -= r * 0.29f } }
        gem(m, x, y, r)
    }

    /** The rail the weights hang from, its underside at [y]. */
    private fun DrawScope.shelf(y: Float, W: Float) {
        drawRect(skin.foot, Offset(0f, (y - 6).d), Size(W.d + 1, 6f.d)); drawRect(Color.White.copy(alpha = if (dark) 0.14f else 0.42f), Offset(0f, (y - 7).d), Size(W.d + 1, 1.6f.d))
        drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = if (dark) 0.40f else 0.20f), 1f to Color.Transparent, startY = y.d, endY = (y + 9).d), Offset(0f, y.d), Size(W.d + 1, 9f.d))
    }

    /** The front of a step, cut from the picture of the stairs. Its top edge catches the light. */
    private fun DrawScope.step(x: Float, y: Float, w: Float, h: Float, red: Boolean = false, top: Boolean = true) {
        val im = decode(res, (if (dark) darkStairs else lightStairs)[5]) ?: return; val px = im.width / 412f
        // The red from the red step and the rest from the floor before the stairs, as much of it as has the same shape.
        val tall = if (red) PITCH - 4 else 168f; val long = if (red) 330f else 400f; val sw = minOf(long, tall * w / h); val sh = sw * h / w; val from = HEAD + PITCH * (if (red) 7 else 8) + (if (red) 2 else 4)
        drawImage(im, IntOffset((4 * px).roundToInt(), (from * px).roundToInt()), IntSize((sw * px).roundToInt(), (sh * px).roundToInt().coerceAtLeast(1)), IntOffset(x.d.roundToInt(), y.d.roundToInt()), IntSize(w.d.roundToInt(), h.d.roundToInt()), filterQuality = FilterQuality.Medium)
        if (top) drawRect(androidx.compose.ui.graphics.lerp(if (red) skin.key else skin.foot, Color.White, if (dark) 0.14f else 0.42f), Offset(x.d, (y - 4).d), Size(w.d, 4.4f.d))
        else drawRect(Color.Black.copy(alpha = if (dark) 0.34f else 0.20f), Offset(x.d, (y - 0.4f).d), Size(w.d, 0.9f.d))
    }
    /** The ball standing on [y]. */
    private fun DrawScope.ball(x: Float, y: Float, r: Float) {
        val c = Offset(x.d, (y - r - 1.5f).d); decode(res, R.drawable.zeena_cast)?.let { clipRect(bottom = (y + 1).d) { put(it, c, (r * CAST).d, alpha = if (dark) 0.66f else 0.55f) } }
        decode(res, if (dark) R.drawable.zeena_ball else R.drawable.zeena_ball_light)?.let { put(it, c, (r * 2.08f).d) }
    }

    /** The dial without its names. */
    private fun DrawScope.face(d: WidgetDay, x: Float, y: Float, r: Float, next: Mark) {
        val m = d.at.hour * 60f + d.at.minute; val c = Offset(x.d, y.d); stone(c, r.d, skin, decode(res, if (dark) R.drawable.saaya_dial else R.drawable.saaya_dial_light), m, d.all, next)
        pin(c, r.d, skin, m, decode(res, if (dark) R.drawable.saaya_pin else R.drawable.saaya_pin_light), decode(res, R.drawable.saaya_cast))
    }

    /** What lies behind the Earth, with stars between [from] and [to] and left of [left], where no words are. */
    private fun DrawScope.sky(from: Float = 0f, to: Float = 9999f, left: Float = 9999f) {
        drawRect(space(skin)); if (!dark) return
        val r = java.util.Random(4); repeat((size.width * size.height / (density * density) / 700).roundToInt()) { val a = (0.10f / (1 - r.nextFloat() * 0.97f)).coerceAtMost(0.8f); val p = Offset(r.nextFloat() * size.width, r.nextFloat() * size.height); if (p.y > from.d && p.y < to.d && p.x < left.d) drawCircle(Color.White.copy(alpha = a), ((0.35f + 0.55f * a) * density), p) }
    }
    /** The Earth as the sun lights it at this minute, [r] large about [x] and [y], and a mark on the place. [off] is how far the place is turned from its middle, in degrees. */
    private fun DrawScope.earth(d: WidgetDay, x: Float, y: Float, r: Float, off: Float, spot: Float, wide: Float = 9999f, you: Float = -0.10f, name: Boolean = false, high: Float = 9999f) {
        val right = minOf(size.width, wide.d); val foot = minOf(size.height, high.d); val k = (1.0 / maxOf(1f, kotlin.math.sqrt(right * foot / 1_400_000f))); val w = (right * k).roundToInt(); val h = (foot * k).roundToInt()
        val eye = EarthEye.over(s.lat, s.lng, ((y + r * you).d * k), r.d * k, x.d * k, y.d * k, off.toDouble()); val sun = Overhead.at(d.at.atZone(s.zone).toInstant()); val night = ((-4 - sun.height(s.lat, s.lng)) / 14).coerceIn(0.0, 1.0)
        if (dark) drawCircle(Color.Black, r.d, Offset(x.d, y.d))
        val picture = kotlinx.coroutines.runBlocking { EarthArt.brief(res, w, h, eye).lit(sun, emptyList(), emptyList(), 1.15 + 0.55 * night, 1, !dark) }.asImageBitmap()
        // Past the Earth's edge the dark picture is black, and the stars have to show there.
        drawImage(picture, dstSize = IntSize(right.roundToInt(), foot.roundToInt()), filterQuality = FilterQuality.Medium, blendMode = if (dark) androidx.compose.ui.graphics.BlendMode.Screen else androidx.compose.ui.graphics.BlendMode.SrcOver)
        val p = eye.spot(s.lat, s.lng).let { Offset((it[0] / k).toFloat(), (it[1] / k).toFloat()) }
        if (!dark) drawCircle(skin.ink.copy(alpha = 0.85f), (spot * 1.35f).d, p); drawCircle((if (dark) Color.White else skin.ink).copy(alpha = 0.28f), (spot * 2.1f).d, p); drawCircle(Color.White, spot.d, p)
        if (name) s.placeName.substringBefore(',').let { n -> 
            val w = wide(n, 12.5f, true); val px = p.x / 1f.d; val py = p.y / 1f.d; val end = size.width / 1f.d - 12
            when {
                px + 13 + w < end -> say(n, px + 13, py + 4.5f, 12.5f, Color.White, true, on = GROUND)
                px - 13 - w > 12 -> say(n, px - 13, py + 4.5f, 12.5f, Color.White, true, At.RIGHT, on = GROUND)
                // No room on either side: over the town.
                else -> say(n, px.coerceIn(12 + w / 2, maxOf(12 + w / 2, end - w / 2)), py - 13, 12.5f, Color.White, true, At.MIDDLE, max = end - 12, on = GROUND)
            }
        }
    }
}
