package com.anaskhan.jantri.ui

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Crescent
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

internal val headDate = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

/** What the first screen shows, worked out once a minute at most. */
internal class TodayView(
    val s: Settings, val now: ZonedDateTime, val hijri: String, val label: String, val left: String,
    val onOpen: (Mark, LocalDate) -> Unit, val onSky: () -> Unit, val onChange: (Settings) -> Unit,
    val animate: Boolean, val top: Dp,
)

/** The first screen: every time of the day on one picture, and how long to the next. */
@Composable
internal fun TodayHero(v: TodayView) {
    when (LocalSkin.current.design) {
        Design.AASMAN -> SkyToday(v)
        Design.BAGH -> GardenToday(v)
        Design.ZAMEEN -> EarthToday(v)
        Design.TASBIH -> BeadsToday(v)
    }
}

@Composable
private fun Head(v: TodayView, u: Float) {
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val big = LocalDensity.current.fontScale.coerceAtLeast(1f)
    Column(Modifier.fillMaxWidth().padding(top = v.top + 6.dp, start = 22.dp, end = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides skin.ink) { PlaceLine(v.s, v.onChange) }
                Note("${v.hijri}, ${v.now.format(headDate)}")
            }
            GlassButton(Icons.Outlined.Public, "The sun and moon now", onClick = v.onSky)
            GlassButton(Icons.Outlined.Contrast, if (LocalScene.current.dark) "Switch to light theme" else "Switch to dark theme", onClick = LocalFlip.current)
        }
        Spacer(Modifier.height((3 * u).dp))
        Text(v.label, style = type.titleLarge.copy(fontSize = (21 * u).sp).lifted(), color = skin.accent)
        // Ten hours and more need a second figure in front, so the row is set a little smaller.
        val size = (if (v.left.length > 7) 82f else if (skin.sky) 98f else 82f) * u / big
        Figures(v.left, figures(size), Modifier.offset(x = (-3).dp, y = (-5 * u).dp))
    }
}

// ---- Aasman ----

/** Where each time stands on the painted day, 412 wide. The colours of the picture belong to these places, whatever the season. */
private val skyLine = floatArrayOf(250f, 286f, 316f, 368f, 531f, 635f, 704f, 735f, 766f)
private const val DAY = 855f
private const val FIRST = 236f
private const val LAST = 806f
/** How far the picture has moved up once it is night, so that Isha stands first and the morning follows. */
private const val NIGHT = 515f

private class Line(val at: Moment, val date: LocalDate, val y: Float, val on: Float)

@Composable
private fun SkyToday(v: TodayView) {
    val s = v.s; val now = v.now; val today = now.toLocalDate(); val minute = now.hour * 60 + now.minute + now.second / 60f
    // Before sunrise the night on show is still yesterday's.
    val base = if (minute < remember(today, s) { PrayerComputer.compute(today, s).sunrise }) today.minusDays(1) else today
    val lines = remember(base, s) {
        Moments.of(base, s).mapIndexed { i, m -> Line(m, base, skyLine[i], m.minute.toFloat()) } +
            Moments.of(base.plusDays(1), s).mapIndexed { i, m -> Line(m, base.plusDays(1), skyLine[i] + DAY, m.minute + 1440f) }
    }
    val live = if (base == today) minute else minute + 1440
    val night = live >= lines[8].on
    // On opening, the sun or moon runs down the day to where it stands now.
    val start = if (night) lines[8].on - 40 else lines[3].on - 20
    val opened = remember { mutableStateOf(!v.animate) }
    val run = remember { Animatable(if (v.animate) 0f else 1f) }
    LaunchedEffect(Unit) { if (!opened.value) { run.animateTo(1f, tween(2200, easing = FastOutSlowInEasing)); opened.value = true } }
    val shown = start + (live - start) * run.value
    fun place(m: Float): Float {
        val all = lines; val i = all.indexOfFirst { it.on >= m }
        if (i <= 0) return all.first().y - 12
        val a = all[i - 1]; val b = all[i]
        return a.y + mid(a) + (m - a.on) / (b.on - a.on).coerceAtLeast(1f) * (b.y + mid(b) - a.y - mid(a))
    }
    val moved = NIGHT * smooth(if (night) 1f else 0f)
    val still = rememberInfiniteTransition(label = "sky")
    val breath = if (v.animate) still.animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Reverse), label = "breath") else remember { mutableStateOf(0.5f) }
    val page = page(); val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)

    BoxWithConstraints(Modifier.bleed().fillMaxWidth()) {
        val u = (maxWidth.value / 412f).coerceIn(0.84f, 1.2f)
        val first = v.top + (206 * u).dp * (0.6f + 0.4f * scale)
        val k = ((page.height - page.bar - 6.dp - first).value / (LAST - FIRST)).coerceIn(0.90f * u * scale, 1.5f * u * scale)
        fun y(at: Float): Dp = first + ((at - moved - FIRST) * k).dp
        val end = if (night) DAY + LAST - NIGHT else LAST
        val tall = maxOf(first + ((end - FIRST) * k).dp + 10.dp + page.bar, page.height)
        val moon = moonNow(s, now)
        Box(Modifier.fillMaxWidth().height(tall)) {
            SkyStrip(first, k, moved, breath)
            Lights(Modifier.matchParentSize(), { y(place(shown)).toPx() }, shown, lines, night, moon, breath, u)
            Head(v, u)
            lines.forEach { line ->
                val at = y(line.y)
                if (at > first - 8.dp && line.y <= if (night) DAY + LAST else LAST) SkyRow(line, s, at, u, scale, v)
            }
        }
    }
}

