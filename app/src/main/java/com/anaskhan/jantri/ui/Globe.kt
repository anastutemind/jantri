package com.anaskhan.jantri.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.core.Crescent
import com.anaskhan.jantri.core.Orbit
import com.anaskhan.jantri.core.SkyDay
import com.anaskhan.jantri.core.View3
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** The photograph wrapped round a ball, turned and lit afresh for every moment. */
internal class GlobeArt(earth: Bitmap, val size: Int, private val lng: Double) {
    private val w = earth.width; private val h = earth.height
    private val src = IntArray(w * h).also { earth.getPixels(it, 0, w, 0, 0, w, h) }
    private val radius = size / 2.0 * BALL
    /** Rows of the photograph by height above the equator, so no arcsine is needed per pixel. */
    private val rows = DoubleArray(2049) { (0.5 - asin((it / 1024.0 - 1).coerceIn(-1.0, 1.0)) / PI) * h - 0.5 }

    private fun ground(x: Double, y: Double, z: Double, eye: Orbit.Camera): Int {
        val r = eye.right; val u = eye.up; val o = eye.out
        val front = x * r.x + y * u.x + z * o.x; val east = x * r.y + y * u.y + z * o.y
        val pole = (x * r.z + y * u.z + z * o.z).coerceIn(-1.0, 1.0)
        val t = (pole + 1) * 1024; val i = t.toInt().coerceAtMost(2047)
        return pick(src, w, h, ((lng + turn(east, front) + 540) % 360) / 360 * w - 0.5, rows[i] + (rows[i + 1] - rows[i]) * (t - i))
    }

    /** atan2 in degrees, good to a hundredth of one and many times quicker. */
    private fun turn(y: Double, x: Double): Double {
        val ax = kotlin.math.abs(x); val ay = kotlin.math.abs(y)
        val q = min(ax, ay) / max(max(ax, ay), 1e-12); val s = q * q
        var a = ((-0.0464964749 * s + 0.15931422) * s - 0.327622764) * s * q + q
        if (ay > ax) a = PI / 2 - a
        if (x < 0) a = PI - a
        return Math.toDegrees(if (y < 0) -a else a)
    }

    /** The ball lit from [sun], with the air round its edge. */
    fun lit(sun: View3, eye: Orbit.Camera): Bitmap {
        val out = IntArray(size * size)
        // Halfway between the sun and the eye, where still water flashes.
        val hl = sqrt(sun.x * sun.x + sun.y * sun.y + (sun.z + 1) * (sun.z + 1)).coerceAtLeast(1e-6)
        val hx = sun.x / hl; val hy = sun.y / hl; val hz = (sun.z + 1) / hl
        for (py in 0 until size) for (px in 0 until size) {
            val x = (px + 0.5 - size / 2.0) / radius; val y = (size / 2.0 - py - 0.5) / radius
            val rr = x * x + y * y
            if (rr > 1.0 / (BALL * BALL)) continue
            val d = sqrt(rr); val i = py * size + px
            val edge = ((1 - d) * radius + 0.5).coerceIn(0.0, 1.0)
            val z = sqrt(max(0.0, 1 - rr))
            val k = if (d > 1) 1 / d else 1.0
            val facing = x * k * sun.x + y * k * sun.y + z * sun.z
            // Air carries light a little past the line where the ground goes dark.
            val air = ((facing + 0.22) / 0.55).coerceIn(0.0, 1.0)
            if (edge <= 0) {
                val fall = ((1 / BALL - d) / (1 / BALL - 1)).coerceIn(0.0, 1.0).pow(2.4)
                val a = fall * (0.10 + 0.72 * air)
                out[i] = argb(a * 255, 96.0, 164.0, 255.0)
                continue
            }
            val t = ((facing + 0.10) / 0.34).coerceIn(0.0, 1.0)
            val day = t * t * (3 - 2 * t) * (0.62 + 0.38 * facing.coerceAtLeast(0.0))
            val rim = (1 - z).pow(3.0)
            val c = ground(x * k, y * k, z, eye)
            val r0 = (c shr 16 and 255).toDouble(); val g0 = (c shr 8 and 255).toDouble(); val b0 = (c and 255).toDouble()
            // Low sun reddens the ground along the line between day and night.
            val dusk = (1 - kotlin.math.abs(facing - 0.06) / 0.16).coerceIn(0.0, 1.0) * 0.35
            var r = r0 * (day * 1.45 + 0.085) + 4 + 60 * dusk
            var g = g0 * (day * 1.42 + 0.105) + 8 + 24 * dusk
            var b = b0 * (day * 1.36 + 0.16) + 18
            if (b0 > r0 * 1.5 && b0 < 130) {
                val s = (x * hx + y * hy + z * hz).coerceAtLeast(0.0).pow(70.0) * 105 * t
                r += s; g += s * 0.96; b += s * 0.86
            }
            val haze = rim * (0.12 + 0.75 * air)
            r += (120 - r) * haze; g += (180 - g) * haze; b += (255 - b) * haze
            out[i] = argb(if (edge < 1) 255 * max(edge, 0.10 + 0.72 * air) else 255.0, r, g, b)
        }
        return Bitmap.createBitmap(out, size, size, Bitmap.Config.ARGB_8888)
    }

