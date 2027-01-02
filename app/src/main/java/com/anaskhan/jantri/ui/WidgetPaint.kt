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
import androidx.compose.ui.text.font.FontFamily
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
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A piece of a widget that moves by itself on the home screen, so it is a view of its own over the picture: the counter,
 * in large figures or small words, or the clock. [x] and [mid] say where the middle of its figures is, in dp, and [at]
 * which end of it is at [x].
 */
internal class Live(val kind: Kind, val x: Float, val mid: Float, val size: Float, val at: At, val ink: Color) {
    enum class Kind { COUNT, SMALL, CLOCK }
    enum class At { LEFT, MIDDLE, RIGHT }
}

/**
 * The widgets, painted with the app's own objects and colours, light or dark. Nothing here knows about home screens:
 * each picture is drawn whole into whatever size it is given. All lengths are in dp. With [still], what moves by itself
 * on a home screen is painted too.
 */
internal open class WidgetPaint(protected val res: Resources, protected val s: Settings, protected val skin: Skin, private val measurer: TextMeasurer, private val still: LocalDateTime? = null) {
    private val type = lettersOf(skin.design); protected val dark = skin.dark
    /** What has to be laid over the picture. */
    val live = mutableListOf<Live>()

    private val lift = if (skin.design == Design.ZAMEEN) skin.lift else null
    private fun style(size: Float, strong: Boolean) = TextStyle(fontFamily = type.titleMedium.fontFamily, fontSize = (size * zoom).sp, fontWeight = if (strong) type.titleMedium.fontWeight else FontWeight.Medium, fontFeatureSettings = "lnum, tnum", shadow = lift)
    /** The large figures of the design. */
    private fun figure(size: Float) = TextStyle(fontFamily = if (skin.design == Design.TASBIH) Fraunces else type.titleMedium.fontFamily, fontWeight = if (skin.design == Design.TASBIH) FontWeight.SemiBold else skin.light, fontSize = (size * zoom).sp, letterSpacing = (TIGHT * size * zoom).sp, fontFeatureSettings = "lnum, tnum")
    /**
     * What moves by itself. A home screen gives its views none of an app's own letters, only the phone's, so these are
     * the phone's wherever they are shown, and the layouts say the same.
     */
    private fun run(kind: Live.Kind, size: Float) = TextStyle(
        fontFamily = if (kind == Live.Kind.COUNT && skin.design == Design.TASBIH) FontFamily.Serif else FontFamily.SansSerif, fontSize = (size * zoom).sp, letterSpacing = (if (kind == Live.Kind.COUNT) TIGHT * size * zoom else 0f).sp,
        fontWeight = when (kind) { Live.Kind.COUNT -> when (skin.design) { Design.ZEENA -> FontWeight.Medium; Design.TASBIH, Design.SAAYA -> FontWeight.Normal; else -> FontWeight.Light }; Live.Kind.SMALL -> FontWeight.Medium; Live.Kind.CLOCK -> FontWeight.Bold },
    )
    /** How wide a word comes out, for what is placed beside it. */
    protected fun wide(text: String, size: Float, strong: Boolean = false): Float = measurer.measure(text, style(size, strong), softWrap = false, maxLines = 1).let { it.size.width / it.layoutInput.density.density / zoom }

    /** One line of words standing on [y], made smaller where it would be wider than [max]. */
    protected fun DrawScope.say(text: String, x: Float, y: Float, size: Float, color: Color, strong: Boolean = false, at: Live.At = Live.At.LEFT, max: Float = 9999f, plain: Boolean = color == skin.onKey, on: androidx.compose.ui.graphics.Shadow? = null) = line(text, x, y, color, at, max, size) { z -> style(z, strong).let { if (on != null || plain) it.copy(shadow = on) else it } }
    protected fun DrawScope.big(text: String, x: Float, y: Float, size: Float, color: Color, at: Live.At = Live.At.LEFT, max: Float = 9999f) = line(text, x, y, color, at, max, size) { figure(it) }
    private fun DrawScope.line(text: String, x: Float, y: Float, color: Color, at: Live.At, max: Float, size: Float, face: (Float) -> TextStyle) {
        var t = measurer.measure(text, face(size), softWrap = false, maxLines = 1); val wide = t.size.width / scale
        if (wide > max) t = measurer.measure(text, face(size * max / wide), softWrap = false, maxLines = 1)
        val left = x.d - when (at) { Live.At.LEFT -> 0f; Live.At.MIDDLE -> t.size.width / 2f; Live.At.RIGHT -> t.size.width.toFloat() }
        drawText(t, color, Offset(left, y.d - t.firstBaseline))
    }

