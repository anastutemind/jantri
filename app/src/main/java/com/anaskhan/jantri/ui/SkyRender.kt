package com.anaskhan.jantri.ui

import android.graphics.Bitmap
import com.anaskhan.jantri.core.Crescent
import com.anaskhan.jantri.core.DomePoint
import com.anaskhan.jantri.core.SkyDay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The view across a lake towards the sun or the moon, with the light worked out rather than painted:
 * sunlight is followed through the air, and what is scattered towards the eye gives the colour of the sky.
 * Everything here is slow enough to belong off the main thread.
 */
internal object SkyRender {
    private const val EARTH = 6_360_000.0
    private const val TOP = 6_420_000.0
    /** How strongly clean air scatters red, green and blue, and how much ozone takes from each. */
    private val air = doubleArrayOf(5.8e-6, 13.5e-6, 33.1e-6)
    private val ozone = doubleArrayOf(1.15e-6, 2.35e-6, 0.10e-6)
    private const val HAZE = 5.5e-6
    private const val BACK = 0.78

    private const val ACROSS = 96.0
    /** Share of the picture above the water line. */
    const val SKYLINE = 0.74f

    /** What the eye opens up to as the light goes, by the sun's height. */
    private val exposure = listOf(-18.0 to 8.6, -12.0 to 8.6, -9.0 to 7.6, -6.0 to 5.75, -3.0 to 4.35, 0.0 to 3.3, 5.0 to 2.75, 15.0 to 2.55, 60.0 to 2.35)

    /** Where the camera looks: at the sun while there is light, then at the moon if it is up. */
    fun facing(sky: SkyDay, minute: Double): Double {
        var e = 0.0; var n = 0.0
        for (k in -2..2) { val p = sky.sunAt(minute + k * 45); e += p.east; n += p.north }
        val sun = hypot(e, n).coerceAtLeast(1e-6); e /= sun; n /= sun
        val moon = sky.moonAt(minute)
        val away = smooth(-9.0, -17.0, sky.sunAt(minute).altitude) * smooth(-4.0, 6.0, moon.altitude) * 0.96
        val m = hypot(moon.east, moon.north).coerceAtLeast(1e-6)
        return Math.toDegrees(atan2(e * (1 - away) + moon.east / m * away, n * (1 - away) + moon.north / m * away))
    }

    /** Light arriving from each height and side of the sky, for one height of the sun. */
    private class Dome(sun: Double) {
        private val light = Array(ROWS * COLS) { DoubleArray(3) }
        /** The colour left in sunlight that has come straight through the air. */
        val beam = through(EARTH + 300, sin(Math.toRadians(max(sun, -1.2))))
        /** The same for thin cloud high up, which catches the sun after the ground has lost it. */
        val highBeam = through(EARTH + 9_000, sin(Math.toRadians(sun)))
        private val open = exp(at(exposure, sun))

        init {
            val s = Math.toRadians(sun)
            for (r in 0 until ROWS) for (c in 0 until COLS) {
                val el = (r / (ROWS - 1.0)).pow(2) * PI / 2; val az = c / (COLS - 1.0) * PI
                light[r * COLS + c] = scatter(max(el, 0.004), az, s)
            }
        }

        fun at(el: Double, az: Double, out: DoubleArray) {
            val y = sqrt((el / 90).coerceIn(0.0, 1.0)) * (ROWS - 1); val x = (abs(az) / 180).coerceIn(0.0, 1.0) * (COLS - 1)
            val r = min(y.toInt(), ROWS - 2); val c = min(x.toInt(), COLS - 2); val v = y - r; val u = x - c
            val a = light[r * COLS + c]; val b = light[r * COLS + c + 1]; val d = light[(r + 1) * COLS + c]; val e = light[(r + 1) * COLS + c + 1]
            for (k in 0..2) out[k] = ((a[k] * (1 - u) + b[k] * u) * (1 - v) + (d[k] * (1 - u) + e[k] * u) * v) * open
        }

