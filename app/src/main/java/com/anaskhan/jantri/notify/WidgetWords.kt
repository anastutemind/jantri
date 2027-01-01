package com.anaskhan.jantri.notify

import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** What a widget says at one moment: worked out apart from how it is drawn. */
data class WidgetWords(
    val date: String, val place: String,
    val first: String, val firstAt: ZonedDateTime, val firstTime: String,
    val second: String, val secondTime: String,
    /** Minutes of today: when the fast begins and ends, and now. */
    val sehri: Int, val iftar: Int, val now: Int,
    val prayers: List<Pair<String, String>>, val next: Int,
    val ramadan: String,
) {
    companion object {
        fun of(s: Settings, at: LocalDateTime): WidgetWords {
            val today = at.toLocalDate(); val now = at.hour * 60 + at.minute
            val t = PrayerComputer.compute(today, s); val sehri = PrayerComputer.sehriEnd(t, s); val iftar = PrayerComputer.iftar(t, s)
            val morrow = PrayerComputer.compute(today.plusDays(1), s); val nextSehri = PrayerComputer.sehriEnd(morrow, s)
            fun time(m: Int) = PrayerComputer.fmt(m, s.use24Hour)
            val list = listOf("Fajr" to t.fajr, "Dhuhr" to t.dhuhr, "Asr" to t.asr, "Maghrib" to t.maghrib, "Isha" to t.isha)
            val coming = list.indexOfFirst { it.second > now }
            val times = list.map { it.first to time(it.second) }.toMutableList()
            // Once Isha has begun the next prayer is tomorrow's Fajr.
            if (coming < 0) times[0] = "Fajr" to time(morrow.fajr)
            val (first, second) = when {
                now < sehri -> Triple("Sehri ends", today, sehri) to ("Iftar" to time(iftar))
                now < iftar -> Triple("Iftar", today, iftar) to ("Sehri ends tomorrow" to time(nextSehri))
                else -> Triple("Sehri ends", today.plusDays(1), nextSehri) to ("Iftar tomorrow" to time(PrayerComputer.iftar(morrow, s)))
            }
            return WidgetWords(
                HijriCalendar.label(HijriCalendar.dayAt(at, s), s), s.placeName, first.first, PrayerComputer.at(first.second, first.third, s.zone), time(first.third),
                second.first, second.second, sehri, iftar, now, times, if (coming < 0) 0 else coming, ramadan(s, at),
            )
        }

        class Fast(val day: String, val date: String, val sehri: String, val iftar: String)
        /** Today, or tomorrow once today's iftar has passed, and the six days after it. */
        fun week(s: Settings, at: LocalDateTime): List<Fast> {
            val today = at.toLocalDate(); val over = at.hour * 60 + at.minute >= PrayerComputer.iftar(PrayerComputer.compute(today, s), s)
            return (0L..6L).map { n ->
                val d = today.plusDays(if (over) n + 1 else n); val t = PrayerComputer.compute(d, s)
                Fast(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), "${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}", PrayerComputer.fmt(PrayerComputer.sehriEnd(t, s), s.use24Hour), PrayerComputer.fmt(PrayerComputer.iftar(t, s), s.use24Hour))
            }
        }

        class Count(val top: String, val big: String, val under: String, val foot: String)
        fun countdown(s: Settings, at: LocalDateTime): Count {
            val today = at.toLocalDate(); val running = HijriCalendar.dayAt(at, s); val (year, month) = HijriCalendar.current(s, running); val here = HijriCalendar.start(year, month, s)
            val day = ChronoUnit.DAYS.between(here, running).toInt() + 1
            fun long(d: java.time.LocalDate) = "${d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}, ${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}"
            if (month == 9 && !(day == 1 && running != today)) return Count("Ramadan", "$day", if (day == 1) "first day" else "day of Ramadan", HijriCalendar.label(running, s))
            val start = if (month == 9) here else HijriCalendar.start(if (month > 9) year + 1 else year, 9, s); val away = ChronoUnit.DAYS.between(today, start)
            return Count("Ramadan", if (away == 1L) "1" else "$away", if (away == 1L) "day to go" else "days to go", "Expected ${long(start)}")
        }

        private fun ramadan(s: Settings, at: LocalDateTime): String {
            val today = at.toLocalDate(); val running = HijriCalendar.dayAt(at, s)
            val (year, month) = HijriCalendar.current(s, running)
            val day = ChronoUnit.DAYS.between(HijriCalendar.start(year, month, s), running).toInt() + 1
            if (month == 9) return if (day == 1 && running != today) "First fast tomorrow" else "Ramadan day $day"
            val away = ChronoUnit.DAYS.between(today, HijriCalendar.start(if (month > 9) year + 1 else year, 9, s))
            return if (away == 1L) "Ramadan tomorrow" else "Ramadan in $away days"
        }
    }
}
