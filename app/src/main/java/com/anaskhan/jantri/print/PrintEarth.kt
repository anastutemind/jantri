package com.anaskhan.jantri.print

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Overhead
import java.lang.ref.SoftReference
import kotlin.math.PI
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

/**
 * The Earth on white paper, as the sun lights it at the minute of a sheet's first iftar. Seen from straight above, so
 * that the place on the page can be worked out without drawing anything.
 */
internal object PrintEarth {
    private const val R0 = 548f; private const val CX = 600f
    private class Map2(val w: Int, val h: Int, val p: IntArray)
    private class Maps(val day: Map2, val night: Map2, val clouds: Map2)
    private var kept: SoftReference<Maps>? = null

    private fun maps(context: Context): Maps = synchronized(this) {
        kept?.get() ?: run {
            fun read(id: Int): Map2 { val b = BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inScaled = false }); val p = IntArray(b.width * b.height); b.getPixels(p, 0, b.width, 0, 0, b.width, b.height); return Map2(b.width, b.height, p).also { b.recycle() } }
            Maps(read(R.drawable.zameen_day), read(R.drawable.zameen_lights), read(R.drawable.print_clouds)).also { kept = SoftReference(it) }
        }
    }

    private fun middle(foot: Float) = foot - 812f
    private fun placeY(foot: Float) = max(middle(foot) + 31f, 120f)

    /** The latitude in the middle of the view from which the place stands where the page wants it. */
    private fun eye(lat: Double, foot: Float): Double {
        val want = -(placeY(foot) - middle(foot)) / R0.toDouble(); val a = Math.toRadians(lat); val d = Math.toRadians(WEST)
        var lo = Math.toRadians(-85.0); var hi = Math.toRadians(85.0)
        repeat(40) { val m = (lo + hi) / 2; if (sin(a) * cos(m) - cos(a) * cos(d) * sin(m) > want) lo = m else hi = m }
        return (lo + hi) / 2
    }

    /** Where the place is on the page, in units. */
    fun spot(r: TimeSheet, foot: Float): Pair<Float, Float> {
        val a = Math.toRadians(r.lat); val d = Math.toRadians(WEST); val m = eye(r.lat, foot)
        return (CX + R0 * cos(a) * sin(d)).toFloat() to (middle(foot) - R0 * (sin(a) * cos(m) - cos(a) * cos(d) * sin(m))).toFloat()
    }

    private val LINEAR = DoubleArray(256) { it / 255.0 }
    private fun Map2.at(u: Double, v: Double, into: DoubleArray) {
        val x = (u - floor(u)) * w - 0.5; val y = (v * h - 0.5).coerceIn(0.0, h - 1.001); val xi = floor(x).toInt(); val yi = y.toInt(); val fx = x - xi; val fy = y - yi
        val a = p[yi * w + Math.floorMod(xi, w)]; val b = p[yi * w + Math.floorMod(xi + 1, w)]; val c = p[(yi + 1) * w + Math.floorMod(xi, w)]; val d = p[(yi + 1) * w + Math.floorMod(xi + 1, w)]
        for (k in 0..2) { val s = 16 - 8 * k; into[k] = (LINEAR[a shr s and 255] * (1 - fx) + LINEAR[b shr s and 255] * fx) * (1 - fy) + (LINEAR[c shr s and 255] * (1 - fx) + LINEAR[d shr s and 255] * fx) * fy }
    }

    private fun ease(a: Double, b: Double, x: Double): Double { val t = ((x - a) / (b - a)).coerceIn(0.0, 1.0); return t * t * (3 - 2 * t) }

    /** The upper part of the page, [k] dots to a unit. */
    fun draw(context: Context, r: TimeSheet, tall: Float, k: Float): Bitmap {
        val foot = SheetArt.earthFoot(r, tall); val w = (1200 * k).toInt(); val h = ((middle(foot) + R0 + 34f) * k).toInt(); val out = IntArray(w * h); val m = maps(context)
        val sun = Overhead.at(r.at); val sd = Math.toRadians(sun.lat); val sl = Math.toRadians(sun.lng); val e = eye(r.lat, foot); val lo = Math.toRadians(r.lng - WEST); val ce = cos(e); val se = sin(e)
        val rad = R0 * k.toDouble(); val cx = CX * k.toDouble(); val cy = middle(foot) * k.toDouble(); val day = DoubleArray(3); val lamp = DoubleArray(3); val cloud = DoubleArray(3); val col = DoubleArray(3)
        for (y in 0 until h) for (x in 0 until w) {
            val px = (x + 0.5 - cx) / rad; val py = -(y + 0.5 - cy) / rad; val rr = sqrt(px * px + py * py); val cover = ((1 - rr) * rad + 0.5).coerceIn(0.0, 1.0)
            // Just outside the ball the air shows blue against the paper, brighter by day.
            val inX = if (rr > 1) px / rr else px; val inY = if (rr > 1) py / rr else py; val pz = sqrt(max(0.0, 1 - inX * inX - inY * inY))
            val up = inY * ce + pz * se; val to = -inY * se + pz * ce; val lat = asin(up.coerceIn(-1.0, 1.0)); val lng = lo + atan2(inX, to)
            val mu = sin(lat) * sin(sd) + cos(lat) * cos(sd) * cos(lng - sl); val lit = ease(-0.15, 0.11, mu)
            if (cover > 0) {
                val u = lng / (2 * PI) + 0.5; val v = 0.5 - lat / PI; m.day.at(u, v, day); m.night.at(u, v, lamp); m.clouds.at(u, v, cloud)
                val over = cloud[0]; val warm = exp(-((mu - 0.02) / 0.085).pow(2)); val light = (0.30 + 0.95 * mu.coerceIn(0.0, 1.0).pow(0.7)) * lit; val dark = 1 - ease(-0.16, 0.02, mu); val rim = (1 - pz).pow(2.6) * (0.10 + 0.95 * lit)
                for (i in 0..2) { val ground = day[i].pow(0.86) * 1.28 * (1 - over * 0.94) + over * 0.97
                    col[i] = (ground * light * (1 + warm * WARM[i]) + (1 - lit) * (ground * MOON[i] + SKY[i]) + dark * lamp[i] * LAMP[i] * (1 - over * 0.55) + rim * AIR[i]).coerceIn(0.0, 1.0) }
            }
            val air = if (rr >= 1) exp(-(rr - 1) * R0 / 7.0) * (0.25 + 0.55 * lit) * 0.75 else 0.0; var p = 0xFF
            for (i in 0..2) { val paper = 1 - air * (1 - EDGE[i]); p = (p shl 8) or ((col[i] * cover + paper * (1 - cover)) * 255 + 0.5).toInt() }
            out[y * w + x] = p
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private const val WEST = 11.4
    private val WARM = doubleArrayOf(0.55, 0.05, -0.42); private val MOON = doubleArrayOf(0.030, 0.045, 0.085); private val SKY = doubleArrayOf(0.006, 0.0096, 0.0192)
    private val LAMP = doubleArrayOf(1.5, 1.18, 0.72); private val AIR = doubleArrayOf(0.20, 0.42, 0.80); private val EDGE = doubleArrayOf(0.60, 0.80, 0.98)
}
