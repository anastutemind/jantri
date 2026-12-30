package com.anaskhan.jantri.core

import java.time.LocalDate
import java.time.ZonedDateTime

/** A moment the counter on Today can run down to, with the words that stand over it. */
data class NextTime(val label: String, val at: ZonedDateTime)

/** Whichever comes next: a prayer, the end of sehri, iftar or tahajjud. */
object NextTimes {

    /**
     * Every moment from yesterday to tomorrow, in order. Three days, because the hours after Isha lead
     * into tomorrow, and far north in summer yesterday's Isha itself falls after midnight.
     *
     * Iftar comes a minute or so after maghrib. While [fasting] in Ramadan the counter runs straight to
     * iftar, so that nobody opens the fast on the earlier one.
     */
    fun around(today: LocalDate, s: Settings, fasting: Boolean): List<NextTime> = (-1L..1L).flatMap { away ->
        val date = today.plusDays(away)
        val t = PrayerComputer.compute(date, s)
        val iftar = PrayerComputer.iftar(t, s)
        // The clock starts again at midnight, so an Isha that reads earlier than maghrib is past it.
        val isha = if (t.isha < t.maghrib) t.isha + 1440 else t.isha
        buildList {
            add("Tahajjud in" to PrayerComputer.tahajjud(date, s))
            add("Sehri ends in" to PrayerComputer.sehriEnd(t, s))
            add("Fajr in" to t.fajr)
            add("Dhuhr in" to t.dhuhr)
            add("Asr in" to t.asr)
            if (!(fasting && iftar - t.maghrib in 0..CLOSE)) add("Maghrib in" to t.maghrib)
            add("Iftar in" to iftar)
            add("Isha in" to isha)
        }.map { (label, minute) -> NextTime(label, PrayerComputer.at(date, minute, s.zone)) }
    }.groupBy { it.at }.map { (at, same) -> NextTime(together(same.map { it.label }), at) }.sortedBy { it.at }

    fun after(now: ZonedDateTime, all: List<NextTime>): NextTime = all.first { it.at.isAfter(now) }

    /** Minutes between maghrib and iftar that still count as one moment in Ramadan. */
    private const val CLOSE = 5

    /** With no safety margin two names share a minute: "Sehri ends, Fajr in", "Maghrib, Iftar in". */
    private fun together(labels: List<String>) = labels.dropLast(1).joinToString("") { it.removeSuffix(" in") + ", " } + labels.last()
}
