package com.anaskhan.jantri.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.core.Crescent
import com.anaskhan.jantri.core.DomePoint
import com.anaskhan.jantri.core.Orbit
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.SkyDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val longDate = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)

/** Height of the picture, the room its heading takes, and where the horizon runs across it. */
internal val SCENE = 384.dp
private val HORIZON = 244.dp
/** From the horizon to straight overhead, and the same again down to the point under your feet. */
private val OVERHEAD = 134.dp

/** What the sky looks like when the sun is at [sun] degrees: overhead, halfway and at the horizon. */
private class Light(val sun: Float, val top: Color, val mid: Color, val low: Color, val land: Color)

private val lights = listOf(
    Light(-18f, Color(0xFF03060F), Color(0xFF070E20), Color(0xFF101C36), Color(0xFF04070D)),
    Light(-12f, Color(0xFF060C1E), Color(0xFF0F1C3C), Color(0xFF27365C), Color(0xFF060A12)),
    Light(-6f, Color(0xFF101D40), Color(0xFF2C3F70), Color(0xFF9A6A6E), Color(0xFF0A0F19)),
    Light(-1f, Color(0xFF1C3463), Color(0xFF5D6794), Color(0xFFE39460), Color(0xFF111620)),
    Light(5f, Color(0xFF27518A), Color(0xFF6E8FB4), Color(0xFFEEC08D), Color(0xFF18241F)),
    Light(15f, Color(0xFF235C9F), Color(0xFF558FC4), Color(0xFFB4D0DF), Color(0xFF1D3229)),
    Light(45f, Color(0xFF1A549C), Color(0xFF3C82C2), Color(0xFF93C0DE), Color(0xFF22392D)),
)

/** The same hours in the light theme: every sky is pale enough for dark lettering. */
private val paleLights = listOf(
    Light(-18f, Color(0xFFB4C1E3), Color(0xFFC9D3EC), Color(0xFFDFE5F3), Color(0xFFA9B8CF)),
    Light(-12f, Color(0xFFB6C4E8), Color(0xFFCFD6EE), Color(0xFFE8E0EC), Color(0xFFA9B9CC)),
    Light(-6f, Color(0xFFB9CAEC), Color(0xFFDCD8EC), Color(0xFFF7D9CB), Color(0xFFABBBC4)),
    Light(-1f, Color(0xFFBCD2F2), Color(0xFFE6E0EA), Color(0xFFFFD2AC), Color(0xFFACBDB8)),
    Light(5f, Color(0xFFB4D3F4), Color(0xFFD8E6F3), Color(0xFFFFE4BE), Color(0xFFABC4B4)),
    Light(15f, Color(0xFFA6CFF5), Color(0xFFCBE3F7), Color(0xFFEAF3F6), Color(0xFFA8C8B2)),
    Light(45f, Color(0xFF9CCAF5), Color(0xFFC2E0F9), Color(0xFFE4F2FB), Color(0xFFA6CAB0)),
)

private fun lightAt(sun: Double, lights: List<Light>): Light {
    val a = sun.toFloat().coerceIn(lights.first().sun, lights.last().sun)
    val i = lights.indexOfLast { it.sun <= a }.coerceAtMost(lights.size - 2)
    val x = lights[i]; val y = lights[i + 1]; val t = (a - x.sun) / (y.sun - x.sun)
    return Light(a, lerp(x.top, y.top, t), lerp(x.mid, y.mid, t), lerp(x.low, y.low, t), lerp(x.land, y.land, t))
}

/**
 * The top of the Today screen: the real sky over this place, unrolled so that a whole turn
 * fits across it. South stands in the middle, height is height, and the part under the
 * horizon is drawn too, so a body that has set can still be found. Dragging sideways runs
 * the day. With [fromSpace] the same hour is shown on the whole Earth instead.
 */
