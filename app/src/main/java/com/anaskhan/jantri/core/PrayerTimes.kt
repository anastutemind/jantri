package com.anaskhan.jantri.core

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/**
 * Everything the user can change. Defaults are tuned for India: Karachi angles (18/18,
 * the convention Indian jantri sheets follow), Hanafi Asr, and a two minute sehri safety
 * margin that matches how most printed sheets round.
 */
data class Settings(
    val placeName: String = "Bhopal, Madhya Pradesh",
    val lat: Double = 23.2547,
    val lng: Double = 77.4029,
    val elevationMetres: Int = 0,
    val zoneId: String = "Asia/Kolkata",

    val methodId: String = "karachi",
    /** Custom overrides. Null means "use the method's value". */
    val customFajrAngle: Double? = null,
    val customIshaAngle: Double? = null,
    val asr: AsrJuristic = AsrJuristic.HANAFI,
    val highLatitudeRule: HighLatitudeRule = HighLatitudeRule.NONE,

    /** Per-prayer minute corrections, the same idea as "adjustment" in any salah app. */
    val adjFajr: Int = 0,
    val adjSunrise: Int = 0,
    val adjDhuhr: Int = 0,
    val adjAsr: Int = 0,
    val adjMaghrib: Int = 0,
    val adjIsha: Int = 0,

    /** Sehri stops this many minutes BEFORE Fajr (safety margin, like a printed sheet). */
    val sehriSafetyMin: Int = 2,
    /** Iftar is this many minutes AFTER sunset (ihtiyat). */
    val iftarSafetyMin: Int = 1,

    /** Ramadan day 1 as announced locally. Null = follow [monthRule]. */
    val ramadanStartOverride: String? = null,
    /** What decides the start of every Hijri month. */
    val monthRule: MonthRule = MonthRule.LOCAL,
    /** Announced starts for the other months, in days from the calculated one: "1448-10" to 1. */
    val monthShifts: Map<String, Int> = emptyMap(),

    /** Notifications */
    val notifySehriLeadMinutes: Int = 15,
    val notifySehriLeadEnabled: Boolean = true,
    val notifySehriEndEnabled: Boolean = true,
    val notifyIftarLeadMinutes: Int = 10,
    val notifyIftarLeadEnabled: Boolean = true,
    val notifyIftarEnabled: Boolean = true,
    val notifyAdhanEnabled: Boolean = false,
    /** Fasting outside Ramadan (Shawwal, Mondays, qada). Off means alerts only ring in the month. */
    val notifyOutsideRamadan: Boolean = false,

    /** Daily alerts beyond the fast, any of [PrayerAlert]. */
    val prayerAlerts: Set<PrayerAlert> = emptySet(),
    /** The small sounds that are turned off, by name. */
    val quiet: Set<String> = emptySet(),
    /** A light tap under the finger when something on the page is moved. */
    val touchTaps: Boolean = true,
    /** Ring until dismissed, on the phone's alarm volume, instead of a single chime. */
    val ringAsAlarm: Boolean = false,
    /** What the alarm plays: "" for the azaan at iftar and prayers with a chime for the rest, "chime" for the chime always,
     *  "phone" for the phone's alarm, or the address of a sound on the phone. */
    val alarmSound: String = "",
    val alarmSoundName: String = "",

    val use24Hour: Boolean = false,
    /** Days that are over are shown in grey. */
    val fadePast: Boolean = false,

    /** How long after sunrise and before sunset prayer is held back. Sheets print 10 to 20. */
    val sunMarginMin: Int = 15,
    val look: Look = Look.SYSTEM,
    val design: Design = Design.TASBIH,
    /** Today's panel shows the sky from the ground instead of the Earth from space. */
    val skyFromGround: Boolean = false,
    /** Whether the question about the place has been answered, or put aside. */
    val placeAsked: Boolean = false,

    /** The place was put aside, not chosen: the app is guessing. */
    val placeIsGuess: Boolean = false,
) {
    val method: Method get() = Methods.byId(methodId)
    /** Whether any prayer has been moved by hand. */
    val adjusted: Boolean get() = listOf(adjFajr, adjSunrise, adjDhuhr, adjAsr, adjMaghrib, adjIsha).any { it != 0 }
    val fajrAngle: Double get() = customFajrAngle ?: method.fajrAngle
    val ishaAngle: Double? get() = customIshaAngle ?: method.ishaAngle
    val zone: ZoneId get() = runCatching { ZoneId.of(zoneId) }.getOrDefault(ZoneId.of("Asia/Kolkata"))
}

