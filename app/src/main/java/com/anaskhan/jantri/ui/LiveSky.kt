package com.anaskhan.jantri.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.core.Crescent
import com.anaskhan.jantri.core.DomePoint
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
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val longDate = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)

/** Room above the dome for the date, and below the horizon for the countdown. */
private val HEADER = 88.dp
private val GROUND = 196.dp
private val SIDE = 24.dp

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

private fun lightAt(sun: Double): Light {
    val a = sun.toFloat().coerceIn(lights.first().sun, lights.last().sun)
    val i = lights.indexOfLast { it.sun <= a }.coerceAtMost(lights.size - 2)
    val x = lights[i]; val y = lights[i + 1]; val t = (a - x.sun) / (y.sun - x.sun)
    return Light(a, lerp(x.top, y.top, t), lerp(x.mid, y.mid, t), lerp(x.low, y.low, t), lerp(x.land, y.land, t))
}

/**
 * The top of the Today screen: the real sky over this place, seen from the side. East and
 * west are the two ends of the horizon and height is height, so the sun and moon sit where
 * they truly are and the light follows the sun. Dragging sideways runs the day. With
 * [fromSpace] the same hour is shown on the whole Earth instead.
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
        value = withContext(Dispatchers.Default) { SkyDay(today, s.zone, s.lat, s.lng) }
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

    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(28.dp)),
    ) {
        val reach = ((maxWidth - SIDE * 2) / 2).coerceAtMost(210.dp)
        val horizon = if (fromSpace) SPACE else HEADER + reach
        val gestures = Modifier.matchParentSize().semantics { contentDescription = spoken }.pointerInput(ready, fromSpace) {
                if (ready == null) return@pointerInput
                val minutesPerPx = 900f / size.width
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
        if (fromSpace) GlobeCanvas(ready, { shown }, texture, s.lat, s.lng, s.placeName.substringBefore(',').substringBefore(" ("), gestures)
        else SkyCanvas(ready, { shown }, disc, sehri, iftar, s.lat < 0, s.lat, s.lng, gestures)
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.height(horizon).padding(horizontal = 22.dp, vertical = 18.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(hijri, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(now.format(longDate), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
                    Text(s.placeName, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
                }
                if (ready != null) MoonNote(ready, { shown }, s)
            }
            Column(
                Modifier.fillMaxWidth().height(GROUND).padding(start = 22.dp, end = 22.dp, top = 30.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Middle(
                    if (previewing && ready != null) (if (fromSpace) "The Earth at" else "The sky at") else label,
                    if (previewing && ready != null) null else String.format(Locale.ENGLISH, "%d:%02d:%02d", left / 3600, left % 3600 / 60, left % 60),
                    { shown.toInt() }, s.use24Hour,
                )
                Spacer(Modifier.weight(1f))
                val ends: @Composable (Boolean, Boolean) -> Unit = { morning, atStart ->
                    Column(horizontalAlignment = if (atStart) Alignment.Start else Alignment.End) {
                        Text(if (morning) "Sehri ends" else "Iftar", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
                        Text(
                            PrayerComputer.fmt(if (morning) sehri else iftar, s.use24Hour),
                            fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    // South of the equator the sun crosses from right to left.
                    ends(s.lat >= 0 || fromSpace, true)
                    Text(
                        if (day != null) "Ramadan\nday $day" else "", modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium, color = JantriGoldLight,
                    )
                    ends(s.lat < 0 && !fromSpace, false)
                }
            }
        }
    }
}

/** The countdown, or the hour being looked at. Only this redraws while the sky is dragged. */
@Composable
private fun Middle(label: String, countdown: String?, minute: () -> Int, use24Hour: Boolean) {
    Text(label, style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.85f))
    Text(
        countdown ?: PrayerComputer.fmt(minute(), use24Hour),
        fontSize = 46.sp, lineHeight = 50.sp, fontWeight = FontWeight.Light, color = Color.White,
        style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
    )
}

private fun place(name: String, p: DomePoint) =
    if (p.altitude < -0.8) "$name below the horizon" else "$name ${p.altitude.roundToInt()} degrees up in the ${side(p)}"

