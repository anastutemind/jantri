package com.anaskhan.jantri.core

import io.github.cosinekitty.astronomy.Aberration
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.Direction
import io.github.cosinekitty.astronomy.EquatorEpoch
import io.github.cosinekitty.astronomy.Observer
import io.github.cosinekitty.astronomy.Refraction
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.Topocentric
import io.github.cosinekitty.astronomy.equator
import io.github.cosinekitty.astronomy.horizon
import io.github.cosinekitty.astronomy.searchMoonPhase
import io.github.cosinekitty.astronomy.searchRiseSet
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.chrono.HijrahDate
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow

/**
 * Crescent visibility for one place on one evening, scored with the Odeh (2004)
 * criterion.
 *
 * The criterion is a single number, V, measured in degrees:
 *
 *   V = ARCV - (-0.1018 W^3 + 0.7319 W^2 - 6.3226 W + 7.1651)
 *
 * where ARCV is the arc of vision (moon altitude minus sun altitude, without refraction,
 * at the best moment to look) and W is the crescent width in arcminutes, both as seen
 * from the ground. V compares tonight's geometry against the
 * thinnest crescent that has actually been seen at that width, so the bands mean
 * something concrete:
 *
 *   A  V >= 5.65    easily visible with the naked eye
 *   B  2.00 .. 5.65 visible with optical aid, and maybe then with the eye
 *   C -0.96 .. 2.00 binoculars or a telescope only
 *   D  below -0.96  not visible even with optical aid
 *
 * [EveningSky] scores the world map with the same formula, and a test holds the two
 * together, so the map and the verdict for a city cannot disagree. All astronomy comes
 * from Astronomy Engine (MIT, Don Cross) and runs on the phone.
 */
object Crescent {

    enum class Zone {
        A, B, C, D,
        /** No crescent above the horizon that evening: it set before the sun, or the new moon had not yet happened. */
        NONE;

        val letter: String get() = if (this == NONE) "-" else name

        /** Visible to an unaided eye, by this criterion. */
        val byEye: Boolean get() = this == A || this == B

        /** Locatable with binoculars or a telescope. */
        val withAid: Boolean get() = this == A || this == B || this == C
    }

    /** One evening, from one place. */
    data class Evening(
        val date: LocalDate,
        val sunset: ZonedDateTime?,
        val moonAltitude: Double,
        val sunAltitude: Double,
        val arcv: Double,
        val elongation: Double,
        val widthArcMin: Double,
        val v: Double,
        val zone: Zone,
        val moonSetsFirst: Boolean = false,
        val conjunctionAfterSunset: Boolean = false,
        /** Minutes the moon stays up after sunset. */
        val lagMinutes: Double = 0.0,
        val bestTime: ZonedDateTime? = null,
        val moonAzimuth: Double = 0.0,
        val sunAzimuth: Double = 0.0,
        /** Lit share of the disc, 0..1. */
        val illumination: Double = 0.0,
        val ageHours: Double = 0.0,
        /** Where lunar north and the lit edge point, in degrees clockwise from straight up. */
        val northAngle: Double = 0.0,
        val limbAngle: Double = 0.0,
        /** Distance from the sun at the best time to look; [elongation] is at sunset. */
        val skyElongation: Double = 0.0,
    ) {
        val crescentUp: Boolean get() = sunset != null && zone != Zone.NONE
    }

    /** A month's opening, as seen from one place. */
    data class Outlook(
        val hijriYear: Int,
        val hijriMonth: Int,
        val code: String,
        val title: String,
        val conjunction: Instant,
        val evenings: List<Evening>,
        /** First day of the month if the local sighting is accepted on the first evening it is possible. */
        val firstDay: LocalDate?,
        /** The evening whose sighting produces [firstDay]. */
        val sightingEvening: LocalDate?,
        /** First day if only an optical sighting is required. */
        val firstDayWithAid: LocalDate?,
    ) {
        /** True when the only way to start the month on [firstDay] was through optical aid. */
        val needsAid: Boolean
            get() = firstDay != null && evenings.firstOrNull { it.date == sightingEvening }?.zone == Zone.C
    }