@Composable
internal fun LiveSky(
    s: Settings, now: ZonedDateTime, hijri: String, day: Int?,
    sehri: Int, iftar: Int, label: String, next: ZonedDateTime, animate: Boolean, fromSpace: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = now.toLocalDate()
    val sky by produceState<SkyDay?>(null, today, s.lat, s.lng, s.zoneId) {
        value = withContext(Dispatchers.Default) { SkyDay.of(today, s.zone, s.lat, s.lng) }
    }
    val ready = sky?.takeIf { it.date == today }
    val live = ChronoUnit.MINUTES.between(today.atStartOfDay(s.zone), now).toDouble()

    // Minutes away from now: a sweep up to the present on opening, then wherever a finger drags it.
    val away = remember { Animatable(0f) }
    var held by remember { mutableStateOf(false) }
    var opened by remember { mutableStateOf(!animate) }
    LaunchedEffect(ready != null) {
        if (ready != null && !opened) {
            opened = true
            away.snapTo(-min(live, 300.0).toFloat())
            away.animateTo(0f, tween(1800, easing = FastOutSlowInEasing))
        }
    }
    val current by rememberUpdatedState(live)
    val shown by remember { derivedStateOf { (current + away.value).coerceIn(0.0, 1439.0) } }

    // The moon's face turns slowly; half an hour apart is closer than an eye can tell.
    val faceAt by remember { derivedStateOf { (shown / 30).toInt() * 30 } }
    val texture by produceState<Bitmap?>(null) { value = withContext(Dispatchers.IO) { MoonRender.moonTexture(context.resources) } }
    val disc by produceState<ImageBitmap?>(null, texture, ready, faceAt) {
        val t = texture; val d = ready
        if (t != null && d != null) value = withContext(Dispatchers.Default) {
            val at = d.start.plusSeconds(faceAt * 60L)
            val (gap, north, limb) = Crescent.face(at, s.lat, s.lng)
            MoonRender.disc(t, 150, gap, north, limb, twilight = d.sunAt(faceAt.toDouble()).altitude > -5).asImageBitmap()
        }
    }

    val left = ChronoUnit.SECONDS.between(now, next).coerceAtLeast(0)
    val previewing by remember { derivedStateOf { held || abs(away.value) > 1f } }
    val spoken = ready?.let {
        val sun = it.sunAt(live); val moon = it.moonAt(live)
        "The sky now. ${place("Sun", sun)}. ${place("Moon", moon)}."
    } ?: "The sky now"

    val scene = LocalScene.current
    fun clockAt(minute: Double): String = (ready?.start ?: now.toInstant()).plusSeconds((minute * 60).toLong()).atZone(s.zone)
        .let { PrayerComputer.fmt(it.hour * 60 + it.minute, s.use24Hour) }
    val tags: (Double) -> Pair<Tag, Tag> = { at ->
        fun next(c: Pair<Double, Boolean>?) = if (c == null) "" else (if (c.second) "rises " else "sets ") + clockAt(c.first)
        Tag("Sun", next(ready?.nextSunCrossing(at))) to Tag("Moon", next(ready?.nextMoonCrossing(at)))
    }
    Surface(
        shape = RoundedCornerShape(28.dp), color = scene.card, contentColor = scene.ink,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(SCENE).clipToBounds()) {
                val gestures = Modifier.matchParentSize().semantics { contentDescription = spoken }.pointerInput(ready, fromSpace) {
                    if (ready == null) return@pointerInput
                    // Across the sky a day is exactly one width, so the sun stays under the finger.
                    val minutesPerPx = (if (fromSpace) 900f else 1440f) / size.width
                    fun letGo() { held = false; scope.launch { away.animateTo(0f, tween(900, easing = FastOutSlowInEasing)) } }
                    detectHorizontalDragGestures(
                        onDragStart = { held = true }, onDragEnd = ::letGo, onDragCancel = ::letGo,
                    ) { change, dx ->
                        change.consume()
                        val to = (away.value + dx * minutesPerPx * if (s.lat < 0 || fromSpace) -1 else 1)
                            .coerceIn(-current.toFloat(), (1439 - current).toFloat())
                        scope.launch { away.snapTo(to) }
                    }
                }
                if (fromSpace) GlobeCanvas(ready, { shown }, texture, s.lat, s.lng, s.placeName.substringBefore(',').substringBefore(" ("), tags, gestures)
                else SkyCanvas(ready, { shown }, disc, sehri, iftar, s.lat, s.lng, tags, ::clockAt, gestures)
                Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(hijri, style = MaterialTheme.typography.titleLarge)
                        Text(now.format(longDate), style = MaterialTheme.typography.bodyMedium)
                        Text(s.placeName, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (ready != null) MoonNote(ready) { shown }
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Middle(
                    if (previewing && ready != null) (if (fromSpace) "The Earth at" else "The sky at") else label,
                    if (previewing && ready != null) null else String.format(Locale.ENGLISH, "%d:%02d:%02d", left / 3600, left % 3600 / 60, left % 60),
                    { shown.toInt() }, s.use24Hour,
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Meal("Sehri ends", PrayerComputer.fmt(sehri, s.use24Hour), Modifier.weight(1f))
                    if (day != null) Text(
                        "Ramadan\nday $day", Modifier.padding(horizontal = 12.dp), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium, color = scene.accent,
                    ) else Spacer(Modifier.width(10.dp))
                    Meal("Iftar", PrayerComputer.fmt(iftar, s.use24Hour), Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    fun hour(all: List<Pair<Double, Boolean>>?, rising: Boolean): String {
                        val m = all?.firstOrNull { it.second == rising }?.first ?: return "–"
                        return clockAt(m) + if (m >= 1440) " +1" else ""
                    }
                    RiseSet("Sun", scene.sunRing, hour(ready?.sunCrossings, true), hour(ready?.sunCrossings, false), Modifier.weight(1f))
                    RiseSet("Moon", scene.moonRing, hour(ready?.moonCrossings, true), hour(ready?.moonCrossings, false), Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Meal(name: String, time: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(LocalScene.current.chipOn).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(name, style = MaterialTheme.typography.labelMedium, color = LocalScene.current.soft)
        Text(time, style = MaterialTheme.typography.titleLarge)
    }
}

/** When a body comes up and goes down today. "+1" marks one that falls after midnight. */
@Composable
private fun RiseSet(name: String, colour: Color, rise: String, set: String, modifier: Modifier) {
    val scene = LocalScene.current
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(scene.chip).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(colour))
            Spacer(Modifier.width(6.dp))
            Text(name, style = MaterialTheme.typography.labelLarge)
        }
        for ((word, time) in listOf("Rises" to rise, "Sets" to set)) Row(Modifier.fillMaxWidth().padding(top = 3.dp)) {
            Text(word, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = scene.soft)
            Text(time, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** The countdown, or the hour being looked at. Only this redraws while the sky is dragged. */
@Composable
private fun Middle(label: String, countdown: String?, minute: () -> Int, use24Hour: Boolean) {
    Text(label, style = MaterialTheme.typography.titleMedium, color = LocalScene.current.soft)
    Text(
        countdown ?: PrayerComputer.fmt(minute(), use24Hour),
        style = MaterialTheme.typography.displaySmall.copy(fontSize = 44.sp, lineHeight = 50.sp),
    )
}

private fun place(name: String, p: DomePoint) =
    if (p.altitude < -0.8) "$name below the horizon" else "$name ${p.altitude.roundToInt()} degrees up in the ${side(p)}"

private fun side(p: DomePoint): String =
    listOf("north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest")[((p.azimuth + 22.5) / 45).toInt() % 8]

/** How much of the moon is lit, and which way to look for it. */
@Composable
private fun MoonNote(sky: SkyDay, at: () -> Double) {
    val whole by remember(sky) { derivedStateOf { (at() / 5).toInt() * 5 } }
    val lines = remember(sky, whole) {
        val phase = Crescent.phaseDegrees(sky.start.plusSeconds(whole * 60L))
        val moon = sky.moonAt(whole.toDouble())
        "Moon ${((1 - cos(Math.toRadians(phase))) * 50).roundToInt()}%" to if (moon.altitude > -0.833) "Up in the ${side(moon)}" else "Below horizon"
    }
    Column(horizontalAlignment = Alignment.End) {
        Text(lines.first, style = MaterialTheme.typography.titleMedium)
        Text(lines.second, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SkyCanvas(
    sky: SkyDay?, minute: () -> Double, disc: ImageBitmap?, sehri: Int, iftar: Int, lat: Double, lng: Double,
    tags: (Double) -> Pair<Tag, Tag>, clockAt: (Double) -> String, modifier: Modifier,
) {
    val scene = LocalScene.current
    val font = MaterialTheme.typography.labelSmall
    val measurer = rememberTextMeasurer(48)
    val south = lat < 0
    val orbit = remember(lat, lng) { Orbit(lat, lng) }
    var ridges by remember { mutableStateOf<Ridges?>(null) }
    Canvas(modifier) {
        val ground = HORIZON.toPx(); val overhead = OVERHEAD.toPx()
        val hills = ridges?.takeIf { it.size == size } ?: Ridges(size, ground, density).also { ridges = it }
        val mid = size.width / 2
        val flip = if (south) 1f else -1f
        /** Across: how far round its daily turn a body is. Up: how far it stands above the plane of the ground. */
        fun spot(p: DomePoint) = Offset(mid + flip * (orbit.hourAngle(p) / 180).toFloat() * mid, ground - p.up.toFloat() * overhead)

        val at = minute()
        val sun = sky?.sunAt(at)
        val height = sun?.altitude ?: -18.0
        val light = lightAt(height, if (scene.dark) lights else paleLights)
        drawRect(
            Brush.verticalGradient(0f to light.top, 0.6f to light.mid, 1f to light.low, endY = ground),
            size = Size(size.width, ground + 1),
        )
        if (sky == null || sun == null) {
            land(hills, light, ground, 0f, mid, scene.dark)
            return@Canvas
        }
        val sunAt = spot(sun); val moon = sky.moonAt(at); val moonAt = spot(moon)
        val dark = ((-height - 5) / 10).coerceIn(0.0, 1.0).toFloat()
        clipRect(bottom = ground) {
            if (dark > 0f) stars(sky.start.plusMillis((at * 60_000).toLong()), lat, lng, dark, if (scene.dark) Color.White else Color(0xFF5A6A94), ::spot)
            glow(sunAt, height, mid, ground, scene.dark)
        }
        land(hills, light, ground, sunGlowOnLand(height), sunAt.x, scene.dark)

        // Each body has its own path. The part above the ground is solid, the part below it faint.
        val from = sky.moonTurns.lastOrNull { it <= at } ?: (at - 745); val to = sky.moonTurns.firstOrNull { it > at } ?: (from + 1490)
        track(sky::moonAt, from, to - 1, ::spot, scene.moonRing, 1.4.dp.toPx(), 0.75f, ground)
        track(sky::sunAt, 0.0, 1440.0, ::spot, scene.sunRing, 1.6.dp.toPx(), 0.75f, ground)
        if (at > sehri) track(sky::sunAt, sehri.toDouble(), min(at, iftar.toDouble()), ::spot, scene.sunRing, 3.6.dp.toPx(), 1f, ground)
        drawLine(scene.ink.copy(alpha = 0.35f), Offset(0f, ground), Offset(size.width, ground), 1.dp.toPx())

        fun words(text: String, colour: Color = scene.ink) = measurer.measure(text, font.copy(color = colour, textAlign = TextAlign.Center))
        for ((text, x) in listOf((if (south) "W" else "E") to size.width * 0.25f, (if (south) "N" else "S") to mid, (if (south) "E" else "W") to size.width * 0.75f)) {
            val t = words(text, scene.ink.copy(alpha = 0.6f))
            drawText(t, topLeft = Offset(x - t.size.width / 2f, size.height - t.size.height - 8.dp.toPx()))
        }
        // Where each one crosses the horizon, with the hour: the sun's above the line, the moon's below.
        fun marks(all: List<Pair<Double, Boolean>>, path: (Double) -> DomePoint, colour: Color, above: Boolean) = all.take(2).forEach { (m, rising) ->
            val p = Offset(spot(path(m)).x, ground)
            drawCircle(light.land, 5.5.dp.toPx(), p); drawCircle(colour, 3.8.dp.toPx(), p)
            val t = words((if (rising) "↑ " else "↓ ") + clockAt(m))
            val left = p.x < mid
            val x = if (above) (if (left) p.x - t.size.width - 7.dp.toPx() else p.x + 7.dp.toPx()) else p.x - t.size.width / 2f
            val y = if (above) ground - t.size.height - 5.dp.toPx() else ground + 9.dp.toPx()
            drawText(t, topLeft = Offset(x.coerceIn(6.dp.toPx(), size.width - t.size.width - 6.dp.toPx()), y))
        }
        marks(sky.sunCrossings, sky::sunAt, scene.sunRing, true)
        marks(sky.moonHorizon.filter { it.first in from..to }, sky::moonAt, scene.moonRing, false)

        if (disc != null) {
            val r = 16.dp.toPx(); val up = moon.altitude > -0.833
            val night = ((-height + 2) / 8).coerceIn(0.0, 1.0).toFloat()
            if (up && night > 0f && scene.dark) drawCircle(
                Brush.radialGradient(listOf(Color(0xFFDDE6F5).copy(alpha = 0.24f * night), Color.Transparent), moonAt, r * 3.6f), r * 3.6f, moonAt,
            )
            // On a pale sky the moon needs a little night of its own to show its shape.
            if (!scene.dark || !up) drawCircle(Color(0xFF18233C).copy(alpha = if (up) 0.92f else 0.55f), r + 1.dp.toPx(), moonAt)
            drawImage(
                disc, dstOffset = IntOffset((moonAt.x - r).roundToInt(), (moonAt.y - r).roundToInt()),
                dstSize = IntSize((2 * r).roundToInt(), (2 * r).roundToInt()), alpha = if (up) 1f else 0.55f,
            )
            if (!up) drawCircle(scene.moonRing, r + 1.dp.toPx(), moonAt, style = Stroke(1.2.dp.toPx(), pathEffect = dash()))
        }
        sunDisc(sunAt, height, scene)

        val (sunTag, moonTag) = tags(at)
        val close = (sunAt - moonAt).getDistance() < 60.dp.toPx()
        fun tag(t: Tag, p: Offset, above: Boolean, avoid: Rect? = null, again: Boolean = true): Rect {
            val laid = words("${t.name}\n${t.next}")
            val pad = 5.dp.toPx(); val gap = 19.dp.toPx()
            val x = (p.x - laid.size.width / 2f).coerceIn(pad * 2, size.width - laid.size.width - pad * 2)
            var y = if (above) p.y - gap - laid.size.height else p.y + gap
            // Clear of the hours written along the horizon.
            if (above && p.y <= ground + 1) y = min(y, ground - 26.dp.toPx() - laid.size.height)
            if (!above && p.y > ground) y = max(y, ground + 28.dp.toPx())
            y = y.coerceIn(84.dp.toPx(), size.height - laid.size.height - pad)
            val box = Rect(x - pad, y - pad / 3, x + laid.size.width + pad, y + laid.size.height + pad / 3)
            if (avoid != null && again && box.overlaps(avoid)) return tag(t, p, !above, avoid, false)
            drawRoundRect(scene.card.copy(alpha = 0.72f), Offset(x - pad, y - pad / 3), Size(laid.size.width + pad * 2, laid.size.height + pad * 2 / 3), CornerRadius(8.dp.toPx()))
            drawText(laid, topLeft = Offset(x, y))
            return box
        }
        // Kept off the horizon, where the hours are written.
        fun free(p: Offset) = if (p.y < ground) p.y > ground - 62.dp.toPx() else p.y > ground + 62.dp.toPx()
        val sunAbove = if (close) sunAt.y <= moonAt.y else free(sunAt)
        val taken = tag(sunTag, sunAt, sunAbove)
        tag(moonTag, moonAt, if (close) !sunAbove else free(moonAt), taken)
    }
}

private fun DrawScope.dash() = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))

private fun sunGlowOnLand(height: Double) = (1 - abs(height - 2) / 10).coerceIn(0.0, 1.0).toFloat()

private fun DrawScope.track(
    path: (Double) -> DomePoint, from: Double, to: Double, spot: (DomePoint) -> Offset, color: Color, width: Float, strength: Float, ground: Float,
) {
    val line = Path()
    var last: Offset? = null
    var m = from
    while (true) {
        val c = spot(path(m)); val q = last
        // Due north the path leaves one edge and comes in at the other.
        if (q == null || abs(q.x - c.x) > size.width / 2) line.moveTo(c.x, c.y) else line.lineTo(c.x, c.y)
        if (m >= to) break
        last = c; m = min(m + 8, to)
    }
    val stroke = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
    clipRect(bottom = ground) { drawPath(line, color.copy(alpha = strength), style = stroke) }
    clipRect(top = ground) { drawPath(line, color.copy(alpha = strength * 0.45f), style = stroke) }
}

/** Warm light pooled round the sun: wide and orange when it is low, small and white when it is high. */
private fun DrawScope.glow(c: Offset, height: Double, reach: Float, ground: Float, strong: Boolean) {
    if (height < -16) return
    val k = if (strong) 1f else 0.8f
    val low = (1 - abs(height + 1) / 15).coerceIn(0.0, 1.0).toFloat()
    val tint = lerp(Color(0xFFFFF4D6), Color(0xFFFF9A4A), low)
    val at = Offset(c.x, min(c.y, ground))
    if (low > 0f) {
        val r = reach * 1.5f
        drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = 0.55f * low * k), tint.copy(alpha = 0.16f * low), Color.Transparent), at, r), r, at)
    }
    if (height > -1) {
        val r = reach * 0.62f
        drawCircle(
            Brush.radialGradient(0f to tint.copy(alpha = 0.75f), 0.18f to tint.copy(alpha = 0.32f), 1f to Color.Transparent, center = at, radius = r),
            r, at, blendMode = if (strong) BlendMode.Screen else BlendMode.SrcOver,
        )
    }
}

private fun DrawScope.sunDisc(c: Offset, height: Double, scene: Scene) {
    val r = 13.dp.toPx()
    if (height < -0.833) {
        // Set, but still in its place on the path.
        drawCircle(scene.sunRing.copy(alpha = 0.28f), r, c)
        drawCircle(scene.sunRing, r, c, style = Stroke(1.4.dp.toPx(), pathEffect = dash()))
        return
    }
    val low = (1 - height / 14).coerceIn(0.0, 1.0).toFloat()
    val body = lerp(Color(0xFFFFF3C4), Color(0xFFFFC46B), low)
    drawCircle(Brush.radialGradient(0f to Color.White, 0.55f to body, 1f to lerp(Color(0xFFFFCF57), Color(0xFFFF8A3D), low), center = c, radius = r), r, c)
}

/** Three ridges, each nearer one darker, and a small masjid standing on the horizon. */
private class Ridges(val size: Size, ground: Float, density: Float) {
    val layers = listOf(ridge(ground, 26 * density, 1.7), ridge(ground + density, 15 * density, 4.1), ridge(ground + 2 * density, 6 * density, 2.6))
    val masjid = Path().apply { masjid(size.width * 0.5f, ground + 1, 15 * density) }

    private fun ridge(base: Float, rise: Float, seed: Double): Path = Path().apply {
        moveTo(0f, size.height)
        for (i in 0..120) {
            val u = i / 120.0 * 2 * PI
            val h = 0.5 + 0.26 * sin(u * 1.3 + seed) + 0.15 * sin(u * 3.1 + seed * 2) + 0.06 * sin(u * 7.7 + seed * 3) + 0.03 * sin(u * 19 + seed)
            lineTo(size.width * i / 120f, base - (h * rise).toFloat())
        }
        lineTo(size.width, size.height); close()
    }
}

/** A dome between two minarets, [u] high, standing on [y] and centred on [x]. */
internal fun Path.masjid(x: Float, y: Float, u: Float) {
    fun box(l: Float, t: Float, r: Float, b: Float) = addRect(Rect(x + l * u, y - t * u, x + r * u, y - b * u))
    box(-0.62f, 0.5f, 0.62f, 0f)
    // Drawn the same way round as the boxes, or the overlap would be cut out.
    moveTo(x + 0.44f * u, y - 0.46f * u)
    cubicTo(x + 0.62f * u, y - 0.92f * u, x + 0.12f * u, y - 1.02f * u, x, y - 1.28f * u)
    cubicTo(x - 0.12f * u, y - 1.02f * u, x - 0.62f * u, y - 0.92f * u, x - 0.44f * u, y - 0.46f * u)
    close()
    for (side in listOf(-1f, 1f)) {
        box(side * 0.86f - 0.075f, 1.32f, side * 0.86f + 0.075f, 0f)
        box(side * 0.86f - 0.12f, 1.05f, side * 0.86f + 0.12f, 0.98f)
        moveTo(x + (side * 0.86f + 0.1f) * u, y - 1.3f * u); lineTo(x + side * 0.86f * u, y - 1.62f * u); lineTo(x + (side * 0.86f - 0.1f) * u, y - 1.3f * u); close()
    }
}

private fun DrawScope.land(hills: Ridges, light: Light, ground: Float, warm: Float, sunX: Float, night: Boolean) {
    drawPath(hills.layers[0], lerp(light.land, light.low, 0.55f))
    drawPath(hills.layers[1], lerp(light.land, light.low, 0.28f))
    drawPath(hills.masjid, lerp(light.land, if (night) Color.Black else Color(0xFF51677A), 0.35f))
    drawPath(hills.layers[2], Brush.verticalGradient(listOf(light.land, lerp(light.land, if (night) Color.Black else Color.White, 0.35f)), ground, size.height))
    if (warm > 0f) {
        val r = size.width * 0.5f
        drawPath(hills.layers[2], Brush.radialGradient(listOf(Color(0xFFFFA25A).copy(alpha = 0.28f * warm), Color.Transparent), Offset(sunX, ground), r))
    }
}

/** Right ascension in hours, declination in degrees, magnitude. The brightest stars, where they really are. */
private val bright = floatArrayOf(
    6.752f, -16.72f, -1.5f, 6.399f, -52.70f, -0.7f, 14.261f, 19.18f, 0f, 18.616f, 38.78f, 0f, 5.278f, 46.00f, 0.1f,
    5.242f, -8.20f, 0.1f, 7.655f, 5.22f, 0.4f, 5.919f, 7.41f, 0.5f, 1.629f, -57.24f, 0.5f, 14.064f, -60.37f, 0.6f,
    19.846f, 8.87f, 0.8f, 12.443f, -63.10f, 0.8f, 4.599f, 16.51f, 0.9f, 16.490f, -26.43f, 1f, 13.420f, -11.16f, 1f,
    7.755f, 28.03f, 1.1f, 22.961f, -29.62f, 1.2f, 20.690f, 45.28f, 1.3f, 12.795f, -59.69f, 1.3f, 10.139f, 11.97f, 1.4f,
    7.577f, 31.89f, 1.6f, 5.419f, 6.35f, 1.6f, 5.438f, 28.61f, 1.7f, 5.604f, -1.20f, 1.7f, 5.679f, -1.94f, 1.7f,
    5.533f, -0.30f, 2.2f, 5.796f, -9.67f, 2.1f, 11.062f, 61.75f, 1.8f, 11.031f, 56.38f, 2.4f, 11.897f, 53.69f, 2.4f,
    12.257f, 57.03f, 3.3f, 12.900f, 55.96f, 1.8f, 13.399f, 54.93f, 2.2f, 13.792f, 49.31f, 1.9f, 2.530f, 89.26f, 2f,
)

/** Fainter ones only fill the dark. They are scattered, not charted. */
private val faint = java.util.Random(29).let { r -> List(170) { Triple(r.nextFloat(), r.nextFloat(), r.nextFloat()) } }

private fun DrawScope.stars(at: Instant, lat: Double, lng: Double, strength: Float, colour: Color, spot: (DomePoint) -> Offset) {
    val days = at.toEpochMilli() / 86_400_000.0 - 10957.5
    val turn = 280.46061837 + 360.98564736629 * days + lng
    val sl = sin(Math.toRadians(lat)); val cl = cos(Math.toRadians(lat))
    // Points of one size and brightness are drawn together, a dozen calls instead of hundreds.
    val groups = HashMap<Int, MutableList<Offset>>()
    val list = bright
    for (i in list.indices step 3) {
        val h = Math.toRadians(turn - list[i] * 15.0); val d = Math.toRadians(list[i + 1].toDouble())
        val up = sl * sin(d) + cl * cos(d) * cos(h)
        if (up < 0.02) continue
        val north = cl * sin(d) - sl * cos(d) * cos(h)
        val size = (5.6f - list[i + 2]).coerceIn(0.5f, 6f)
        val haze = (up * 4).coerceAtMost(1.0).toFloat()
        val key = (size * 2).roundToInt() * 10 + (haze * 4).roundToInt()
        groups.getOrPut(key) { ArrayList() } += spot(DomePoint(-cos(d) * sin(h), up, north))
    }
    val ground = HORIZON.toPx()
    faint.groupBy { (it.third * 3).toInt() }.forEach { (k, some) ->
        // Thinner towards the horizon, where the air dims them.
        drawPoints(some.map { Offset(it.first * size.width, it.second * it.second.coerceAtLeast(0.4f) * ground * 0.95f) }, PointMode.Points, colour.copy(alpha = strength * (0.18f + 0.14f * k)), (0.9f + 0.35f * k).dp.toPx(), StrokeCap.Round)
    }
    for ((key, points) in groups) {
        val size = key / 10 / 2f; val haze = key % 10 / 4f
        drawPoints(
            points, PointMode.Points, colour.copy(alpha = (strength * haze * (0.28f + size * 0.13f)).coerceAtMost(1f)),
            (0.7f + size * 0.4f).dp.toPx(), StrokeCap.Round,
        )
    }
}
