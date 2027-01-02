package com.anaskhan.jantri.ui

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Overhead
import com.anaskhan.jantri.core.SunLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** A place to look at the Earth from, 3.2 radii above [lat], [lng], with the ball drawn [r] pixels wide about [cx], [cy]. */
internal class EarthEye(val lat: Double, val lng: Double, val r: Double, val cx: Double, val cy: Double) {
    val cam = ball(lat, lng).map { it * FAR }.toDoubleArray()
    val out = DoubleArray(3) { -cam[it] / FAR }
    val right = doubleArrayOf(-sin(Math.toRadians(lng)), cos(Math.toRadians(lng)), 0.0)
    val up = doubleArrayOf(right[1] * out[2] - right[2] * out[1], right[2] * out[0] - right[0] * out[2], right[0] * out[1] - right[1] * out[0])
    val lens = r * sqrt(FAR * FAR - 1)

    /** x and y on the picture, and how squarely the place faces the eye: at nought it is on the edge, below it is behind. */
    fun spot(lat: Double, lng: Double): DoubleArray {
        val p = ball(lat, lng); val d = DoubleArray(3) { p[it] - cam[it] }
        val z = dot(d, out); return doubleArrayOf(cx + lens * dot(d, right) / z, cy - lens * dot(d, up) / z, -dot(p, out) - 1 / FAR)
    }

    fun scaled(k: Double) = EarthEye(lat, lng, r * k, cx * k, cy * k)

    companion object {
        const val FAR = 4.2
        fun ball(lat: Double, lng: Double): DoubleArray { val a = Math.toRadians(lat); val o = Math.toRadians(lng); return doubleArrayOf(cos(a) * cos(o), cos(a) * sin(o), sin(a)) }
        fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]

        /** The eye from which a place stands at height [y], a little west of the middle, so that what is coming from the east shows. */
        fun over(lat: Double, lng: Double, y: Double, r: Double, cx: Double, cy: Double, east: Double = 11.6): EarthEye {
            var lo = (lat - 62).coerceAtLeast(-80.0); var hi = (lat + 62).coerceAtMost(80.0); val o = (lng + east + 540).mod(360.0) - 180
            repeat(30) { val m = (lo + hi) / 2; if (EarthEye(m, o, r, cx, cy).spot(lat, lng)[1] < y) lo = m else hi = m }
            return EarthEye((lo + hi) / 2, o, r, cx, cy)
        }
    }
}

/** How one line of prayer shines: [power] nought to one. */
internal class Glow(val line: SunLine, val power: Double)

/** A makruh stretch as a band on the Earth: from one height of the sun to another, or a slice of longitude at noon. */
internal class Band(val kind: SunLine.Kind, val from: Double, val to: Double)

/**
 * The Earth from orbit. The ground that shows is worked out once for a place; after that only the sun
 * moves over it, which is quick enough to do every minute, or many times a second at [step] 2.
 */
internal class EarthArt private constructor(private val w: Int, private val h: Int, eye: EarthEye) {
    var eye = eye; private set
    private val land = IntArray(w * h); private val sky = IntArray(w * h); private val rough = IntArray(w * h)

    private suspend fun rows(n: Int, work: (Int) -> Unit) = coroutineScope {
        (0 until 16).map { k -> async(Dispatchers.Default) { for (y in n * k / 16 until n * (k + 1) / 16) work(y) } }.awaitAll()
    }

    /** Lays the ground anew under another eye. While the Earth turns it is laid [quick], many times a second, without the relief. */
    suspend fun turn(maps: Maps, to: EarthEye) { eye = to; land.fill(0); lay(maps, quick = true) }

