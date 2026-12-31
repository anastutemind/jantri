package com.anaskhan.jantri.ui

import android.content.res.Resources
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Crescent
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.notify.WidgetWords
import java.time.LocalDateTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The widgets, painted with the app's own objects and colours, light or dark. Nothing here knows about home screens:
 * each picture is drawn whole into whatever size it is given. All lengths are in dp.
 */
internal class WidgetPaint(private val res: Resources, private val s: Settings, private val skin: Skin, private val measurer: TextMeasurer) {
    private val type = lettersOf(skin.design); private val dark = skin.dark
    private enum class At { LEFT, MIDDLE, RIGHT }

    private fun style(size: Float, strong: Boolean) = TextStyle(fontFamily = type.titleMedium.fontFamily, fontSize = size.sp, fontWeight = if (strong) type.titleMedium.fontWeight else FontWeight.Medium, fontFeatureSettings = "lnum, tnum", shadow = if (skin.design == Design.ZAMEEN) skin.lift else null)
    /** How wide a word comes out, in dp, for what is placed after it. */
    fun wide(text: String, size: Float): Float = measurer.measure(text, style(size, false), softWrap = false, maxLines = 1).size.width / measurer.measure("0", style(size, false)).layoutInput.density.density

    /** One line of words standing on [y], made smaller where it would be wider than [max]. */
    private fun DrawScope.say(text: String, x: Float, y: Float, size: Float, color: Color, strong: Boolean = false, at: At = At.LEFT, max: Float = 9999f) {
        val face = { z: Float -> style(z, strong).let { if (color == skin.onKey) it.copy(shadow = null) else it } }
        var t = measurer.measure(text, face(size), softWrap = false, maxLines = 1); val wide = t.size.width / density
        if (wide > max) t = measurer.measure(text, face(size * max / wide), softWrap = false, maxLines = 1)
        val left = x.d - when (at) { At.LEFT -> 0f; At.MIDDLE -> t.size.width / 2f; At.RIGHT -> t.size.width.toFloat() }
        drawText(t, color, Offset(left, y.d - t.firstBaseline))
    }
    private val Float.d get() = this * scale
    private var scale = 1f

    /** The design's own ground, cut to fit without being stretched. */
    private fun DrawScope.ground(low: Float = 0f) {
        val im = decode(res, when (skin.design) {
            Design.ZAMEEN -> if (dark) R.drawable.zameen_dusk else R.drawable.zameen_dusk_light; Design.TASBIH -> if (dark) R.drawable.tasbih_cloth else R.drawable.tasbih_cloth_light; Design.ZEENA -> if (dark) R.drawable.zeena_wall else R.drawable.zeena_wall_light
            Design.SAAYA -> if (dark) R.drawable.saaya_stone else R.drawable.saaya_stone_light; Design.SAAHUL -> if (dark) R.drawable.saahul_wall else R.drawable.saahul_wall_light
        }); drawRect(skin.base)
        if (im != null) {
            val w = im.width; val h = (w * size.height / size.width).roundToInt().coerceAtMost(im.height); val top = ((im.height - h) * low).roundToInt()
            drawImage(im, IntOffset(0, top), IntSize(w, h), IntOffset.Zero, IntSize(size.width.roundToInt() + 1, size.height.roundToInt() + 1), alpha = if (skin.design == Design.TASBIH && dark) 0.86f else 1f, filterQuality = FilterQuality.Medium)
        }
    }

