package com.anaskhan.jantri.ui

import kotlinx.coroutines.launch
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.core.AvoidTime
import com.anaskhan.jantri.core.Overhead
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.SunLine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/** Cities people know, to say where a prayer is at this moment. */
private val known = listOf(
    MapPlace("Tokyo", 35.68, 139.69), MapPlace("Seoul", 37.57, 126.98), MapPlace("Manila", 14.60, 120.98), MapPlace("Shanghai", 31.23, 121.47), MapPlace("Makassar", -5.15, 119.43),
    MapPlace("Hong Kong", 22.32, 114.17), MapPlace("Brunei", 4.94, 114.95), MapPlace("Surabaya", -7.26, 112.75), MapPlace("Jakarta", -6.21, 106.85), MapPlace("Hanoi", 21.03, 105.85),
    MapPlace("Kuala Lumpur", 3.14, 101.69), MapPlace("Bangkok", 13.76, 100.50), MapPlace("Yangon", 16.87, 96.20), MapPlace("Imphal", 24.82, 93.94), MapPlace("Guwahati", 26.14, 91.74), MapPlace("Dhaka", 23.81, 90.41),
    MapPlace("Kolkata", 22.57, 88.36), MapPlace("Kathmandu", 27.72, 85.32), MapPlace("Patna", 25.59, 85.14), MapPlace("Varanasi", 25.32, 82.97), MapPlace("Lucknow", 26.85, 80.95), MapPlace("Chennai", 13.08, 80.27), MapPlace("Colombo", 6.93, 79.86),
    MapPlace("Nagpur", 21.15, 79.09), MapPlace("Hyderabad", 17.39, 78.49), MapPlace("Delhi", 28.61, 77.21), MapPlace("Bhopal", 23.26, 77.41), MapPlace("Srinagar", 34.08, 74.80), MapPlace("Lahore", 31.55, 74.34), MapPlace("Mumbai", 19.08, 72.88), MapPlace("Kabul", 34.56, 69.21),
    MapPlace("Tashkent", 41.30, 69.24), MapPlace("Karachi", 24.86, 67.01), MapPlace("Muscat", 23.59, 58.41), MapPlace("Dubai", 25.20, 55.27), MapPlace("Tehran", 35.69, 51.39), MapPlace("Riyadh", 24.71, 46.68), MapPlace("Baghdad", 33.31, 44.37), MapPlace("Makkah", 21.42, 39.83),
    MapPlace("Moscow", 55.76, 37.62), MapPlace("Nairobi", -1.29, 36.82), MapPlace("Cairo", 30.04, 31.24), MapPlace("Istanbul", 41.01, 28.98), MapPlace("Cape Town", -33.92, 18.42), MapPlace("Berlin", 52.52, 13.41), MapPlace("Tunis", 36.81, 10.18), MapPlace("Lagos", 6.52, 3.38),
    MapPlace("Paris", 48.86, 2.35), MapPlace("London", 51.51, -0.13), MapPlace("Casablanca", 33.57, -7.59), MapPlace("Dakar", 14.72, -17.47), MapPlace("São Paulo", -23.55, -46.63), MapPlace("New York", 40.71, -74.01), MapPlace("Toronto", 43.65, -79.38),
    MapPlace("Chicago", 41.88, -87.63), MapPlace("Mexico City", 19.43, -99.13), MapPlace("Denver", 39.74, -104.99), MapPlace("Los Angeles", 34.05, -118.24), MapPlace("Sydney", -33.87, 151.21), MapPlace("Perth", -31.95, 115.86),
)