    private suspend fun lay(maps: Maps, quick: Boolean = false) {
        val day = maps.day; val lights = maps.lights; val low = maps.low; val clouds = maps.clouds
        val c = eye.cam; val f = eye.out; val r = eye.right; val u = eye.up; val far = EarthEye.FAR
        rows(h) { y ->
            val col = DoubleArray(3)
            for (x in 0 until w) {
                val i = y * w + x; val dx = (x + 0.5 - eye.cx) / eye.lens; val dy = -(y + 0.5 - eye.cy) / eye.lens
                val n = 1 / sqrt(1 + dx * dx + dy * dy)
                val rx = (f[0] + dx * r[0] + dy * u[0]) * n; val ry = (f[1] + dx * r[1] + dy * u[1]) * n; val rz = (f[2] + dx * r[2] + dy * u[2]) * n
                val b = c[0] * rx + c[1] * ry + c[2] * rz; val q = b * b - far * far + 1
                if (q < 0) continue
                val t = -b - sqrt(q); val pz = (c[2] + t * rz).coerceIn(-1.0, 1.0)
                val lat = asin(pz); val lng = atan2(c[1] + t * ry, c[0] + t * rx)
                val a = lng / (2 * Math.PI) + 0.5; val v = 0.5 - lat / Math.PI
                if (quick) day.near(a, v, col) else day.fine(a, v, col)
                // Richer land and a deeper sea than the photograph's own.
                val mean = (col[0] + col[1] + col[2]) / 3
                fun rich(q0: Double, k: Double) = (sqrt((max(0.0, mean + (q0 - mean) * 1.28) * k / 2).coerceIn(0.0, 1.0)) * 1023).toInt()
                land[i] = (rich(col[0], 1.9) shl 20) or (rich(col[1], 1.8) shl 10) or rich(col[2], 1.72)
                fun cover(at: Double) = min(1.0, max(0.0, (at - 0.03) * 1.15)).pow(0.9)
                val lamp = lights.one(a, v, 0.0, 1.0)
                if (quick) { val k = byte(cover(clouds.one(a, v, 0.0, 1.0))); sky[i] = (byte(lamp) shl 24) or (k shl 16) or (k shl 8) or k; rough[i] = (128 shl 16) or (128 shl 8) or byte(low.near(a, v, 0.5, 0.5)); continue }
                sky[i] = (byte(lamp) shl 24) or (byte(cover(clouds.one(a, v, 0.0, 1.0))) shl 16) or (byte(clouds.one(a - 0.004, v, 0.0, 1.0)) shl 8) or byte(clouds.one(a + 0.004, v, 0.0, 1.0))
                val e = 1 / 2048.0
                val hx = low.one(a + e, v, 0.0, 0.5) - low.one(a - e, v, 0.0, 0.5); val hy = low.one(a, v + 2 * e, 0.0, 0.5) - low.one(a, v - 2 * e, 0.0, 0.5)
                rough[i] = (byte(hx + 0.5) shl 16) or (byte(hy + 0.5) shl 8) or byte(low.one(a, v, 0.5, 0.5))
            }
        }
    }

    private fun byte(v: Double) = (v.coerceIn(0.0, 1.0) * 255 + 0.5).toInt()