    /** The design's object for one time: the moon as it is, a stone on its string, the ball on a step, the dial with its shadow, or a weight. [c] is its middle and [r] half its size. */
    private fun DrawScope.thing(mark: Mark, c: Offset, r: Float, at: LocalDateTime, hang: Boolean = true, share: Float = 1f) {
        when (skin.design) {
            Design.ZAMEEN -> put(moon(at, (r * 2.4f).roundToInt().coerceIn(40, 420)), c, r * 2)
            Design.TASBIH -> {
                val dusk = if (dark) 0.80f else 0.50f; val q = r * 0.84f; decode(res, R.drawable.shade_stone)?.let { shadow(it, c, q * 9.565f, dusk) }
                if (hang) { hang(Offset(c.x, -4f), c.y, q / 0.40f, decode(res, R.drawable.bead_cord), null); decode(res, R.drawable.bead_seed)?.let { b -> var y = c.y - q * 1.42f; while (y > -q) { put(b, Offset(c.x, y), q * 0.62f); y -= q * 0.42f } } }
                decode(res, stones[mark.ordinal])?.let { put(it, c, q * 3.043f, turn = if (hang) 0f else 90f) }
            }
            Design.ZEENA -> {
                val q = r * 0.80f; if (hang) slab(Offset(c.x - r * 1.5f, c.y + q + 2.5f.d), Size(size.width, size.height), skin)
                if (r > 20f.d) decode(res, R.drawable.zeena_cast)?.let { put(it, c, q * 7.4f, alpha = if (dark) 0.50f else 0.40f) }; decode(res, if (dark) R.drawable.zeena_ball else R.drawable.zeena_ball_light)?.let { put(it, c, q * 2.08f) }
            }
            Design.SAAYA -> {
                val m = at.hour * 60f + at.minute; stone(c, r * 0.94f, skin, decode(res, if (dark) R.drawable.saaya_dial else R.drawable.saaya_dial_light), m, if (r > 24f.d) Moments.of(at.toLocalDate(), s) else emptyList(), mark)
                pin(c, r * 0.94f, skin, m, decode(res, if (dark) R.drawable.saaya_pin else R.drawable.saaya_pin_light), decode(res, R.drawable.saaya_cast))
            }
            Design.SAAHUL -> {
                val clay = Clay(decode(res, if (dark) R.drawable.saahul_weight else R.drawable.saahul_weight_light), decode(res, R.drawable.saahul_cast))
                hung(clay, clay(mark, dark), Offset(c.x, 0f), Offset(c.x, c.y + r), r * 1.9f * share, dark, still = !hang)
            }
        }
    }
    private fun moon(at: LocalDateTime, px: Int): ImageBitmap { val (gap, north, limb) = Crescent.face(at.atZone(s.zone).toInstant(), s.lat, s.lng); return MoonRender.disc(MoonRender.moonTexture(res), px, gap, north, limb, day = !dark).asImageBitmap() }
    private fun markOf(name: String) = when (name) { "Fajr" -> Mark.FAJR; "Dhuhr" -> Mark.DHUHR; "Asr" -> Mark.ASR; "Maghrib" -> Mark.MAGHRIB; "Isha" -> Mark.ISHA; "Iftar" -> Mark.IFTAR; else -> Mark.SEHRI }

    /** Runs a picture in dp. */
    private fun DrawScope.sheet(block: (Float, Float) -> Unit) { scale = density; block(size.width / density, size.height / density) }

