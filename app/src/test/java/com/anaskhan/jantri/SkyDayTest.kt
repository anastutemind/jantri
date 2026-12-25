package com.anaskhan.jantri

import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.SkyDay
import com.anaskhan.jantri.core.steps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SkyDayTest {
    private val s = Settings()
    private val dates = listOf("2026-03-20", "2026-06-21", "2026-12-25").map(LocalDate::parse)

    @Test
    fun `the drawn sun meets the horizon when the timetable says it does`() = dates.forEach { d ->
        val sky = SkyDay(d, s.zone, s.lat, s.lng)
        val t = PrayerComputer.compute(d, s)
        val rise = sky.sunAt(t.sunrise.toDouble()); val set = sky.sunAt(t.maghrib.toDouble())
        assertEquals("sunrise $d", -0.83, rise.altitude, 0.5); assertTrue(rise.east > 0.8)
        assertTrue("sunset $d ${set.altitude}", set.altitude in -1.6..0.0); assertTrue(set.east < -0.8)
        assertEquals("fajr $d", -s.fajrAngle, sky.sunAt(t.fajr.toDouble()).altitude, 0.6)
    }

    @Test
    fun `a full moon rises near sunset`() {
        val d = LocalDate.of(2026, 12, 24)
        val (at, rising) = SkyDay(d, s.zone, s.lat, s.lng).nextMoonCrossing(12.0 * 60)!!
        assertTrue(rising)
        assertEquals(PrayerComputer.compute(d, s).maghrib.toDouble(), at, 45.0)
    }

    @Test
    fun `the way into a month is told in the order it happens`() =
        HijriCalendar.upcoming(s, LocalDate.of(2026, 12, 25)).forEach { m ->
            val steps = m.steps(s)
            assertEquals(steps.sortedBy { it.at.toInstant() }, steps)
            assertEquals("New moon", steps.first().label)
            assertTrue(steps.indexOfFirst { it.label.startsWith("Look") } < steps.indexOfFirst { it.label.endsWith("begins") })
        }
}