    /** The Earth under this sun. [pale] is the light theme's: its night side is a blue dusk, its lines are ink and the space around it is left open. */
    suspend fun lit(sun: Overhead, glows: List<Glow>, bands: List<Band>, open: Double, step: Int = 1, pale: Boolean = false): Bitmap {
        val ow = w / step; val oh = h / step; val out = IntArray(ow * oh)
        val s = EarthEye.ball(sun.lat, sun.lng); val c = eye.cam; val f = eye.out; val r = eye.right; val u = eye.up; val far = EarthEye.FAR
        val tone = if (pale) PALE else tones(open); val on = glows.filter { it.power > 0 }; val east = doubleArrayOf(-s[1], s[0]); val el = sqrt(s[0] * s[0] + s[1] * s[1])
        rows(oh) { oy ->
            val y = oy * step + step / 2
            for (ox in 0 until ow) {
                val x = ox * step + step / 2; val i = y * w + x
                val dx = (x + 0.5 - eye.cx) / eye.lens; val dy = -(y + 0.5 - eye.cy) / eye.lens
                val n = 1 / sqrt(1 + dx * dx + dy * dy)
                val rx = (f[0] + dx * r[0] + dy * u[0]) * n; val ry = (f[1] + dx * r[1] + dy * u[1]) * n; val rz = (f[2] + dx * r[2] + dy * u[2]) * n
                val b = c[0] * rx + c[1] * ry + c[2] * rz; val q = b * b - far * far + 1
                var cr: Double; var cg: Double; var cb: Double
                if (q < 0) {
                    // Past the edge: only the air, bright where the sun reaches it.
                    val near = sqrt(max(far * far - b * b, 0.0)); val up = near - 1
                    if (up > 0.5) { out[oy * ow + ox] = if (pale) 0 else BLACK; continue }
                    if (pale) { out[oy * ow + ox] = (byte(exp(-up / 0.010) * 0.55 + exp(-up / 0.045) * 0.40) shl 24) or 0xFFFFFF; continue }
                    val side = ((c[0] - b * rx) * s[0] + (c[1] - b * ry) * s[1] + (c[2] - b * rz) * s[2]) / near
                    val lit = 1 / (1 + exp(-(side + 0.06) * 16)); val thin = exp(-up / 0.012)
                    val a = exp(-up / 0.0085) * 0.95 + exp(-up / 0.03) * 0.20 + exp(-up / 0.11) * 0.035; val warm = exp(-((side + 0.02) / 0.13).pow(2))
                    cr = a * lit * (0.16 + 0.95 * warm * thin); cg = a * lit * (0.42 + 0.12 * warm); cb = a * lit * (1.05 - 0.35 * warm)
                } else {
                    val t = -b - sqrt(q); val px = c[0] + t * rx; val py = c[1] + t * ry; val pz = c[2] + t * rz
                    val nds = (px * s[0] + py * s[1] + pz * s[2]).coerceIn(-1.0, 1.0); val mu = -(px * rx + py * ry + pz * rz)
                    val k = ((nds + 1) * HALF).toInt(); val g = sky[i]; val m = rough[i]; val flat = sqrt(max(1e-9, 1 - pz * pz))
                    // The sun's direction along the ground: east and north.
                    val se = (px * s[1] - py * s[0]) / flat; val sn = flat * s[2] - pz * (px * s[0] + py * s[1]) / flat
                    val slope = if (nds > -0.05) (((m shr 16 and 255) / 255.0 - 0.502) * se - ((m shr 8 and 255) / 255.0 - 0.502) * sn) * 3.2 else 0.0
                    val nb = nds - slope
                    val tr = RED[k]; val tg = GREEN[k]; val tb = BLUE[k]
                    val dl = (if (nb > 0) SOFT[(min(nb, 1.499) * 1365).toInt()] else 0.0) * DAY[k]
                    val ck = (g shr 16 and 255) / 255.0; val cs = ((if (se < 0) g and 255 else g shr 8 and 255) / 255.0) * 0.55
                    val e = land[i]; val shade = (1 - cs * 0.75) * 2.1 * dl
                    cr = ROOT[e shr 20 and 1023] * tr * shade; cg = ROOT[e shr 10 and 1023] * tg * shade; cb = ROOT[e and 1023] * tb * shade
                    val wa = (m and 255) / 255.0
                    if (wa > 0.05 && nds > -0.05) {
                        val hx = s[0] - rx; val hy = s[1] - ry; val hz = s[2] - rz; val nh = (px * hx + py * hy + pz * hz) / sqrt(hx * hx + hy * hy + hz * hz)
                        if (nh > 0.95) { val sp = (nh.pow(90) * 0.16 + nh.pow(700) * 0.35) * wa * (1 - ck) / (1 + exp(-(nds - 0.02) * 60)); cr += sp * tr * 1.3; cg += sp * tg * 1.1; cb += sp * tb * 0.9 }
                    }
                    if (pale) {
                        // The whole ball in clear daylight, its hills lit from one side, and over the part where the sun has set one clean blue shade.
                        val hill = ((m shr 16 and 255) / 255.0 - 0.502) * -0.7 - ((m shr 8 and 255) / 255.0 - 0.502) * 0.7
                        val day = edge(nds, -0.075, 0.045); val sun0 = (1.06 - hill * 4.6).coerceIn(0.35, 1.9) * (1 - cs * 0.55) * (0.90 + 0.22 * max(nds, 0.0))
                        val ur = day + (1 - day) * 0.30; val ug = day + (1 - day) * 0.42; val ub = day + (1 - day) * 0.72; val lift = 0.012
                        cr = ROOT[e shr 20 and 1023] * 1.62 * sun0 + lift; cg = ROOT[e shr 10 and 1023] * 1.66 * sun0 + lift * 1.6; cb = ROOT[e and 1023] * 1.80 * sun0 + lift * 2.6
                        val cloud = min(1.0, ck * 1.02)
                        cr = (cr * (1 - cloud) + cloud * 1.10) * ur; cg = (cg * (1 - cloud) + cloud * 1.12) * ug; cb = (cb * (1 - cloud) + cloud * 1.16) * ub
                        val air = 0.015 + 0.62 * RIM[((1 - mu).coerceIn(0.0, 1.0) * 1023).toInt()]
                        cr = cr * (1 - air) + air * 0.62 * (0.7 + 0.3 * day); cg = cg * (1 - air) + air * 0.80 * (0.78 + 0.22 * day); cb = cb * (1 - air) + air * 1.05 * (0.9 + 0.1 * day)
                    } else {
                    val cd = CLOUD[k]; val clear = 1 - ck * 0.92
                    cr = cr * clear + ck * cd * tr * 1.02; cg = cg * clear + ck * cd * tg; cb = cb * clear + ck * cd * (tb * 0.9 + 0.1 * tg)
                    val nn = NIGHT[k]
                    if (nn > 0.002) {
                        val a = nn * (1 - ck * 0.75) * LAMP[g ushr 24]
                        val moonlit = nn * (1 - ck)
                        cr += a * 1.25 + nn * (0.0042 + ck * 0.0065) + moonlit * ROOT[e shr 20 and 1023] * 0.020; cg += a * 0.80 + nn * (0.0070 + ck * 0.0100) + moonlit * ROOT[e shr 10 and 1023] * 0.027; cb += a * 0.38 + nn * (0.0190 + ck * 0.019) + moonlit * ROOT[e and 1023] * 0.042
                    }
                    val air = (0.045 + 0.95 * RIM[((1 - mu).coerceIn(0.0, 1.0) * 1023).toInt()]) * AIR[k]; val wm = WARM[k]; val dim = 1 - air * 0.45
                    cr = cr * dim + air * (0.10 + 0.75 * wm) * 0.95; cg = cg * dim + air * (0.27 + 0.12 * wm) * 0.95; cb = cb * dim + air * (0.66 - 0.25 * wm) * 0.95
                    }
                    // The lines of prayer: heights of the sun, on its evening side or its morning side.
                    val alt = HEIGHT[k] + (HEIGHT[min(k + 1, LAST)] - HEIGHT[k]) * ((nds + 1) * HALF - k); val side = (px * east[0] + py * east[1]) / el
                    var lat = 99.0
                    for (j in on.indices) {
                        val l = on[j].line
                        val off = when (l.kind) {
                            SunLine.Kind.NOON -> if (px * s[0] + py * s[1] < 0) continue else Math.toDegrees(asin((side / flat).coerceIn(-1.0, 1.0))).minus(l.rule) * flat
                            SunLine.Kind.ASR -> { if (side < 0 || alt < 1) continue; if (lat == 99.0) lat = Math.toDegrees(asin(pz.coerceIn(-1.0, 1.0))); alt - SunLine.shadow(l.rule, lat, sun) }
                            else -> if ((side < 0) != l.morning) continue else alt - l.rule
                        }
                        val a = abs(off); if (a > 34) continue
                        if (lat == 99.0) lat = Math.toDegrees(asin(pz.coerceIn(-1.0, 1.0)))
                        val v = SHINE[(a * 120).toInt()] * on[j].power * edge(mu, 0.02, 0.34) * fade(lat); if (pale) {
                            // A clean stroke of ink between two pale edges, so it reads on sand, forest and sea alike.
                            val near = (0.45 + 0.55 * on[j].power) * edge(mu, 0.02, 0.34) * fade(lat); val q = a / 0.55; val halo = min(0.72, exp(-(q / 1.05).pow(2)) * 1.1 * near); val a1 = min(1.0, exp(-(q / 0.46).pow(4)) * 1.7 * near); val ink = inks(l.kind)
                            cr = (cr * (1 - halo) + halo * 1.0) * (1 - a1) + a1 * ink[0]; cg = (cg * (1 - halo) + halo * 1.0) * (1 - a1) + a1 * ink[1]; cb = (cb * (1 - halo) + halo * 0.98) * (1 - a1) + a1 * ink[2]
                        } else { val tint = tint(l.kind); cr += v * tint[0]; cg += v * tint[1]; cb += v * tint[2] }
                    }
                    for (j in bands.indices) {
                        val d = bands[j]
                        val place = if (d.kind == SunLine.Kind.NOON) { if (px * s[0] + py * s[1] < 0) continue else Math.toDegrees(asin((side / flat).coerceIn(-1.0, 1.0))) }
                        else if ((side < 0) == (d.kind == SunLine.Kind.SUNRISE)) alt else continue
                        // Its two sides are soft over a fifth of a degree, so the strokes end cleanly at the line.
                        val inside = min(place - d.from, d.to - place) / 0.2; if (inside <= 0) continue
                        if (lat == 99.0) lat = Math.toDegrees(asin(pz.coerceIn(-1.0, 1.0)))
                        val stripe = 1 / (1 + exp(-9 * sin((lat + Math.toDegrees(atan2(py, px))) * Math.PI / 0.62)))
                        val a = 0.85 * min(1.0, inside) * (0.10 + 0.34 * stripe) * edge(mu, 0.10, 0.48) * fade(lat)
                        if (pale) { val veil = 0.34 * min(1.0, inside) * edge(mu, 0.10, 0.48) * fade(lat); cr = cr * (1 - veil) + veil * 1.0; cg = cg * (1 - veil) + veil * 0.86; cb = cb * (1 - veil) + veil * 0.78; val a1 = min(1.0, 0.85 * min(1.0, inside) * stripe * 1.25 * edge(mu, 0.10, 0.48) * fade(lat)); cr = cr * (1 - a1) + a1 * 0.50; cg = cg * (1 - a1) + a1 * 0.055; cb = cb * (1 - a1) + a1 * 0.015; continue }
                        val keep = 1 - min(1.0, a * 2.7)
                        cr = cr * keep + a * 0.66; cg = cg * keep + a * 0.105; cb = cb * keep + a * 0.03
                    }
                }
                // A grain too fine to see keeps the dark from breaking into steps.
                val grain = ((x * 7919 + y * 104729) * 1103515245 ushr 16 and 255) / 255.0 - 0.5
                fun put(v: Double) = (tone[(sqrt(min(v, 7.99) / 8) * 4095).toInt()] + grain * 1.6).toInt().coerceIn(0, 255)
                out[oy * ow + ox] = BLACK or (put(cr) shl 16) or (put(cg) shl 8) or put(cb)
            }
        }
        drawn++
        return Bitmap.createBitmap(out, ow, oh, Bitmap.Config.ARGB_8888)
    }