/** Three things share a line here, so letters grow with the phone's setting only as far as all three still fit. */
internal fun androidx.compose.ui.text.TextStyle.fit(scale: Float) = copy(fontSize = fontSize * (scale.coerceAtMost(1.18f) / scale), lineHeight = lineHeight * (scale.coerceAtMost(1.18f) / scale))

/** The sun's own height among the letters: a little under the line of a time when that time comes. */
private fun mid(l: Line) = when (l.at.mark) { Mark.SUNRISE -> 13f; Mark.DHUHR -> 13f; Mark.ASR -> 13f; Mark.MAGHRIB -> 14f; Mark.SEHRI -> 13f; else -> 0f }
internal fun smooth(t: Float): Float { val x = t.coerceIn(0f, 1f); return x * x * (3 - 2 * x) }

@Composable
private fun androidx.compose.foundation.layout.BoxScope.SkyStrip(first: Dp, k: Float, moved: Float, breath: State<Float>) {
    val res = LocalContext.current.resources
    val strip = remember { decode(res, R.drawable.aasman_day) } ?: return
    Canvas(Modifier.matchParentSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val pic = strip.width / 412f; val unit = k * density
        val from = first.toPx() - (FIRST * unit) - moved * unit
        drawImage(
            strip, dstOffset = IntOffset(0, from.roundToInt()), dstSize = IntSize(size.width.roundToInt(), (strip.height / pic * unit).roundToInt()), filterQuality = FilterQuality.Medium,
        )
        val a = (first.toPx() - 34.dp.toPx()) / size.height; val b = (first.toPx() + 6.dp.toPx()) / size.height
        drawRect(Brush.verticalGradient(0f to Color.Transparent, a to Color.Transparent, b to Color.Black, 0.965f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
    }
}

/** The sun by day and the moon by night, with their light on the sky around them. */
@Composable
private fun Lights(modifier: Modifier, y: DrawScope.() -> Float, m: Float, lines: List<Line>, night: Boolean, moon: ImageBitmap?, breath: State<Float>, u: Float) {
    val rise = if (night) lines[12].on else lines[3].on; val set = lines[6].on
    val low = if (night) 0f else maxOf(1 - smooth((m - rise) / 70), smooth((m - (set - 65)) / 60))
    val up = if (night) 0f else smooth((m - rise + 14) / 16) * (1 - smooth((m - set + 1) / 5))
    val glow = if (night) 0f else smooth((m - rise + 34) / 40) * (1 - smooth((m - set - 2) / 58))
    val after = if (night) 1f - smooth((m - rise + 58) / 40) else smooth((m - set - 22) / 26)
    Canvas(modifier) {
        val c = Offset(size.width * 0.687f, y()); val b = breath.value
        if (glow > 0f) {
            val r = 230.dp.toPx() * u * (0.98f + 0.04f * b)
            drawCircle(
                Brush.radialGradient(
                    0f to Color(0xFFFFF0C8).copy(alpha = 0.95f * glow), 0.09f to Color(0xFFFFE2A0).copy(alpha = 0.69f * glow), 0.22f to Color(0xFFFFD58A).copy(alpha = 0.40f * glow),
                    0.46f to Color(0xFFFFCB80).copy(alpha = 0.15f * glow), 1f to Color.Transparent, center = c, radius = r,
                ), r, c, blendMode = BlendMode.Screen,
            )
        }
        if (up > 0f) {
            val rim = lerp(Color(0xFFFFF3CF), Color(0xFFFFD68A), low); val r = 17.dp.toPx() * u
            drawCircle(Brush.radialGradient(0f to rim.copy(alpha = up), 0.68f to rim.copy(alpha = 0.75f * up), 1f to Color.Transparent, center = c, radius = r * 1.75f), r * 1.75f, c)
            drawCircle(Brush.radialGradient(0f to Color.White.copy(alpha = up), (0.40f - 0.32f * low) to Color.White.copy(alpha = up), 0.80f to rim.copy(alpha = up), 1f to rim.copy(alpha = up), center = c, radius = r), r, c)
        }
        if (after > 0f && moon != null) {
            val r = 20.dp.toPx() * u; val far = 118.dp.toPx() * u * (0.97f + 0.06f * b); val d = Offset(size.width * 0.55f, c.y)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF1D8).copy(alpha = 0.40f * after), Color(0xFFFFF1D8).copy(alpha = 0.09f * after), Color.Transparent), d, far), far, d, blendMode = BlendMode.Screen)
            drawImage(moon, dstOffset = IntOffset((d.x - r).roundToInt(), (d.y - r).roundToInt()), dstSize = IntSize((2 * r).roundToInt(), (2 * r).roundToInt()), alpha = after, blendMode = BlendMode.Screen)
        }
    }
}

