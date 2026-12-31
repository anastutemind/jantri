package com.anaskhan.jantri.ui

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.EveningSky
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Pixels for the moon screen. Everything here is slow enough to belong off the main thread. */
object MoonRender {

    const val EYE = 0xFF35D08A.toInt()
    const val CLEAR = 0xFFF5C04A.toInt()
    const val AID = 0xFF58A6F0.toInt()
    /** Where nothing can be seen the photo falls into night, so the bright part is the answer. */
    private const val VEIL = 0xFF050A14.toInt()

    private val colors = intArrayOf(VEIL, AID, CLEAR, EYE)
    private val alphas = floatArrayOf(0.62f, 0.50f, 0.50f, 0.46f)
    private val levels = floatArrayOf(-0.96f, 2.00f, 5.65f)

    fun earth(res: Resources): Bitmap = BitmapFactory.decodeResource(res, R.drawable.earth)

    /** Pole to pole, for the globe. [earth] is the strip the visibility map uses. */
    fun earthWhole(res: Resources): Bitmap = BitmapFactory.decodeResource(res, R.drawable.earth_whole)

    @Volatile private var moonPhoto: Bitmap? = null
    fun moonTexture(res: Resources): Bitmap = moonPhoto ?: BitmapFactory.decodeResource(res, R.drawable.moon_surface).also { moonPhoto = it }