    private const val J2000 = 2451545.0
    private const val UNIX_EPOCH_JD = 2440587.5
    private const val MOON_RADIUS_KM = 1737.4

    /** Astronomy Engine vectors are in astronomical units. */
    private const val AU_KM = 149_597_870.7

    fun timeOf(instant: Instant): Time =
        Time(UNIX_EPOCH_JD + instant.toEpochMilli() / 86_400_000.0 - J2000)

    fun instantOf(time: Time): Instant = Instant.ofEpochMilli(
        ((time.ut + J2000 - UNIX_EPOCH_JD) * 86_400_000.0).toLong()
    )

    /** The Odeh V number for one geometry. Exposed so tests can check the bands directly. */
    fun vValue(arcv: Double, widthArcMin: Double): Double {
        val w = widthArcMin
        val minArcv = -0.1018 * w.pow(3) + 0.7319 * w.pow(2) - 6.3226 * w + 7.1651
        return arcv - minArcv
    }

    fun zoneOf(v: Double): Zone = when {
        v >= 5.65 -> Zone.A
        v >= 2.00 -> Zone.B
        v >= -0.96 -> Zone.C
        else -> Zone.D
    }

    /**
     * The evening of [date] at this place: sunset, the moon's position at that moment,
     * and the resulting band. [date] is the civil date of the evening, which is the day
     * that ends when the month begins.
     */
    fun evening(
        lat: Double,
        lng: Double,
        elevationMetres: Double,
        date: LocalDate,
        zone: ZoneId,
    ): Evening {
        val observer = Observer(lat, lng, elevationMetres)
        val dayStart = timeOf(date.atStartOfDay(zone).toInstant())
        val sunsetTime = searchRiseSet(Body.Sun, observer, Direction.Set, dayStart, 1.0)
            ?: return Evening(date, null, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, Zone.NONE)

        val sunsetInstant = instantOf(sunsetTime)
        val moonsetTime = searchRiseSet(Body.Moon, observer, Direction.Set, dayStart, 1.0)
        val moonsetFirst = moonsetTime == null || instantOf(moonsetTime).isBefore(sunsetInstant)

        // Odeh scored his observations at "best time", four ninths of the way from sunset
        // to moonset, with refraction ignored and the moon seen from the ground.
        val lagMinutes = if (moonsetFirst) 0.0
        else Duration.between(sunsetInstant, instantOf(moonsetTime!!)).toMillis() / 60_000.0
        val best = sunsetTime.addDays(lagMinutes * 4.0 / 9.0 / 1440.0)

        // What a person reads off the sky is the height at sunset, so that is what is shown.
        val moonAtSunset = place(Body.Moon, sunsetTime, observer)
        val sunAtSunset = place(Body.Sun, sunsetTime, observer)

        val sunEq = equator(Body.Sun, best, observer, EquatorEpoch.OfDate, Aberration.Corrected)
        val sunHor = horizon(best, observer, sunEq.ra, sunEq.dec, Refraction.None)
        val moonEq = equator(Body.Moon, best, observer, EquatorEpoch.OfDate, Aberration.Corrected)
        val moonHor = horizon(best, observer, moonEq.ra, moonEq.dec, Refraction.None)

        val moonAlt = moonHor.altitude
        val sunAlt = sunHor.altitude
        val arcv = moonAlt - sunAlt
        val elong = separation(sunEq.ra * 15.0, sunEq.dec, moonEq.ra * 15.0, moonEq.dec)

        val semiDiameterArcMin = Math.toDegrees(asin(MOON_RADIUS_KM / (moonEq.dist * AU_KM))) * 60.0
        // Crescent width is the illuminated sliver across the moon's disc: semi-diameter
        // times (1 - cos(arc of light)). At conjunction the sliver is zero, at full moon
        // it is the whole diameter, which is how Yallop and Odeh both define it.
        val width = semiDiameterArcMin * (1.0 - cos(Math.toRadians(elong)))

        val conjunction = nearestNewMoon(sunsetInstant)
        val conjunctionAfterSunset = conjunction != null && conjunction.isAfter(sunsetInstant)

        val v = vValue(arcv, width)
        val zoneScore = when {
            moonsetFirst || conjunctionAfterSunset -> Zone.NONE
            else -> zoneOf(v)
        }

        return Evening(
            date = date,
            sunset = ZonedDateTime.ofInstant(sunsetInstant, zone),
            moonAltitude = moonAtSunset.altitude,
            sunAltitude = sunAtSunset.altitude,
            arcv = moonAtSunset.altitude - sunAtSunset.altitude,
            elongation = separation(
                sunAtSunset.azimuth, sunAtSunset.altitude, moonAtSunset.azimuth, moonAtSunset.altitude,
            ),
            widthArcMin = width,
            v = v,
            zone = zoneScore,
            moonSetsFirst = moonsetFirst,
            conjunctionAfterSunset = conjunctionAfterSunset,
            lagMinutes = lagMinutes,
            bestTime = ZonedDateTime.ofInstant(instantOf(best), zone),
            moonAzimuth = moonAtSunset.azimuth,
            sunAzimuth = sunAtSunset.azimuth,
            illumination = (1.0 - cos(Math.toRadians(elong))) / 2.0,
            ageHours = conjunction?.let { Duration.between(it, sunsetInstant).toMinutes() / 60.0 } ?: 0.0,
            northAngle = bearing(moonAlt, moonHor.azimuth, lat, 0.0),
            limbAngle = bearing(moonAlt, moonHor.azimuth, sunAlt, sunHor.azimuth),
            skyElongation = elong,
        )
    }