/** The colour of a time's line: light on the dark Earth, ink on the pale one. */
private fun colour(m: Mark, dark: Boolean) = if (dark) when (m) {
    Mark.MAGHRIB, Mark.IFTAR -> Color(0xFFFFB45E); Mark.ISHA -> Color(0xFF7FE9EE); Mark.ASR -> Color(0xFFFFDD8E); Mark.DHUHR -> Color(0xFFFFF0C4)
    Mark.FAJR, Mark.SEHRI -> Color(0xFFA9C8FF); Mark.SUNRISE -> Color(0xFFFFD9A0); Mark.TAHAJJUD -> Color(0xFFB4C4F4)
} else when (m) {
    Mark.MAGHRIB, Mark.IFTAR -> Color(0xFFA83A0A); Mark.ISHA -> Color(0xFF0B5F6E); Mark.ASR -> Color(0xFF8A4B00); Mark.DHUHR -> Color(0xFF775200)
    Mark.FAJR, Mark.SEHRI -> Color(0xFF2347A0); Mark.SUNRISE -> Color(0xFFA63E1C); Mark.TAHAJJUD -> Color(0xFF3F4A93)
}
internal fun lineOf(m: Mark) = when (m) {
    Mark.FAJR, Mark.SEHRI -> SunLine.Kind.FAJR; Mark.SUNRISE -> SunLine.Kind.SUNRISE; Mark.DHUHR -> SunLine.Kind.NOON; Mark.ASR -> SunLine.Kind.ASR
    Mark.MAGHRIB, Mark.IFTAR -> SunLine.Kind.SUNSET; Mark.ISHA -> SunLine.Kind.ISHA; Mark.TAHAJJUD -> null
}
private fun mark(k: SunLine.Kind) = when (k) {
    SunLine.Kind.FAJR -> Mark.FAJR; SunLine.Kind.SUNRISE -> Mark.SUNRISE; SunLine.Kind.NOON -> Mark.DHUHR; SunLine.Kind.ASR -> Mark.ASR; SunLine.Kind.SUNSET -> Mark.MAGHRIB; SunLine.Kind.ISHA -> Mark.ISHA
}
private fun there(k: SunLine.Kind) = when (k) {
    SunLine.Kind.FAJR -> "Fajr begins there now"; SunLine.Kind.SUNRISE -> "sun is rising now"; SunLine.Kind.NOON -> "Dhuhr begins there now"
    SunLine.Kind.ASR -> "Asr begins there now"; SunLine.Kind.SUNSET -> "sun is setting now"; SunLine.Kind.ISHA -> "Isha begins there now"
}

/** Which bead, line or cell is next: the first time after now, as the counter names it. */
internal fun nextMark(label: String): Mark = when {
    "Tahajjud" in label -> Mark.TAHAJJUD; "Sehri" in label -> Mark.SEHRI; "Fajr" in label -> Mark.FAJR; "Dhuhr" in label -> Mark.DHUHR
    "Asr" in label -> Mark.ASR; "Maghrib" in label -> Mark.MAGHRIB; "Iftar" in label -> Mark.IFTAR; else -> Mark.ISHA
}
/** Under an hour the counter needs no nought in front. */
internal fun short(left: String) = left.removePrefix("0:").let { if (it.length == 5 && it[0] == '0') it.drop(1) else it }

/** The four long months, as calendars shorten them. */
private fun brief(moon: String) = listOf("Rabi al-Awwal" to "Rabi I", "Rabi al-Thani" to "Rabi II", "Jumada al-Awwal" to "Jumada I", "Jumada al-Thani" to "Jumada II").fold(moon) { s, (long, few) -> s.replace(long, few) }

/** Opens the qibla compass; set once at the top of the app. */
val LocalQibla = androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }

/** The best place to break [name] in two: where the longer half is as short as it can be. Null for a name of one word. */
internal fun halves(name: String, wide: (String) -> Int): Pair<String, String>? =
    name.indices.filter { name[it] == ' ' || name[it] == '-' }.map { i -> name.substring(0, if (name[i] == '-') i + 1 else i) to name.substring(i + 1) }.minByOrNull { (a, b) -> maxOf(wide(a), wide(b)) }

/**
 * The place and the day by both calendars. Neither is ever cut: the date gives way first, to two short lines, and where
 * the place still has no room beside it the date goes under the place.
 */
