package com.anaskhan.jantri.ui

import android.content.res.Resources
import android.graphics.Bitmap
import com.anaskhan.jantri.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.lang.ref.SoftReference
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Globes and maps in the designs' own materials, turned to any place. Each is worked out once, away from the
 * screen's own thread, from one small map of where land is.
 */
internal object PlaceArt {
    /** A globe of painted clay or stone: the sea and the land on it, how far the place stands above its middle, and the light it stands in. */
    class Globe(val sea: Long, val seaTo: Long, val land: Long, val landTo: Long, val lift: Double, val light: Int)

    val lapis = Globe(0xFF12287E, 0xFF2A4CB8, 0xFFCB9040, 0xFFF2C878, 6.0, R.drawable.place_light_t)
    val clay = Globe(0xFF285688, 0xFF2F6199, 0xFFEADBC4, 0xFFF5E8D4, 4.0, R.drawable.place_light_z_light)
    val clayDark = Globe(0xFF456070, 0xFF4F6C7C, 0xFFD89F36, 0xFFE8B348, 4.0, R.drawable.place_light_z)

    /** A flat map of raised land: [span] degrees from the place to its rim. What is not land is left open, but for the shadow the land throws. It is cut straight at [foot], clear of the words below. */
    class Map(val land: Long, val span: Double, val right: Float, val down: Float, val dark: Float, val lit: Float, val foot: Double = 9.0)

    val stone = Map(0xFFF3EEE3, 24.0, -3.2f, -1.6f, 0.34f, 0.10f)
    val stoneDark = Map(0xFF73797C, 24.0, -3.2f, -1.6f, 0.55f, 0.16f)
    val wall = Map(0xFFEFE9DD, 30.0, 8f, 9f, 0.42f, 0.07f, 0.64)
    val wallDark = Map(0xFF7A4A39, 30.0, 8f, 9f, 0.62f, 0.14f, 0.64)

    @Volatile private var held = SoftReference<EarthArt.Grey>(null)
    private fun ground(res: Resources) = held.get() ?: EarthArt.Grey.read(res, R.drawable.place_land).also { held = SoftReference(it) }

