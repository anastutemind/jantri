package com.anaskhan.jantri.core

import io.github.cosinekitty.astronomy.Aberration
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.geoVector
import io.github.cosinekitty.astronomy.rotationEqjEqd
import io.github.cosinekitty.astronomy.searchMoonPhase
import io.github.cosinekitty.astronomy.siderealTime
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The sky over the whole planet for one civil evening.
 *
 * [Crescent] asks the ephemeris to search for sunset at one place, which is exact but far
 * too slow to repeat for eleven thousand map points. Here the sun and moon are sampled
 * once an hour, and every point on Earth reuses those samples: sunset, moonset and the
 * moon's place in the sky become plain trigonometry. A world map takes milliseconds, so
 * the app can draw any month instead of shipping pictures of a few.
 */
class EveningSky(val date: LocalDate) {

    /** What one place sees that evening. Angles in degrees, times in UT hours from 0h of [date]. */
    data class Point(
        val sunset: Double,
        val lagHours: Double,
        val v: Double,
        /** Hours from new moon to sunset; negative means the month has not been born. */
        val ageHours: Double,
    ) {
        /** Above zero only where a crescent exists and is still up after sunset. */
        val possible: Double get() = minOf(lagHours * 4.0, ageHours)
        val zone: Crescent.Zone
            get() = if (possible <= 0.0) Crescent.Zone.NONE else Crescent.zoneOf(v)
    }

    private val sun = Array(HOURS) { DoubleArray(3) }
    private val moon = Array(HOURS) { DoubleArray(3) }
    private val gast = DoubleArray(HOURS)
    private val conjunctionHour: Double

    init {
        val midnight = date.atStartOfDay().toInstant(ZoneOffset.UTC)
        val t0 = Crescent.timeOf(midnight)
        for (h in 0 until HOURS) {
            val t = t0.addDays(h / 24.0)
            val toDate = rotationEqjEqd(t)
            val s = toDate.rotate(geoVector(Body.Sun, t, Aberration.Corrected))
            val m = toDate.rotate(geoVector(Body.Moon, t, Aberration.Corrected))
            val sl = sqrt(s.x * s.x + s.y * s.y + s.z * s.z)
            sun[h][0] = s.x / sl; sun[h][1] = s.y / sl; sun[h][2] = s.z / sl
            // Earth radii, so the observer can be subtracted directly.
            moon[h][0] = m.x * AU_ER; moon[h][1] = m.y * AU_ER; moon[h][2] = m.z * AU_ER
            // Unwrapped, so it can be interpolated across midnight.
            var g = siderealTime(t) * 15.0
            if (h > 0) while (g < gast[h - 1]) g += 360.0
            gast[h] = g
        }
        // The new moon nearest this evening, before or after it.
        val near = searchMoonPhase(0.0, t0.addDays(-14.0), 30.0)
        conjunctionHour = if (near == null) Double.NEGATIVE_INFINITY else (near.ut - t0.ut) * 24.0
    }

    private fun at(a: Array<DoubleArray>, t: Double, i: Int): Double {
        val h = t.toInt().coerceIn(0, HOURS - 2)
        val f = t - h
        return a[h][i] * (1 - f) + a[h + 1][i] * f
    }

    private fun gastAt(t: Double): Double {
        val h = t.toInt().coerceIn(0, HOURS - 2)
        return gast[h] + (gast[h + 1] - gast[h]) * (t - h)
    }

    /** When a body crosses [altitude] going down, starting the search at [from]. NaN if it never does. */
    private fun setting(body: Array<DoubleArray>, lat: Double, lng: Double, from: Double, altitude: Double, rate: Double): Double {
        var t = from
        val sinLat = sin(lat * RAD); val cosLat = cos(lat * RAD)
        for (pass in 0 until 5) {
            val x = at(body, t, 0); val y = at(body, t, 1); val z = at(body, t, 2)
            val r = sqrt(x * x + y * y + z * z)
            val sinDec = z / r
            val cosDec = sqrt(1 - sinDec * sinDec)
            val c = (sin(altitude * RAD) - sinLat * sinDec) / (cosLat * cosDec)
            if (c < -1.0 || c > 1.0) return Double.NaN
            val target = atan2(y, x) / RAD + acos(c) / RAD
            val step = wrap(target - gastAt(t) - lng) / rate
            t += step
            if (abs(step) < 1e-4) break
        }
        return t
    }

