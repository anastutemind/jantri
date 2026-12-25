package com.anaskhan.jantri.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Ramadan day numbering for the timetable, the countdown and the alerts.
 *
 * The date itself comes from [HijriCalendar], the same source the Moon screen reads, so
 * the sheet and the sky cannot disagree. What the user's masjid announces wins over both.
 */
object Ramadan {

    data class Month(val start: LocalDate, val days: Int, val year: Int)

    /** The Ramadan running on [today], otherwise the next one. */
    fun monthOf(today: LocalDate, settings: Settings): Month {
        val y = HijriCalendar.current(settings, today).first
        // Thirty rows always: the 29th evening decides whether the last one is fasted.
        return (y..y + 1).map { Month(HijriCalendar.start(it, 9, settings), 30, it) }
            .first { today.isBefore(it.start.plusDays(it.days.toLong())) }
    }

    /** Day of Ramadan (1..30), or null when [date] is outside the month. */
    fun dayOf(date: LocalDate, start: LocalDate): Int? {
        val idx = ChronoUnit.DAYS.between(start, date).toInt()
        return if (idx in 0..29) idx + 1 else null
    }
}