    private val kept = object : LinkedHashMap<String, Bitmap>(4, 0.75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Bitmap>) = size > 3 }
    private suspend fun once(key: String, make: suspend () -> Bitmap): Bitmap = synchronized(kept) { kept[key] } ?: withContext(Dispatchers.Default) { make() }.also { synchronized(kept) { kept[key] = it } }

    private suspend fun rows(n: Int, work: (Int) -> Unit) = coroutineScope { (0 until 8).map { k -> async(Dispatchers.Default) { for (y in n * k / 8 until n * (k + 1) / 8) work(y) } }.awaitAll() }

    private val linear = FloatArray(256) { (it / 255.0).pow(2.2).toFloat() }
    private val screen = IntArray(4096) { ((it / 4095.0).pow(1 / 2.2) * 255).roundToInt() }
    private fun byte(v: Float) = screen[(v.coerceIn(0f, 1f) * 4095).toInt()]
    private fun part(c: Long, shift: Int) = linear[(c shr shift and 255).toInt()]
    private fun smooth(v: Float, from: Float, to: Float): Float { val t = ((v - from) / (to - from)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

    private fun hash(x: Int, y: Int, z: Int): Float { var h = x * 374761393 + y * 668265263 + z * 1274126177; h = (h xor (h ushr 13)) * 1103515245; return ((h xor (h ushr 16)) and 0xFFFF) / 65535f }
    private fun blot(x: Float, y: Float, z: Float): Float {
        val i = floor(x).toInt(); val j = floor(y).toInt(); val k = floor(z).toInt(); var a = x - i; var b = y - j; var c = z - k; a = a * a * (3 - 2 * a); b = b * b * (3 - 2 * b); c = c * c * (3 - 2 * c)
        fun row(j: Int, k: Int) = hash(i, j, k) * (1 - a) + hash(i + 1, j, k) * a
        return (row(j, k) * (1 - b) + row(j + 1, k) * b) * (1 - c) + (row(j, k + 1) * (1 - b) + row(j + 1, k + 1) * b) * c
    }
    /** Uneven paint, nought to one. */
    private fun paint(x: Float, y: Float, z: Float): Float { var s = 0f; var k = 0.5f; var f = 1f; repeat(5) { s += blot(x * f + it * 17, y * f, z * f) * k; k *= 0.55f; f *= 2.05f }; return ((s / 0.96f - 0.5f) * 1.9f + 0.5f).coerceIn(0f, 1f) }

    /** The globe [side] pixels across, looking at the place from in front. */
    suspend fun globe(res: Resources, g: Globe, lat: Double, lng: Double, side: Int): Bitmap = once("g ${g.light} $lat $lng $side") {
        val map = ground(res); val light = EarthArt.Sheet.read(res, g.light); val r = side / 2f - 1; val t = Math.toRadians(lat - g.lift); val ct = cos(t); val st = sin(t)
        val land = FloatArray(side * side); val out = IntArray(side * side)
        rows(side) { y -> for (x in 0 until side) {
            val nx = (x + 0.5 - side / 2.0) / r; val ny = -(y + 0.5 - side / 2.0) / r; var d = nx * nx + ny * ny; val s = if (d > 1) { val k = 1 / sqrt(d); d = 1.0; k } else 1.0
            val nz = sqrt(1 - d); val yy = ny * s * ct + nz * st; val zz = -ny * s * st + nz * ct
            val la = asin(yy.coerceIn(-1.0, 1.0)); val lo = Math.toRadians(lng) + atan2(nx * s, zz)
            land[y * side + x] = smooth(map.one(lo / (2 * Math.PI) + 0.5, 0.5 - la / Math.PI, 0.0, 1.0).toFloat(), 0.42f, 0.58f)
        } }
        // The land stands a little proud of the sea: its edge towards the light is bright, and it throws a thin shadow on the other side.
        val one = side / 340f; fun at(x: Int, y: Int, k: Float) = land[(y - (k * one).roundToInt()).coerceIn(0, side - 1) * side + (x - (k * one).roundToInt()).coerceIn(0, side - 1)]
        rows(side) { y -> for (x in 0 until side) {
            val dx = x + 0.5f - side / 2f; val dy = y + 0.5f - side / 2f; val far = hypot(dx, dy); val edge = (r - far + 0.5f).coerceIn(0f, 1f); if (edge <= 0f) continue
            val h = land[y * side + x]; val nx = dx / r; val ny = -dy / r; val nz = sqrt(max(0f, 1 - nx * nx - ny * ny))
            val ly = ny * ct.toFloat() + nz * st.toFloat(); val lz = -ny * st.toFloat() + nz * ct.toFloat(); val turn = Math.toRadians(lng).toFloat(); val wx = nx * cos(turn) + lz * sin(turn); val wz = lz * cos(turn) - nx * sin(turn)
            val p = paint(wx * 2.6f + 9, ly * 2.6f + 9, wz * 2.6f + 9); val q = paint(wx * 5f + 40, ly * 5f + 9, wz * 5f + 9)
            val slope = h - at(x, y, 1.6f); val cast = max(at(x, y, 1.2f), at(x, y, 2.4f)) * (1 - h)
            val u = ((x + 0.5f) * light.w / side - 0.5f).coerceIn(0f, light.w - 1.001f); val v = ((y + 0.5f) * light.h / side - 0.5f).coerceIn(0f, light.h - 1.001f); val i = u.toInt(); val j = v.toInt(); val fu = u - i; val fv = v - j
            val a = light.p[j * light.w + i]; val b = light.p[j * light.w + i + 1]; val c = light.p[(j + 1) * light.w + i]; val d = light.p[(j + 1) * light.w + i + 1]
            val grain = (hash(x, y, 7) - 0.5f) * 0.05f; val k = (1 + 0.42f * slope) * (1 - 0.46f * cast) * (1 + grain) * 2f
            fun one(shift: Int): Int {
                val shine = (linear[a shr shift and 255] * (1 - fu) + linear[b shr shift and 255] * fu) * (1 - fv) + (linear[c shr shift and 255] * (1 - fu) + linear[d shr shift and 255] * fu) * fv
                val sea = part(g.sea, shift) * (1 - p) + part(g.seaTo, shift) * p; val dry = part(g.land, shift) * (1 - q) + part(g.landTo, shift) * q
                val z = (sea * (1 - h) + dry * h) * shine * k; return byte(if (z > 0.8f) 0.8f + 0.2f * (1 - 1 / (1 + (z - 0.8f) * 5)) else z)
            }
            out[y * side + x] = ((edge * 255).roundToInt() shl 24) or (one(16) shl 16) or (one(8) shl 8) or one(0)
        } }
        Bitmap.createBitmap(out, side, side, Bitmap.Config.ARGB_8888)
    }

    /** The flat map [side] pixels across with the place at its middle, drawn at [px] pixels to one of the design's own units. */
    suspend fun map(res: Resources, m: Map, lat: Double, lng: Double, side: Int, px: Float): Bitmap = once("m ${m.land} $lat $lng $side") {
        val map = ground(res); val land = FloatArray(side * side); val out = IntArray(side * side); val pad = PAD * px; val r = side / 2f - pad; val a0 = Math.toRadians(lat); val sa = sin(a0); val ca = cos(a0)
        rows(side) { y -> for (x in 0 until side) {
            val nx = (x + 0.5 - side / 2.0) / r; val ny = -(y + 0.5 - side / 2.0) / r; val rr = max(1e-6, hypot(nx, ny)); if (rr > 1.02) continue
            val c = Math.toRadians(rr * m.span); val s = sin(c); val co = cos(c); val la = asin((co * sa + ny * s * ca / rr).coerceIn(-1.0, 1.0)); val lo = Math.toRadians(lng) + atan2(nx * s, rr * ca * co - ny * sa * s)
            val rim = (min(1 - rr, m.foot + ny) * r + 0.5).coerceIn(0.0, 1.0).toFloat()
            land[y * side + x] = smooth(map.one(lo / (2 * Math.PI) + 0.5, 0.5 - la / Math.PI, 0.0, 1.0).toFloat(), 0.44f, 0.56f) * rim
        } }
        // Soft shadow: the land's own shape, moved away from the light and blurred the more the thicker it is.
        val wide = max(1, (max(abs(m.right), abs(m.down)) * 0.32f * px).roundToInt()); val blur = soften(land, side, wide); val ox = (m.right * px).roundToInt(); val oy = (m.down * px).roundToInt(); val e = max(1, (0.9f * px).roundToInt())
        val lx = if (m.right > 0) 1 else -1; val ly = if (m.down > 0) 1 else -1
        rows(side) { y -> for (x in 0 until side) {
            val h = land[y * side + x]; fun at(f: FloatArray, dx: Int, dy: Int): Float { val i = x - dx; val j = y - dy; return if (i in 0 until side && j in 0 until side) f[j * side + i] else 0f }
            // Three steps of the way, so that the shadow starts at the foot of the land.
            val shade = max(max(at(blur, ox, oy), at(blur, ox * 2 / 3, oy * 2 / 3) * 0.97f), at(blur, ox / 3, oy / 3) * 0.95f) * m.dark * (1 - h); val alpha = h + shade; if (alpha <= 0.002f) continue
            val slope = at(land, 0, 0) - at(land, lx * e, ly * e); val back = at(land, 0, 0) - at(land, -lx * e, -ly * e)
            val p = paint(x / px / 46f + 3, y / px / 46f + 3, 2f); val k = (1 + m.lit * 2.2f * slope.coerceAtLeast(0f) - 0.30f * back.coerceAtLeast(0f)) * (0.93f + 0.13f * p) * (1 + (hash(x, y, 3) - 0.5f) * 0.045f) * h / alpha
            fun one(shift: Int) = byte(part(m.land, shift) * k)
            out[y * side + x] = ((alpha.coerceAtMost(1f) * 255).roundToInt() shl 24) or (one(16) shl 16) or (one(8) shl 8) or one(0)
        } }
        Bitmap.createBitmap(out, side, side, Bitmap.Config.ARGB_8888)
    }
    /** Room round the map for its shadow, in the design's units. */
    const val PAD = 14f

    private fun soften(a: FloatArray, n: Int, r: Int): FloatArray {
        var from = a; repeat(2) { from = slide(slide(from, n, r, 1, n), n, r, n, 1) }; return from
    }
    private fun slide(a: FloatArray, n: Int, r: Int, step: Int, line: Int): FloatArray {
        val out = FloatArray(n * n); val all = 2f * r + 1
        for (l in 0 until n) { val o = l * line; var s = 0f; for (i in 0..r.coerceAtMost(n - 1)) s += a[o + i * step]; for (i in 0 until n) { out[o + i * step] = s / all; if (i + r + 1 < n) s += a[o + (i + r + 1) * step]; if (i - r >= 0) s -= a[o + (i - r) * step] } }
        return out
    }
}