    /** What comes next of sehri and iftar, on the design's own ground, and the day underneath. The countdown itself is a live view on top. */
    fun DrawScope.today(at: LocalDateTime, t: WidgetWords) = sheet { W, H ->
        ground(if (skin.design == Design.ZAMEEN) 0.55f else 0f); val mark = markOf(t.first.substringBefore(" ends"))
        if (H < TALL) {
            say(t.first, 18f, H / 2 - 8, 14f, skin.soft); say(t.firstTime, 18f, H / 2 + 22, 30f, skin.ink, true, max = W * 0.5f)
            say(t.second, W - 18, H / 2 - 8, 13f, skin.soft, at = At.RIGHT, max = W * 0.42f); say(t.secondTime, W - 18, H / 2 + 18, 20f, skin.ink, true, At.RIGHT); return@sheet
        }
        // The object stands in the upper right, clear of the words on the left and below.
        val r = ((H - (if (skin.design == Design.SAAYA || skin.design == Design.ZAMEEN) 114 else 96)) / 2).coerceIn(18f, 46f); val c = Offset((W - 26 - r).d, (if (skin.design == Design.SAAYA || skin.design == Design.ZAMEEN) 14 + r else H - 100 - r).d)
        if (skin.design == Design.SAAHUL) {
            // All five prayers, each as high as it is far off.
            val names = t.prayers.map { markOf(it.first) }; val all = Moments.of(at.toLocalDate(), s).associateBy { it.mark }; val from = W * 0.46f; val step = (W - 18 - from) / 5; val h = minOf(step * 1.15f, 34f); val rail = 9f; val low = H - 100
            slab(Offset((from - 6).d, 4f.d), Size(size.width, 5f.d), skin); val clay = Clay(decode(res, if (dark) R.drawable.saahul_weight else R.drawable.saahul_weight_light), decode(res, R.drawable.saahul_cast))
            names.forEachIndexed { i, m -> val up = height(((all.getValue(m).minute - t.now).mod(1440))); val x = (from + step * (i + 0.5f)).d; hung(clay, clay(m, dark), Offset(x, rail.d - 1), Offset(x, (low - (low - rail - h - 4) * up).d), h.d, dark) }
        } else {
            // A step wide enough for the words that stand on it.
            if (skin.design == Design.ZEENA) slab(Offset((W - 36 - maxOf(wide(t.second, 13f), wide(t.secondTime, 20f)).coerceAtMost(W * 0.44f)).d, (c.y / density + r * 0.80f + 2.5f).d), Size(size.width, size.height), skin)
            thing(mark, c, r.d, at, hang = skin.design != Design.ZEENA)
        }
        val words = W * 0.44f
        say(t.date, 18f, 29f, 16f, skin.ink, true, max = words); say(t.place.substringBefore(','), 18f, 47f, 13f, skin.soft, max = words)
        say(t.first, 18f, H - 80, 14f, skin.soft); say(t.firstTime, 18f, H - 46, 36f, skin.ink, true, max = W * 0.52f)
        say(t.second, W - 18, H - 72, 13f, skin.soft, at = At.RIGHT, max = W * 0.44f); say(t.secondTime, W - 18, H - 49, 19f, skin.ink, true, At.RIGHT)
        // The day from midnight to midnight; the fast is the thick part and the ring is now.
        val y = (H - 20).d; fun x(m: Int) = (18 + (W - 36) * m / 1440f).d
        drawLine(skin.ink.copy(alpha = 0.26f), Offset(x(0), y), Offset(x(1440), y), 4f.d, StrokeCap.Round); drawLine(skin.accent, Offset(x(t.sehri), y), Offset(x(t.iftar), y), 4f.d, StrokeCap.Round)
        drawCircle(skin.base, 8.5f.d, Offset(x(t.now), y)); drawCircle(skin.ink, 6f.d, Offset(x(t.now), y))
    }

