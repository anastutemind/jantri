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
 * The sun and moon over one place from midnight and for two days after, worked out once
 * so that drawing a moment costs nothing.
 */
class SkyDay(val date: LocalDate, zone: ZoneId, private val lat: Double, private val lng: Double) {
    val start: Instant = date.atStartOfDay(zone).toInstant()
    private val sun: List<DomePoint>
    private val moon: List<DomePoint>

    init {
        val both = List(HOURS * 60 / STEP + 1) { i ->
            val (s, m) = Crescent.sunAndMoon(start.plus(Duration.ofMinutes(i * STEP.toLong())), lat, lng)
            DomePoint.of(s.altitude, s.azimuth) to DomePoint.of(m.altitude, m.azimuth)
        }
        sun = both.map { it.first }; moon = both.map { it.second }
    }

    /** Minutes since [start], which stay true across a clock change. */
    fun minuteOf(at: Instant): Double = Duration.between(start, at).toMillis() / 60_000.0

    fun sunAt(minute: Double) = at(sun, minute)
    fun moonAt(minute: Double) = at(moon, minute)

    /** The next moment after [minute] that the moon's upper edge crosses the horizon, and whether it is rising. */
    fun nextMoonCrossing(minute: Double): Pair<Double, Boolean>? {
        var before = moonAt(minute).altitude + EDGE
        var m = minute
        while (m + 1 <= HOURS * 60) {
            m += 1
            val now = moonAt(m).altitude + EDGE
            if ((before < 0) != (now < 0)) return m - now / (now - before) to (now > before)
            before = now
        }
        return null
    }

    private fun at(path: List<DomePoint>, minute: Double): DomePoint {
        val x = (minute / STEP).coerceIn(0.0, path.size - 1.0)
        val i = x.toInt().coerceAtMost(path.size - 2); val t = x - i
        val a = path[i]; val b = path[i + 1]
        val e = a.east + (b.east - a.east) * t; val u = a.up + (b.up - a.up) * t; val n = a.north + (b.north - a.north) * t
        val r = sqrt(e * e + u * u + n * n)
        return DomePoint(e / r, u / r, n / r)
    }

    private companion object {
        const val STEP = 10
        const val HOURS = 48
        /** Refraction and the moon's own radius lift its edge into view this early. */
        const val EDGE = 0.833
    }
}
