package com.anaskhan.jantri.core

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class HorizonPoint(val altitude: Double, val azimuth: Double)

/** A direction on the sky dome: [east] and [up] of the observer, and [north]. A unit vector. */
data class DomePoint(val east: Double, val up: Double, val north: Double) {
    val altitude: Double get() = Math.toDegrees(asin(up.coerceIn(-1.0, 1.0)))
    val azimuth: Double get() = (Math.toDegrees(kotlin.math.atan2(east, north)) + 360) % 360

    companion object {
        fun of(altitude: Double, azimuth: Double): DomePoint {
            val a = Math.toRadians(altitude); val z = Math.toRadians(azimuth)
            return DomePoint(cos(a) * sin(z), sin(a), cos(a) * cos(z))
        }
    }
}

/**
 * The sun and moon over one place from the day before [date] until two days on, worked out once
 * so that drawing a moment costs nothing.
 */
class SkyDay(val date: LocalDate, zone: ZoneId, private val lat: Double, private val lng: Double) {
    val start: Instant = date.atStartOfDay(zone).toInstant()
    private val sun: List<DomePoint>
    private val moon: List<DomePoint>

    init {
        val both = List((BEFORE + HOURS) * 60 / STEP + 1) { i ->
            val (s, m) = Crescent.sunAndMoon(start.plus(Duration.ofMinutes(i * STEP.toLong() - BEFORE * 60)), lat, lng)
            DomePoint.of(s.altitude, s.azimuth) to DomePoint.of(m.altitude, m.azimuth)
        }
        sun = both.map { it.first }; moon = both.map { it.second }
    }

    /** Minutes since [start], which stay true across a clock change. */
    fun minuteOf(at: Instant): Double = Duration.between(start, at).toMillis() / 60_000.0

    fun sunAt(minute: Double) = at(sun, minute)
    fun moonAt(minute: Double) = at(moon, minute)

    /** Every moment from midnight on that the upper edge of a body crosses the horizon, and whether it is rising. */
    val sunCrossings: List<Pair<Double, Boolean>>
    val moonCrossings: List<Pair<Double, Boolean>>

    /** The moon's crossings from the day before as well. */
    val moonHorizon: List<Pair<Double, Boolean>>

    /** When the moon passes lowest, on the far side of the pole: each full turn of its path runs between two of these. */
    val moonTurns: List<Double>

    init {
        fun crossings(path: List<DomePoint>): List<Pair<Double, Boolean>> {
            val out = ArrayList<Pair<Double, Boolean>>()
            var before = at(path, -BEFORE * 60.0).altitude + EDGE
            for (m in 1 - BEFORE * 60..HOURS * 60) {
                val now = at(path, m.toDouble()).altitude + EDGE
                if ((before < 0) != (now < 0)) out += m - now / (now - before) to (now > before)
                before = now
            }
            return out
        }
        sunCrossings = crossings(sun).filter { it.first >= 0 }
        moonHorizon = crossings(moon); moonCrossings = moonHorizon.filter { it.first >= 0 }
        val orbit = Orbit(lat, lng)
        moonTurns = (1 - BEFORE * 60..HOURS * 60).filter { m ->
            kotlin.math.abs(orbit.hourAngle(moonAt(m.toDouble())) - orbit.hourAngle(moonAt(m - 1.0))) > 180
        }.map { it.toDouble() }
    }

    fun nextSunCrossing(minute: Double) = sunCrossings.firstOrNull { it.first > minute }
    fun nextMoonCrossing(minute: Double) = moonCrossings.firstOrNull { it.first > minute }

    private fun at(path: List<DomePoint>, minute: Double): DomePoint {
        val x = ((minute + BEFORE * 60) / STEP).coerceIn(0.0, path.size - 1.0)
        val i = x.toInt().coerceAtMost(path.size - 2); val t = x - i
        val a = path[i]; val b = path[i + 1]
        val e = a.east + (b.east - a.east) * t; val u = a.up + (b.up - a.up) * t; val n = a.north + (b.north - a.north) * t
        val r = sqrt(e * e + u * u + n * n)
        return DomePoint(e / r, u / r, n / r)
    }

    companion object {
        @Volatile private var last: Pair<List<Any>, SkyDay>? = null
        /** Several pictures show the same day, so the newest one is kept rather than worked out again. */
        fun of(date: LocalDate, zone: ZoneId, lat: Double, lng: Double): SkyDay = synchronized(this) {
            val key = listOf(date, zone, lat, lng)
            last?.takeIf { it.first == key }?.second ?: SkyDay(date, zone, lat, lng).also { last = key to it }
        }
        private const val STEP = 10
        private const val HOURS = 51
        private const val BEFORE = 26
        /** Refraction and the moon's own radius lift its edge into view this early. */
        private const val EDGE = 0.833
    }
}