@Composable
private fun PlaceAndDay(v: TodayView, modifier: Modifier) {
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f); val soft = LocalSkin.current.soft; val measurer = rememberTextMeasurer()
    val name = MaterialTheme.typography.bodyMedium.lifted(); val day = name.copy(fontSize = name.fontSize * (scale.coerceAtMost(1.1f) / scale)); val low = day.copy(fontSize = day.fontSize * 0.88f, lineHeight = day.fontSize * 1.16f)
    val town = townLine(v.s); val west = v.now.format(headDate); val bare = west.substringAfter(' '); val moon = v.hijri.substringBeforeLast(' '); val few = brief(moon)
    BoxWithConstraints(modifier, contentAlignment = Alignment.CenterStart) {
        fun wide(s: String, st: TextStyle) = measurer.measure(s, st, softWrap = false, maxLines = 1).size.width
        val room = constraints.maxWidth - with(LocalDensity.current) { 22.dp.roundToPx() }; val beside = room - wide(town, name) - with(LocalDensity.current) { 12.dp.roundToPx() }
        val line = listOf("$west, $moon", "$bare, $moon").firstOrNull { wide(it, day) <= beside }
        val pair = listOf(west to moon, west to few, bare to few).firstOrNull { (a, b) -> maxOf(wide(a, low), wide(b, low)) <= beside }
        @Composable fun word(s: String, st: TextStyle, m: Modifier = Modifier) = Text(s, m, style = st, color = soft, maxLines = 1, softWrap = false)
        if (line != null || pair != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            PlaceLine(v.s, v.onChange, plain = true); Spacer(Modifier.weight(1f))
            if (line != null) word(line, day) else Column(Modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.End) { word(pair!!.first, low); word(pair.second, low) }
        } else PlaceLine(v.s, v.onChange, plain = true, broken = room < 0.6f * wide(town, name)) {
            Fit { word(listOf("$west, $moon", "$west, $few", "$bare, $few").firstOrNull { wide(it, low) <= room } ?: "$bare, $few", low) }
        }
    }
}
/** The first line of Today, the same in every design: the place, the day by both calendars, and the switch. */
@Composable
internal fun DayLine(v: TodayView, modifier: Modifier = Modifier) = TopLine(modifier) {
    PlaceAndDay(v, Modifier.weight(1f).padding(end = 4.dp))
    LocalQibla.current?.let { open ->
        androidx.compose.material3.IconButton(onClick = open, modifier = Modifier.size(44.dp, 48.dp)) {
            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.Explore, "Qibla", Modifier.size(24.dp), tint = LocalSkin.current.ink)
        }
    }
}

/** What lies behind the Earth: the dark, or a morning sky seen from very high up. */
internal fun space(skin: Skin): Brush = if (skin.dark) Brush.verticalGradient(listOf(Color.Black, Color.Black)) else Brush.verticalGradient(0f to Color(0xFFCBDDF4), 0.30f to Color(0xFFDDE8F6), 0.7f to Color(0xFFEDF2F8), 1f to skin.base)

/** The makruh time that is on now or comes next. */
internal fun makruhNext(all: List<Moment>, minute: Int): AvoidTime = all.mapNotNull { it.makruh }.sortedBy { it.from }.let { z -> z.firstOrNull { it.to > minute } ?: z.first() }

private val stars = java.util.Random(4).let { r -> List(170) { Triple(r.nextFloat(), r.nextFloat(), (0.10f / (1 - r.nextFloat() * 0.97f)).coerceAtMost(1f)) } }

/** What is written on the Earth at one moment. */
/** White words on land and sea stand on a dark mist in both themes. */
private val onGround = androidx.compose.ui.graphics.Shadow(Color(0xE6050C1E), Offset(0f, 1f), 11f)

private class Pill(val text: AnnotatedString, val colour: Color, val box: Rect)

