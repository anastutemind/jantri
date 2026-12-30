package com.anaskhan.jantri.ui

import com.anaskhan.jantri.core.AsrJuristic
import com.anaskhan.jantri.core.AvoidTime
import com.anaskhan.jantri.core.AvoidTimes
import com.anaskhan.jantri.core.PrayerAlert
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import java.time.LocalDate

/** Everything Today names, in the order it comes. [flower] is the bloom that opens then in the garden. */
enum class Mark(val label: String, val prayer: PrayerAlert?, internal val flower: Flower) {
    TAHAJJUD("Tahajjud", PrayerAlert.TAHAJJUD, Flower.JASMINE), SEHRI("Sehri ends", null, Flower.JASMINE), FAJR("Fajr", PrayerAlert.FAJR, Flower.LOTUS),
    SUNRISE("Sunrise", null, Flower.LOTUS), DHUHR("Dhuhr", PrayerAlert.DHUHR, Flower.SUNFLOWER), ASR("Asr", PrayerAlert.ASR, Flower.HIBISCUS),
    MAGHRIB("Maghrib", PrayerAlert.MAGHRIB, Flower.ROSE), IFTAR("Iftar", null, Flower.ROSE), ISHA("Isha", PrayerAlert.ISHA, Flower.JASMINE),
    ;

    val meal get() = this == SEHRI || this == IFTAR
}

internal enum class Flower { JASMINE, LOTUS, SUNFLOWER, HIBISCUS, ROSE }

/** One time on one day, in minutes of that day, with the makruh stretch it begins or ends. */
class Moment(val mark: Mark, val minute: Int, val makruh: AvoidTime? = null)

internal object Moments {
    fun of(date: LocalDate, s: Settings): List<Moment> {
        val t = PrayerComputer.compute(date, s); val (rise, noon, set) = AvoidTimes.of(t, s)
        return listOf(
            Moment(Mark.TAHAJJUD, PrayerComputer.tahajjud(date, s)), Moment(Mark.SEHRI, PrayerComputer.sehriEnd(t, s)), Moment(Mark.FAJR, t.fajr),
            Moment(Mark.SUNRISE, t.sunrise, rise), Moment(Mark.DHUHR, t.dhuhr, noon), Moment(Mark.ASR, t.asr), Moment(Mark.MAGHRIB, t.maghrib, set),
            Moment(Mark.IFTAR, PrayerComputer.iftar(t, s)), Moment(Mark.ISHA, if (t.isha < t.maghrib) t.isha + 1440 else t.isha),
        )
    }

    /** Whether a time has an alert, or null where it can have none. */
    fun rings(m: Mark, s: Settings): Boolean? = when (m) {
        Mark.SEHRI -> s.notifySehriEndEnabled
        Mark.IFTAR -> s.notifyIftarEnabled
        Mark.SUNRISE -> null
        else -> m.prayer in s.prayerAlerts
    }

    fun ring(m: Mark, on: Boolean, s: Settings): Settings = when (m) {
        Mark.SEHRI -> s.copy(notifySehriEndEnabled = on)
        Mark.IFTAR -> s.copy(notifyIftarEnabled = on)
        else -> m.prayer?.let { s.copy(prayerAlerts = if (on) s.prayerAlerts + it else s.prayerAlerts - it) } ?: s
    }

    /** How a time was worked out, in a few words. */
    fun rule(m: Mark, s: Settings): String = when (m) {
        Mark.TAHAJJUD -> "The last third of the night"
        Mark.SEHRI -> if (s.sehriSafetyMin == 0) "At Fajr" else "${minutes(kotlin.math.abs(s.sehriSafetyMin))} ${if (s.sehriSafetyMin > 0) "before" else "after"} Fajr"
        Mark.FAJR -> "Dawn, the sun ${s.fajrAngle.plain()}° below"
        Mark.SUNRISE -> "Fajr ends"
        Mark.DHUHR -> "Just after the sun is highest"
        Mark.ASR -> "By the ${if (s.asr == AsrJuristic.HANAFI) "Hanafi" else "Shafi'i"} rule"
        Mark.MAGHRIB -> "When the sun has set"
        Mark.IFTAR -> if (s.iftarSafetyMin == 0) "At Maghrib" else "${minutes(kotlin.math.abs(s.iftarSafetyMin))} ${if (s.iftarSafetyMin > 0) "after" else "before"} Maghrib"
        Mark.ISHA -> s.ishaAngle?.let { "Night, the sun ${it.plain()}° below" } ?: "${s.method.ishaMinutes ?: 90} min after Maghrib"
    }

    /** "7:01 to 7:16", without AM or PM where it is plain from the line it stands on. */
    fun span(z: AvoidTime, s: Settings): String = "${PrayerComputer.fmt(z.from, s.use24Hour).substringBefore(' ')} to ${PrayerComputer.fmt(z.to, s.use24Hour).substringBefore(' ')}"

    fun minutes(n: Int) = if (n < 60) "$n min" else "${n / 60} h" + if (n % 60 > 0) " ${n % 60} min" else ""
    private fun Double.plain() = if (this % 1.0 == 0.0) toInt().toString() else toString()
}