    /** All five prayers, the next one filled in. */
    fun DrawScope.prayers(at: LocalDateTime, t: WidgetWords) = sheet { W, H ->
        ground(if (skin.design == Design.ZAMEEN) 0.45f else 0f); val top = if (H >= 96) 42f else 0f
        if (top > 0) { say(t.date, 18f, 28f, 15f, skin.ink, true, max = W * 0.6f); say(t.place.substringBefore(','), W - 18, 28f, 13f, skin.soft, at = At.RIGHT, max = W * 0.32f); drawRect(skin.ink.copy(alpha = 0.16f), Offset(18f.d, (top - 1).d), Size((W - 36).d, 1f.d)) }
        if (H - top >= LIST) {
            // With room to spare the five stand under each other, each beside its own stone, ball or weight.
            val row = (H - top - 14) / 5; val size = (row * 0.54f).coerceAtMost(23f); val own = skin.design == Design.TASBIH || skin.design == Design.SAAHUL; val left = if (own) 22f + row * 0.86f else 22f
            t.prayers.forEachIndexed { i, (name, time) ->
                val y = top + 7 + row * i; val on = i == t.next; val base = y + row / 2 + size * 0.35f
                if (on) drawRoundRect(skin.key, Offset(9f.d, (y + 1).d), Size((W - 18).d, (row - 2).d), CornerRadius(((row - 2) / 2).coerceAtMost(14f).d))
                if (own && on) drawCircle(skin.sheet, (row * 0.39f).d, Offset((16 + row * 0.43f).d, (y + row / 2).d))
                if (own) thing(markOf(name), Offset((16 + row * 0.43f).d, (y + row / 2).d), (row * 0.36f).d, at, hang = false)
                say(name, left, base, size, if (on) skin.onKey else skin.ink, on); say(time, W - 22, base, size, if (on) skin.onKey else skin.ink, true, At.RIGHT)
            }; return@sheet
        }
        val cell = (W - 20) / 5; val mid = top + (H - top) / 2
        t.prayers.forEachIndexed { i, (name, time) ->
            val x = 10 + cell * (i + 0.5f); val on = i == t.next; val half = minOf(30f, (H - top) / 2 - 6)
            if (on) drawRoundRect(skin.key, Offset((x - cell / 2 + 2).d, (mid - half).d), Size((cell - 4).d, (half * 2).d), CornerRadius(14f.d))
            say(name, x, mid - 5, 13f, if (on) skin.onKey else skin.soft, at = At.MIDDLE, max = cell - 10); say(time.substringBefore(' '), x, mid + 16, 18f, if (on) skin.onKey else skin.ink, true, At.MIDDLE, cell - 10)
        }
    }

    /** The next prayer, large enough to read at a glance, under its own object. */
    fun DrawScope.next(at: LocalDateTime, t: WidgetWords) = sheet { W, H ->
        ground(if (skin.design == Design.ZAMEEN) 0.32f else 0f); val (name, time) = t.prayers[t.next]; val mid = W / 2; val r = ((H - 92) / 2).coerceIn(0f, 40f)
        if (r >= 16) thing(markOf(name), Offset(mid.d, (if (skin.design == Design.ZEENA) r + 8 else r + 10).d), r.d, at)
        val size = minOf(24f, H * 0.17f)
        if (skin.design == Design.ZEENA && r >= 16) { slab(Offset(0f, (r + 8 + r * 0.80f + 2.5f).d), Size(this.size.width, this.size.height), skin); thing(markOf(name), Offset(mid.d, (r + 8).d), r.d, at, hang = false) }
        say(name, mid, H - 51, size, skin.accent, true, At.MIDDLE, W - 24); say(time, mid, H - 28, size * 0.94f, skin.ink, true, At.MIDDLE, W - 24); say(t.date, mid, H - 11, 12.5f, skin.soft, at = At.MIDDLE, max = W - 24)
    }

    /** The coming days' fasts in rows, as many as there is room for. */
    fun DrawScope.week(days: List<WidgetWords.Companion.Fast>) = sheet { W, H ->
        ground(if (skin.design == Design.ZAMEEN) 0.45f else 0f); val top = 33f; val b = W * 0.68f; val c = W - 18
        say("Sehri ends", b, 23f, 13f, skin.soft, at = At.RIGHT); say("Iftar", c, 23f, 13f, skin.soft, at = At.RIGHT)
        val shown = days.take(((H - top - 6) / 21).toInt().coerceIn(1, 7)); val row = (H - top - 6) / shown.size; val size = minOf(16.5f, row * 0.62f)
        shown.forEachIndexed { i, d ->
            val y = top + row * i; val base = y + row / 2 + size * 0.35f; val ink = if (i == 0) skin.accent else skin.ink; drawRect(skin.ink.copy(alpha = 0.16f), Offset(18f.d, y.d), Size((W - 36).d, 0.8f.d))
            say(d.day, 18f, base, size, ink, i == 0); say(d.date, 18 + size * 2.6f, base, size * 0.9f, if (i == 0) ink else skin.soft, max = W * 0.22f); say(d.sehri, b, base, size, ink, true, At.RIGHT, W * 0.3f); say(d.iftar, c, base, size, ink, true, At.RIGHT, W * 0.28f)
        }
    }