    private fun argb(a: Double, r: Double, g: Double, b: Double) =
        (a.toInt().coerceIn(0, 255) shl 24) or (r.toInt().coerceIn(0, 255) shl 16) or (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)

    private fun pick(s: IntArray, w: Int, h: Int, x: Double, y: Double): Int {
        val x0 = kotlin.math.floor(x).toInt(); val y0 = y.coerceIn(0.0, h - 1.001).toInt()
        val fx = x - x0; val fy = (y - y0).coerceIn(0.0, 1.0)
        val a = Math.floorMod(x0, w); val b = (a + 1) % w
        val p = s[y0 * w + a]; val q = s[y0 * w + b]; val m = s[(y0 + 1) * w + a]; val n = s[(y0 + 1) * w + b]
        fun ch(sh: Int): Int {
            val top = (p shr sh and 255) * (1 - fx) + (q shr sh and 255) * fx
            val low = (m shr sh and 255) * (1 - fx) + (n shr sh and 255) * fx
            return (top * (1 - fy) + low * fy).toInt()
        }
        return (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    companion object {
        /** Share of the picture the ball fills; the rest is air. */
        const val BALL = 0.9
    }
}

private val specks: List<Offset> = java.util.Random(11).let { r -> List(150) { Offset(r.nextFloat(), r.nextFloat()) } }

/** What to write beside a body: its name and when it next rises or sets. */
internal class Tag(val name: String, val next: String)

/**
 * The whole Earth as it is lit at [minute]. The sun and the moon each travel on their own
 * tilted ring, drawn from the real planes of their paths, and stand in their true directions.
 */
@Composable
internal fun GlobeCanvas(
    sky: SkyDay?, minute: () -> Double, moonTexture: Bitmap?, lat: Double, lng: Double, homeName: String,
    tags: (Double) -> Pair<Tag, Tag>, modifier: Modifier,
) {
    val context = LocalContext.current
    val scene = LocalScene.current
    val measurer = rememberTextMeasurer(32)
    val font = MaterialTheme.typography.labelSmall
    val orbit = remember(lat, lng) { Orbit(lat, lng) }
    val art by produceState<GlobeArt?>(null, lat, lng) {
        value = withContext(Dispatchers.Default) { GlobeArt(MoonRender.earthWhole(context.resources), 440, lng) }
    }
    val kept = remember { mutableMapOf<String, Int>() }
    var ball by remember { mutableStateOf<ImageBitmap?>(null) }
    var moon by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(art, sky) {
        val a = art; val s = sky
        // Three minutes of sun is under a degree. Conflated, so a fast drag skips hours instead of queueing them.
        if (a != null && s != null) snapshotFlow { (minute() / 3).toInt() }.conflate().collect { step ->
            ball = withContext(Dispatchers.Default) { orbit.camera(s.start.plusSeconds(step * 180L)).let { a.lit(it.view(s.sunAt(step * 3.0)), it) }.asImageBitmap() }
        }
    }
    LaunchedEffect(moonTexture, sky) {
        val t = moonTexture; val s = sky
        if (t != null && s != null) snapshotFlow { (minute() / 30).toInt() }.conflate().collect { step ->
            moon = withContext(Dispatchers.Default) {
                val at = step * 30.0
                val phase = Crescent.phaseDegrees(s.start.plusSeconds(step * 1800L))
                val eye = orbit.camera(s.start.plusSeconds(step * 1800L)); val m = eye.view(s.moonAt(at)); val sun = eye.view(s.sunAt(at))
                val towards = Math.toDegrees(atan2(sun.x - m.x, sun.y - m.y))
                MoonRender.disc(t, 130, if (phase > 180) 360 - phase else phase, 0.0, towards).asImageBitmap()
            }
        }
    }
    Canvas(modifier) {
        val space = SCENE.toPx()
        drawRect(Brush.verticalGradient(listOf(scene.top, scene.mid, scene.low), endY = space))
        if (scene.dark) {
            drawPoints(specks.map { Offset(it.x * size.width, it.y * space) }, PointMode.Points, Color.White.copy(alpha = 0.30f), 1.2.dp.toPx(), StrokeCap.Round)
            drawPoints(specks.take(24).map { Offset(it.y * size.width, it.x * space) }, PointMode.Points, Color.White.copy(alpha = 0.65f), 1.9.dp.toPx(), StrokeCap.Round)
        }
        val s = sky ?: return@Canvas
        val far = min(size.width / 2 - 30.dp.toPx(), 158.dp.toPx())
        val near = far * 0.45f
        val mid = far * 0.72f
        val c = Offset(size.width / 2, space - 146.dp.toPx())
        fun spot(v: View3, r: Float) = Offset(c.x + (v.x * r).toFloat(), c.y - (v.y * r).toFloat())
        val at = minute()
        val instant = s.start.plusMillis((at * 60_000).toLong())
        val eye = orbit.camera(instant)
        val sun = eye.view(s.sunAt(at)); val luna = eye.view(s.moonAt(at))
        val sunSpot = spot(sun, far); val moonSpot = spot(luna, mid)

        val rings = listOf(
            Triple(Orbit.circle(eye.sunAxis), far, scene.sunRing), Triple(Orbit.circle(eye.moonAxis), mid, scene.moonRing),
        )
        // The far half of each ring first, then the Earth, then the near half.
        fun half(front: Boolean) = rings.forEach { (ring, r, colour) ->
            val path = Path()
            for (k in 1 until ring.size) if ((ring[k].z + ring[k - 1].z >= 0) == front) {
                val a = spot(ring[k - 1], r); val b = spot(ring[k], r)
                path.moveTo(a.x, a.y); path.lineTo(b.x, b.y)
            }
            drawPath(path, colour.copy(alpha = if (front) 0.85f else 0.30f), style = Stroke((if (front) 1.6.dp else 1.1.dp).toPx(), cap = StrokeCap.Round))
        }
        val r11 = 13.dp.toPx()
        // Below the heading, above the edge.
        val labels = Labels(kept, androidx.compose.ui.geometry.Rect(8.dp.toPx(), 96.dp.toPx(), size.width - 8.dp.toPx(), space - 6.dp.toPx()), 6.dp.toPx())
        rings.forEach { (ring, r, _) -> labels.line(ring.map { spot(it, r) }) }
        labels.disc(sunSpot, r11 + 3.dp.toPx()); labels.disc(moonSpot, r11 + 2.dp.toPx())
        half(false)
        if (sun.z < 0) sunInSpace(sunSpot, far)
        if (luna.z < 0) moon?.let { moonInSpace(it, moonSpot) }
        ball?.let {
            val r = near / GlobeArt.BALL.toFloat()
            drawImage(
                it, dstOffset = IntOffset((c.x - r).roundToInt(), (c.y - r).roundToInt()),
                dstSize = IntSize((2 * r).roundToInt(), (2 * r).roundToInt()),
            )
        }
        // Behind the Earth the moon still shows, as an outline, so it is never lost.
        val hidden = luna.z < 0 && (moonSpot - c).getDistance() < near + 8.dp.toPx()
        if (hidden) {
            drawCircle(Color.White.copy(alpha = 0.22f), 11.dp.toPx(), moonSpot)
            drawCircle(Color.White.copy(alpha = 0.9f), 11.dp.toPx(), moonSpot, style = Stroke(1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))))
        }
        val home = Offset(c.x + (eye.home.x * near).toFloat(), c.y - (eye.home.y * near).toFloat())
        drawCircle(Color.Black.copy(alpha = 0.45f), 6.dp.toPx(), home)
        drawCircle(Color.White, 4.6.dp.toPx(), home)
        drawCircle(Color(0xFFE0483B), 3.2.dp.toPx(), home)
        val name = measurer.measure(
            homeName, font.copy(color = Color.White, shadow = androidx.compose.ui.graphics.Shadow(Color.Black, Offset.Zero, 8f)), maxLines = 1,
        )
        labels.disc(home, 6.dp.toPx())
        drawText(name, topLeft = labels.place("home", home, name.size.width.toFloat(), name.size.height.toFloat(), 8.dp.toPx()).topLeft)
        labels.disc(c, near + 2.dp.toPx())
        half(true)
        if (sun.z >= 0) sunInSpace(sunSpot, far)
        if (luna.z >= 0) moon?.let { moonInSpace(it, moonSpot) }

        val (sunTag, moonTag) = tags(at)
        for ((tag, p) in listOf(sunTag to sunSpot, moonTag to moonSpot)) {
            val t = measurer.measure("${tag.name}\n${tag.next}", font.copy(color = scene.ink, textAlign = TextAlign.Center))
            val pad = 5.dp.toPx()
            val box = labels.place(tag.name, p, t.size.width + pad * 2, t.size.height + pad * 2 / 3, 16.dp.toPx())
            drawRoundRect(scene.card.copy(alpha = 0.72f), box.topLeft, box.size, CornerRadius(8.dp.toPx()))
            drawText(t, topLeft = Offset(box.left + pad, box.top + pad / 3))
        }
    }
}

private fun DrawScope.sunInSpace(c: Offset, far: Float) {
    val wide = far * 0.42f
    drawCircle(Brush.radialGradient(0f to Color(0xCCFFD98A), 0.2f to Color(0x66FFC04D), 0.55f to Color(0x1AFFA63D), 1f to Color.Transparent, center = c, radius = wide), wide, c)
    val r = 13.dp.toPx()
    drawCircle(Brush.radialGradient(0f to Color(0xFFFFFBEA), 0.5f to Color(0xFFFFE08A), 1f to Color(0xFFFFB52E), center = c, radius = r), r, c)
}

private fun DrawScope.moonInSpace(disc: ImageBitmap, c: Offset) {
    val r = 11.dp.toPx()
    drawCircle(Color(0xFF0A1020), r + 1.5.dp.toPx(), c)
    drawImage(disc, dstOffset = IntOffset((c.x - r).roundToInt(), (c.y - r).roundToInt()), dstSize = IntSize((2 * r).roundToInt(), (2 * r).roundToInt()))
    drawCircle(Color.White.copy(alpha = 0.45f), r + 1.dp.toPx(), c, style = Stroke(1.dp.toPx()))
}