        private fun scatter(el: Double, az: Double, sun: Double): DoubleArray {
            val dx = cos(el) * cos(az); val dy = sin(el)
            val sx = cos(sun); val sy = sin(sun)
            val near = dx * sx + dy * sy
            val rayleigh = 3 / (16 * PI) * (1 + near * near) + 0.020
            val mie = 3 / (8 * PI) * (1 - BACK * BACK) * (1 + near * near) / ((2 + BACK * BACK) * (1 + BACK * BACK - 2 * BACK * near).pow(1.5)) + 0.012
            val from = EARTH + 200; val end = reach(from, dy, TOP); val out = DoubleArray(3)
            var r = 0.0; var m = 0.0; var o = 0.0; var before = 0.0
            for (i in 1..VIEW) {
                // Short steps near the eye, where the air is thick.
                val t = end * (i / VIEW.toDouble()).pow(1.7); val step = t - before; val mid = before + step / 2; before = t
                val px = dx * mid; val py = from + dy * mid; val pz = cos(el) * sin(az) * mid
                val h = sqrt(px * px + py * py + pz * pz); val up = h - EARTH
                val dr = exp(-up / 8000) * step; val dm = exp(-up / 1200) * step; val doz = layer(up) * step
                r += dr; m += dm; o += doz
                val through = path(h, (px * sx + py * sy) / h) ?: continue
                for (k in 0..2) {
                    val t2 = exp(-(air[k] * (r + through[0]) + HAZE * 1.1 * (m + through[1]) + ozone[k] * (o + through[2])))
                    out[k] += t2 * (dr * air[k] * rayleigh + dm * HAZE * mie)
                }
            }
            // Light that has bounced more than once fills the shadowed side with blue.
            val all = (out[0] + out[1] + out[2]) / 3; val low = smooth(3.0, -3.0, Math.toDegrees(sun))
            val fill = all * (0.10 + 0.34 * low * smooth(0.0, 0.5, el))
            out[0] = out[0] * (1 - 0.16 * low) + fill * 0.55; out[1] += fill * 0.85; out[2] += fill * 1.75
            return out
        }

        private fun through(h: Double, up: Double): DoubleArray {
            val p = path(h, up) ?: return DoubleArray(3)
            return DoubleArray(3) { exp(-(air[it] * p[0] + HAZE * 1.1 * p[1] + ozone[it] * p[2])) }
        }

        /** Air, haze and ozone between a point and the sun, or null when the Earth is in the way. */
        private fun path(h: Double, up: Double): DoubleArray? {
            if (up < 0 && h * h * (1 - up * up) < EARTH * EARTH) return null
            val end = reach(h, up, TOP); val step = end / LIGHT
            var r = 0.0; var m = 0.0; var o = 0.0
            for (i in 0 until LIGHT) {
                val t = (i + 0.5) * step; val y = sqrt(h * h + t * t + 2 * h * t * up) - EARTH
                r += exp(-y / 8000) * step; m += exp(-y / 1200) * step; o += layer(y) * step
            }
            return doubleArrayOf(r, m, o)
        }

        private fun layer(y: Double) = max(0.0, 1 - abs(y - 25_000) / 15_000)
        private fun reach(h: Double, up: Double, r: Double) = -h * up + sqrt(max(0.0, h * h * up * up - h * h + r * r))

        private companion object { const val ROWS = 26; const val COLS = 25; const val VIEW = 14; const val LIGHT = 8 }
    }

    /* ---------- the place itself, the same every day ---------- */

