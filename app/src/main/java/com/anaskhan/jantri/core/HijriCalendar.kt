package com.anaskhan.jantri.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit
import java.util.concurrent.ConcurrentHashMap

/** What counts as "the moon was seen" when the app works out a month. */
enum class MonthRule(val label: String, val detail: String) {
    LOCAL("Naked eye", "The month starts after the first evening the crescent can be seen by eye from your place."),
    OPTICAL("Telescope", "Accepts a crescent that can only be found with binoculars or a telescope. Often a day earlier."),
    UMM_AL_QURA("Saudi calendar", "The printed Umm al-Qura calendar. It is set years ahead and does not wait for a sighting."),
}

/** A date inside a month that people plan around. [night] ones begin at maghrib the day before. */
data class KeyDay(val title: String, val hijriDay: Int, val date: LocalDate, val night: Boolean)

/**
 * One Hijri month as this place should expect it.
 *
 * Every month obeys the same rule: it opens at maghrib on the evening the crescent is
 * seen, and the day that follows is day 1. Eid al-Adha only looks different because it is
 * day 10 of its month, so its moon is looked for ten evenings earlier.
 */
data class IslamicMonth(
    val year: Int,
    val month: Int,
    /** Day 1, after any adjustment. */
    val start: LocalDate,
    /** Day 1 as calculated, before adjustment. */
    val calculated: LocalDate,
    val days: Int,
    val conjunction: Instant,
    /** The sky here on the evening before [calculated] and on the one before that. */
    val sighting: Crescent.Evening?,
    val before: Crescent.Evening?,
    /** Maghrib on the evening the month opens, minutes after midnight. */
    val opensAt: Int,
) {
    val name: String get() = HijriCalendar.names[month - 1]
    val shift: Int get() = ChronoUnit.DAYS.between(calculated, start).toInt()
    /** The evening to go out and look: the last one of the month before. */
    val lookOn: LocalDate get() = start.minusDays(1)
    val evenings: List<LocalDate> get() = Crescent.decidingEvenings(conjunction)
    val keyDays: List<KeyDay> get() = HijriCalendar.keyDaysOf(month).map { (day, title, night) ->
        KeyDay(title, day, start.plusDays(day - 1L), night)
    }
    /** The day this month is waited for: Eid al-Adha rather than 1 Dhul Hijjah. */
    val headline: KeyDay
        get() = keyDays.firstOrNull { it.title.startsWith("Eid") } ?: KeyDay(name, 1, start, false)
    val ummAlQura: LocalDate? get() = HijriCalendar.ummAlQura(year, month)
}

/** A moment on the way into a month. [timed] is false where only the date matters. */
data class MonthStep(val label: String, val at: ZonedDateTime, val timed: Boolean)

/** New moon, sighting, first day and any feast, in the order they happen. */
fun IslamicMonth.steps(s: Settings): List<MonthStep> {
    val maghrib = PrayerComputer.at(lookOn, opensAt, s.zone)
    val dawn = { d: LocalDate -> d.atTime(4, 0).atZone(s.zone) }
    return listOfNotNull(
        MonthStep("New moon", conjunction.atZone(s.zone), true),
        MonthStep("Look for the moon", maghrib, true),
        MonthStep("$name begins", maghrib, true),
        MonthStep(headline.title.takeIf { it.startsWith("Eid") && month == 10 } ?: if (month == 9) "First fast" else "First day", dawn(start), false),
        headline.takeIf { it.hijriDay > 1 }?.let { MonthStep(it.title, dawn(it.date), false) },
    ).sortedBy { it.at.toInstant() }
}

object HijriCalendar {

    val names = listOf(
        "Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Awwal",
        "Jumada al-Thani", "Rajab", "Shaban", "Ramadan", "Shawwal", "Dhul Qadah", "Dhul Hijjah",
    )

    const val MAX_SHIFT = 2

    internal fun keyDaysOf(month: Int): List<Triple<Int, String, Boolean>> = when (month) {
        1 -> listOf(Triple(1, "Islamic new year", false), Triple(10, "Ashura", false))
        3 -> listOf(Triple(12, "Mawlid", false))
        7 -> listOf(Triple(27, "Shab-e-Meraj", true))
        8 -> listOf(Triple(15, "Shab-e-Barat", true))
        9 -> listOf(Triple(1, "First fast", false), Triple(27, "27th night", true))
        10 -> listOf(Triple(1, "Eid al-Fitr", false))
        12 -> listOf(Triple(9, "Day of Arafah", false), Triple(10, "Eid al-Adha", false))
        else -> emptyList()
    }

    fun ummAlQura(year: Int, month: Int): LocalDate? =
        runCatching { LocalDate.from(HijrahDate.of(year, month, 1)) }.getOrNull()

