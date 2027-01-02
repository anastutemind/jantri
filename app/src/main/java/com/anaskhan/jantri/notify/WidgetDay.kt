package com.anaskhan.jantri.notify

import com.anaskhan.jantri.core.AvoidTime
import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.NextTime
import com.anaskhan.jantri.core.NextTimes
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Ramadan
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.ui.Mark
import com.anaskhan.jantri.ui.Moment
import com.anaskhan.jantri.ui.Moments
import com.anaskhan.jantri.ui.nextMark
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** One day as the larger widgets show it: every time, what comes next, the makruh times and the Islamic days around it. */
internal class WidgetDay(val s: Settings, val at: LocalDateTime) {
    private val now = at.atZone(s.zone); private val today = at.toLocalDate()
    /** The Islamic day that is running; it is a day ahead of the other calendar from Maghrib to midnight. */
    val running: LocalDate = HijriCalendar.dayAt(at, s)
    val date = HijriCalendar.label(running, s)
    val west: String = at.format(long); val westShort: String = at.format(short)

    /** What the large counter runs down to, the same as on Today. */
    val next: NextTime = NextTimes.after(now, NextTimes.around(today, s, fasting = Ramadan.dayOf(today, Ramadan.monthOf(today, s).start) != null))
    val mark: Mark = nextMark(next.label)

    /** The day whose times are listed: the one that holds the next time, so that after Isha it is tomorrow's. */
    val day: LocalDate = listOf(today, today.plusDays(1), today.minusDays(1)).first { d -> Moments.of(d, s).any { it.mark == mark && PrayerComputer.at(d, it.minute, s.zone) == next.at } }
    /** Now, in minutes of [day]: below nought when that is still to come. */
    val minute: Int = at.hour * 60 + at.minute + ChronoUnit.DAYS.between(day, today).toInt() * 1440
    /** On a fast the counter runs straight to iftar, so it stands before Maghrib. */
    val all: List<Moment> = Moments.of(day, s).let { m -> if (mark != Mark.IFTAR) m else m.toMutableList().apply { val i = indexOfFirst { it.mark == Mark.MAGHRIB }; if (i >= 0 && !past(this[i])) add(i, removeAt(i + 1)) } }
    fun past(m: Moment) = m.minute <= minute
    fun of(m: Mark) = all.first { it.mark == m }
    val makruh: List<AvoidTime> = all.mapNotNull { it.makruh }.sortedBy { it.from }
    /** The makruh time that is on or comes next, if there is one left in this day. */
    val ahead: AvoidTime? get() = makruh.firstOrNull { it.to > minute }
    val dayName = when (day) { today -> "today"; today.plusDays(1) -> "tomorrow"; else -> "" }

    /** The next of the five prayers, whatever the counter runs to. */
    val prayer: Pair<Moment, ZonedDateTime> = listOf(today.minusDays(1), today, today.plusDays(1)).flatMap { d -> Moments.of(d, s).filter { it.mark in five }.map { it to PrayerComputer.at(d, it.minute, s.zone) } }.first { it.second.isAfter(now) }

    /** A time as it is written beside its name, and with AM or PM where it stands alone. */
    fun time(m: Int) = PrayerComputer.fmt(m, s.use24Hour).substringBefore(' ')
    fun full(m: Int) = PrayerComputer.fmt(m, s.use24Hour)

    class Day(val hijri: Int, val date: LocalDate)
    /** The Islamic days from three before the running one to three after it. */
    val week: List<Day> by lazy { (-3L..3L).map { n -> val d = running.plusDays(n); val (y, m) = HijriCalendar.current(s, d); Day(ChronoUnit.DAYS.between(HijriCalendar.start(y, m, s), d).toInt() + 1, d) } }

    /** The Islamic month that is running. */
    val month by lazy { val (y, m) = HijriCalendar.current(s, running); HijriCalendar.month(y, m, s) }
    val hijriDay: Int get() = ChronoUnit.DAYS.between(month.start, running).toInt() + 1
    /** The next day or night people plan around, in this month or one of the next, and how far off it is. */
    val feast: Triple<String, String, String>? by lazy {
        HijriCalendar.upcoming(s, running, 6).firstNotNullOfOrNull { m -> m.keyDays.firstOrNull { !it.date.isBefore(running) }?.let { k ->
            val away = ChronoUnit.DAYS.between(running, k.date); val evening = k.date.minusDays(1)
            Triple(k.title, "${k.hijriDay} ${m.name}", when {
                // A night comes before its day.
                k.night && today.isBefore(evening) -> "night of ${evening.format(brief)}"; k.night && (today == evening) -> "tonight"
                away == 0L -> "today"; away == 1L -> "tomorrow"; else -> "in $away days"
            })
        } }
    }

    companion object {
        val five = listOf(Mark.FAJR, Mark.DHUHR, Mark.ASR, Mark.MAGHRIB, Mark.ISHA)
        private val brief = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
        private val long = DateTimeFormatter.ofPattern("EEE, d MMMM", Locale.ENGLISH); private val short = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)

        /**
         * When what the widgets show next changes by itself: a time or a makruh stretch begins or ends, the Islamic day
         * turns at maghrib, or the other one at midnight.
         */
        fun turn(s: Settings, at: LocalDateTime): LocalDateTime {
            val today = at.toLocalDate()
            return (-1L..1L).flatMap { n -> val d = today.plusDays(n); Moments.of(d, s).flatMap { m -> listOfNotNull(m.minute, m.makruh?.from, m.makruh?.to) }.map { PrayerComputer.at(d, it, s.zone).toLocalDateTime() } + d.plusDays(1).atStartOfDay() }.filter { it.isAfter(at) }.min()
        }
    }
}