    /** Where the sun and moon stand in this place's sky at one moment, without refraction. */
    fun sunAndMoon(instant: Instant, lat: Double, lng: Double): Pair<HorizonPoint, HorizonPoint> {
        val t = timeOf(instant); val o = Observer(lat, lng, 0.0)
        fun at(b: Body) = place(b, t, o).let { HorizonPoint(it.altitude, it.azimuth) }
        return at(Body.Sun) to at(Body.Moon)
    }

    /** How the moon's face is turned: distance from the sun, then the tilt of its north and of its lit edge. */
    fun face(instant: Instant, lat: Double, lng: Double): Triple<Double, Double, Double> {
        val (sun, moon) = sunAndMoon(instant, lat, lng)
        return Triple(
            separation(sun.azimuth, sun.altitude, moon.azimuth, moon.altitude),
            bearing(moon.altitude, moon.azimuth, lat, 0.0),
            bearing(moon.altitude, moon.azimuth, sun.altitude, sun.azimuth),
        )
    }

    private fun place(body: Body, time: Time, observer: Observer): Topocentric {
        val eq = equator(body, time, observer, EquatorEpoch.OfDate, Aberration.Corrected)
        return horizon(time, observer, eq.ra, eq.dec, Refraction.None)
    }

    /** The new moon this evening belongs to, whether it is just past or still to come. */
    private fun nearestNewMoon(instant: Instant): Instant? =
        searchMoonPhase(0.0, timeOf(instant.minus(Duration.ofDays(14))), 30.0)?.let(::instantOf)

    /** Angle between two directions given as longitude and latitude, in degrees. */
    private fun separation(ra1: Double, dec1: Double, ra2: Double, dec2: Double): Double {
        val a = Math.toRadians(dec1); val b = Math.toRadians(dec2)
        val c = kotlin.math.sin(a) * kotlin.math.sin(b) + cos(a) * cos(b) * cos(Math.toRadians(ra1 - ra2))
        return Math.toDegrees(acos(c.coerceIn(-1.0, 1.0)))
    }

    /** Direction from one point of the sky to another, clockwise from the zenith. */
    private fun bearing(alt1: Double, az1: Double, alt2: Double, az2: Double): Double {
        val a = Math.toRadians(alt1); val b = Math.toRadians(alt2); val d = Math.toRadians(az2 - az1)
        return Math.toDegrees(kotlin.math.atan2(
            kotlin.math.sin(d) * cos(b),
            cos(a) * kotlin.math.sin(b) - kotlin.math.sin(a) * cos(b) * cos(d),
        ))
    }

    /** Tonight's disc from anywhere: lit share and whether it is growing. For the home screen. */
    fun phaseDegrees(instant: Instant): Double =
        io.github.cosinekitty.astronomy.moonPhase(timeOf(instant))

