package com.anaskhan.jantri.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

/**
 * The photograph wrapped round a ball. Which piece of ground each pixel shows is worked
 * out once for a place; after that a new hour only changes the light.
 */
internal class GlobeArt(earth: Bitmap, val size: Int, lng: Double, tilt: Double) {
    private val ground = IntArray(size * size)
    private val sea = BooleanArray(size * size)
    private val radius = size / 2.0 * BALL

    init {
        val w = earth.width; val h = earth.height
        val src = IntArray(w * h).also { earth.getPixels(it, 0, w, 0, 0, w, h) }
        val st = sin(Math.toRadians(tilt)); val ct = cos(Math.toRadians(tilt))
        for (py in 0 until size) for (px in 0 until size) {
            val x = (px + 0.5 - size / 2.0) / radius; val y = (size / 2.0 - py - 0.5) / radius
            val rr = x * x + y * y
            if (rr > 1.02) continue
            val k = if (rr > 1) 1 / sqrt(rr) else 1.0
            val z = sqrt(max(0.0, 1 - rr))
            val pole = y * k * ct + z * st; val front = z * ct - y * k * st
            val u = ((lng + Math.toDegrees(atan2(x * k, front)) + 540) % 360) / 360 * w
            val v = (0.5 - asin(pole.coerceIn(-1.0, 1.0)) / PI) * h
            val c = pick(src, w, h, u - 0.5, v - 0.5)
            ground[py * size + px] = c
            val r = c shr 16 and 255; val b = c and 255
            sea[py * size + px] = b > r * 1.5 && b < 130
        }
    }

