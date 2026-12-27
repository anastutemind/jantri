package com.anaskhan.jantri.print

import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Ramadan
import com.anaskhan.jantri.core.Settings
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** One square of a printed month. */
data class PrintDay(
    val date: LocalDate, val inside: Boolean, val hijri: Int,
    /** The Hijri month that begins here, 1 to 12, or 0. */
    val starts: Int, val ends: Boolean,
    val fasting: Boolean, val sehri: String, val iftar: String,
    val names: List<String>,
)

class PrintMonth(val month: YearMonth, val days: List<PrintDay>, val hijri: List<Pair<Int, Int>>, val line: Line, val place: String, val method: String) {
    val title: String = month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    val rows get() = days.size / 7
}

/** A day of the Ramadan timetable. */
class FastRow(val day: Int, val date: LocalDate, val sehri: String, val fajr: String, val dhuhr: String, val asr: String, val iftar: String, val isha: String)
class PrintRamadan(val year: Int, val rows: List<FastRow>, val line: Line, val place: String, val method: String)

object PrintData {
    val URDU = listOf("محرم", "صفر", "ربیع الاول", "ربیع الثانی", "جمادی الاول", "جمادی الثانی", "رجب", "شعبان", "رمضان", "شوال", "ذوالقعدہ", "ذوالحجہ")

    /** Nastaliq packs letters that do not join tightly together. A sliver of space keeps small words readable. */
    fun airy(s: String) = s.replace(Regex("([رزڑژ])(?=[\u0621-\u06d3])"), "$1\u2009").replace(Regex("([اآدذڈو])(?=[\u0621-\u06d3])"), "$1\u200a")
    fun urduDigits(n: Int) = n.toString().map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")

    private fun short(minutes: Int, s: Settings) = PrayerComputer.fmt(minutes, s.use24Hour).substringBefore(" ")
    private fun method(s: Settings) = s.method.label

    fun month(of: YearMonth, s: Settings, monday: Boolean = false): PrintMonth {
        val first = of.atDay(1); val lead = if (monday) first.dayOfWeek.value - 1 else first.dayOfWeek.value % 7
        val count = (lead + of.lengthOfMonth() + 6) / 7 * 7; val from = first.minusDays(lead.toLong())
        // Every Hijri month that touches the page.
        val starts = generateSequence(HijriCalendar.current(s, from)) { (y, m) -> if (m == 12) y + 1 to 1 else y to m + 1 }
            .map { (y, m) -> Triple(y, m, HijriCalendar.start(y, m, s)) }.takeWhile { !it.third.isAfter(from.plusDays(count + 1L)) }.toList()
        val key = starts.flatMap { (y, m, at) -> HijriCalendar.keyDaysOf(m).map { (d, title, _) -> at.plusDays(d - 1L) to if (m == 9 && d == 1) "Ramadan begins" else title } }.groupBy({ it.first }, { it.second })
        val days = (0 until count).map { i ->
            val date = from.plusDays(i.toLong()); val inside = YearMonth.from(date) == of
            val run = starts.last { !it.third.isAfter(date) }; val at = ChronoUnit.DAYS.between(run.third, date).toInt() + 1
            val t = if (inside) PrayerComputer.compute(date, s) else null
            PrintDay(date, inside, at, if (at == 1) run.second else 0, starts.any { it.third == date.plusDays(1) }, run.second == 9,
                t?.let { short(PrayerComputer.sehriEnd(it, s), s) }.orEmpty(), t?.let { short(PrayerComputer.iftar(it, s), s) }.orEmpty(), key[date].orEmpty())
        }
        val shown = days.filter { it.inside }
        val spans = starts.filter { (_, _, at) -> !at.isAfter(shown.last().date) }.map { it.first to it.second }.takeLast(starts.count { !it.third.isAfter(shown.last().date) && starts.none { n -> n.third.isAfter(it.third) && !n.third.isAfter(shown.first().date) } })
        val fasts = shown.count { it.fasting }
        val line = if (fasts > 0) Lines.RAMADAN[if (shown.first().fasting) 2 else if (fasts > 15) 0 else 1] else Lines.YEAR[(of.monthValue - 1 + of.year) % Lines.YEAR.size]
        return PrintMonth(of, days, spans, line, s.placeName, method(s))
    }

    fun ramadan(today: LocalDate, s: Settings): PrintRamadan {
        val m = Ramadan.monthOf(today, s); val (y, _) = HijriCalendar.current(s, m.start)
        val end = HijriCalendar.start(y, 10, s); val many = ChronoUnit.DAYS.between(m.start, end).toInt().coerceIn(29, 30)
        return PrintRamadan(y, (0 until many).map { i ->
            val d = m.start.plusDays(i.toLong()); val t = PrayerComputer.compute(d, s)
            FastRow(i + 1, d, short(PrayerComputer.sehriEnd(t, s), s), short(t.fajr, s), short(t.dhuhr, s), short(t.asr, s), short(PrayerComputer.iftar(t, s), s), short(t.isha, s))
        }, Lines.RAMADAN[0], s.placeName, method(s))
    }
}