@Composable
internal fun EarthToday(v: TodayView) {
    val s = v.s; val now = v.now; val today = now.toLocalDate(); val minute = now.hour * 60 + now.minute
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val density = LocalDensity.current; val scale = density.fontScale.coerceAtLeast(1f)
    val all = remember(today, s) { Moments.of(today, s) }; val next = nextMark(v.label); val page = page(); val res = LocalContext.current.resources
    val tick = now.toEpochSecond() / 60; val lines = remember(tick / 10, today, s) { SunLine.around(now.toInstant(), s) }

    BoxWithConstraints(Modifier.bleed().fillMaxWidth()) {
        val u = (maxWidth.value / 412f).coerceIn(0.84f, 1.2f); val wide = maxWidth; val big = (scale.coerceAtMost(1.18f))
        val head = v.top + (178 * u).dp * (0.7f + 0.3f * big); val panel = 150.dp * big; val tall = maxOf(page.height, head + 170.dp + panel + page.bar); val foot = tall - page.bar + 4.dp - panel
        val w = with(density) { wide.roundToPx() }.coerceAtMost(1080); val px = w / wide.value
        // The ball begins under the counter, and the user's place stands in the open part above the panel.
        val r = 345f * u * px; val h = (tall.value * px).roundToInt(); val cy = head.value * px + r
        val eye = remember(w, h, s.lat, s.lng) { EarthEye.over(s.lat, s.lng, ((head.value + (foot - head).value * 0.62f) * px).toDouble(), r.toDouble(), (wide.value / 2 + 9 * u) * px.toDouble(), cy.toDouble()) }
        val art by produceState<EarthArt?>(null, eye) { value = EarthArt.of(res, w, h, eye) }
        var picture by remember { mutableStateOf<ImageBitmap?>(null) }
        val run = remember { Animatable(if (v.animate) 0f else 1f) }; val seen = remember { Animatable(if (v.animate) 0f else 1f) }
        // On opening the day runs up to this minute, and the lines come over the Earth with it.
        val from = 130f
        fun at(k: Float, minute: Long = tick): Instant = Instant.ofEpochSecond((minute * 60 - (from * 60 * (1 - k)).toLong()))
        val latest by rememberUpdatedState(Triple(lines, next, tick))
        /** How far a finger has turned the Earth, in degrees. At nought it stands over you. */
        val spin = remember { Animatable(0f) }; val scope = rememberCoroutineScope(); val play = LocalPlay.current
        fun turned(by: Float) = if (by == 0f) eye else EarthEye(eye.lat, (eye.lng + by + 540).mod(360.0) - 180, eye.r, eye.cx, eye.cy)
        LaunchedEffect(Unit) { var at = 0; snapshotFlow { (spin.value / 9).roundToInt() }.collect { if (it != at) { at = it; play.hit(Sfx.EARTH, (abs(spin.velocity) / 260f).coerceIn(0.30f, 0.9f)) } } }
        // The rumble follows how fast the Earth goes round, frame by frame, and dies away after it.
        LaunchedEffect(Unit) {
            while (true) {
                var was = snapshotFlow { spin.value }.first { it != 0f }; var at = withFrameNanos { it }; var still = 0; var pace = 0f
                while (true) { val now = withFrameNanos { it }; val by = spin.value; val dt = (now - at) / 1e9f; if (dt < 0.004f) continue; 
                    // A finger does not move the ground in every frame, so the speed is taken over a few of them.
                    pace += (abs(by - was).let { if (it > 180) 360 - it else it } / dt - pace) * (1 - exp(-dt / 0.07f)); val on = play.turn(if (pace < 0.6f) 0f else pace); was = by; at = now
                    if (on) still = 0 else if (++still > 30) break
                }
            }
        }
        androidx.compose.runtime.DisposableEffect(Unit) { onDispose { play.turn(-1f) } }
        LaunchedEffect(art != null) { if (art != null && v.animate) { run.animateTo(1f, tween(2600, easing = FastOutSlowInEasing)) } }
        LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); EarthArt.Maps.drop(60_000) } }
        androidx.compose.runtime.DisposableEffect(Unit) { onDispose { EarthArt.Maps.drop() } }
        LaunchedEffect(picture != null) { if (picture != null && v.animate) seen.animateTo(1f, tween(700)) }
        LaunchedEffect(art, all, skin.dark) {
            val a = art ?: return@LaunchedEffect
            // A slow phone is given fewer dots to draw while the Earth is turning.
            var coarse = 2; var part = 2; var small: EarthArt? = null
            snapshotFlow { Triple(run.value, latest.third, latest.second) to spin.value }.distinctUntilChanged().conflate().collect { (what, by) ->
                val (k, minuteNow, n) = what
                // The minute has to come from the flow: this block lives on while the page around it is drawn anew.
                val t = at(k, minuteNow); val sun = Overhead.at(t); val coming = lineOf(n) ?: SunLine.Kind.FAJR
                val glows = latest.first.map { Glow(it, if (it.kind == coming) 1.0 else when (it.kind) { SunLine.Kind.ISHA -> 0.8; SunLine.Kind.NOON -> 0.25; else -> 0.5 }) }
                val dark = ((-4 - sun.height(s.lat, s.lng)) / 14).coerceIn(0.0, 1.0)
                val began = System.nanoTime()
                if (by != 0f) {
                    // Turning, the ground itself is laid again each time, at a half or a third of the dots.
                    val maps = EarthArt.Maps.of(res); val g = small ?: EarthArt.blank(w / part, h / part, eye.scaled(1.0 / part)).also { small = it }
                    g.turn(maps, turned(by).scaled(1.0 / part)); picture = g.lit(sun, glows, bandsOf(all, latest.first, coming, s, today), 1.12 + 0.55 * dark, 1, !skin.dark).asImageBitmap()
                    if (part == 2 && System.nanoTime() - began > 45_000_000L) { part = 3; small = null }
                    return@collect
                }
                small = null
                picture = a.lit(sun, glows, bandsOf(all, latest.first, coming, s, today), 1.12 + 0.55 * dark, if (k < 1f) coarse else 1, !skin.dark).asImageBitmap()
                if (k < 1f && System.nanoTime() - began > 40_000_000L) coarse = 3
            }
        }
        val sun = remember(tick, run.value) { Overhead.at(at(run.value)) }
        val measurer = rememberTextMeasurer()
        val view = turned(spin.value); val here = view.spot(s.lat, s.lng); val shown = here[2] > 0.12; val you = Offset((here[0] / px).toFloat(), (here[1] / px).toFloat())
        val tag = type.titleMedium.copy(fontSize = (16 * u * big / scale).sp, lineHeight = (20 * u * big / scale).sp)

        Box(Modifier.fillMaxWidth().height(tall).background(space(skin))) {
            Canvas(
                Modifier.matchParentSize().clickable(role = Role.Button, onClickLabel = "Open the sun and moon now", interactionSource = null, indication = null, onClick = v.onSky)
                    .semantics { contentDescription = "The Earth from space. The line of ${mark(lineOf(next) ?: SunLine.Kind.FAJR).label} is moving west towards you." },
            ) {
                picture?.let { drawImage(it, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), alpha = seen.value, filterQuality = FilterQuality.Medium) }
                // Stars only at night, and none behind the words or the counter.
                if (skin.dark) stars.forEach { (x, y, a) ->
                    val p = Offset(x * size.width, y * (head + 150.dp).toPx()); val c = Offset((eye.cx / px).toFloat().dp.toPx(), (eye.cy / px).toFloat().dp.toPx())
                    if (p.y > (v.top - 4.dp).toPx() && (p.y < (v.top + 78.dp * u * big).toPx() || p.y < (head + 6.dp).toPx() && p.x < size.width * (if (short(v.left).length <= 5) 0.66f else 1f))) return@forEach
                    if ((p - c).getDistance() > (r / px + 5).dp.toPx()) drawCircle(Color.White.copy(alpha = a), (0.45f + 0.75f * a).dp.toPx(), p)
                }
                drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.6f to skin.base.copy(alpha = 0.80f), 1f to skin.base, startY = size.height - 210.dp.toPx(), endY = size.height))
                // You, and the lines' names.
                val me = Offset(you.x.dp.toPx(), you.y.dp.toPx())
                // While the Earth is turned by hand the names stand back: the lines run close together near its edge.
                val k = seen.value * (1 - abs(spin.value) / 7).coerceIn(0f, 1f); val edge = ((size.width - me.x) / 20.dp.toPx() - 1).coerceIn(0f, 1f) * (me.x / 20.dp.toPx() - 1).coerceIn(0f, 1f) * seen.value
                if (shown) { drawCircle((if (skin.dark) Color.White else skin.ink).copy(alpha = 0.26f * edge), 12.dp.toPx() * u, me); if (!skin.dark) drawCircle(skin.ink.copy(alpha = edge), 9.dp.toPx() * u, me); drawCircle(Color.White.copy(alpha = edge), (if (skin.dark) 7 else 6).dp.toPx() * u, me) }
                val name = measurer.measure("You", tag.copy(fontSize = tag.fontSize * 0.84f, color = Color.White.copy(alpha = edge), shadow = onGround)); // By day the ground is bright and striped, so words on it get a soft shade of their own.
                fun shade(x: Float, y: Float, w: Int, h: Int, a: Float) { if (!skin.dark) drawRoundRect(Color(0xFF0B1E33).copy(alpha = 0.42f * a), Offset(x - 7.dp.toPx(), y - 1.dp.toPx()), Size(w + 14.dp.toPx(), h + 2.dp.toPx()), CornerRadius(9.dp.toPx())) }
                if (shown) { val x = me.x - name.size.width / 2; val y = me.y + 15.dp.toPx() * u; shade(x, y, name.size.width, name.size.height, edge); drawText(name, topLeft = Offset(x, y)) }
                val taken = if (!shown) mutableListOf() else mutableListOf(Rect(me, 26.dp.toPx()), Rect(me.x - name.size.width / 2, me.y, me.x + name.size.width / 2, me.y + 40.dp.toPx() * u))
                val zone = Rect(12.dp.toPx(), (head + 26.dp).toPx(), size.width - 12.dp.toPx(), foot.toPx() - 14.dp.toPx())
                fun along(l: SunLine): List<Offset> = (-44..44).mapNotNull { d ->
                    val lat = view.lat + d; if (abs(lat) > 80) return@mapNotNull null
                    l.lng(lat, sun)?.let { view.spot(lat, it) }?.takeIf { it[2] > 0.10 }?.let { Offset((it[0] / px).toFloat().dp.toPx(), (it[1] / px).toFloat().dp.toPx()) }
                }
                val coming = lineOf(next); val order = lines.sortedByDescending { it.kind == coming }
                // A city where the coming time is now.
                order.first().takeIf { it.kind == coming }?.let { l ->
                    known.mapNotNull { c -> val off = l.past(c.lat, c.lng, sun) ?: return@mapNotNull null; if (abs(off) > 0.8 || abs(c.lat - s.lat) + abs(c.lng - s.lng) < 3) null else view.spot(c.lat, c.lng).takeIf { it[2] > 0.25 }?.let { Triple(c, Offset((it[0] / px).toFloat().dp.toPx(), (it[1] / px).toFloat().dp.toPx()), abs(off)) } }
                        .filter { zone.contains(it.second) }.sortedBy { it.third }.firstNotNullOfOrNull { (c, p, _) ->
                            val small = tag.copy(fontSize = tag.fontSize * 0.82f, lineHeight = tag.lineHeight * 0.86f, shadow = onGround)
                            val t = measurer.measure(buildAnnotatedString { withStyle(SpanStyle(color = Color.White.copy(alpha = k))) { append(c.name) }; append("\n"); withStyle(SpanStyle(color = (if (skin.dark) Color(0xFFFFD9A8) else Color.White).copy(alpha = k), fontWeight = FontWeight.Medium)) { append(there(l.kind)) } }, small)
                            // To the right of its place or to the left, and never over anything already written.
                            listOf(p.x + 14.dp.toPx(), p.x - 14.dp.toPx() - t.size.width).firstOrNull { x -> x >= zone.left && x + t.size.width <= zone.right && Rect(x - 8, p.y - t.size.height / 2, x + t.size.width + 8, p.y + t.size.height / 2).let { b -> taken.none { it.overlaps(b) } } }?.let { Triple(p, it, t) }
                        }?.let { (p, x, t) ->
                            drawCircle(Brush.radialGradient(listOf(colour(next, skin.dark).copy(alpha = 0.9f * k), Color.Transparent), p, 13.dp.toPx()), 13.dp.toPx(), p); drawCircle((if (skin.dark) Color(0xFFFFE9CC) else skin.accent).copy(alpha = k), 4.dp.toPx(), p)
                            shade(x, p.y - t.size.height / 2, t.size.width, t.size.height, k); drawText(t, topLeft = Offset(x, p.y - t.size.height / 2), alpha = k); taken += Rect(x - 8, p.y - t.size.height / 2, x + t.size.width + 8, p.y + t.size.height / 2)
                        }
                }
                // Named: the one that is coming, the one after it and the one that passed last.
                val gone = lines.filter { it.kind != coming && !it.at.isAfter(at(run.value)) }.maxByOrNull { it.at }; val after = lines.filter { it.kind != coming && it.at.isAfter(at(run.value)) }.minByOrNull { it.at }
                order.filter { it.kind == coming || it === gone || it === after }.forEach { l ->
                    val m = mark(l.kind); val path = along(l); if (path.size < 6) return@forEach
                    val time = l.at.atZone(s.zone).let { it.hour * 60 + it.minute }
                    val t = measurer.measure(buildAnnotatedString { append(m.label); withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("  ${PrayerComputer.fmt(time, s.use24Hour).substringBefore(' ')}") } }, tag.copy(color = if (skin.dark) Color(0xFF0A0D16) else Color.White))
                    val hw = t.size.width / 2 + 11.dp.toPx(); val hh = t.size.height / 2 + 4.dp.toPx()
                    val want = zone.top + zone.height * if (l.kind == coming) 0.80f else if (l === gone) 0.38f else 0.27f
                    val box = path.filter { it.y - hh > zone.top && it.y + hh < zone.bottom && it.x > zone.left && it.x < zone.right }.sortedBy { abs(it.y - want) }.firstNotNullOfOrNull { p ->
                        val x = (if (l.kind == coming) p.x + hw - 14.dp.toPx() else if (l === gone) p.x + 12.dp.toPx() else p.x).coerceIn(zone.left + hw, zone.right - hw); if (abs(x - p.x) > hw * 0.95f) null else Rect(x - hw, p.y - hh, x + hw, p.y + hh).takeIf { b -> taken.none { it.inflate(6.dp.toPx()).overlaps(b) } }
                    } ?: return@forEach
                    taken += box
                    drawRoundRect(Color.Black.copy(alpha = (if (skin.dark) 0.28f else 0.14f) * k), box.topLeft + Offset(0f, 2.dp.toPx()), Size(box.width, box.height + 1.dp.toPx()), CornerRadius(hh))
                    drawRoundRect(colour(m, skin.dark).copy(alpha = k), box.topLeft, box.size, CornerRadius(hh)); drawText(t, topLeft = Offset(box.left + 11.dp.toPx(), box.top + 4.dp.toPx()), alpha = k)
                }
            }
            if (v.animate && picture != null && spin.value == 0f) Pulse(Modifier.offset(x = you.x.dp - (33 * u).dp, y = you.y.dp - (33 * u).dp).size((66 * u).dp))
            // The Earth can be spun with a finger. It runs on, slows down, waits a moment and comes back the short way.
            Box(
                Modifier.fillMaxWidth().offset(y = head + 20.dp).height(foot - head - 34.dp).pointerInput(eye) {
                    val ball = r / px * density.density; val pace = androidx.compose.ui.input.pointer.util.VelocityTracker(); fun degrees(x: Float) = -x / ball * 57.3f * 1.08f
                    detectHorizontalDragGestures(
                        onDragStart = { pace.resetTracking(); scope.launch { spin.stop(); EarthArt.Maps.of(res) } },
                        onDragEnd = {
                            val fast = degrees(pace.calculateVelocity().x).coerceIn(-520f, 520f)
                            scope.launch {
                                spin.animateDecay(fast, exponentialDecay(frictionMultiplier = 0.55f)); kotlinx.coroutines.delay(1100)
                                spin.snapTo((spin.value + 180).mod(360f) - 180); spin.animateTo(0f, tween((700 + abs(spin.value) * 11).toInt(), easing = FastOutSlowInEasing))
                            }
                        },
                        onDragCancel = { scope.launch { spin.animateTo(0f, tween(900, easing = FastOutSlowInEasing)) } },
                    ) { c, dx -> c.consume(); pace.addPosition(c.uptimeMillis, c.position); scope.launch { spin.snapTo(spin.value + degrees(dx)) } }
                },
            )
            Column(Modifier.fillMaxWidth().padding(top = v.top, start = 20.dp, end = 16.dp)) {
                DayLine(v)
                Text(
                    v.label.substringAfter(". ").let { l -> if (lineOf(next) != null && !next.meal && "," !in l) l.removeSuffix(" in") + " reaches you in" else if (next == Mark.TAHAJJUD) "Tahajjud begins in" else l },
                    Modifier.padding(top = (2 * u).dp), style = type.titleLarge.copy(fontSize = (19 * u * big / scale).sp, fontWeight = FontWeight.Medium).lifted(), color = colour(next, skin.dark), maxLines = 1,
                )
                val left = short(v.left); val size = (if (left.length <= 5) 92f else if (left.length == 7) 82f else 72f) * u / scale
                Figures(left, figures(size).copy(shadow = null), Modifier.offset(x = (-5).dp, y = (-4 * u).dp))
            }
            EarthTimes(v, all, next, minute, Modifier.offset(y = foot - 6.dp).padding(horizontal = 12.dp).height(panel), u * big / scale)
        }
    }
}

