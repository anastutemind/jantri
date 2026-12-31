package com.anaskhan.jantri.core

import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** Where the sun stands straight overhead at one instant, in degrees. */
class Overhead(val lat: Double, val lng: Double) {
    /** How far east of the sun a place lies, -180 to 180. Its evening is to the east, its morning to the west. */
    fun east(lng: Double): Double = (lng - this.lng + 540).mod(360.0) - 180

    /** Height of the sun over a place. */
    fun height(lat: Double, lng: Double): Double =
        deg(asin((sin(rad(lat)) * sin(rad(this.lat)) + cos(rad(lat)) * cos(rad(this.lat)) * cos(rad(east(lng)))).coerceIn(-1.0, 1.0)))

    companion object {
        fun at(t: Instant): Overhead {
            val days = (t.epochSecond + t.nano / 1e9) / 86400.0
            val (decl, eqt) = Solar.sunPosition(days + 2440587.5)
            val hours = days.mod(1.0) * 24
            return Overhead(decl, ((12 - hours - eqt) * 15 + 540).mod(360.0) - 180)
        }
    }
}

private fun rad(d: Double) = Math.toRadians(d)
private fun deg(r: Double) = Math.toDegrees(r)

/**
 * A prayer time as a line across the Earth: every place where that time is now. It sweeps west, and passes
 * over the user's place at exactly the minute the app gives for it, whatever the method or the corrections,
 * because its rule is read back from the sun at that minute.
 */
class SunLine private constructor(val kind: Kind, val rule: Double, val at: Instant) {
    enum class Kind { FAJR, SUNRISE, NOON, ASR, SUNSET, ISHA }

    val morning get() = kind == Kind.FAJR || kind == Kind.SUNRISE

    /** The longitude of the line at a latitude, or null where the sun never stands so. */
    fun lng(lat: Double, sun: Overhead): Double? {
        val east = when (kind) {
            Kind.NOON -> rule
            else -> {
                val h = if (kind == Kind.ASR) shadow(rule, lat, sun) else rule
                val c = (sin(rad(h)) - sin(rad(lat)) * sin(rad(sun.lat))) / (cos(rad(lat)) * cos(rad(sun.lat)))
                if (c < -1 || c > 1) return null
                deg(acos(c)) * if (morning) -1 else 1
            }
        }
        return (sun.lng + east + 540).mod(360.0) - 180
    }

    /** Degrees of longitude from the line to a place: below nought it has still to come. */
    fun past(lat: Double, lng: Double, sun: Overhead): Double? = lng(lat, sun)?.let { (lng - it + 540).mod(360.0) - 180 }

    companion object {
        fun of(kind: Kind, at: Instant, s: Settings): SunLine {
            val sun = Overhead.at(at); val h = sun.height(s.lat, s.lng)
            return SunLine(
                kind,
                when (kind) {
                    Kind.NOON -> sun.east(s.lng)
                    Kind.ASR -> 1 / tan(rad(h.coerceAtLeast(1.0))) - tan(rad(abs(s.lat - sun.lat)))
                    else -> h
                },
                at,
            )
        }

        /** The height of the sun when a shadow has grown by [factor] times the thing that throws it. */
        fun shadow(factor: Double, lat: Double, sun: Overhead): Double = deg(atan2(1.0, factor + tan(rad(abs(lat - sun.lat).coerceAtMost(89.0)))))

        /** The six lines, each at its passing nearest to [now]. */
        fun around(now: Instant, s: Settings): List<SunLine> {
            val today = now.atZone(s.zone).toLocalDate()
            val days = (-1L..1L).map { d -> val date: LocalDate = today.plusDays(d); date to PrayerComputer.compute(date, s) }
            return Kind.entries.map { k ->
                days.map { (date, t) ->
                    val m = when (k) {
                        Kind.FAJR -> t.fajr; Kind.SUNRISE -> t.sunrise; Kind.NOON -> t.dhuhr; Kind.ASR -> t.asr; Kind.SUNSET -> t.maghrib
                        Kind.ISHA -> if (t.isha < t.maghrib) t.isha + 1440 else t.isha
                    }
                    PrayerComputer.at(date, m, s.zone).toInstant()
                }.minBy { abs(it.epochSecond - now.epochSecond) }.let { of(k, it, s) }
            }
        }
    }
}