/** The moon's real face at this hour. */
@Composable
internal fun moonNow(s: Settings, now: ZonedDateTime, size: Int = 160): ImageBitmap? {
    val res = LocalContext.current.resources; val hour = now.toEpochSecond() / 3600
    val moon by produceState<ImageBitmap?>(null, hour, s.lat, s.lng) {
        value = withContext(Dispatchers.Default) {
            val (gap, north, limb) = Crescent.face(now.toInstant(), s.lat, s.lng)
            MoonRender.disc(MoonRender.moonTexture(res), size, gap, north, limb).asImageBitmap()
        }
    }
    return moon
}

@Composable
private fun SkyRow(line: Line, s: Settings, at: Dp, u: Float, scale: Float, v: TodayView) {
    val m = line.at; val mark = m.mark; val meal = mark.meal || mark == Mark.MAGHRIB; val rings = Moments.rings(mark, s)
    val style = MaterialTheme.typography.bodyLarge.copy(fontSize = ((if (meal) 19.5f else 16.8f) * u).sp, fontWeight = if (meal) FontWeight.Bold else FontWeight.Medium, lineHeight = 24.sp).fit(scale).lifted()
    val tall = 28.dp * scale; val ink = LocalSkin.current.ink; val tag = m.makruh?.let { "Makruh ${Moments.span(it, s)}" }
    val under = mark == Mark.SUNRISE
    Box(Modifier.fillMaxWidth().offset(y = at - tall / 2).padding(horizontal = 22.dp)) {
        Row(
            Modifier.fillMaxWidth().height(tall).clickable(role = Role.Button, onClickLabel = "Open ${mark.label}") { v.onOpen(mark, line.date) }
                .drawBehind { if (mark != Mark.FAJR && mark != Mark.IFTAR && mark != Mark.TAHAJJUD) drawLine(Color.White.copy(alpha = 0.32f), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.widthIn(min = (110 * u).dp), verticalAlignment = Alignment.CenterVertically) {
                Text(mark.label, style = style, color = ink, maxLines = 1, softWrap = false)
                if (rings != null) Bell(rings, mark.label, Modifier.size(width = 36.dp, height = tall)) { v.onChange(Moments.ring(mark, !rings, s)) }
            }
            if (tag != null && !under) MakruhTag(tag, size = 11.8f * u / scale)
            Spacer(Modifier.weight(1f))
            Text(PrayerComputer.fmt(m.minute, s.use24Hour), style = style, color = ink, maxLines = 1, softWrap = false)
        }
        if (tag != null && under) MakruhTag(tag, Modifier.padding(start = (110 * u).dp, top = tall + 4.dp), size = 11.8f * u / scale)
    }
}

// ---- Bagh ----

/** The bed of six flowers from one Tahajjud to the next: five pictures from each time to the one after. */
private val bed = intArrayOf(
    R.drawable.bagh_00, R.drawable.bagh_01, R.drawable.bagh_02, R.drawable.bagh_03, R.drawable.bagh_04, R.drawable.bagh_05, R.drawable.bagh_06, R.drawable.bagh_07,
    R.drawable.bagh_08, R.drawable.bagh_09, R.drawable.bagh_10, R.drawable.bagh_11, R.drawable.bagh_12, R.drawable.bagh_13, R.drawable.bagh_14, R.drawable.bagh_15,
    R.drawable.bagh_16, R.drawable.bagh_17, R.drawable.bagh_18, R.drawable.bagh_19, R.drawable.bagh_20, R.drawable.bagh_21, R.drawable.bagh_22, R.drawable.bagh_23,
    R.drawable.bagh_24, R.drawable.bagh_25, R.drawable.bagh_26, R.drawable.bagh_27, R.drawable.bagh_28, R.drawable.bagh_29, R.drawable.bagh_30,
)

/** How far through [bed] the day is. A flower loosens in the last minutes before its time and stands open a little after. */
internal fun bloom(minute: Float, all: List<Moment>): Float {
    fun at(m: Mark) = all.first { it.mark == m }.minute.toFloat()
    val times = listOf(at(Mark.TAHAJJUD), at(Mark.FAJR), at(Mark.DHUHR), at(Mark.ASR), at(Mark.MAGHRIB), at(Mark.ISHA))
    if (minute < times[0]) return 25f
    return times.drop(1).sumOf { smooth((minute - it + 12) / 14).toDouble() }.toFloat() * 5
}

internal fun decode(res: Resources, id: Int): ImageBitmap? = BitmapFactory.decodeResource(res, id, BitmapFactory.Options().apply { inScaled = false })?.asImageBitmap()

/** Two neighbouring pictures of the bed, the second laid over the first as far as it has come. */
@Composable
private fun Bed(at: Float, modifier: Modifier) {
    val res = LocalContext.current.resources; val i = at.toInt().coerceIn(0, bed.size - 1); val j = (i + 1).coerceAtMost(bed.size - 1)
    val kept = remember { object : LinkedHashMap<Int, ImageBitmap>(8, 0.75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<Int, ImageBitmap>) = size > 3 } }
    fun ready(n: Int) = synchronized(kept) { kept[n] }
    fun load(n: Int): ImageBitmap? = ready(n) ?: decode(res, bed[n])?.also { synchronized(kept) { kept[n] = it } }
    // The first picture is there at once; the rest are read ahead, away from the screen's own thread.
    var pair by remember { mutableStateOf(Triple(i, load(i), null as ImageBitmap?)) }
    LaunchedEffect(i) { pair = withContext(Dispatchers.IO) { Triple(i, load(i), if (j == i) null else load(j)) }; withContext(Dispatchers.IO) { load((j + 1).coerceAtMost(bed.size - 1)) } }
    Canvas(modifier) {
        val (n, a, b) = pair
        fun paint(p: ImageBitmap, alpha: Float) {
            // As wide as the page; on a wide screen the foot of the picture is cut.
            val high = (size.height * p.width / size.width).coerceAtMost(p.height.toFloat())
            drawImage(p, srcSize = IntSize(p.width, high.roundToInt()), dstSize = IntSize(size.width.roundToInt(), (high * size.width / p.width).roundToInt()), alpha = alpha, filterQuality = FilterQuality.Medium)
        }
        a?.let { paint(it, 1f) }
        if (b != null) paint(b, (at - n).coerceIn(0f, 1f))
    }
}