    /**
     * The three evenings that settle a month: the day of the new moon, when nothing can be
     * seen almost anywhere, and the two after it.
     */
    fun decidingEvenings(conjunction: Instant): List<LocalDate> {
        val first = conjunction.atZone(java.time.ZoneOffset.UTC).toLocalDate()
        return listOf(first, first.plusDays(1), first.plusDays(2))
    }

    /** Next new moon after [instant]. */
    fun nextConjunction(instant: Instant): Instant? {
        val found = searchMoonPhase(0.0, timeOf(instant), 40.0) ?: return null
        return instantOf(found)
    }

    private val monthTitles = mapOf(
        9 to "Ramadan",
        10 to "Shawwal (Eid al-Fitr)",
        12 to "Dhul Hijjah (Eid al-Adha)",
    )
    private val monthCodes = mapOf(9 to "rmd", 10 to "shw", 12 to "zhj")

    /**
     * The opening of a Hijri month at this place, with the evenings a sighting is
     * possible. [hijriMonth] is 9, 10 or 12 in the app's use, but any month works.
     */
    fun outlook(
        hijriYear: Int,
        hijriMonth: Int,
        lat: Double,
        lng: Double,
        elevationMetres: Double,
        zone: ZoneId,
        today: LocalDate = LocalDate.now(zone),
    ): Outlook {
        val approximate = runCatching {
            LocalDate.from(HijrahDate.of(hijriYear, hijriMonth, 1))
        }.getOrDefault(today)
        // The calculated month start can be a day or two off the conjunction, so search
        // for the new moon in a window around it rather than trusting the calendar.
        val conjunction = nextConjunction(approximate.minusDays(4).atTime(12, 0).toInstant(java.time.ZoneOffset.UTC))
            ?: approximate.atTime(12, 0).toInstant(java.time.ZoneOffset.UTC)
        val conjDate = conjunction.atZone(zone).toLocalDate()

        val evenings = ArrayList<Evening>()
        var date = conjDate.minusDays(1)
        while (date.isBefore(conjDate.plusDays(5))) {
            val e = evening(lat, lng, elevationMetres, date, zone)
            if (e.sunset != null) evenings.add(e)
            date = date.plusDays(1)
        }

        val byEye = evenings.firstOrNull { it.zone.byEye }
        val withAid = evenings.firstOrNull { it.zone.withAid }

        return Outlook(
            hijriYear = hijriYear,
            hijriMonth = hijriMonth,
            code = monthCodes[hijriMonth] ?: "%02d".format(java.util.Locale.ENGLISH, hijriMonth),
            title = monthTitles[hijriMonth] ?: "Month $hijriMonth",
            conjunction = conjunction,
            evenings = evenings,
            firstDay = byEye?.date?.plusDays(1),
            sightingEvening = byEye?.date,
            firstDayWithAid = withAid?.date?.plusDays(1),
        )
    }

    /**
     * Eid al-Adha is 10 Dhul Hijjah, so it sits nine days after the first of Dhul
     * Hijjah, not ten: day one already counts as the first day of the month.
     */
    fun eidAlAdha(firstOfDhulHijjah: LocalDate): LocalDate = firstOfDhulHijjah.plusDays(9)

    /** Distance in degrees between two angles, for tests and diagnostics. */
    fun angleGap(a: Double, b: Double): Double = abs(a - b)

    /** Solar elevation used by the refraction correction, exposed for diagnostics. */
    fun refractionLift(altitude: Double): Double {
        if (altitude > 89.0) return 0.0
        val te = Math.tan(Math.toRadians(altitude))
        val arcSec = if (altitude > 15.0) 58.1 / te - 0.07 / te.pow(3) + 0.000086 / te.pow(5)
        else if (altitude > -0.575) 1735.0 + altitude * (-518.2 + altitude * (103.4 + altitude * (-12.79 + altitude * 0.711)))
        else -20.774 / te
        return arcSec / 3600.0
    }

    @Suppress("unused")
    private fun degrees(x: Double): Double = Math.toDegrees(acos(cos(Math.toRadians(x))))
}
