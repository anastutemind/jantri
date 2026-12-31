package com.anaskhan.jantri.notify

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Crescent
import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.Look
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.SkyDay
import com.anaskhan.jantri.ui.MoonRender
import com.anaskhan.jantri.ui.SkyRender
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** What a widget says at one moment: worked out apart from how it is drawn. */
data class WidgetWords(
    val date: String, val place: String,
    val first: String, val firstAt: ZonedDateTime, val firstTime: String,
    val second: String, val secondTime: String,
    /** Minutes of today: when the fast begins and ends, and now. */
    val sehri: Int, val iftar: Int, val now: Int,
    val prayers: List<Pair<String, String>>, val next: Int,
    val ramadan: String,
) {
    companion object {
        fun of(s: Settings, at: LocalDateTime): WidgetWords {
            val today = at.toLocalDate(); val now = at.hour * 60 + at.minute
            val t = PrayerComputer.compute(today, s); val sehri = PrayerComputer.sehriEnd(t, s); val iftar = PrayerComputer.iftar(t, s)
            val morrow = PrayerComputer.compute(today.plusDays(1), s); val nextSehri = PrayerComputer.sehriEnd(morrow, s)
            fun time(m: Int) = PrayerComputer.fmt(m, s.use24Hour)
            val list = listOf("Fajr" to t.fajr, "Dhuhr" to t.dhuhr, "Asr" to t.asr, "Maghrib" to t.maghrib, "Isha" to t.isha)
            val coming = list.indexOfFirst { it.second > now }
            val times = list.map { it.first to time(it.second) }.toMutableList()
            // Once Isha has begun the next prayer is tomorrow's Fajr.
            if (coming < 0) times[0] = "Fajr" to time(morrow.fajr)
            val (first, second) = when {
                now < sehri -> Triple("Sehri ends", today, sehri) to ("Iftar" to time(iftar))
                now < iftar -> Triple("Iftar", today, iftar) to ("Sehri ends tomorrow" to time(nextSehri))
                else -> Triple("Sehri ends", today.plusDays(1), nextSehri) to ("Iftar tomorrow" to time(PrayerComputer.iftar(morrow, s)))
            }
            return WidgetWords(
                HijriCalendar.label(HijriCalendar.dayAt(at, s), s), s.placeName, first.first, PrayerComputer.at(first.second, first.third, s.zone), time(first.third),
                second.first, second.second, sehri, iftar, now, times, if (coming < 0) 0 else coming, ramadan(s, at),
            )
        }

        class Fast(val day: String, val date: String, val sehri: String, val iftar: String)
        /** Today, or tomorrow once today's iftar has passed, and the six days after it. */
        fun week(s: Settings, at: LocalDateTime): List<Fast> {
            val today = at.toLocalDate(); val over = at.hour * 60 + at.minute >= PrayerComputer.iftar(PrayerComputer.compute(today, s), s)
            return (0L..6L).map { n ->
                val d = today.plusDays(if (over) n + 1 else n); val t = PrayerComputer.compute(d, s)
                Fast(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), "${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}", PrayerComputer.fmt(PrayerComputer.sehriEnd(t, s), s.use24Hour), PrayerComputer.fmt(PrayerComputer.iftar(t, s), s.use24Hour))
            }
        }

        class Count(val top: String, val big: String, val under: String, val foot: String)
        fun countdown(s: Settings, at: LocalDateTime): Count {
            val today = at.toLocalDate(); val running = HijriCalendar.dayAt(at, s); val (year, month) = HijriCalendar.current(s, running); val here = HijriCalendar.start(year, month, s)
            val day = ChronoUnit.DAYS.between(here, running).toInt() + 1
            fun long(d: java.time.LocalDate) = "${d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}, ${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}"
            if (month == 9 && !(day == 1 && running != today)) return Count("Ramadan", "$day", if (day == 1) "first day" else "day of Ramadan", HijriCalendar.label(running, s))
            val start = if (month == 9) here else HijriCalendar.start(if (month > 9) year + 1 else year, 9, s); val away = ChronoUnit.DAYS.between(today, start)
            return Count("Ramadan", if (away == 1L) "1" else "$away", if (away == 1L) "day to go" else "days to go", "Expected ${long(start)}")
        }

        private fun ramadan(s: Settings, at: LocalDateTime): String {
            val today = at.toLocalDate(); val running = HijriCalendar.dayAt(at, s)
            val (year, month) = HijriCalendar.current(s, running)
            val day = ChronoUnit.DAYS.between(HijriCalendar.start(year, month, s), running).toInt() + 1
            if (month == 9) return if (day == 1 && running != today) "First fast tomorrow" else "Ramadan day $day"
            val away = ChronoUnit.DAYS.between(today, HijriCalendar.start(if (month > 9) year + 1 else year, 9, s))
            return if (away == 1L) "Ramadan tomorrow" else "Ramadan in $away days"
        }
    }
}