/** The makruh stretches where the sun's height, or the noon, stands within them. */
internal fun bandsOf(all: List<Moment>, lines: List<SunLine>, coming: SunLine.Kind, s: Settings, date: LocalDate): List<Band> {
    fun height(minute: Int) = Overhead.at(PrayerComputer.at(date, minute, s.zone).toInstant()).height(s.lat, s.lng)
    return all.mapNotNull { m ->
        val z = m.makruh ?: return@mapNotNull null
        when (m.mark) {
            Mark.SUNRISE -> Band(SunLine.Kind.SUNRISE, height(z.from), height(z.to)); Mark.MAGHRIB -> Band(SunLine.Kind.SUNSET, height(z.to), height(z.from))
            else -> if (coming != SunLine.Kind.NOON) null else lines.first { it.kind == SunLine.Kind.NOON }.rule.let { Band(SunLine.Kind.NOON, it - (z.to - z.from) / 4.0, it) }
        }
    }
}

/** A ring that goes out from where you are, a few times and then no more, so that a phone left open on this page rests. */
@Composable
internal fun Pulse(modifier: Modifier) {
    val out = remember { Animatable(0f) }; val ink = LocalSkin.current.let { if (it.dark) Color.White else it.ink }
    LaunchedEffect(Unit) { repeat(9) { out.snapTo(0f); out.animateTo(1f, tween(2600, easing = LinearEasing)) } }
    // Only this layer is moved and faded from frame to frame; nothing is drawn again.
    Canvas(modifier.graphicsLayer { val p = out.value; scaleX = 0.22f + 0.78f * p; scaleY = scaleX; alpha = 0.42f * (1 - p) }) { drawCircle(ink) }
}