    /** The ball lit from [sun], with the air round its edge. */
    fun lit(sun: View3): Bitmap {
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
            val c = ground[i]
            val r0 = (c shr 16 and 255).toDouble(); val g0 = (c shr 8 and 255).toDouble(); val b0 = (c and 255).toDouble()
            // Low sun reddens the ground along the line between day and night.
            val dusk = (1 - kotlin.math.abs(facing - 0.06) / 0.16).coerceIn(0.0, 1.0) * 0.35
            var r = r0 * (day * 1.45 + 0.085) + 4 + 60 * dusk
            var g = g0 * (day * 1.42 + 0.105) + 8 + 24 * dusk
            var b = b0 * (day * 1.36 + 0.16) + 18
            if (sea[i]) {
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

/** Height of the space view above the countdown. */
internal val SPACE = 356.dp

private val specks: List<Offset> = java.util.Random(11).let { r -> List(150) { Offset(r.nextFloat(), r.nextFloat()) } }

/** The whole Earth as it is lit at [minute], with the sun and moon on the sides of it where they really are. */
@Composable
internal fun GlobeCanvas(sky: SkyDay?, minute: () -> Double, moonTexture: Bitmap?, lat: Double, lng: Double, homeName: String, modifier: Modifier) {
    val context = LocalContext.current
    val measurer = rememberTextMeasurer()
    val orbit = remember(lat) { Orbit(lat) }
    val art by produceState<GlobeArt?>(null, lat, lng) {
        value = withContext(Dispatchers.Default) { GlobeArt(MoonRender.earthWhole(context.resources), 560, lng, orbit.tilt) }
    }
    var ball by remember { mutableStateOf<ImageBitmap?>(null) }
    var moon by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(art, sky) {
        val a = art; val s = sky
        // Three minutes of sun is under a degree. Conflated, so a fast drag skips hours instead of queueing them.
        if (a != null && s != null) snapshotFlow { (minute() / 3).toInt() }.conflate().collect { step ->
            ball = withContext(Dispatchers.Default) { a.lit(orbit.view(s.sunAt(step * 3.0))).asImageBitmap() }
        }
    }
    LaunchedEffect(moonTexture, sky) {
        val t = moonTexture; val s = sky
        if (t != null && s != null) snapshotFlow { (minute() / 30).toInt() }.conflate().collect { step ->
            moon = withContext(Dispatchers.Default) {
                val at = step * 30.0
                val phase = Crescent.phaseDegrees(s.start.plusSeconds(step * 1800L))
                val m = orbit.ring(s.moonAt(at)); val sun = orbit.ring(s.sunAt(at))
                val towards = Math.toDegrees(atan2(sun.x - m.x, sun.y - m.y))
                MoonRender.disc(t, 130, if (phase > 180) 360 - phase else phase, 0.0, towards).asImageBitmap()
            }
        }
    }
    Canvas(modifier) {
        val space = SPACE.toPx()
        drawRect(Brush.verticalGradient(listOf(Color(0xFF03060F), Color(0xFF081124), Color(0xFF060B16))))
        drawPoints(specks.map { Offset(it.x * size.width, it.y * space) }, PointMode.Points, Color.White.copy(alpha = 0.32f), 1.2.dp.toPx(), StrokeCap.Round)
        drawPoints(specks.take(24).map { Offset(it.y * size.width, it.x * space) }, PointMode.Points, Color.White.copy(alpha = 0.7f), 1.9.dp.toPx(), StrokeCap.Round)
        val s = sky ?: return@Canvas
        val far = min(size.width / 2 - 24.dp.toPx(), 152.dp.toPx())
        val near = far * 0.60f
        val c = Offset(size.width / 2, space - far * 0.71f - 30.dp.toPx())
        fun spot(v: View3) = Offset(c.x + (v.x * far).toFloat(), c.y - (v.y * far).toFloat())
        val at = minute()
        val sun = orbit.ring(s.sunAt(at)); val luna = orbit.ring(s.moonAt(at))

        // The ring they travel on: the half behind the Earth first.
        val tall = far * sin(Math.toRadians(Orbit.TILT)).toFloat()
        fun half(front: Boolean) = drawArc(
            Color.White.copy(alpha = if (front) 0.30f else 0.14f), if (front == lat >= 0) 0f else 180f, 180f, false,
            Offset(c.x - far, c.y - tall), Size(far * 2, tall * 2), style = Stroke(1.dp.toPx()),
        )
        fun sunHere() = sunInSpace(spot(sun), far)
        fun moonHere() { moon?.let { moonInSpace(it, spot(luna)) } }
        half(false)
        if (sun.z < 0) sunHere()
        if (luna.z < 0) moonHere()
        ball?.let {
            val r = near / GlobeArt.BALL.toFloat()
            drawImage(
                it, dstOffset = IntOffset((c.x - r).roundToInt(), (c.y - r).roundToInt()),
                dstSize = IntSize((2 * r).roundToInt(), (2 * r).roundToInt()),
            )
        }
        val home = Offset(c.x + (orbit.home.x * near).toFloat(), c.y - (orbit.home.y * near).toFloat())
        drawCircle(Color.Black.copy(alpha = 0.45f), 6.5.dp.toPx(), home)
        drawCircle(Color.White, 5.dp.toPx(), home)
        drawCircle(Color(0xFFE0483B), 3.5.dp.toPx(), home)
        val name = measurer.measure(
            homeName, TextStyle(
                color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                shadow = androidx.compose.ui.graphics.Shadow(Color.Black, Offset.Zero, 8f),
            ), maxLines = 1,
        )
        drawText(name, topLeft = Offset(home.x + 9.dp.toPx(), home.y - name.size.height / 2f))
        half(true)
        if (sun.z >= 0) sunHere()
        if (luna.z >= 0) moonHere()
        val words = TextStyle(color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        for ((text, v) in listOf("Sun" to sun, "Moon" to luna)) {
            val t = measurer.measure(text, words); val p = spot(v)
            // Two bodies side by side at new moon would print over each other.
            val close = (spot(sun) - spot(luna)).getDistance() < 40.dp.toPx()
            val drop = if (close && text == "Moon") -34.dp.toPx() else 17.dp.toPx()
            drawText(t, topLeft = Offset((p.x - t.size.width / 2f).coerceIn(4f, size.width - t.size.width - 4f), p.y + drop))
        }
    }
}

private fun DrawScope.sunInSpace(c: Offset, far: Float) {
    val wide = far * 0.55f
    drawCircle(Brush.radialGradient(0f to Color(0xCCFFE9B8), 0.16f to Color(0x66FFC766), 0.5f to Color(0x1AFFA63D), 1f to Color.Transparent, center = c, radius = wide), wide, c)
    val r = 13.dp.toPx()
    drawCircle(Brush.radialGradient(0f to Color.White, 0.55f to Color(0xFFFFF3CF), 1f to Color(0xFFFFCB66), center = c, radius = r), r, c)
}

private fun DrawScope.moonInSpace(disc: ImageBitmap, c: Offset) {
    val r = 12.dp.toPx()
    drawCircle(Color(0xFF0A1020), r, c)
    drawImage(disc, dstOffset = IntOffset((c.x - r).roundToInt(), (c.y - r).roundToInt()), dstSize = IntSize((2 * r).roundToInt(), (2 * r).roundToInt()))
    drawCircle(Color.White.copy(alpha = 0.35f), r, c, style = Stroke(0.8.dp.toPx()))
}