    private fun edge(mu: Double, from: Double, to: Double): Double { val t = ((mu - from) / (to - from)).coerceIn(0.0, 1.0); return t * t * (3 - 2 * t) }
    private fun fade(lat: Double) = 1 / (1 + exp((abs(lat - eye.lat) - 39) / 4))

    /** One of the maps, read whole and let go once the ground is laid. */
    internal class Sheet(val w: Int, val h: Int, val p: IntArray) {
        /** Smooth colour, for the ground. */
        fun fine(u: Double, v: Double, into: DoubleArray) {
            val x = u * w - 0.5; val y = v * h - 0.5; val xi = floor(x).toInt(); val yi = floor(y).toInt(); val fx = x - xi; val fy = y - yi
            into.fill(0.0)
            for (j in -1..2) {
                val wy = bend(abs(fy - j)); val row = (yi + j).coerceIn(0, h - 1) * w
                for (i in -1..2) { val k = wy * bend(abs(fx - i)); val c = p[row + Math.floorMod(xi + i, w)]; into[0] += LINEAR[c shr 16 and 255] * k; into[1] += LINEAR[c shr 8 and 255] * k; into[2] += LINEAR[c and 255] * k }
            }
            for (i in 0..2) into[i] = max(0.0, into[i])
        }
        fun near(u: Double, v: Double, into: DoubleArray) { val c = p[(v * h).toInt().coerceIn(0, h - 1) * w + Math.floorMod((u * w).toInt(), w)]; into[0] = LINEAR[c shr 16 and 255]; into[1] = LINEAR[c shr 8 and 255]; into[2] = LINEAR[c and 255] }
        private fun bend(d: Double) = if (d < 1) (1.5 * d - 2.5) * d * d + 1 else ((-0.5 * d + 2.5) * d - 4) * d + 2