    private const val ROUND = 2880
    private const val CLOUD_ROWS = 256
    private class Star(val az: Double, val el: Double, val size: Double, val warm: Double)
    private class Ridge(val base: Double, val rise: Double, val haze: Double, seed: Int, rough: Double) {
        val line = DoubleArray(ROUND) { base + rise * ring(it / ROUND.toDouble(), rough, seed, 6) }
        fun at(az: Double): Double { val x = turn(az) / 360 * ROUND; val i = x.toInt() % ROUND; val f = x - floor(x); return line[i] * (1 - f) + line[(i + 1) % ROUND] * f }
    }
    private val ridges by lazy { listOf(Ridge(0.3, 6.4, 0.66, 3, 17.0), Ridge(0.0, 4.3, 0.38, 17, 23.0), Ridge(0.0, 1.5, 0.10, 41, 60.0)) }
    private val stars by lazy { java.util.Random(9).let { r -> List(1500) { Star(r.nextDouble() * 360, Math.toDegrees(asin(r.nextDouble())), r.nextDouble().pow(7.0), r.nextDouble()) } } }
    private val lamps by lazy { java.util.Random(4).let { r -> DoubleArray(150) { r.nextGaussian() * 9 + (it % 9) * 40 } } }
    /** Thin high cloud all the way round, as if on a flat sheet far above. */
    private val clouds by lazy {
        FloatArray(ROUND * CLOUD_ROWS).also { out ->
            for (r in 0 until CLOUD_ROWS) {
                val el = Math.toRadians(1.5 + 74.0 * r / (CLOUD_ROWS - 1)); val d = min(1 / kotlin.math.tan(el), 14.0)
                for (c in 0 until ROUND) {
                    val a = c * 2 * PI / ROUND; val x = cos(a) * d; val y = sin(a) * d
                    val bend = noise(x * 0.7 + 5, y * 0.7, 71) * 1.8
                    var v = 0.0; var amp = 0.52; var f = 0.85
                    for (o in 0 until 5) { v += amp * noise((x + bend) * f, y * f * 2.6 + bend, 80 + o); amp *= 0.52; f *= 2.1 }
                    out[r * ROUND + c] = (smooth(0.50, 0.86, v) * smooth(0.0, 0.18, r / CLOUD_ROWS.toDouble()) * smooth(0.97, 0.66, r / CLOUD_ROWS.toDouble())).toFloat()
                }
            }
        }
    }

    /** Width of the picture over its height. */
    const val SHAPE = 1.36f

    /** The view at [minute] of a day, [w] pixels wide. */
    fun moment(day: SkyDay, minute: Double, w: Int, lat: Double, lng: Double, moonPhoto: Bitmap, h: Int = (w / SHAPE).toInt()): Bitmap {
        val sun = day.sunAt(minute); val moon = day.moonAt(minute)
        val noon = (0..1440 step 10).maxOf { day.sunAt(it.toDouble()).altitude }
        val (gap, north, limb) = Crescent.face(day.start.plusMillis((minute * 60_000).toLong()), lat, lng)
        val disc = if (moon.altitude > -1.5) MoonRender.disc(moonPhoto, max(9, w / 19), gap, north, limb, twilight = sun.altitude > -5) else null
        return draw(w, h, sun, moon, (1 - cos(Math.toRadians(gap))) / 2, facing(day, minute), noon, disc)
    }