    private val cache = ConcurrentHashMap<String, Crescent.Outlook>()

    private fun outlook(year: Int, month: Int, s: Settings): Crescent.Outlook {
        val key = "$year/$month/${Math.round(s.lat * 50)}/${Math.round(s.lng * 50)}/${s.zoneId}"
        cache[key]?.let { return it }
        if (cache.size > 200) cache.clear()
        return Crescent.outlook(year, month, s.lat, s.lng, 0.0, s.zone).also { cache[key] = it }
    }

    /** Day 1 by the chosen rule, before any adjustment. */
    fun calculated(year: Int, month: Int, s: Settings): LocalDate {
        val printed = ummAlQura(year, month)
        if (s.monthRule == MonthRule.UMM_AL_QURA && printed != null) return printed
        val o = outlook(year, month, s)
        val seen = if (s.monthRule == MonthRule.OPTICAL) o.firstDayWithAid else o.firstDay
        // Far north or south the sun may not set at all; the printed calendar still answers.
        return seen ?: printed ?: o.conjunction.atZone(s.zone).toLocalDate().plusDays(2)
    }

    fun start(year: Int, month: Int, s: Settings): LocalDate {
        val base = calculated(year, month, s)
        if (month == 9) {
            val announced = s.ramadanStartOverride?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            // Only the Ramadan it was announced for, never the next one.
            if (announced != null && ChronoUnit.DAYS.between(base, announced) in -5L..5L) return announced
            return base
        }
        return base.plusDays((s.monthShifts[key(year, month)] ?: 0).toLong())
    }

    /** Settings with this month moved by [days] from its calculated start. */
    fun shifted(s: Settings, year: Int, month: Int, days: Int): Settings {
        val d = days.coerceIn(-MAX_SHIFT, MAX_SHIFT)
        if (month == 9) {
            val date = calculated(year, month, s).plusDays(d.toLong())
            return s.copy(ramadanStartOverride = if (d == 0) null else date.toString())
        }
        val k = key(year, month)
        return s.copy(monthShifts = if (d == 0) s.monthShifts - k else s.monthShifts + (k to d))
    }

    fun month(year: Int, month: Int, s: Settings): IslamicMonth {
        val o = outlook(year, month, s)
        val calculated = calculated(year, month, s)
        val start = start(year, month, s)
        val (ny, nm) = next(year, month)
        fun sky(date: LocalDate) = o.evenings.firstOrNull { it.date == date }
        return IslamicMonth(
            year = year, month = month, start = start, calculated = calculated,
            days = ChronoUnit.DAYS.between(start, start(ny, nm, s)).toInt(),
            conjunction = o.conjunction,
            sighting = sky(calculated.minusDays(1)), before = sky(calculated.minusDays(2)),
            opensAt = PrayerComputer.compute(start.minusDays(1), s).maghrib,
        )
    }

    /** The month running on [today], then the ones after it. */
    fun upcoming(s: Settings, today: LocalDate, count: Int = 14): List<IslamicMonth> {
        var (y, m) = current(s, today)
        return List(count) { month(y, m, s).also { val n = next(y, m); y = n.first; m = n.second } }
    }

    /** The whole year, Muharram to Dhul Hijjah. */
    fun year(year: Int, s: Settings): List<IslamicMonth> = (1..12).map { month(year, it, s) }

    /** Year and month running on [today], by this place's own starts. */
    fun current(s: Settings, today: LocalDate): Pair<Int, Int> {
        val h = HijrahDate.from(today.plusDays(6))
        var y = h.get(ChronoField.YEAR)
        var m = h.get(ChronoField.MONTH_OF_YEAR)
        while (start(y, m, s).isAfter(today)) { val p = previous(y, m); y = p.first; m = p.second }
        return y to m
    }

    /** The Islamic day that is running: a new one begins at Maghrib, not at midnight. */
    fun dayAt(at: LocalDateTime, s: Settings): LocalDate {
        val today = at.toLocalDate()
        return if (at.hour * 60 + at.minute >= PrayerComputer.compute(today, s).maghrib) today.plusDays(1) else today
    }

    fun label(today: LocalDate, s: Settings): String {
        val (y, m) = current(s, today)
        val day = ChronoUnit.DAYS.between(start(y, m, s), today) + 1
        return "$day ${names[m - 1]} $y"
    }

    private fun key(y: Int, m: Int) = "$y-$m"
    private fun next(y: Int, m: Int) = if (m == 12) y + 1 to 1 else y to m + 1
    private fun previous(y: Int, m: Int) = if (m == 1) y - 1 to 12 else y to m - 1
}