        companion object {
            fun read(res: Resources, id: Int): Sheet {
                val b = BitmapFactory.decodeResource(res, id, BitmapFactory.Options().apply { inScaled = false })
                return Sheet(b.width, b.height, IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }).also { b.recycle() }
            }
        }
    }

    /** A map without colour, at a quarter of the room. */
    internal class Grey(val w: Int, val h: Int, val p: ByteArray) {
        /** A grey map between [top] and [top] + [part] of the sheet. */
        fun one(u: Double, v: Double, top: Double, part: Double): Double {
            val hh = (h * part).toInt(); val t = (h * top).toInt()
            val x = u * w - 0.5; val y = v * hh - 0.5; val xi = floor(x).toInt(); val yi = floor(y).toInt(); val fx = x - xi; val fy = y - yi
            val a = Math.floorMod(xi, w); val b = (a + 1) % w; val r0 = (t + yi.coerceIn(0, hh - 1)) * w; val r1 = (t + (yi + 1).coerceIn(0, hh - 1)) * w
            return (((p[r0 + a].toInt() and 255) * (1 - fx) + (p[r0 + b].toInt() and 255) * fx) * (1 - fy) + ((p[r1 + a].toInt() and 255) * (1 - fx) + (p[r1 + b].toInt() and 255) * fx) * fy) / 255
        }

        fun near(u: Double, v: Double, top: Double, part: Double): Double = (p[(h * top + v * h * part).toInt().coerceIn(0, h - 1) * w + Math.floorMod((u * w).toInt(), w)].toInt() and 255) / 255.0

        companion object {
            fun read(res: Resources, id: Int): Grey {
                val b = BitmapFactory.decodeResource(res, id, BitmapFactory.Options().apply { inScaled = false })
                val out = ByteArray(b.width * b.height); val row = IntArray(b.width)
                for (y in 0 until b.height) { b.getPixels(row, 0, b.width, 0, y, b.width, 1); for (x in row.indices) out[y * b.width + x] = row[x].toByte() }
                return Grey(b.width, b.height, out).also { b.recycle() }
            }
        }
    }

    /** The maps of the ground, read whole. The phone may let go of them when it needs the room. */
    internal class Maps(val day: Sheet, val lights: Grey, val low: Grey, val clouds: Grey) {
        companion object {
            @Volatile private var held = java.lang.ref.SoftReference<Maps>(null)
            @Volatile private var used = 0L
            /** The maps take some fifty megabytes, so they are let go once the Earth has not been turned for [ms]. */
            fun drop(ms: Long = 0) { if (System.currentTimeMillis() - used >= ms) held = java.lang.ref.SoftReference<Maps>(null) }
            suspend fun of(res: Resources): Maps = held.get().also { used = System.currentTimeMillis() } ?: kotlinx.coroutines.withContext(Dispatchers.Default) {
                Maps(Sheet.read(res, R.drawable.zameen_day), Grey.read(res, R.drawable.zameen_lights), Grey.read(res, R.drawable.zameen_ground), Grey.read(res, R.drawable.zameen_clouds)).also { held = java.lang.ref.SoftReference(it) }
            }
        }
    }

    companion object {
        private const val BLACK = 0xFF shl 24
        private const val LAST = 4095
        private const val HALF = LAST / 2.0
        private fun table(n: Int = LAST + 1, f: (Double) -> Double) = DoubleArray(n) { f(it / HALF - 1) }
        private fun sig(x: Double) = 1 / (1 + exp(-x))
        private val LINEAR = DoubleArray(256) { (it / 255.0).pow(2.2) }
        private val LAMP = DoubleArray(256) { (it / 255.0).pow(2.4) * 11 }
        private val ROOT = DoubleArray(1024) { (it / 1023.0).pow(2) * 2 }
        private fun air(k: Double) = table { exp(-k / (max(it, 0.0) + 0.045)) }
        private val RED = air(0.035); private val GREEN = air(0.085); private val BLUE = air(0.19)
        private val DAY = table { sig((it - 0.012) * 90) }
        private val SOFT = DoubleArray(2048) { (it / 1365.0).pow(0.85) }
        private val CLOUD = table { max(it + 0.035, 0.0).pow(0.8) * 1.55 }
        private val NIGHT = table { sig(-(it + 0.055) * 55) }
        private val AIR = table { sig((it + 0.03) * 18) }
        private val WARM = table { exp(-(it / 0.085).pow(2)) }
        private val HEIGHT = table { Math.toDegrees(asin(it.coerceIn(-1.0, 1.0))) }
        private val RIM = DoubleArray(1024) { (it / 1023.0).pow(3.4) }
        private val SHINE = DoubleArray(4096) { val q = it / 120.0 / 0.55; exp(-(q / 0.30).pow(2)) * 1.5 + exp(-q / 1.3) * 0.26 + exp(-q / 7) * 0.055 }
        private fun tones(open: Double) = DoubleArray(4096) { val x = (it / 4095.0).pow(2) * 8 * open; (((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14)).coerceIn(0.0, 1.0)).pow(1 / 2.2) * 255 + 0.5 }
        private val TINTS = mapOf(
            SunLine.Kind.FAJR to doubleArrayOf(0.45, 0.75, 1.35), SunLine.Kind.SUNRISE to doubleArrayOf(1.5, 0.95, 0.45), SunLine.Kind.NOON to doubleArrayOf(1.5, 1.30, 0.75),
            SunLine.Kind.ASR to doubleArrayOf(1.55, 0.95, 0.30), SunLine.Kind.SUNSET to doubleArrayOf(1.9, 0.62, 0.22), SunLine.Kind.ISHA to doubleArrayOf(0.35, 1.05, 1.15),
        )
        private fun tint(k: SunLine.Kind) = TINTS.getValue(k)
        private val INKS = mapOf(
            SunLine.Kind.FAJR to doubleArrayOf(0.04, 0.10, 0.52), SunLine.Kind.SUNRISE to doubleArrayOf(0.62, 0.13, 0.05), SunLine.Kind.NOON to doubleArrayOf(0.45, 0.21, 0.01),
            SunLine.Kind.ASR to doubleArrayOf(0.48, 0.17, 0.01), SunLine.Kind.SUNSET to doubleArrayOf(0.66, 0.085, 0.01), SunLine.Kind.ISHA to doubleArrayOf(0.005, 0.17, 0.25),
        )
        private fun inks(k: SunLine.Kind) = INKS.getValue(k)
        private val PALE = DoubleArray(4096) { val x = (it / 4095.0).pow(2) * 8; (1 - exp(-x * 1.75)).pow(1 / 2.2) * 255 * 1.03 + 0.5 }

        /** How many pictures have been drawn, for the tests. */
        @Volatile internal var drawn = 0

        /** The last grounds laid, kept so that coming back to a page costs nothing. */
        private val kept = object : LinkedHashMap<String, EarthArt>(4, 0.75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, EarthArt>) = size > 3 }
        private val laying = Mutex()
        /** An empty ground for the turning Earth, laid again for every picture. */
        fun blank(w: Int, h: Int, eye: EarthEye) = EarthArt(w, h, eye)

        suspend fun of(res: Resources, w: Int, h: Int, eye: EarthEye): EarthArt {
            val key = "$w $h ${eye.lat} ${eye.lng} ${eye.cy} ${eye.r}"
            // One at a time: the maps are large, and a page that asks for the same ground gets the first one's.
            return laying.withLock { kept[key] ?: EarthArt(w, h, eye).also { it.lay(Maps.of(res)); kept[key] = it } }
        }

        /** The grounds laid for widgets. They are drawn again every now and then, by day and by night, but the phone may have their room back whenever it likes. */
        private val brief = object : LinkedHashMap<String, java.lang.ref.SoftReference<EarthArt>>(4, 0.75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, java.lang.ref.SoftReference<EarthArt>>) = size > 3 }
        suspend fun brief(res: Resources, w: Int, h: Int, eye: EarthEye): EarthArt = laying.withLock {
            val key = "$w $h ${eye.lat} ${eye.lng} ${eye.cy} ${eye.r}"; brief[key]?.get() ?: EarthArt(w, h, eye).also { it.lay(Maps.of(res)); brief[key] = java.lang.ref.SoftReference(it) }
        }
    }
}
