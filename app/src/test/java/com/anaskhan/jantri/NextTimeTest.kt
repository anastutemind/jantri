package com.anaskhan.jantri

import com.anaskhan.jantri.core.NextTime
import com.anaskhan.jantri.core.NextTimes
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

/** The counter on Today: whichever time is closest, at every hour of the day. */
class NextTimeTest {
    private val panjim = Settings(placeName = "Panjim, Goa", lat = 15.4989, lng = 73.8278)
    private val day = LocalDate.of(2026, 12, 30)

    private fun at(minute: Int, second: Int = 0, date: LocalDate = day, s: Settings = panjim): ZonedDateTime =
        PrayerComputer.at(date, minute, s.zone).plusSeconds(second.toLong())

    /** What the screen shows at [now]: it works the list out afresh for each date, as the app does. */
    private fun shown(now: ZonedDateTime, s: Settings = panjim, fasting: Boolean = false): NextTime =
        NextTimes.after(now, NextTimes.around(now.toLocalDate(), s, fasting))

    /** The labels in the order they appear over [minutes], starting at midnight. */
    private fun run(s: Settings = panjim, date: LocalDate = day, fasting: Boolean = false, minutes: Int = 1440): List<String> {
        val seen = (0 until minutes).map { shown(at(it, date = date, s = s), s, fasting).label }
        return seen.filterIndexed { i, label -> i == 0 || label != seen[i - 1] }
    }

    @Test
    fun `a whole day names every time in turn and ends on the next tahajjud`() = assertEquals(
        listOf("Tahajjud in", "Sehri ends in", "Fajr in", "Dhuhr in", "Asr in", "Maghrib in", "Iftar in", "Isha in", "Tahajjud in"), run(),
    )

    @Test
    fun `in Ramadan the counter runs straight to iftar and not to the maghrib a minute before it`() {
        assertEquals(listOf("Tahajjud in", "Sehri ends in", "Fajr in", "Dhuhr in", "Asr in", "Iftar in", "Isha in", "Tahajjud in"), run(fasting = true))
        val t = PrayerComputer.compute(day, panjim)
        assertEquals(at(PrayerComputer.iftar(t, panjim)), shown(at(t.maghrib - 1), fasting = true).at)
    }

    @Test
    fun `a long iftar margin leaves maghrib its own turn in Ramadan too`() {
        val s = panjim.copy(iftarSafetyMin = 12)
        assertEquals(listOf("Asr in", "Maghrib in", "Iftar in", "Isha in"), run(s, fasting = true).subList(4, 8))
    }

    @Test
    fun `nothing on the list is ever passed over, in winter, in summer and in Ramadan`() {
        for (date in listOf(day, LocalDate.of(2026, 6, 21), LocalDate.of(2027, 2, 20))) for (minute in 0 until 1440) {
            val now = at(minute, 30, date); val t = PrayerComputer.compute(date, panjim); val tomorrow = date.plusDays(1)
            val soonest = (listOf(PrayerComputer.tahajjud(date, panjim), t.fajr - 2, t.fajr, t.dhuhr, t.asr, t.maghrib, t.maghrib + 1, t.isha).map { at(it, date = date) } +
                at(PrayerComputer.tahajjud(tomorrow, panjim), date = tomorrow)).filter { it > now }.min()
            assertEquals("$date $minute", soonest, shown(now).at)
        }
    }

    @Test
    fun `the counter keeps its target across midnight`() {
        val before = shown(at(1439, 59)); val after = shown(at(0, 0, day.plusDays(1)))
        assertEquals("Tahajjud in", before.label); assertEquals(before, after)
        assertEquals(1L, Duration.between(at(1439, 59), before.at).seconds - Duration.between(at(0, 0, day.plusDays(1)), after.at).seconds)
    }

    @Test
    fun `it turns over on the second at the end of sehri and at Fajr`() {
        val t = PrayerComputer.compute(day, panjim); val sehri = PrayerComputer.sehriEnd(t, panjim)
        assertEquals("two minutes apart", 2, t.fajr - sehri)
        assertEquals("Sehri ends in" to at(sehri), shown(at(sehri - 1, 59)).let { it.label to it.at })
        assertEquals("Fajr in" to at(t.fajr), shown(at(sehri)).let { it.label to it.at })
        assertEquals("Fajr in", shown(at(t.fajr - 1, 59)).label)
        assertEquals("Dhuhr in", shown(at(t.fajr)).label)
    }

    @Test
    fun `it turns over on the second at maghrib and at iftar`() {
        val t = PrayerComputer.compute(day, panjim); val iftar = PrayerComputer.iftar(t, panjim)
        assertEquals("one minute apart", 1, iftar - t.maghrib)
        assertEquals("Maghrib in", shown(at(t.maghrib - 1, 59)).label)
        assertEquals("Iftar in" to at(iftar), shown(at(t.maghrib)).let { it.label to it.at })
        assertEquals("Isha in", shown(at(iftar)).label)
        assertEquals("Iftar in", shown(at(iftar - 1, 59), fasting = true).label)
        assertEquals("Isha in", shown(at(iftar), fasting = true).label)
    }

    @Test
    fun `without safety margins the two that share a minute are named together`() {
        val s = panjim.copy(sehriSafetyMin = 0, iftarSafetyMin = 0)
        assertEquals(listOf("Tahajjud in", "Sehri ends, Fajr in", "Dhuhr in", "Asr in", "Maghrib, Iftar in", "Isha in", "Tahajjud in"), run(s))
        assertEquals("Iftar in", run(s, fasting = true)[4])
    }

    /** In London in June twilight lasts past midnight, so Isha belongs to the evening before. */
    @Test
    fun `an Isha after midnight still follows maghrib`() {
        val london = Settings(lat = 51.5, lng = -0.13, zoneId = "Europe/London", customFajrAngle = 12.0, customIshaAngle = 14.5)
        val june = (1..30).map { LocalDate.of(2026, 6, it) }.first { PrayerComputer.compute(it, london).let { t -> t.isha < t.maghrib } }
        val t = PrayerComputer.compute(june, london)
        val late = shown(at(t.maghrib + 5, date = june, s = london), london)
        assertEquals("Isha in" to at(t.isha + 1440, date = june, s = london), late.label to late.at)
        assertEquals(late, shown(at(0, 0, june.plusDays(1), london), london))
        assertTrue(Duration.between(at(t.maghrib + 5, date = june, s = london), late.at).toHours() < 6)
    }
}
