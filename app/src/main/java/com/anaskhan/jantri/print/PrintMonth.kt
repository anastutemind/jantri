package com.anaskhan.jantri.print

import com.anaskhan.jantri.core.Ashras
import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** One day of a printed jantri. */
class SheetRow(
    /** The day of the sheet's own month, and the date beside it in the other calendar. */
    val number: Int, val beside: String, val date: LocalDate, val sehri: String, val iftar: String,
    /** A day people wait for, like Ashura or Eid. */
    val feast: String?,
    /** A night that begins at this day's iftar, like Shab-e-Barat or the 27th of Ramadan. */
    val night: String?,
)

/** A month with when sehri ends and iftar on every day. [ramadan] sheets carry the three ashras. */
class TimeSheet(val title: String, val urdu: String, val under: String, val rows: List<SheetRow>, val ramadan: Boolean, val line: Line)

object PrintData {
    val URDU = listOf("محرم", "صفر", "ربیع الاول", "ربیع الثانی", "جمادی الاول", "جمادی الثانی", "رجب", "شعبان", "رمضان", "شوال", "ذوالقعدہ", "ذوالحجہ")
    private val SHORT = listOf("Muharram", "Safar", "Rabi I", "Rabi II", "Jumada I", "Jumada II", "Rajab", "Shaban", "Ramadan", "Shawwal", "Qadah", "Hijjah")

    /** Nastaliq packs letters that do not join tightly together. A sliver of space keeps small words readable. */
    fun airy(s: String) = s.replace(Regex("([رزڑژ])(?=[\u0621-\u06d3])"), "$1\u2009").replace(Regex("([اآدذڈو])(?=[\u0621-\u06d3])"), "$1\u200a")
    fun urduDigits(n: Int) = n.toString().map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")

    private fun short(minutes: Int, s: Settings) = PrayerComputer.fmt(minutes, s.use24Hour).substringBefore(" ")

    private class Hijri(val year: Int, val month: Int, val day: Int)

    private fun rows(from: LocalDate, many: Int, s: Settings, islamic: Boolean): Pair<List<SheetRow>, List<Hijri>> {
        // Every Hijri month these days touch, and the one after, whose first night may fall on the last day.
        val starts = generateSequence(HijriCalendar.current(s, from)) { (y, m) -> if (m == 12) y + 1 to 1 else y to m + 1 }
            .map { (y, m) -> Triple(y, m, HijriCalendar.start(y, m, s)) }.takeWhile { !it.third.isAfter(from.plusDays(many + 1L)) }.toList()
        fun of(d: LocalDate) = starts.last { !it.third.isAfter(d) }.let { Hijri(it.first, it.second, ChronoUnit.DAYS.between(it.third, d).toInt() + 1) }
        val days = List(many) { of(from.plusDays(it.toLong())) }
        return days.mapIndexed { i, h ->
            val date = from.plusDays(i.toLong()); val t = PrayerComputer.compute(date, s); val next = of(date.plusDays(1))
            val feast = HijriCalendar.keyDaysOf(h.month).firstOrNull { it.first == h.day && !it.third }?.second
            val night = if (next.month == 9 && Ashras.oddNight(next.day)) "Night ${next.day}" else HijriCalendar.keyDaysOf(next.month).firstOrNull { it.first == next.day && it.third && next.month != 9 }?.second
            SheetRow(
                if (islamic) h.day else date.dayOfMonth,
                if (islamic) "${date.dayOfMonth} ${date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}" else "${h.day} ${SHORT[h.month - 1]}",
                date, short(PrayerComputer.sehriEnd(t, s), s), short(PrayerComputer.iftar(t, s), s), feast.takeIf { it != "First fast" || !islamic }, night,
            )
        } to days
    }

    /** An Islamic month, 1 to 12, of a Hijri [year]. */
    fun islamic(year: Int, month: Int, s: Settings): TimeSheet {
        val start = HijriCalendar.start(year, month, s); val next = if (month == 12) HijriCalendar.start(year + 1, 1, s) else HijriCalendar.start(year, month + 1, s)
        val many = ChronoUnit.DAYS.between(start, next).toInt().coerceIn(29, 30); val rows = rows(start, many, s, true).first; val end = rows.last().date
        fun day(d: LocalDate) = "${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}"
        val name = airy(if (month == 9) "رمضان المبارک" else URDU[month - 1])
        return TimeSheet(
            "${HijriCalendar.names[month - 1]} $year", "$name ${urduDigits(year)}", "${day(start)}${if (start.year != end.year) " ${start.year}" else ""} to ${day(end)} ${end.year}, ${s.placeName}",
            rows, month == 9, if (month == 9) Lines.RAMADAN[0] else Lines.YEAR[(month - 1 + year) % Lines.YEAR.size],
        )
    }

    /** A month of the English year, with the Islamic date beside each day. */
    fun english(of: YearMonth, s: Settings): TimeSheet {
        val (rows, days) = rows(of.atDay(1), of.lengthOfMonth(), s, false); val runs = days.distinctBy { it.month }
        val urdu = runs.mapIndexed { i, r -> airy(URDU[r.month - 1]) + if (i == runs.lastIndex || runs[i + 1].year != r.year) " " + urduDigits(r.year) else "" }.joinToString(" – ")
        val fasts = days.count { it.month == 9 }
        return TimeSheet("${of.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${of.year}", urdu, s.placeName, rows, false,
            if (fasts > 0) Lines.RAMADAN[if (days.first().month == 9) 2 else if (fasts > 15) 0 else 1] else Lines.YEAR[(of.monthValue - 1 + of.year) % Lines.YEAR.size])
    }
}
