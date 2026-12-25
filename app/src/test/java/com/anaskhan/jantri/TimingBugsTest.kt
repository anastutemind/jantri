package com.anaskhan.jantri

import com.anaskhan.jantri.core.HighLatitudeRule
import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Ramadan
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.notify.Scheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TimingBugsTest {
    private val day = LocalDate.of(2026, 3, 1)

    @Test
    fun jafariIftarWaitsForTheRednessToPass() {
        val sunset = PrayerComputer.compute(day, Settings()).maghrib
        val jafari = PrayerComputer.compute(day, Settings(methodId = "jafari")).maghrib
        assertTrue("got ${jafari - sunset} min", jafari - sunset in 12..18)
    }

    @Test
    fun makkahIshaIsTwoHoursInRamadanOnly() {
        val s = Settings(methodId = "makkah")
        val inside = PrayerComputer.compute(day, s)
        val outside = PrayerComputer.compute(LocalDate.of(2026, 6, 1), s)
        assertEquals(120, inside.isha - inside.maghrib)
        assertEquals(90, outside.isha - outside.maghrib)
    }

    /** London in June never gets dark enough for 18 degrees. */
    @Test
    fun highLatitudeFallbackStaysBetweenMidnightAndSunrise() {
        val london = Settings(lat = 51.5, lng = -0.13, zoneId = "Europe/London")
        for (rule in HighLatitudeRule.entries) {
            val t = PrayerComputer.compute(LocalDate.of(2026, 6, 21), london.copy(highLatitudeRule = rule))
            assertTrue("$rule fajr ${t.fajr} sunrise ${t.sunrise}", t.fajr in 55 until t.sunrise)
        }
    }

    @Test
    fun lastYearsAnnouncementDoesNotPinTheTable() {
        val s = Settings(ramadanStartOverride = "2026-02-19")
        assertEquals(LocalDate.of(2026, 2, 19), Ramadan.monthOf(LocalDate.of(2026, 2, 10), s).start)
        assertEquals(LocalDate.of(2026, 2, 19), Ramadan.monthOf(LocalDate.of(2026, 3, 20), s).start)
        val next = Ramadan.monthOf(LocalDate.of(2026, 12, 25), s)
        assertEquals(LocalDate.of(2027, 2, 8), next.start)
        assertEquals(1448, next.year)
    }

    @Test
    fun hijriDateFollowsTheAnnouncedStart() {
        val s = Settings(ramadanStartOverride = "2026-02-19")
        assertEquals("1 Ramadan 1447", HijriCalendar.label(LocalDate.of(2026, 2, 19), s))
        val early = Settings(ramadanStartOverride = "2027-02-07")
        assertEquals("1 Ramadan 1448", HijriCalendar.label(LocalDate.of(2027, 2, 7), early))
    }

    @Test
    fun alertsStayQuietOutsideRamadanUnlessAsked() {
        val today = LocalDate.of(2026, 12, 1)
        val now = today.atStartOfDay()
        assertEquals(0, Scheduler.plan(Settings(), today, now).size)
        assertEquals(180, Scheduler.plan(Settings(notifyOutsideRamadan = true), today, now).size)
        val inMonth = Scheduler.plan(Settings(ramadanStartOverride = "2026-02-19"), day, day.atStartOfDay())
        assertEquals("20 days left in the month", 80, inMonth.size)
    }
}