/** The pictures the widgets are made of. A home screen can only show a picture, so each is drawn whole. */
class WidgetArt(private val context: Context, private val s: Settings) {
    private val medium = face(R.font.alegreya_medium); private val bold = face(R.font.alegreya_bold)
    private fun face(id: Int): Typeface = runCatching { context.resources.getFont(id) }.getOrDefault(Typeface.DEFAULT)

    val dark = when (s.look) {
        Look.LIGHT -> false
        Look.DARK -> true
        Look.SYSTEM -> context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }

    /** The colours of the design picked in the app: night blue and dawn gold for the sky, dark leaf and rose for the garden. */
    private val sky = s.design != com.anaskhan.jantri.core.Design.BAGH
    private val earth = s.design == com.anaskhan.jantri.core.Design.ZAMEEN; private val beads = s.design == com.anaskhan.jantri.core.Design.TASBIH
    private fun own(earthDark: Long, earthLight: Long, beadsDark: Long, beadsLight: Long, else_: Int) = if (earth) (if (dark) earthDark else earthLight).toInt() else if (beads) (if (dark) beadsDark else beadsLight).toInt() else else_
    private fun pick(skyDark: Long, skyLight: Long, gardenDark: Long, gardenLight: Long) = (if (sky) (if (dark) skyDark else skyLight) else (if (dark) gardenDark else gardenLight)).toInt()
    private val paper = own(0xFF0B1120, 0xFFFFFFFF, 0xFF07291F, 0xFFFFF7EF, pick(0xFF0E1534, 0xFFFFFFFF, 0xFF0F1D16, 0xFFFFF7EF)); private val ink = own(0xFFFFFFFF, 0xFF0D1836, 0xFFF6EEDC, 0xFF1E1A12, pick(0xFFF7F8FF, 0xFF0D1836, 0xFFF6F1E4, 0xFF1E1A12))
    private val soft = own(0xFFC9D2E3, 0xFF4C587A, 0xFFCFE0D3, 0xFF5E564A, pick(0xFFBFC7E6, 0xFF4C587A, 0xFFC6D3C7, 0xFF5E564A)); private val rule = own(0xFF27324A, 0xFFD6DDEE, 0xFF1F5244, 0xFFE6D9CA, pick(0xFF344072, 0xFFD6DDEE, 0xFF2E463A, 0xFFE6D9CA))
    private val mark = own(0xFFFFB45E, 0xFF14306E, 0xFFFFB07A, 0xFF8A3A17, pick(0xFFFFD98C, 0xFF14306E, 0xFFFFB6CF, 0xFFA81F54)); private val onMark = own(0xFF1A0E04, 0xFFFFFFFF, 0xFF2A1206, 0xFFFFFFFF, pick(0xFF2A1B00, 0xFFFFFFFF, 0xFF3A0A1E, 0xFFFFFFFF))