    /** The counter to [to], in the design's large figures. */
    protected fun DrawScope.count(to: ZonedDateTime, x: Float, y: Float, size: Float, at: Live.At = Live.At.LEFT) {
        over(Live.Kind.COUNT, x, y, size, at, skin.ink); if (still != null) line(left(to), x, y, skin.ink, at, 9999f, size) { run(Live.Kind.COUNT, it) }
    }
    /** The counter in small words. */
    protected fun DrawScope.small(to: ZonedDateTime, x: Float, y: Float, size: Float, color: Color, at: Live.At) {
        over(Live.Kind.SMALL, x, y, size, at, color); if (still != null) line("in " + left(to), x, y, color, at, 9999f, size) { run(Live.Kind.SMALL, it) }
    }
    /** The time now. */
    protected fun DrawScope.clock(x: Float, y: Float, size: Float, color: Color) {
        over(Live.Kind.CLOCK, x, y, size, Live.At.MIDDLE, color); if (still != null) line("Now " + PrayerComputer.fmt(still.hour * 60 + still.minute, s.use24Hour).substringBefore(' '), x, y, color, Live.At.MIDDLE, 9999f, size) { run(Live.Kind.CLOCK, it) }
    }
    private fun over(kind: Live.Kind, x: Float, y: Float, size: Float, at: Live.At, ink: Color) { live += Live(kind, x * zoom, (y - size * 0.355f) * zoom, size * zoom, at, ink) }
    private fun left(to: ZonedDateTime): String { val n = ChronoUnit.SECONDS.between(still!!.atZone(s.zone), to).coerceAtLeast(0); return if (n >= 3600) "%d:%02d:%02d".format(Locale.ENGLISH, n / 3600, n / 60 % 60, n % 60) else "%02d:%02d".format(Locale.ENGLISH, n / 60, n % 60) }

    protected val Float.d get() = this * scale
    private var scale = 1f; private var zoom = 1f

    /** The design's own ground, cut to fit without being stretched. */
    protected fun DrawScope.ground(low: Float = 0f) {
        val im = decode(res, when (skin.design) {
            Design.ZAMEEN -> if (dark) R.drawable.zameen_dusk else R.drawable.zameen_dusk_light; Design.TASBIH -> if (dark) R.drawable.tasbih_cloth else R.drawable.tasbih_cloth_light; Design.ZEENA -> if (dark) R.drawable.zeena_wall else R.drawable.zeena_wall_light
            Design.SAAYA -> if (dark) R.drawable.saaya_stone else R.drawable.saaya_stone_light; Design.SAAHUL -> if (dark) R.drawable.saahul_wall else R.drawable.saahul_wall_light
        }); drawRect(skin.base)
        if (im != null) {
            // A tall card takes a narrower piece, so that the edge of the Earth at the foot of the sky stays out of the words.
            val deep = if (skin.design == Design.ZAMEEN) minOf(im.height, im.width * 9 / 10) else im.height; val tall = size.height / size.width; val w = minOf(im.width, (deep / tall).roundToInt()); val h = (w * tall).roundToInt().coerceAtMost(im.height); val top = ((im.height - h) * low).roundToInt()
            drawImage(im, IntOffset((im.width - w) / 2, top), IntSize(w, h), IntOffset.Zero, IntSize(size.width.roundToInt() + 1, size.height.roundToInt() + 1), alpha = if (skin.design == Design.TASBIH && dark) 0.86f else 1f, filterQuality = FilterQuality.Medium)
        }
    }