private fun side(p: DomePoint): String =
    listOf("north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest")[((p.azimuth + 22.5) / 45).toInt() % 8]

/** Where the moon is, since on many evenings it has not come up yet. */
@Composable
private fun MoonNote(sky: SkyDay, at: () -> Double, s: Settings) {
    val whole by remember(sky) { derivedStateOf { (at() / 5).toInt() * 5 } }
    val lines = remember(sky, whole, s.use24Hour) {
        val minute = whole.toDouble()
        val phase = Crescent.phaseDegrees(sky.start.plusSeconds(whole * 60L))
        val lit = ((1 - cos(Math.toRadians(phase))) * 50).roundToInt()
        val up = sky.moonAt(minute).altitude > -0.833
        val next = sky.nextMoonCrossing(minute)?.let { (at, rising) ->
            val t = sky.start.plusSeconds((at * 60).toLong()).atZone(s.zone)
            (if (rising) "Rises " else "Sets ") + PrayerComputer.fmt(t.hour * 60 + t.minute, s.use24Hour)
        }
        Triple("Moon $lit%", if (up) "Up in the ${side(sky.moonAt(minute))}" else "Below horizon", next.orEmpty())
    }
    Column(horizontalAlignment = Alignment.End) {
        Text(lines.first, style = MaterialTheme.typography.titleMedium, color = Color.White)
        Text(lines.second, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
        Text(lines.third, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
    }
}

@Composable
private fun SkyCanvas(
    sky: SkyDay?, minute: () -> Double, disc: ImageBitmap?, sehri: Int, iftar: Int,
    south: Boolean, lat: Double, lng: Double, modifier: Modifier,
) {
    val measurer = rememberTextMeasurer()
    var ridges by remember { mutableStateOf<Ridges?>(null) }
    Canvas(modifier) {
        val ground = size.height - GROUND.toPx()
        val hills = ridges?.takeIf { it.size == size } ?: Ridges(size, ground, density).also { ridges = it }
        val reach = ground - HEADER.toPx()
        val mid = size.width / 2
        val flip = if (south) 1f else -1f
        fun spot(p: DomePoint) = Offset(mid + flip * (p.east * reach).toFloat(), ground - (p.up * reach).toFloat())

        val at = minute()
        val sun = sky?.sunAt(at)
        val height = sun?.altitude ?: -18.0
        val light = lightAt(height)
        drawRect(
            Brush.verticalGradient(0f to light.top, 0.55f to light.mid, 1f to light.low, endY = ground),
            size = Size(size.width, ground + 1),
        )
        if (sky == null || sun == null) {
            land(hills, light, ground, 0f, mid)
            return@Canvas
        }
        val sunAt = spot(sun)
        clipRect(bottom = ground) {
            val dark = ((-height - 5) / 10).coerceIn(0.0, 1.0).toFloat()
            if (dark > 0f) stars(sky.start.plusMillis((at * 60_000).toLong()), lat, lng, dark, south, ::spot)
            glow(sunAt, height, reach, ground)
        }
        land(hills, light, ground, sunGlowOnLand(height), sunAt.x)

        // The moon's way across, faint, then the sun's: gold for the part of the fast already done.
        track(sky::moonAt, at - 720, at + 720, ::spot, Color.White.copy(alpha = 0.16f), dashed = true)
        track(sky::sunAt, sehri.toDouble(), iftar.toDouble(), ::spot, Color.White.copy(alpha = 0.34f))
        if (at > sehri) track(sky::sunAt, sehri.toDouble(), min(at, iftar.toDouble()), ::spot, JantriGoldLight, 3.dp.toPx())
        for (m in listOf(sehri, iftar)) {
            val p = spot(sky.sunAt(m.toDouble()))
            if ((p - sunAt).getDistance() < 12.dp.toPx()) continue // the sun itself is there
            drawCircle(light.land, 6.dp.toPx(), p)
            drawCircle(if (at >= m) JantriGoldLight else Color.White.copy(alpha = 0.8f), 4.dp.toPx(), p)
        }
        val words = TextStyle(color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        for ((text, x) in listOf("E" to mid + flip * reach * 0.86f, (if (south) "N" else "S") to mid, "W" to mid - flip * reach * 0.86f)) {
            val t = measurer.measure(text, words)
            drawText(t, topLeft = Offset(x - t.size.width / 2f, ground + 6.dp.toPx()))
        }

        val moon = sky.moonAt(at)
        if (disc != null && moon.altitude > -4) clipRect(bottom = ground) {
            val c = spot(moon); val r = 19.dp.toPx()
            val night = ((-height + 2) / 8).coerceIn(0.0, 1.0).toFloat()
            if (night > 0f) drawCircle(
                Brush.radialGradient(listOf(Color(0xFFDDE6F5).copy(alpha = 0.22f * night), Color.Transparent), c, r * 3.4f), r * 3.4f, c,
            )
            drawImage(
                disc, dstOffset = IntOffset((c.x - r).roundToInt(), (c.y - r).roundToInt()),
                dstSize = IntSize((2 * r).roundToInt(), (2 * r).roundToInt()), alpha = 0.72f + 0.28f * night,
            )
        }
        sunDisc(sunAt, height, ground)
    }
}

private fun sunGlowOnLand(height: Double) = (1 - abs(height - 2) / 10).coerceIn(0.0, 1.0).toFloat()

private fun DrawScope.track(
    path: (Double) -> DomePoint, from: Double, to: Double, spot: (DomePoint) -> Offset,
    color: Color, width: Float = 1.5.dp.toPx(), dashed: Boolean = false,
) {
    val above = Path(); val below = Path()
    var last: Offset? = null; var wasUp = false
    var m = max(from, 0.0)
    while (true) {
        val p = path(m); val c = spot(p); val up = p.up >= 0
        val q = last
        if (q != null) (if (up) above else below).let {
            if (up != wasUp || it.isEmpty) it.moveTo(q.x, q.y)
            it.lineTo(c.x, c.y)
        }
        if (m >= to) break
        last = c; wasUp = up
        m = min(m + 8, to)
    }
    val stroke = Stroke(width, cap = StrokeCap.Round, pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 8.dp.toPx())) else null)
    drawPath(above, color, style = stroke)
    // Under the horizon the line is only a hint of where the light is going.
    if (!dashed) drawPath(below, color.copy(alpha = color.alpha * 0.55f), style = stroke)
}

/** Warm light pooled round the sun: wide and orange when it is low, small and white when it is high. */
private fun DrawScope.glow(c: Offset, height: Double, reach: Float, ground: Float) {
    if (height < -16) return
    val low = (1 - abs(height + 1) / 15).coerceIn(0.0, 1.0).toFloat()
    val tint = lerp(Color(0xFFFFF4D6), Color(0xFFFF9A4A), low)
    val at = Offset(c.x, min(c.y, ground))
    if (low > 0f) {
        val r = reach * 1.5f
        drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = 0.55f * low), tint.copy(alpha = 0.16f * low), Color.Transparent), at, r), r, at)
    }
    if (height > -1) {
        val r = reach * 0.62f
        drawCircle(
            Brush.radialGradient(0f to tint.copy(alpha = 0.75f), 0.18f to tint.copy(alpha = 0.32f), 1f to Color.Transparent, center = at, radius = r),
            r, at, blendMode = BlendMode.Screen,
        )
    }
}