@Composable
private fun GardenToday(v: TodayView) {
    val s = v.s; val now = v.now; val today = now.toLocalDate(); val minute = now.hour * 60 + now.minute + now.second / 60f
    val all = remember(today, s) { Moments.of(today, s) }
    val here = bloom(minute, all)
    val run = remember { Animatable(if (v.animate) 0f else 1f) }
    LaunchedEffect(Unit) { run.animateTo(1f, tween(2600, delayMillis = 250, easing = FastOutSlowInEasing)) }
    val shown = here - (here - (here - 5).coerceAtLeast(0f)) * (1 - run.value)
    val sway = if (v.animate) rememberInfiniteTransition(label = "garden").animateFloat(0f, 1f, infiniteRepeatable(tween(5200), RepeatMode.Reverse), label = "sway") else remember { mutableStateOf(0f) }
    // Fajr ends at sunrise, and nothing is open again until Dhuhr.
    val open = (all.lastOrNull { (it.mark.prayer != null || it.mark == Mark.SUNRISE) && it.minute <= minute }?.mark ?: Mark.ISHA).takeIf { it != Mark.SUNRISE }
    val page = page(); val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)

    BoxWithConstraints(Modifier.bleed().fillMaxWidth()) {
        val u = (maxWidth.value / 412f).coerceIn(0.84f, 1.2f); val wide = maxWidth
        val picture = minOf(wide * (1160f / 824f), page.height * 0.74f)
        val rows = minOf(wide * (432f / 412f), page.height * 0.52f) + v.top
        val row = maxOf(((page.height - page.bar - 10.dp - rows) / 9), 36.dp * u * (0.35f + 0.65f * scale)).coerceAtMost(46.dp * scale)
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(picture + v.top).graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                val g = 1.006f + 0.010f * sway.value; scaleX = g; scaleY = g; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
            }) {
                Bed(shown, Modifier.fillMaxWidth().height(picture + v.top))
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color(0xB306100A), 0.34f to Color.Transparent, 0.70f to Color.Transparent, 0.86f to Color(0xD9060D09), 1f to Color(0xFF050B08))))
            }
            Box(Modifier.matchParentSize().padding(top = picture + v.top - 1.dp).background(Color(0xFF050B08)))
            Head(v, u)
            Column(Modifier.fillMaxWidth().padding(top = rows, start = 14.dp, end = 18.dp, bottom = 10.dp + page.bar)) {
                all.forEach { m -> GardenRow(m, m.mark == open, s, row, u, v, today) }
            }
        }
    }
}