    /** Draws in dp on a [w] by [h] dp card with rounded corners. */
    private fun card(w: Int, h: Int, draw: Canvas.() -> Unit): Bitmap {
        // Large widgets on dense screens are drawn a little under full sharpness, to stay inside what a launcher accepts.
        val d = minOf(context.resources.displayMetrics.density, 1100f / w, 1100f / h)
        val flat = Bitmap.createBitmap((w * d).toInt(), (h * d).toInt(), Bitmap.Config.ARGB_8888)
        Canvas(flat).apply { scale(d, d); draw() }
        val out = Bitmap.createBitmap(flat.width, flat.height, Bitmap.Config.ARGB_8888)
        val r = 24 * d
        Canvas(out).drawRoundRect(0f, 0f, out.width.toFloat(), out.height.toFloat(), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(flat, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) })
        return out
    }

    /** How wide a word comes out, for what is placed after it. */
    fun wide(text: String, size: Float) = Paint(Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = medium; textSize = size; fontFeatureSettings = "lnum, tnum" }.measureText(text)

    private fun Canvas.say(text: String, x: Float, y: Float, size: Float, color: Int, strong: Boolean = false, align: Paint.Align = Paint.Align.LEFT, max: Float = Float.MAX_VALUE, shade: Boolean = false) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = if (strong) bold else medium; textSize = size; this.color = color; textAlign = align; fontFeatureSettings = "lnum, tnum"
            if (shade) setShadowLayer(3f, 0f, 0.6f, 0x99000000.toInt())
        }
        val wide = p.measureText(text); if (wide > max) p.textSize = size * max / wide
        drawText(text, x, y, p)
    }

    private fun sky(w: Int, h: Int, at: LocalDateTime): Bitmap {
        val px = 540; val day = SkyDay.of(at.toLocalDate(), s.zone, s.lat, s.lng)
        return SkyRender.moment(day, at.hour * 60.0 + at.minute, px, s.lat, s.lng, MoonRender.moonTexture(context.resources), px * h / w)
    }

    /** The sky over your place right now, and the time that comes next. The countdown itself is a live view on top. */
    fun today(w: Int, h: Int, at: LocalDateTime, t: WidgetWords): Bitmap = card(w, h) {
        val W = w.toFloat(); val H = h.toFloat(); val small = h < TALL
        drawBitmap(sky(w, h, at), null, RectF(0f, 0f, W, H), Paint(Paint.FILTER_BITMAP_FLAG))
        drawRect(0f, 0f, W, H, Paint().apply { shader = LinearGradient(0f, 0f, 0f, H, intArrayOf(0x66000000, 0x2E000000, 0xB3000000.toInt()), floatArrayOf(0f, 0.42f, 1f), Shader.TileMode.CLAMP) })
        val white = Color.WHITE; val soft = 0xE6FFFFFF.toInt()
        if (small) {
            say(t.first, 18f, H / 2 - 8, 14f, soft, shade = true); say(t.firstTime, 18f, H / 2 + 22, 30f, white, true, max = W * 0.5f, shade = true)
            say(t.second, W - 18, H / 2 - 8, 13f, soft, align = Paint.Align.RIGHT, max = W * 0.42f, shade = true); say(t.secondTime, W - 18, H / 2 + 18, 20f, white, true, Paint.Align.RIGHT, shade = true)
            return@card
        }
        say(t.date, 18f, 29f, 16f, white, true, max = W * 0.6f, shade = true); say(t.place, W - 18, 29f, 13f, soft, align = Paint.Align.RIGHT, max = W * 0.32f, shade = true)
        say(t.first, 18f, H - 80, 14f, soft, shade = true); say(t.firstTime, 18f, H - 46, 36f, white, true, max = W * 0.52f, shade = true)
        say(t.second, W - 18, H - 80, 13f, soft, align = Paint.Align.RIGHT, max = W * 0.44f, shade = true); say(t.secondTime, W - 18, H - 57, 19f, white, true, Paint.Align.RIGHT, shade = true)
        // The day from midnight to midnight; the fast is the bright part and the ring is now.
        val left = 18f; val wide = W - 36; val y = H - 20; fun x(m: Int) = left + wide * m / 1440f
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 4f; strokeCap = Paint.Cap.ROUND; color = 0x59FFFFFF }
        drawLine(left, y, left + wide, y, line); line.color = GOLD; drawLine(x(t.sehri), y, x(t.iftar), y, line)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG)
        dot.color = 0xFF0D1520.toInt(); drawCircle(x(t.now), y, 8.5f, dot); dot.color = white; drawCircle(x(t.now), y, 6f, dot)
    }

    /** All five prayers, the next one filled in. */
    fun prayers(w: Int, h: Int, t: WidgetWords): Bitmap = card(w, h) {
        val W = w.toFloat(); val H = h.toFloat()
        drawColor(paper)
        val top = if (h >= 96) 42f else 0f; val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        if (top > 0) {
            say(t.date, 18f, 28f, 15f, ink, true, max = W * 0.6f); say(t.place, W - 18, 28f, 13f, soft, align = Paint.Align.RIGHT, max = W * 0.32f)
            fill.color = rule; drawRect(18f, top - 1, W - 18, top, fill)
        }
        if (H - top >= LIST) {
            // With room to spare the five stand under each other, large enough to read across a room.
            val row = (H - top - 14) / 5; val size = (row * 0.56f).coerceAtMost(24f)
            t.prayers.forEachIndexed { i, (name, time) ->
                val y = top + 7 + row * i; val on = i == t.next
                if (on) { fill.color = mark; drawRoundRect(9f, y + 1, W - 9, y + row - 1, 10f, 10f, fill) }
                say(name, 18f, y + row / 2 + size * 0.34f, size, if (on) onMark else soft)
                say(time, W - 18, y + row / 2 + size * 0.34f, size, if (on) onMark else ink, true, Paint.Align.RIGHT)
            }
            return@card
        }
        val cell = (W - 20) / 5; val mid = top + (H - top) / 2
        t.prayers.forEachIndexed { i, (name, time) ->
            val x = 10 + cell * (i + 0.5f); val on = i == t.next
            if (on) { fill.color = mark; val half = minOf(30f, (H - top) / 2 - 6); drawRoundRect(x - cell / 2 + 2, mid - half, x + cell / 2 - 2, mid + half, 10f, 10f, fill) }
            say(name, x, mid - 5, 13.5f, if (on) onMark else soft, align = Paint.Align.CENTER, max = cell - 10)
            say(time, x, mid + 15, 17f, if (on) onMark else ink, true, Paint.Align.CENTER, cell - 10)
        }
    }

    /** The next prayer, large enough to read at a glance. */
    fun next(w: Int, h: Int, t: WidgetWords): Bitmap = card(w, h) {
        val W = w.toFloat(); val H = h.toFloat(); val (name, time) = t.prayers[t.next]; val soft = (if (sky) 0xFFD5DDF8 else 0xFFDCE6DC).toInt(); val mid = W / 2; val size = minOf(38f, H * 0.23f)
        drawRect(0f, 0f, W, H, Paint().apply { shader = LinearGradient(0f, 0f, W * 0.3f, H, own(0xFF16254A, 0xFF16254A, 0xFF0F5241, 0xFF0F5241, (if (sky) 0xFF1C3A86 else 0xFF1F4A33).toInt()), own(0xFF02050D, 0xFF02050D, 0xFF03170F, 0xFF03170F, (if (sky) 0xFF0A1440 else 0xFF0A1A11).toInt()), Shader.TileMode.CLAMP) })
        say("Next prayer", mid, 27f, 14f, soft, align = Paint.Align.CENTER, max = W - 24)
        say(name, mid, H / 2 + 1, size, Color.WHITE, true, Paint.Align.CENTER, W - 24)
        say(time, mid, H / 2 + size * 0.86f, size * 0.74f, GOLD, true, Paint.Align.CENTER, W - 24)
        say(t.date, mid, H - 14, 13.5f, soft, align = Paint.Align.CENTER, max = W - 24)
    }

    /** The coming days' fasts in rows, as many as there is room for. */
    fun week(w: Int, h: Int, days: List<WidgetWords.Companion.Fast>): Bitmap = card(w, h) {
        val W = w.toFloat(); val H = h.toFloat(); val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        drawColor(paper); val top = 33f; val b = W * 0.68f; val c = W - 18
        say("Sehri ends", b, 23f, 13f, soft, align = Paint.Align.RIGHT); say("Iftar", c, 23f, 13f, soft, align = Paint.Align.RIGHT)
        val shown = days.take(((H - top - 6) / 21).toInt().coerceIn(1, 7)); val row = (H - top - 6) / shown.size; val size = minOf(17f, row * 0.64f)
        shown.forEachIndexed { i, d ->
            val y = top + row * i; val base = y + row / 2 + size * 0.34f; fill.color = rule; drawRect(18f, y - 0.4f, W - 18, y + 0.4f, fill)
            say(d.day, 18f, base, size, ink, i == 0); say(d.date, 18 + size * 2.5f, base, size * 0.9f, soft, max = W * 0.22f)
            say(d.sehri, b, base, size, ink, true, Paint.Align.RIGHT); say(d.iftar, c, base, size, ink, true, Paint.Align.RIGHT)
        }
    }

    fun ramadan(w: Int, h: Int, r: WidgetWords.Companion.Count): Bitmap = card(w, h) {
        val W = w.toFloat(); val H = h.toFloat(); val mid = W / 2; val size = minOf(62f, H * 0.36f); val star = Paint(Paint.ANTI_ALIAS_FLAG)
        drawRect(0f, 0f, W, H, Paint().apply { shader = LinearGradient(0f, 0f, W * 0.3f, H, own(0xFF101C38, 0xFF101C38, 0xFF0C4436, 0xFF0C4436, (if (sky) 0xFF14245E else 0xFF17352A).toInt()), own(0xFF02050D, 0xFF02050D, 0xFF03170F, 0xFF03170F, (if (sky) 0xFF070C26 else 0xFF07110C).toInt()), Shader.TileMode.CLAMP) })
        for (i in 0 until 40) { star.color = Color.argb(50 + i * 37 % 130, 255, 255, 255); drawCircle((i * 97.3f) % W, (i * 53.9f) % (H - 34), 0.35f + i % 4 * 0.16f, star) }
        say(r.top, mid, 28f, 16f, GOLD, true, Paint.Align.CENTER, W - 24)
        say(r.big, mid, H / 2 + size * 0.3f, size, Color.WHITE, true, Paint.Align.CENTER, W - 24)
        say(r.under, mid, H / 2 + size * 0.3f + 18, 14f, 0xFFD6D8EA.toInt(), align = Paint.Align.CENTER, max = W - 24)
        say(r.foot, mid, H - 13, 13f, 0xFFD6D8EA.toInt(), align = Paint.Align.CENTER, max = W - 20)
    }

    /** The moon as it is tonight. */
    fun moon(w: Int, h: Int, at: LocalDateTime, t: WidgetWords): Bitmap = card(w, h) {
        val W = w.toFloat(); val H = h.toFloat()
        drawRect(0f, 0f, W, H, Paint().apply { shader = LinearGradient(0f, 0f, W * 0.3f, H, 0xFF0A1428.toInt(), 0xFF04070F.toInt(), Shader.TileMode.CLAMP) })
        val star = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 46) { star.color = Color.argb(60 + i * 37 % 150, 255, 255, 255); drawCircle((i * 97.3f) % W, (i * 53.9f) % (H - 52), 0.35f + i % 4 * 0.16f, star) }
        val (gap, north, limb) = Crescent.face(at.atZone(s.zone).toInstant(), s.lat, s.lng)
        val size = minOf(W - 34, H - 64).coerceAtLeast(40f); val px = (size * 3).toInt().coerceIn(120, 480)
        drawBitmap(MoonRender.disc(MoonRender.moonTexture(context.resources), px, gap, north, limb), null, RectF((W - size) / 2, 12f, (W + size) / 2, 12 + size), Paint(Paint.FILTER_BITMAP_FLAG))
        say(t.date, W / 2, H - 31, 15.5f, Color.WHITE, true, Paint.Align.CENTER, W - 20)
        say(t.ramadan, W / 2, H - 13, 13f, GOLD, align = Paint.Align.CENTER, max = W - 20)
    }

    companion object {
        /** Under this height, in dp, there is room for the two times and nothing else. */
        const val TALL = 126
        /** With this much under the heading, the prayers stand in a list. */
        private const val LIST = 130
        private const val GOLD = 0xFFEBC873.toInt()
    }
}