private fun DrawScope.sunDisc(c: Offset, height: Double, ground: Float) {
    val r = 11.dp.toPx()
    val low = (1 - height / 14).coerceIn(0.0, 1.0).toFloat()
    val body = lerp(Color(0xFFFFFBEB), Color(0xFFFFC46B), low)
    clipRect(bottom = ground) {
        drawCircle(Brush.radialGradient(0f to Color.White, 0.6f to body, 1f to lerp(body, Color(0xFFFF9D4D), low * 0.6f), center = c, radius = r), r, c)
    }
    // Before dawn and after dusk an outline keeps its place under the ground.
    if (height > -20 && c.y + r > ground) clipRect(top = ground) {
        val a = ((height + 20) / 6).coerceIn(0.0, 1.0).toFloat()
        drawCircle(JantriGoldLight.copy(alpha = 0.20f * a), r, c)
        drawCircle(JantriGoldLight.copy(alpha = 0.75f * a), r, c, style = Stroke(1.2.dp.toPx()))
    }
}

/** Two low ridges, the far one hazier, catching the colour of a low sun. */
private class Ridges(val size: Size, ground: Float, density: Float) {
    val far = ridge(ground + 3 * density, 15 * density, 1.7)
    val near = ridge(ground + 4 * density, 7 * density, 4.1)