    /** The design's object for one time: the moon as it is, a stone on its string, the ball on a step, the dial with its shadow, or a weight. [c] is its middle and [r] half its size. */
    protected fun DrawScope.thing(mark: Mark, c: Offset, r: Float, at: LocalDateTime, hang: Boolean = true, share: Float = 1f) {
        when (skin.design) {
            Design.ZAMEEN -> put(moon(at, (r * 2.4f).roundToInt().coerceIn(40, 420)), c, r * 2)
            Design.TASBIH -> {
                val dusk = if (dark) 0.80f else 0.34f; val q = r * 0.84f; decode(res, R.drawable.shade_stone)?.let { shadow(it, c, q * 9.565f, dusk) }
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
    private fun moon(at: LocalDateTime, px: Int): ImageBitmap { val (gap, north, limb) = Crescent.face(at.atZone(s.zone).toInstant(), s.lat, s.lng); return MoonRender.disc(MoonRender.moonTexture(res), px, gap, north, limb, day = false).asImageBitmap() }

    /**
     * Runs a picture in dp. One that was laid out for [w] by [h] is drawn smaller on a widget smaller than that, and up to
     * [most] times larger on a larger one; either way [block] gets the room there is in its own lengths, never less than it asked for.
     */
    protected fun DrawScope.sheet(w: Float = 0f, h: Float = 0f, most: Float = 1f, block: (Float, Float) -> Unit) {
        zoom = if (w == 0f) 1f else minOf(size.width / density / w, size.height / density / h, most); scale = density * zoom
        block(size.width / scale, size.height / scale)
    }

    /** The coming days' fasts in rows, as many as there is room for. */
    fun DrawScope.week(days: List<WidgetWords.Companion.Fast>) = sheet { W, H ->
        ground(); val top = 33f; val b = W * 0.68f; val c = W - 18
        say("Sehri ends", b, 23f, 13f, skin.soft, at = Live.At.RIGHT); say("Iftar", c, 23f, 13f, skin.soft, at = Live.At.RIGHT)
        val shown = days.take(((H - top - 6) / 21).toInt().coerceIn(1, 7)); val row = (H - top - 6) / shown.size; val size = minOf(16.5f, row * 0.62f)
        shown.forEachIndexed { i, d ->
            val y = top + row * i; val base = y + row / 2 + size * 0.35f; val ink = if (i == 0) skin.accent else skin.ink; drawRect(skin.ink.copy(alpha = 0.16f), Offset(18f.d, y.d), Size((W - 36).d, 0.8f.d))
            say(d.day, 18f, base, size, ink, i == 0); say(d.date, 18 + size * 2.6f, base, size * 0.9f, if (i == 0) ink else skin.soft, max = W * 0.22f); say(d.sehri, b, base, size, ink, true, Live.At.RIGHT, W * 0.3f); say(d.iftar, c, base, size, ink, true, Live.At.RIGHT, W * 0.28f)
        }
    }

    /** The days to Ramadan, or the day of it, in the middle of a month that goes once round. */
    fun DrawScope.ramadan(r: WidgetWords.Companion.Count) = sheet { W, H ->
        ground(); val mid = Offset(size.width / 2, size.height / 2); val far = (minOf(W, H) / 2 - 15).d; val tens = tens(skin); val day = if (r.under.startsWith("day of") || r.under == "first day") r.big.toIntOrNull() else null
        val dot = far * 0.075f; val wood = decode(res, R.drawable.bead_seed); val stone = if (skin.design == Design.TASBIH) listOf(Mark.SEHRI, Mark.ASR, Mark.MAGHRIB).map { decode(res, stones[it.ordinal]) } else emptyList()
        if (skin.design == Design.TASBIH) drawCircle(Color(0xFFB4423A), far, mid, style = Stroke(1.6f.d))
        for (d in 1..30) {
            val a = (d - 0.5) * 12 * PI / 180; val p = Offset(mid.x + (sin(a) * far).toFloat(), mid.y - (cos(a) * far).toFloat()); val on = day == null || d <= day; val k = (d - 1) / 10
            if (skin.design == Design.TASBIH) { if (on) stone[k]?.let { put(it, p, dot * 1.15f * 3.043f, turn = (d - 0.5f) * 12f) } else wood?.let { put(it, p, dot * 2.7f) } }
            else drawCircle(if (on) tens[k] else skin.ink.copy(alpha = 0.24f), dot * (if (d == day) 1.35f else 1f), p)
        }
        val f = far / density; say(r.top, W / 2, H / 2 - f * 0.42f, f * 0.21f, skin.accent, true, Live.At.MIDDLE, f * 1.5f); say(r.big, W / 2, H / 2 + f * 0.22f, f * 0.72f, skin.ink, true, Live.At.MIDDLE, f * 1.5f); say(r.under, W / 2, H / 2 + f * 0.47f, f * 0.185f, skin.soft, at = Live.At.MIDDLE, max = f * 1.5f)
    }

    /** The moon as it is tonight. */
    fun DrawScope.moon(at: LocalDateTime, t: WidgetWords) = sheet { W, H ->
        ground(); val side = minOf(W - 34, H - 64).coerceAtLeast(40f); val over = (H - 64 - side).coerceAtLeast(0f); val foot = H - over * 0.42f; val c = Offset(size.width / 2, (12 + side / 2 + over * 0.42f).d); val r = side.d / 2
        if (skin.design != Design.ZAMEEN || !dark) { drawCircle(Brush.radialGradient(0.80f to Color.Black.copy(alpha = if (dark) 0.50f else 0.24f), 1f to Color.Transparent, center = c + Offset(r * 0.10f, r * 0.14f), radius = r * 1.18f), r * 1.18f, c + Offset(r * 0.10f, r * 0.14f)) }
        put(moon(at, (r * 2).roundToInt().coerceIn(120, 480)), c, r * 2)
        say(t.date, W / 2, foot - 31, 15.5f, skin.ink, true, Live.At.MIDDLE, W - 20); say(t.ramadan, W / 2, foot - 13, 13f, skin.accent, at = Live.At.MIDDLE, max = W - 20)
    }

    companion object {
        /** The figures of a counter stand a little closer than they were cut. The layouts say the same. */
        const val TIGHT = -0.02f
    }
}