    /** The days to Ramadan, or the day of it, in the middle of a month that goes once round. */
    fun DrawScope.ramadan(r: WidgetWords.Companion.Count) = sheet { W, H ->
        ground(if (skin.design == Design.ZAMEEN) 0.1f else 0f); val mid = Offset(size.width / 2, size.height / 2); val far = (minOf(W, H) / 2 - 15).d; val tens = tens(skin); val day = if (r.under.startsWith("day of") || r.under == "first day") r.big.toIntOrNull() else null
        val dot = far * 0.075f; val wood = decode(res, R.drawable.bead_seed); val stone = if (skin.design == Design.TASBIH) listOf(Mark.SEHRI, Mark.ASR, Mark.MAGHRIB).map { decode(res, stones[it.ordinal]) } else emptyList()
        if (skin.design == Design.TASBIH) drawCircle(Color(0xFFB4423A), far, mid, style = Stroke(1.6f.d))
        for (d in 1..30) {
            val a = (d - 0.5) * 12 * PI / 180; val p = Offset(mid.x + (sin(a) * far).toFloat(), mid.y - (cos(a) * far).toFloat()); val on = day == null || d <= day; val k = (d - 1) / 10
            if (skin.design == Design.TASBIH) { if (on) stone[k]?.let { put(it, p, dot * 1.15f * 3.043f, turn = (d - 0.5f) * 12f) } else wood?.let { put(it, p, dot * 2.7f) } }
            else drawCircle(if (on) tens[k] else skin.ink.copy(alpha = 0.24f), dot * (if (d == day) 1.35f else 1f), p)
        }
        val f = far / density; say(r.top, W / 2, H / 2 - f * 0.42f, f * 0.21f, skin.accent, true, At.MIDDLE, f * 1.5f); say(r.big, W / 2, H / 2 + f * 0.22f, f * 0.72f, skin.ink, true, At.MIDDLE, f * 1.5f); say(r.under, W / 2, H / 2 + f * 0.47f, f * 0.185f, skin.soft, at = At.MIDDLE, max = f * 1.5f)
    }

    /** The moon as it is tonight. */
    fun DrawScope.moon(at: LocalDateTime, t: WidgetWords) = sheet { W, H ->
        ground(if (skin.design == Design.ZAMEEN) 0.1f else 0f); val side = minOf(W - 34, H - 64).coerceAtLeast(40f); val c = Offset(size.width / 2, (12 + side / 2).d); val r = side.d / 2
        if (skin.design != Design.ZAMEEN) { drawCircle(Brush.radialGradient(0.80f to Color.Black.copy(alpha = if (dark) 0.50f else 0.24f), 1f to Color.Transparent, center = c + Offset(r * 0.10f, r * 0.14f), radius = r * 1.18f), r * 1.18f, c + Offset(r * 0.10f, r * 0.14f)) }
        put(moon(at, (r * 2).roundToInt().coerceIn(120, 480)), c, r * 2)
        say(t.date, W / 2, H - 31, 15.5f, skin.ink, true, At.MIDDLE, W - 20); say(t.ramadan, W / 2, H - 13, 13f, skin.accent, at = At.MIDDLE, max = W - 20)
    }

    companion object {
        /** Under this height, in dp, there is room for the two times and nothing else. */
        const val TALL = 126
        /** With this much under the heading, the prayers stand in a list. */
        private const val LIST = 130
    }
}
