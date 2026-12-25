package com.anaskhan.jantri

import com.anaskhan.jantri.core.Orbit
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.SkyDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.sqrt

class OrbitTest {
    private val delhi = Settings()
    private val sydney = Settings(lat = -33.87, lng = 151.21, zoneId = "Australia/Sydney")

    @Test
    fun `the sun stands over the right place on the globe`() = listOf(delhi, sydney).forEach { s ->
        val o = Orbit(s.lat)
        fun sun(d: String, m: Double) = LocalDate.parse(d).let { SkyDay(it, s.zone, s.lat, s.lng).sunAt(m) }
        assertEquals(23.4, o.declination(sun("2026-06-21", 720.0)), 0.3)
        assertEquals(-23.4, o.declination(sun("2026-12-21", 720.0)), 0.3)
        val day = LocalDate.of(2026, 12, 25); val t = PrayerComputer.compute(day, s)
        val noon = sun("2026-12-25", t.dhuhr.toDouble())
        assertEquals("over this meridian at noon", 0.0, o.hourAngle(noon), 1.5)
        assertTrue("in front of the globe at noon", o.ring(noon).z > 0)
        assertTrue("east of here in the morning", o.ring(sun("2026-12-25", t.dhuhr - 240.0)).x > 0.5)
        assertTrue("west of here in the evening", o.ring(sun("2026-12-25", t.dhuhr + 240.0)).x < -0.5)
    }

    @Test
    fun `the line between day and night crosses home at sunset`() = listOf(delhi, sydney).forEach { s ->
        val o = Orbit(s.lat); val day = LocalDate.of(2026, 12, 25)
        val sky = SkyDay(day, s.zone, s.lat, s.lng); val t = PrayerComputer.compute(day, s)
        fun light(m: Double) = o.view(sky.sunAt(m)).let { it.x * o.home.x + it.y * o.home.y + it.z * o.home.z }
        assertEquals(0.0, light(t.maghrib.toDouble()), 0.03)
        assertTrue(light(t.dhuhr.toDouble()) > 0.5); assertTrue(light(5.0) < -0.5)
        val v = o.view(sky.sunAt(600.0)); assertEquals(1.0, sqrt(v.x * v.x + v.y * v.y + v.z * v.z), 1e-6)
    }
}