/** All nine times and the makruh one, small, on glass. */
@Composable
private fun EarthTimes(v: TodayView, all: List<Moment>, next: Mark, minute: Int, modifier: Modifier, f: Float) {
    val skin = LocalSkin.current; val s = v.s; val z = makruhNext(all, minute); val red = skin.redSheet; val shape = RoundedCornerShape(24.dp)
    fun style(size: Float, weight: FontWeight) = TextStyle(fontSize = (size * f).sp, lineHeight = (size * 1.22f * f).sp, fontWeight = weight)
    val face = MaterialTheme.typography.bodyMedium
    Column(modifier.fillMaxWidth().clip(shape).background(skin.glass).border(1.dp, skin.rim, shape).padding(start = 6.dp, end = 6.dp, top = 11.dp, bottom = 6.dp)) {
        listOf(all.take(5), all.drop(5)).forEach { row ->
            Row(Modifier.fillMaxWidth().weight(1f)) {
                row.forEach { m ->
                    val on = m.mark == next; val ink = if (on) colour(next, skin.dark) else skin.ink; val rings = Moments.rings(m.mark, s)
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClickLabel = "Open ${m.mark.label}") { v.onOpen(m.mark, v.now.toLocalDate()) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (m.mark == Mark.SEHRI) "Sehri" else m.mark.label, style = face.merge(style(12f, FontWeight.Medium)), color = if (on) ink else skin.soft, maxLines = 1, softWrap = false)
                        Text(PrayerComputer.fmt(m.minute, s.use24Hour).substringBefore(' '), style = face.merge(style(18f, if (on) FontWeight.Bold else FontWeight.Medium)).copy(letterSpacing = (-0.4).sp), color = ink, maxLines = 1, softWrap = false)
                        if (rings != null) PlainBell(rings, m.mark.label, ink, 16.dp, Modifier.fillMaxWidth().weight(1f), Alignment.TopCenter) { v.onChange(Moments.ring(m.mark, !rings, s)) }
                    }
                }
                if (row.size == 4) Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                    val live = z.holds(minute)
                    Text("Makruh", style = face.merge(style(12f, FontWeight.Bold)), color = red, maxLines = 1, softWrap = false)
                    Text(if (live) "Now" else PrayerComputer.fmt(z.from, s.use24Hour).substringBefore(' '), style = face.merge(style(18f, FontWeight.Bold)).copy(letterSpacing = (-0.4).sp), color = red, maxLines = 1, softWrap = false)
                    Text((if (live) "until " else "to ") + PrayerComputer.fmt(z.to, s.use24Hour).substringBefore(' '), Modifier.padding(top = 1.dp), style = face.merge(style(11.5f, FontWeight.Medium)), color = red, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** A bell drawn in a line: struck through and faint when it will not ring. */
@Composable
internal fun PlainBell(on: Boolean, name: String, ink: Color, size: Dp, modifier: Modifier = Modifier, align: Alignment = Alignment.Center, onClick: () -> Unit) { val play = LocalPlay.current; Box(
    modifier.clip(RoundedCornerShape(14.dp)).clickable(role = Role.Switch, onClickLabel = if (on) "Turn off the alert for $name" else "Turn on the alert for $name") { play.hit(Sfx.TOUCH, 0.7f); onClick() }
        .semantics { contentDescription = "Alert for $name, ${if (on) "on" else "off"}" },
    contentAlignment = align,
) { Icon(if (on) Icons.Outlined.Notifications else Icons.Outlined.NotificationsOff, null, Modifier.padding(top = if (align == Alignment.TopCenter) 3.dp else 0.dp).size(size), tint = ink.copy(alpha = ink.alpha * if (on) 0.95f else 0.45f)) } }