@Composable
private fun GardenRow(m: Moment, open: Boolean, s: Settings, tall: Dp, u: Float, v: TodayView, date: LocalDate) {
    val skin = LocalSkin.current; val mark = m.mark; val rings = Moments.rings(mark, s); val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val ink = if (mark.meal) skin.gold else skin.ink
    val style = MaterialTheme.typography.bodyLarge.copy(fontSize = ((if (mark.meal) 19.5f else 17.8f) * u).sp, fontWeight = if (mark.meal || mark == Mark.MAGHRIB) FontWeight.Bold else FontWeight.SemiBold, lineHeight = 24.sp).fit(scale).lifted()
    Row(Modifier.fillMaxWidth().height(tall).clickable(role = Role.Button, onClickLabel = "Open ${mark.label}") { v.onOpen(mark, date) }, verticalAlignment = Alignment.CenterVertically) {
        if (rings == null) Spacer(Modifier.width(38.dp)) else Bell(rings, mark.label, Modifier.width(38.dp).fillMaxHeight()) { v.onChange(Moments.ring(mark, !rings, s)) }
        Text(mark.label, Modifier.padding(start = 6.dp), style = style, color = ink, maxLines = 1, softWrap = false)
        if (open) Text(
            "Open now", Modifier.padding(start = 10.dp).background(Color(0xFFFF8DB4), RoundedCornerShape(11.dp)).padding(horizontal = 9.dp, vertical = 1.dp), maxLines = 1, softWrap = false,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = (12.5f * u / scale).sp, fontWeight = FontWeight.Bold), color = Color(0xFF2A0418),
        )
        Spacer(Modifier.weight(1f))
        // Once Dhuhr or Maghrib is in, the makruh time before it is over.
        m.makruh?.takeIf { !open }?.let { MakruhTag("Makruh ${Moments.span(it, s)}", Modifier.padding(end = 8.dp), size = 12f * u / scale) }
        Text(PrayerComputer.fmt(m.minute, s.use24Hour), style = style, color = ink, maxLines = 1, softWrap = false)
    }
}
