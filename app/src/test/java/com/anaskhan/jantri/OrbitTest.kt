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
        val o = Orbit(s.lat, s.lng)
        fun sun(d: String, m: Double) = LocalDate.parse(d).let { SkyDay(it, s.zone, s.lat, s.lng).sunAt(m) }
        assertEquals(23.4, o.declination(sun("2026-06-21", 720.0)), 0.3)
        assertEquals(-23.4, o.declination(sun("2026-12-21", 720.0)), 0.3)
        val day = LocalDate.of(2026, 12, 25); val t = PrayerComputer.compute(day, s)
        val noon = sun("2026-12-25", t.dhuhr.toDouble())
        fun eye(m: Double) = o.camera(day.atStartOfDay(s.zone).toInstant().plusSeconds((m * 60).toLong()))
        assertEquals("over this meridian at noon", 0.0, o.hourAngle(noon), 1.5)
        assertTrue("in front of the globe at noon", eye(t.dhuhr.toDouble()).view(noon).z > 0)
        assertTrue("east of here in the morning", eye(t.dhuhr - 240.0).view(sun("2026-12-25", t.dhuhr - 240.0)).x > 0.5)
        assertTrue("west of here in the evening", eye(t.dhuhr + 240.0).view(sun("2026-12-25", t.dhuhr + 240.0)).x < -0.5)
    }

    @Test
    fun `the line between day and night crosses home at sunset`() = listOf(delhi, sydney).forEach { s ->
        val o = Orbit(s.lat, s.lng); val day = LocalDate.of(2026, 12, 25)
        val sky = SkyDay(day, s.zone, s.lat, s.lng); val t = PrayerComputer.compute(day, s)
        fun light(m: Double) = o.camera(sky.start.plusSeconds((m * 60).toLong())).let { it.view(sky.sunAt(m)).dot(it.home) }
        assertEquals(0.0, light(t.maghrib.toDouble()), 0.03)
        assertTrue(light(t.dhuhr.toDouble()) > 0.5); assertTrue(light(5.0) < -0.5)
        val v = o.camera(sky.start).view(sky.sunAt(600.0)); assertEquals(1.0, sqrt(v.x * v.x + v.y * v.y + v.z * v.z), 1e-6)
    }

    @Test
    fun `sun and moon each sit on their own orbit, at any hour`() = listOf(delhi, sydney).forEach { s ->
        val o = Orbit(s.lat, s.lng)
        listOf("2026-03-04", "2026-06-20", "2026-12-25", "2027-02-09").map(LocalDate::parse).forEach { day ->
            val sky = SkyDay(day, s.zone, s.lat, s.lng)
            (0..1380 step 230).forEach { m ->
                val eye = o.camera(sky.start.plusSeconds(m * 60L)); val sun = eye.sunAxis; val moon = eye.moonAxis
                assertEquals("sun on the ecliptic", 0.0, sun.dot(eye.view(sky.sunAt(m.toDouble()))), 0.02)
                assertEquals("moon on its orbit", 0.0, moon.dot(eye.view(sky.moonAt(m.toDouble()))), 0.03)
                assertEquals("the two lean 5 degrees apart", 5.145, Math.toDegrees(kotlin.math.acos(sun.dot(moon))), 0.01)
                Orbit.circle(moon).forEach { assertEquals(0.0, moon.dot(it), 1e-9) }
                // A ring looks this much shorter than it is wide: an oval always, never a circle or a line.
                assertEquals(0.53, kotlin.math.abs(sun.z), 0.01); assertTrue(kotlin.math.abs(moon.z) in 0.44..0.61)
                assertTrue("home faces us", eye.home.z > 0.5)
                // Never hidden behind the globe, which fills 0.45 of the sun's distance in the picture.
                val v = eye.view(sky.sunAt(m.toDouble()))
                assertTrue(v.z > 0 || sqrt(v.x * v.x + v.y * v.y) > 0.45)
            }
        }
    }

    @Test
    fun `sunrise and sunset agree with the timetable`() {
        val day = LocalDate.of(2026, 12, 25); val t = PrayerComputer.compute(day, delhi)
        val (rise, set) = SkyDay(day, delhi.zone, delhi.lat, delhi.lng).sunCrossings.take(2)
        assertEquals(t.sunrise.toDouble(), rise.first, 2.0); assertTrue(rise.second)
        assertEquals(t.maghrib.toDouble(), set.first, 3.0); assertTrue(!set.second)
    }
}