/** The ways the whole app can look. The first is the one a new phone opens in. */
enum class Design(val label: String, val title: String, val about: String) {
    TASBIH("Tasbih", "Tasbih, the beads", "A stone for each time, from the first at the top to the last at the bottom. A line marks now."),
    ZAMEEN("Zameen", "Zameen, the Earth", "The Earth from space, with each prayer sweeping over it towards you."),
    ZEENA("Zeena", "Zeena, the stairs", "Each time is a step. The ball rolls along the one you are on and drops when the next begins."),
    SAAYA("Saaya", "Saaya, the shadow", "A pin on a stone dial. Its shadow goes round once a day and points to the time now."),
    SAAHUL("Saahul", "Saahul, the weights", "A clay weight on a string for each time. It comes down as its time gets closer and stands on the shelf when the time is here."),
    ;

    companion object {
        /** What a phone gets for the design it had. Of the two that are gone, the garden gives way to the beads and the sky to the Earth. */
        fun kept(name: String?): Design = entries.firstOrNull { it.name == name } ?: if (name == "BAGH") TASBIH else ZAMEEN
    }
}

enum class Look(val label: String) { SYSTEM("Phone's setting"), LIGHT("Light"), DARK("Dark") }

enum class PrayerAlert(val label: String, val detail: String) {
    TAHAJJUD("Tahajjud", "When the last third of the night begins"),
    FAJR("Fajr", "At dawn, by your calculation method"),
    DHUHR("Dhuhr", "Just after noon"),
    ASR("Asr", "By your Asr setting"),
    MAGHRIB("Maghrib", "At sunset. Quiet on days the iftar alert rings"),
    ISHA("Isha", "When twilight ends"),
}

/** Times for one calendar day, as minutes after local midnight. */
data class DayTimes(
    val date: LocalDate,
    val fajr: Int,
    val sunrise: Int,
    val dhuhr: Int,
    val asr: Int,
    val maghrib: Int,
    val isha: Int,
    val fajrAngle: Double,
    val resolvedFajr: Boolean = true,
    val resolvedIsha: Boolean = true,
)

object PrayerComputer {

    private fun fixHour(h: Double): Double = Solar.fixHour(h)

    fun compute(date: LocalDate, s: Settings): DayTimes {
        val zone = s.zone
        val offsetHours = zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0
        val lat = s.lat
        val lng = s.lng

        val jd = Solar.julian(date.year, date.monthValue, date.dayOfMonth)
        val riseSetAngle = 0.833 + Solar.elevationAngle(s.elevationMetres.toDouble())

        fun sunAngleTime(angle: Double, ccw: Boolean, guess: Double): Double? =
            solarTime(jd, lat, lng, offsetHours, angle, ccw, guess)

        fun asrAngle(guess: Double): Double {
            val jdGuess = jd - lng / (15.0 * 24.0) + (guess - offsetHours) / 24.0
            val (decl, _) = Solar.sunPosition(jdGuess)
            val angle = -Math.toDegrees(kotlin.math.atan(1.0 / (s.asr.factor + tanDeg(Math.abs(lat - decl)))))
            return angle
        }

        fun toLocal(hours: Double): Double = fixHour(hours + offsetHours - lng / 15.0)

        val (_, eqtNoon) = Solar.sunPosition(jd - lng / (15.0 * 24.0))
        val noonLocal = toLocal(fixHour(12.0 - eqtNoon))

        val sunriseRaw = sunAngleTime(riseSetAngle, true, 5.0)
        val sunsetRaw = sunAngleTime(riseSetAngle, false, 18.0)
        // Jafari and Tehran wait for the redness to leave the east, so maghrib is an angle
        // below the horizon and not sunset itself.
        val maghribRaw = s.method.maghribAngle?.let { sunAngleTime(it, false, 18.0) } ?: sunsetRaw
        var fajrRaw = sunAngleTime(s.fajrAngle, true, 5.0)
        var ishaRaw = s.ishaAngle?.let { sunAngleTime(it, false, 18.0) }
        val asrRaw = sunAngleTime(asrAngle(13.0), false, 13.0)

        // High latitude fallbacks, only relevant far from the equator.
        // These stay in the same solar hours as the raw values; toLocal runs once, below.
        if (sunriseRaw != null && sunsetRaw != null) {
            val nightLength = fixHour(sunriseRaw - sunsetRaw)
            if (s.highLatitudeRule != HighLatitudeRule.NONE) {
                val portion = when (s.highLatitudeRule) {
                    HighLatitudeRule.ONE_SEVENTH -> nightLength / 7.0
                    else -> nightLength / 2.0
                }
                if (fajrRaw == null) fajrRaw = sunriseRaw - portion
                if (ishaRaw == null && s.ishaAngle != null) ishaRaw = sunsetRaw + portion
            }
            // Last resort so the app never shows a blank where a time belongs.
            if (fajrRaw == null) fajrRaw = sunriseRaw - Math.min(nightLength / 7.0, 1.5)
            if (ishaRaw == null && s.ishaAngle != null) ishaRaw = sunsetRaw + Math.min(nightLength / 7.0, 1.5)
        }

        val sunrise = toLocal(sunriseRaw ?: noonLocal)
        val maghrib = toLocal(maghribRaw ?: noonLocal)
        val fajr = toLocal(fajrRaw ?: sunrise)
        val asr = toLocal(asrRaw ?: noonLocal)
        val isha = when {
            s.ishaAngle != null -> toLocal(ishaRaw ?: maghrib)
            else -> maghrib + ishaMinutesOn(date, s) / 60.0
        }
        val dhuhr = noonLocal

        fun minutesOf(hours: Double, adj: Int): Int = Math.round(hours * 60.0).toInt() + adj

        return DayTimes(
            date = date,
            fajr = minutesOf(fajr, s.adjFajr),
            sunrise = minutesOf(sunrise, s.adjSunrise),
            dhuhr = minutesOf(dhuhr, s.adjDhuhr),
            asr = minutesOf(asr, s.adjAsr),
            maghrib = minutesOf(maghrib, s.adjMaghrib),
            isha = minutesOf(isha, s.adjIsha),
            fajrAngle = s.fajrAngle,
            resolvedFajr = fajrRaw != null,
            resolvedIsha = ishaRaw != null || s.ishaAngle == null,
        )
    }