    /** The moon is drawn in several places and sizes, so its photograph is unpacked only once. */
    @Volatile private var unpacked: Pair<Bitmap, IntArray>? = null
    private fun pixels(b: Bitmap): IntArray = unpacked?.takeIf { it.first === b }?.second
        ?: IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height); unpacked = b to it }

    /** The visibility bands as a translucent layer the size of the map strip. */
    fun bands(field: EveningSky.Field, w: Int): Bitmap {
        val h = (w * (EveningSky.NORTH - EveningSky.SOUTH) / 360.0).toInt()
        val v = FloatArray(w * h)
        for (y in 0 until h) {
            val fy = y.toFloat() / (h - 1) * (field.rows - 1)
            val r = min(fy.toInt(), field.rows - 2); val ty = fy - r
            for (x in 0 until w) {
                val fx = x.toFloat() / (w - 1) * (field.cols - 1)
                val c = min(fx.toInt(), field.cols - 2); val tx = fx - c
                val i = r * field.cols + c
                val score = mix(field.v, i, field.cols, tx, ty)
                // No crescent, no colour, however wide the numbers say it would be.
                val gate = levels[0] + 1000f * mix(field.possible, i, field.cols, tx, ty)
                v[y * w + x] = min(score, gate)
            }
        }
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val s = v[i]
            val dx = abs(v[if (x < w - 1) i + 1 else i - 1] - s)
            val dy = abs(v[if (y < h - 1) i + w else i - w] - s)
            val slope = max(dx + dy, 1e-4f)
            var a = alphas[0]
            var red = chan(colors[0], 16); var green = chan(colors[0], 8); var blue = chan(colors[0], 0)
            var line = 0f
            for (k in levels.indices) {
                val d = (s - levels[k]) / slope
                val t = (d + 0.5f).coerceIn(0f, 1f)
                if (t > 0f) {
                    a += (alphas[k + 1] - a) * t
                    red += (chan(colors[k + 1], 16) - red) * t
                    green += (chan(colors[k + 1], 8) - green) * t
                    blue += (chan(colors[k + 1], 0) - blue) * t
                }
                // A cliff is the edge of the data near the poles, not a contour.
                if (slope < 1.5f) line = max(line, (1.6f - abs(d)).coerceIn(0f, 1f))
            }
            line *= 0.75f
            a += (0.9f - a) * line
            red += (255f - red) * line; green += (255f - green) * line; blue += (255f - blue) * line
            out[i] = ((a * 255).toInt() shl 24) or (red.toInt() shl 16) or (green.toInt() shl 8) or blue.toInt()
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * The moon as it hangs in the sky: real surface, lit from where the sun is.
     * [elongation] is its distance from the sun; the two angles are clockwise from up.
     */
    fun disc(texture: Bitmap, size: Int, elongation: Double, northAngle: Double, limbAngle: Double, twilight: Boolean = false, day: Boolean = false): Bitmap {
        val tw = texture.width; val th = texture.height
        val tex = pixels(texture)
        // By day a crescent under 44 degrees is drawn as one of 44, or it could not be told from the edge.
        val e = Math.toRadians(elongation.coerceIn(if (day) 44.0 else 0.5, 180.0))
        val limb = Math.toRadians(limbAngle); val north = Math.toRadians(northAngle)
        val sx = sin(e) * sin(limb); val sy = sin(e) * cos(limb); val sz = -cos(e)
        val cn = cos(north); val sn = sin(north)
        // White on a pale sky would be lost, so a thin crescent is gold by day.
        val gold = ((Math.toRadians(68.0) - e) / Math.toRadians(22.0)).coerceIn(0.0, 1.0)
        // A camera opens up for a thin crescent; without this it would be near black.
        val exposure = 1.0 / max(sin(min(e, PI / 2)), 0.05)
        val radius = size / 2.0 - 1.0
        val out = IntArray(size * size)
        val glow = FloatArray(size * size)
        for (py in 0 until size) for (px in 0 until size) {
            val x = (px + 0.5 - size / 2.0) / radius
            val y = (size / 2.0 - py - 0.5) / radius
            val rr = x * x + y * y
            val edge = ((1.0 - sqrt(rr)) * radius + 0.5).coerceIn(0.0, 1.0)
            if (edge <= 0.0) continue
            val z = sqrt(max(0.0, 1.0 - rr))
            // Undo the tilt so the seas sit where they do tonight.
            val mx = x * cn - y * sn
            val my = x * sn + y * cn
            val u = 0.5 + atan2(mx, z) / (2 * PI)
            val vv = 0.5 - asin(my.coerceIn(-1.0, 1.0)) / PI
            val tone = sample(tex, tw, th, u * tw, vv * th)
            // Low sun picks out the high ground, so craters stand up along the edge of night.
            val fall = x * sx + y * sy + z * sz
            val relief = if (fall < 0.45) (tone - sample(tex, tw, th, (u + sx * cn * 0.004) * tw, (vv - sy * 0.004) * th)) / 255.0 * 0.55 * (1 - fall / 0.45).coerceIn(0.0, 1.0) else 0.0
            val sun = max(0.0, (fall + relief * (fall + 0.06).coerceIn(0.0, 0.3)) * exposure).pow(0.55).coerceAtMost(1.0)
            val lit = tone * sun * 1.25
            glow[py * size + px] = (lit * edge).toFloat()
            val earthshine = tone * 0.13 * (1.0 - min(e / PI * 1.6, 1.0))
            val r = min(255.0, lit + earthshine * 0.80)
            val g = min(255.0, lit * 0.975 + earthshine * 0.92)
            val b = min(255.0, lit * 0.91 + earthshine * 1.15)
            // By day the lit part is a warm white with its seas, and the rest a quiet blue a little deeper than the sky.
            if (day) {
                val k = max(sun.coerceIn(0.0, 1.0).let { it * it * (3 - 2 * it) }, (fall / 0.16).coerceIn(0.0, 1.0).let { it * it * (3 - 2 * it) } * gold); val face = (tone / 255.0).pow(0.62)
                fun mix(dark: Double, light: Double) = (dark * (0.86 + 0.28 * face) * (1 - k) + light * (0.52 + 0.56 * face) * k).coerceIn(0.0, 255.0).toInt()
                // Beside a thin crescent the unlit part all but goes into the sky.
                val solid = edge * (1 - (1 - k) * gold * 0.72)
                out[py * size + px] = ((solid * 255).toInt() shl 24) or (mix(124.0, 255.0 - 33 * gold) shl 16) or (mix(138.0, 250.0 - 120 * gold) shl 8) or mix(166.0, 236.0 - 222 * gold); continue
            }
            // Against a bright sky the unlit part cannot be seen at all.
            if (!twilight) out[py * size + px] = ((edge * 255).toInt() shl 24) or (r.toInt() shl 16) or (g.toInt() shl 8) or b.toInt()
        }
        if (!day && (twilight || e < Math.toRadians(35.0))) bloom(out, glow, size)
        // Light only ever adds to the sky, so the colour stays white and only its strength varies.
        if (twilight) for (i in out.indices) out[i] = (out[i] and 0xFF000000.toInt()) or 0xFFF8E6
        return Bitmap.createBitmap(out, size, size, Bitmap.Config.ARGB_8888)
    }

    /** A hairline of sunlight spreads in the eye and in a lens; without it the crescent vanishes on a screen. */
    private fun bloom(out: IntArray, light: FloatArray, n: Int) {
        val r = max(1, n / 150)
        var a = light
        repeat(2) {
            for (vertical in listOf(false, true)) {
                val b = FloatArray(n * n)
                val step = if (vertical) n else 1
                val line = if (vertical) 1 else n
                for (j in 0 until n) {
                    var sum = 0f
                    for (i in -r until n) {
                        if (i + r < n) sum += a[j * line + (i + r) * step]
                        if (i - r - 1 >= 0) sum -= a[j * line + (i - r - 1) * step]
                        if (i >= 0) b[j * line + i * step] = sum / (2 * r + 1)
                    }
                }
                a = b
            }
        }
        val gain = 330f / max(1f, a.max())
        for (i in out.indices) {
            val g = min(255f, a[i] * gain)
            if (g < 1f) continue
            val c = out[i]
            fun up(shift: Int, k: Float) = min(255, ((c shr shift) and 0xFF) + (g * k).toInt())
            val alpha = max(c ushr 24, g.toInt())
            out[i] = (alpha shl 24) or (up(16, 1f) shl 16) or (up(8, 0.96f) shl 8) or up(0, 0.86f)
        }
    }

    private fun sample(t: IntArray, w: Int, h: Int, x: Double, y: Double): Double {
        val x0 = (x - 0.5).coerceIn(0.0, w - 2.0); val y0 = (y - 0.5).coerceIn(0.0, h - 2.0)
        val i = y0.toInt() * w + x0.toInt()
        val fx = x0 - x0.toInt(); val fy = y0 - y0.toInt()
        fun g(k: Int) = (t[k] and 0xFF).toDouble()
        return (g(i) * (1 - fx) + g(i + 1) * fx) * (1 - fy) + (g(i + w) * (1 - fx) + g(i + w + 1) * fx) * fy
    }

    private fun mix(a: FloatArray, i: Int, cols: Int, tx: Float, ty: Float): Float =
        (a[i] * (1 - tx) + a[i + 1] * tx) * (1 - ty) + (a[i + cols] * (1 - tx) + a[i + cols + 1] * tx) * ty

    private fun chan(c: Int, shift: Int): Float = ((c shr shift) and 0xFF).toFloat()
}