    /** One moment, [w] by [h] pixels. [moonDisc] is already lit and turned as it hangs. */
    fun draw(w: Int, h: Int, sun: DomePoint, moon: DomePoint?, moonLit: Double, facing: Double, noon: Double, moonDisc: Bitmap?): Bitmap {
        val dome = Dome(sun.altitude)
        val px = IntArray(w * h); val line = (h * SKYLINE).toInt()
        val tall = max(ACROSS / w * line, noon + 11)
        val perX = ACROSS / w; val perY = tall / line; val square = perX / perY
        val night = smooth(-7.0, -16.0, sun.altitude)
        val sunEl = sun.altitude + if (sun.altitude > -2) 0.45 * exp(-max(sun.altitude, 0.0) / 3) else 0.0
        val sunX = off(sun.azimuth, facing) * cos(Math.toRadians(max(sunEl, 0.0)))
        val moonUp = moon != null && moon.altitude > -1.5
        val moonX = if (moon != null) off(moon.azimuth, facing) * cos(Math.toRadians(max(moon.altitude, 0.0))) else 0.0
        val moonShine = if (moonUp) moonLit * night * smooth(-1.0, 8.0, moon!!.altitude) else 0.0
        val dusk = smooth(1.0, -5.0, sun.altitude)
        val drift = facing
        val c = DoubleArray(3)

        /** The open sky in one direction, before the hills. */
        fun sky(x: Double, el: Double, out: DoubleArray, withCloud: Boolean) {
            val side = x / max(cos(Math.toRadians(min(el, 75.0))), 0.26)
            dome.at(el, off(facing + side, sun.azimuth), out)
            val veil = exp(-el / 16.0)
            out[0] += 0.0016 + 0.0030 * veil * night; out[1] += 0.0034 + 0.0042 * veil * night; out[2] += 0.0115 + 0.0080 * veil * night
            if (moonShine > 0) {
                val far = hypot(x - moonX, (el - moon!!.altitude) * square); val g = moonShine * (0.007 + 0.30 * exp(-far / 3.2) + 0.050 * exp(-far / 13))
                out[0] += g * 0.66; out[1] += g * 0.86; out[2] += g * 1.22
            }
            if (withCloud) {
                val cy = (el - 1.5) / 74 * (CLOUD_ROWS - 1)
                if (cy > 0 && cy < CLOUD_ROWS - 1) {
                    val r = min(cy.toInt(), CLOUD_ROWS - 2); val f = cy - r; val u = turn(drift + side) / 360 * ROUND; val i = u.toInt() % ROUND; val g = u - floor(u); val j = (i + 1) % ROUND
                    val v = (clouds[r * ROUND + i] * (1 - g) + clouds[r * ROUND + j] * g) * (1 - f) + (clouds[(r + 1) * ROUND + i] * (1 - g) + clouds[(r + 1) * ROUND + j] * g) * f
                    if (v > 0.003) {
                        val far = hypot(x - sunX, (el - sunEl) * square); val lift = 0.55 + 1.3 * exp(-far / 22)
                        val a = v * (0.72 - 0.42 * night)
                        for (k in 0..2) { val lit = dome.highBeam[k] * lift * (1.0 - 0.35 * dusk) + out[k] * 0.92 + moonShine * 0.035; out[k] += (lit - out[k]) * a }
                    }
                }
            }
        }

        val beamTop = max(dome.beam.max(), 1e-3)
        val disc = DoubleArray(3) { (dome.beam[it] / beamTop).pow(0.55) }
        val sunSize = 1.35; val glare = smooth(-1.2, 6.0, sun.altitude)
        for (y in 0 until line) for (x in 0 until w) {
            val gx = (x + 0.5 - w / 2.0) * perX; val el = (line - y - 0.5) * perY
            sky(gx, el, c, true)
            if (sunEl > -sunSize) {
                val d = hypot(gx - sunX, (el - sunEl) * square)
                val halo = 0.95 * exp(-d / 2.1) + 0.28 * exp(-d / 7.5) * (0.4 + 0.6 * glare)
                for (k in 0..2) c[k] += halo * disc[k]
                val core = smooth(sunSize + perX, sunSize - perX, d) * 9
                for (k in 0..2) c[k] += core * disc[k]
            }
            px[y * w + x] = tone(c)
        }
        if (night > 0) for (s in stars) {
            val x = off(s.az - sun.azimuth * 0.55, facing) * cos(Math.toRadians(s.el)); val gx = x / perX + w / 2.0; val gy = line - s.el / perY
            if (gx < 1 || gx >= w - 1 || gy < 1 || gy >= line - 1) continue
            val b = night * (0.20 + 1.1 * s.size) * (1 - exp(-s.el / 9)) * (1 - 0.65 * moonShine)
            spot(px, w, gx, gy, b * (0.86 + 0.14 * s.warm), b * 0.93, b * (1.05 - 0.15 * s.warm), if (s.size > 0.5) 0.95 else 0.62)
        }
        if (moonUp && moonDisc != null) stamp(px, w, line, moonDisc, moonX / perX + w / 2.0, line - moon!!.altitude / perY)

        // Hills, each further one paler and closer to the colour of the sky behind it.
        val lights = DoubleArray(3); sky(0.0, 24.0, lights, false)
        val hill = Array(3) { DoubleArray(w) }
        for ((n, r) in ridges.withIndex()) for (x in 0 until w) {
            val gx = (x + 0.5 - w / 2.0) * perX; val az = facing + gx; val top = r.at(az); hill[n][x] = top
            sky(gx, 1.2 + 5 * dusk, c, false)
            val from = ((line - top / perY).toInt()).coerceIn(0, line); val exact = line - top / perY
            val slope = r.at(az + 0.35) - r.at(az - 0.35); val side = if (sunX > gx) 1 else -1
            val sunny = (0.5 + slope * side * 0.7).coerceIn(0.0, 1.0) * smooth(0.0, 25.0, sun.altitude)
            for (y in from until line) {
                val deep = (line - y) * perY / max(top, 0.1)
                val grain = 0.82 + 0.36 * noise(az * 5.0, y * perY * 7.0 + n * 9, 200 + n)
                val low = (1 - deep) * 0.16 * (1 - r.haze)
                val a = if (y == from) (y + 1 - exact).coerceIn(0.0, 1.0) else 1.0
                val old = px[y * w + x]
                val mix = (r.haze + low).coerceAtMost(0.95) * (1 - 0.62 * dusk)
                val v = DoubleArray(3) { k ->
                    val land = LAND[k] * grain * (lights[k] * 1.15 + dome.beam[k] * (0.25 + 1.3 * sunny) * smooth(-1.0, 6.0, sun.altitude) + 0.003 + 0.02 * moonShine)
                    land * (1 - mix) + c[k] * 0.86 * mix
                }
                px[y * w + x] = blend(old, tone(v), a)
            }
        }
        // Still water: the sky again, broken up by small waves that shorten with distance.
        val t = DoubleArray(3)
        for (y in line until h) {
            val depth = (y - line + 0.6) / (h - line).toDouble(); val dist = 1 / (depth + 0.035)
            for (x in 0 until w) {
                val gx = (x + 0.5 - w / 2.0) * perX; val az = facing + gx
                val wx = az * dist * 0.10; val wy = dist * 9
                val wave = noise(wx * 1.6, wy * 1.5, 301) + 0.6 * noise(wx * 4.3, wy * 3.6, 302) + 0.35 * noise(wx * 11, wy * 8, 303) - 0.97
                val el = (depth * tall * 0.52 + wave * (1.2 + 7.0 * depth)).coerceAtLeast(0.15)
                val sx = gx + wave * 1.4
                val i = ((sx / perX + w / 2.0).toInt()).coerceIn(0, w - 1)
                sky(sx, el, c, true)
                for (n in ridges.indices) if (el < hill[n][i]) { sky(sx, 1.2 + 5 * dusk, t, false); val m = ridges[n].haze * (1 - 0.62 * dusk); for (k in 0..2) c[k] = t[k] * 0.80 * m + LAND[k] * lights[k] * (1 - m) }
                val glint = 0.5 + 1.6 * max(0.0, wave + 0.12) * (0.6 + depth)
                if (sunEl > -1) { val g = exp(-((gx - sunX) / (1.3 + 6.0 * depth)).pow(2)) * glint * glare.coerceAtLeast(0.35) * smooth(48.0, 18.0, sunEl); for (k in 0..2) c[k] += 1.5 * g * disc[k] }
                if (moonShine > 0) { val g = exp(-((gx - moonX) / (1.1 + 4.5 * depth)).pow(2)) * glint * moonShine * smooth(60.0, 20.0, moon!!.altitude); c[0] += 0.42 * g; c[1] += 0.46 * g; c[2] += 0.52 * g }
                val shine = 0.62 + 0.30 * (1 - depth)
                for (k in 0..2) c[k] = c[k] * shine + WATER[k] * lights[k] * 0.35
                px[y * w + x] = tone(c)
            }
        }
        // Lamps come on along the far shore.
        val lit = smooth(-1.0, -7.0, sun.altitude)
        if (lit > 0) for ((n, a) in lamps.withIndex()) {
            val gx = off(a, facing) / perX + w / 2.0; if (gx < 2 || gx > w - 3) continue
            val b = lit * (0.35 + 0.65 * noise(n * 3.7, 1.0, 401)); val gy = line - 1.0 - 3.2 * noise(n * 1.9, 4.0, 402)
            spot(px, w, gx, gy, b, b * 0.72, b * 0.38, 0.8)
            for (k in 1..9) { val yy = line + k * 1.6; if (yy < h - 2) spot(px, w, gx + (noise(n * 2.0, k * 1.7, 403) - 0.5) * 2, yy, b * 0.26 * (1 - k / 10.0), b * 0.17 * (1 - k / 10.0), b * 0.08, 0.8) }
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    private val LAND = doubleArrayOf(0.20, 0.235, 0.15)
    private val WATER = doubleArrayOf(0.05, 0.12, 0.16)

    /** Film rather than a cut-off: bright light rolls away gently. */
    private fun tone(c: DoubleArray): Int {
        fun ch(v: Double) = ((1 - exp(-max(v, 0.0) * 1.25)).pow(1 / 1.9) * 255).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(c[0]) shl 16) or (ch(c[1]) shl 8) or ch(c[2])
    }

    private fun blend(a: Int, b: Int, t: Double): Int {
        if (t >= 1) return b
        fun ch(s: Int) = ((a shr s and 255) * (1 - t) + (b shr s and 255) * t).toInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** A point of light with soft edges, added to what is there. */
    private fun spot(px: IntArray, w: Int, x: Double, y: Double, r: Double, g: Double, b: Double, size: Double) {
        val h = px.size / w
        for (j in y.toInt() - 1..y.toInt() + 1) for (i in x.toInt() - 1..x.toInt() + 1) {
            if (i < 0 || j < 0 || i >= w || j >= h) continue
            val d = hypot(i + 0.5 - x, j + 0.5 - y); val k = exp(-d * d / (size * size)); val o = px[j * w + i]
            fun ch(s: Int, v: Double) = min(255, (o shr s and 255) + (v * k * 255).toInt())
            px[j * w + i] = (0xFF shl 24) or (ch(16, r) shl 16) or (ch(8, g) shl 8) or ch(0, b)
        }
    }

    private fun stamp(px: IntArray, w: Int, line: Int, disc: Bitmap, cx: Double, cy: Double) {
        val n = disc.width; val d = IntArray(n * n); disc.getPixels(d, 0, n, 0, 0, n, n)
        val x0 = (cx - n / 2.0).toInt(); val y0 = (cy - n / 2.0).toInt()
        for (j in 0 until n) for (i in 0 until n) {
            val x = x0 + i; val y = y0 + j; if (x < 0 || y < 0 || x >= w || y >= line) continue
            val c = d[j * n + i]; val a = c ushr 24; if (a == 0) continue
            val o = px[y * w + x]
            // The moon's light adds to the sky in front of it; its dark side is the sky itself.
            fun ch(s: Int): Int { val under = o shr s and 255; val over = (c shr s and 255) * a / 255; return max(under, under + over * (255 - under) / 255) }
            px[y * w + x] = (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }
    }

    /* ---------- small sums ---------- */

    private fun off(a: Double, b: Double) = ((a - b) % 360 + 540) % 360 - 180
    private fun turn(a: Double) = ((a % 360) + 360) % 360
    internal fun smooth(from: Double, to: Double, v: Double): Double { val t = ((v - from) / (to - from)).coerceIn(0.0, 1.0); return t * t * (3 - 2 * t) }
    private fun at(t: List<Pair<Double, Double>>, v: Double): Double {
        val i = t.indexOfLast { it.first <= v }.coerceIn(0, t.size - 2); val (a, x) = t[i]; val (b, y) = t[i + 1]
        return x + (y - x) * ((v - a) / (b - a)).coerceIn(0.0, 1.0)
    }
    private fun hash(x: Int, y: Int, seed: Int): Double {
        var n = x * 374761393 + y * 668265263 + seed * 1274126177; n = (n xor (n ushr 13)) * 1274126177
        return ((n xor (n ushr 16)) and 0xFFFFFF) / 16777215.0
    }
    private fun noise(x: Double, y: Double, seed: Int): Double {
        val i = floor(x).toInt(); val j = floor(y).toInt(); var u = x - i; var v = y - j; u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v)
        return (hash(i, j, seed) * (1 - u) + hash(i + 1, j, seed) * u) * (1 - v) + (hash(i, j + 1, seed) * (1 - u) + hash(i + 1, j + 1, seed) * u) * v
    }
    /** Hills that meet themselves again after a full turn. */
    private fun ring(t: Double, rough: Double, seed: Int, octaves: Int): Double {
        val a = t * 2 * PI; var v = 0.0; var amp = 0.5; var f = rough / (2 * PI)
        repeat(octaves) { v += amp * noise(cos(a) * f + 50, sin(a) * f + 50, seed + it); amp *= 0.5; f *= 2.05 }
        return v
    }
}