    /** Solar hour at which the sun stands [angle] degrees below the horizon, or null if it never does. */
    private fun solarTime(
        jd: Double, lat: Double, lng: Double, offsetHours: Double, angle: Double, morning: Boolean, guess: Double,
    ): Double? {
        val (decl, eqt) = Solar.sunPosition(jd - lng / (15.0 * 24.0) + (guess - offsetHours) / 24.0)
        val x = (-sinDeg(angle) - sinDeg(decl) * sinDeg(lat)) / (cosDeg(decl) * cosDeg(lat))
        if (x < -1.0 || x > 1.0) return null
        val t = Math.toDegrees(kotlin.math.acos(x)) / 15.0
        return fixHour(12.0 - eqt) + if (morning) -t else t
    }

    /** Clock minutes when the sun is [angle] degrees below the horizon; negative means above it. */
    fun sunAt(date: LocalDate, angle: Double, morning: Boolean, s: Settings): Int? {
        val offset = s.zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0
        val jd = Solar.julian(date.year, date.monthValue, date.dayOfMonth)
        val t = solarTime(jd, s.lat, s.lng, offset, angle, morning, if (morning) 5.0 else 18.0) ?: return null
        return Math.round(fixHour(t + offset - s.lng / 15.0) * 60.0).toInt()
    }

    /** The last third of the night, maghrib to fajr: the best time for tahajjud, on the morning of [date]. */
    fun tahajjud(date: LocalDate, s: Settings): Int {
        val fajr = compute(date, s).fajr
        val night = fajr + 1440 - compute(date.minusDays(1), s).maghrib
        return fajr - night / 3
    }

    private fun sinDeg(x: Double) = kotlin.math.sin(Math.toRadians(x))
    private fun cosDeg(x: Double) = kotlin.math.cos(Math.toRadians(x))
    private fun tanDeg(x: Double) = kotlin.math.tan(Math.toRadians(x))

    /** Fixed-interval Isha. Umm al-Qura stretches it from 90 to 120 minutes in Ramadan. */
    fun ishaMinutesOn(date: LocalDate, s: Settings): Int {
        val base = s.method.ishaMinutes ?: 90
        val ramadan = s.method.ishaMinutesRamadan ?: return base
        return if (Ramadan.dayOf(date, Ramadan.monthOf(date, s).start) != null) ramadan else base
    }

    /** Sehri ends at Fajr minus the safety margin. */
    fun sehriEnd(t: DayTimes, s: Settings): Int = t.fajr - s.sehriSafetyMin

    /** Iftar is Maghrib plus the precaution margin. */
    fun iftar(t: DayTimes, s: Settings): Int = t.maghrib + s.iftarSafetyMin

    fun at(date: LocalDate, minutesOfDay: Int, zone: ZoneId): ZonedDateTime =
        date.atStartOfDay(zone).plusMinutes(minutesOfDay.toLong())

    fun fmt(minutesOfDay: Int, use24h: Boolean): String {
        val m = ((minutesOfDay % 1440) + 1440) % 1440
        val h = m / 60
        val min = m % 60
        return if (use24h) {
            String.format(Locale.ENGLISH, "%02d:%02d", h, min)
        } else {
            val h12 = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            String.format(Locale.ENGLISH, "%d:%02d %s", h12, min, if (h < 12) "AM" else "PM")
        }
    }
}