    private fun ridge(base: Float, rise: Float, seed: Double): Path = Path().apply {
        moveTo(0f, size.height)
        for (i in 0..90) {
            val u = i / 90.0 * 2 * PI
            val h = 0.5 + 0.26 * sin(u * 1.3 + seed) + 0.15 * sin(u * 3.1 + seed * 2) + 0.06 * sin(u * 7.7 + seed * 3) + 0.02 * sin(u * 19 + seed)
            lineTo(size.width * i / 90f, base - (h * rise).toFloat())
        }
        lineTo(size.width, size.height); close()
    }
}

private fun DrawScope.land(hills: Ridges, light: Light, ground: Float, warm: Float, sunX: Float) {
    val near = hills.near
    drawPath(hills.far, lerp(light.land, light.low, 0.34f))
    drawPath(near, Brush.verticalGradient(listOf(lerp(light.land, light.low, 0.10f), light.land, lerp(light.land, Color.Black, 0.35f)), ground, size.height))
    if (warm > 0f) {
        val r = size.width * 0.5f
        drawPath(near, Brush.radialGradient(listOf(Color(0xFFFFA25A).copy(alpha = 0.24f * warm), Color.Transparent), Offset(sunX, ground), r))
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

/** Fainter ones only fill the dark. They are scattered evenly, not charted, but turn with the rest. */
private val faint: FloatArray = java.util.Random(29).let { r ->
    FloatArray(420 * 3) { i ->
        when (i % 3) {
            0 -> r.nextFloat() * 24
            1 -> Math.toDegrees(asin(r.nextDouble() * 2 - 1)).toFloat()
            else -> 3.2f + r.nextFloat() * 2.2f
        }
    }
}

private fun DrawScope.stars(at: Instant, lat: Double, lng: Double, strength: Float, south: Boolean, spot: (DomePoint) -> Offset) {
    val days = at.toEpochMilli() / 86_400_000.0 - 10957.5
    val turn = 280.46061837 + 360.98564736629 * days + lng
    val sl = sin(Math.toRadians(lat)); val cl = cos(Math.toRadians(lat))
    // Points of one size and brightness are drawn together, a dozen calls instead of hundreds.
    val groups = HashMap<Int, MutableList<Offset>>()
    for (list in listOf(bright, faint)) for (i in list.indices step 3) {
        val h = Math.toRadians(turn - list[i] * 15.0); val d = Math.toRadians(list[i + 1].toDouble())
        val up = sl * sin(d) + cl * cos(d) * cos(h)
        if (up < 0.02) continue
        val north = cl * sin(d) - sl * cos(d) * cos(h)
        // Only the half of the sky being faced, or two skies would lie on top of each other.
        if ((north > 0) != south) continue
        val size = (5.6f - list[i + 2]).coerceIn(0.5f, 6f)
        val haze = (up * 4).coerceAtMost(1.0).toFloat()
        val key = (size * 2).roundToInt() * 10 + (haze * 4).roundToInt()
        groups.getOrPut(key) { ArrayList() } += spot(DomePoint(-cos(d) * sin(h), up, north))
    }
    for ((key, points) in groups) {
        val size = key / 10 / 2f; val haze = key % 10 / 4f
        drawPoints(
            points, PointMode.Points, Color.White.copy(alpha = (strength * haze * (0.28f + size * 0.13f)).coerceAtMost(1f)),
            (0.7f + size * 0.4f).dp.toPx(), StrokeCap.Round,
        )
    }
}