    /** Null where the sun does not set that day. */
    fun point(lat: Double, lng: Double): Point? {
        val sunset = setting(sun, lat, lng, 18.0 - lng / 15.0, -0.8333, 15.0)
        if (sunset.isNaN()) return null
        // Upper limb with refraction and the moon's own parallax: about +0.13 degrees.
        val moonset = setting(moon, lat, lng, sunset, 0.13, 14.5)
        val lag = if (moonset.isNaN()) -1.0 else moonset - sunset
        val best = sunset + maxOf(lag, 0.0) * 4.0 / 9.0

        val lst = (gastAt(best) + lng) * RAD
        val sinLat = sin(lat * RAD); val cosLat = cos(lat * RAD)
        val ux = cosLat * cos(lst); val uy = cosLat * sin(lst); val uz = sinLat

        val c = 1.0 / sqrt(cosLat * cosLat + POLAR2 * sinLat * sinLat)
        val mx = at(moon, best, 0) - c * ux
        val my = at(moon, best, 1) - c * uy
        val mz = at(moon, best, 2) - c * POLAR2 * uz
        val md = sqrt(mx * mx + my * my + mz * mz)
        val sx = at(sun, best, 0); val sy = at(sun, best, 1); val sz = at(sun, best, 2)

        val moonAlt = asin((mx * ux + my * uy + mz * uz) / md) / RAD
        val sunAlt = asin((sx * ux + sy * uy + sz * uz).coerceIn(-1.0, 1.0)) / RAD
        val cosArcl = ((mx * sx + my * sy + mz * sz) / md).coerceIn(-1.0, 1.0)
        val semiDiameter = asin(MOON_ER / md) / RAD * 60.0
        val width = semiDiameter * (1.0 - cosArcl)
        return Point(sunset, lag, Crescent.vValue(moonAlt - sunAlt, width), sunset - conjunctionHour)
    }

    /** Sampled field for drawing: V, and how possible a sighting is, row by row from the north. */
    class Field(val cols: Int, val rows: Int, val v: FloatArray, val possible: FloatArray)

    fun field(step: Double = 2.0): Field {
        val cols = (360.0 / step).toInt() + 1
        val rows = ((NORTH - SOUTH) / step).toInt() + 1
        val v = FloatArray(cols * rows)
        val p = FloatArray(cols * rows)
        for (r in 0 until rows) {
            val lat = NORTH - r * step
            for (c in 0 until cols) {
                val pt = point(lat, -180.0 + c * step)
                v[r * cols + c] = (pt?.v ?: -20.0).coerceIn(-20.0, 40.0).toFloat()
                p[r * cols + c] = (pt?.possible ?: -4.0).coerceIn(-12.0, 12.0).toFloat()
            }
        }
        return Field(cols, rows, v, p)
    }

    companion object {
        /** The strip of the world the map shows. The Earth photo is cropped to match. */
        const val NORTH = 78.0
        const val SOUTH = -58.0

        private const val HOURS = 44
        private const val RAD = Math.PI / 180.0
        private const val EARTH_KM = 6378.1366
        private const val AU_ER = 149_597_870.7 / EARTH_KM
        private const val MOON_ER = 1737.4 / EARTH_KM
        /** Polar flattening squared: the observer stands on an ellipsoid. */
        private const val POLAR2 = 0.99664719 * 0.99664719

        private fun wrap(a: Double): Double {
            val x = (a + 180.0) % 360.0
            return (if (x < 0) x + 360.0 else x) - 180.0
        }
    }
}

/** Share of the mapped world in each band, weighted by true area, adding up to 100. */
fun shares(field: EveningSky.Field): Map<Crescent.Zone, Double> {
    val sum = DoubleArray(Crescent.Zone.entries.size)
    var total = 0.0
    for (r in 0 until field.rows) {
        val lat = EveningSky.NORTH - r * (EveningSky.NORTH - EveningSky.SOUTH) / (field.rows - 1)
        val w = cos(Math.toRadians(lat))
        for (c in 0 until field.cols - 1) {
            val i = r * field.cols + c
            val zone = if (field.possible[i] <= 0f) Crescent.Zone.D else Crescent.zoneOf(field.v[i].toDouble())
            sum[zone.ordinal] += w
            total += w
        }
    }
    return Crescent.Zone.entries.associateWith { sum[it.ordinal] * 100.0 / total }
}
