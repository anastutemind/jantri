package com.anaskhan.jantri

import com.anaskhan.jantri.core.Overhead
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.SunLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

/** The lines on the Earth must keep the same minutes as the timetable beside them. */
class SunLineTest {
    private val places = listOf(
        Settings(placeName = "Bhopal", lat = 23.2599, lng = 77.4126), Settings(placeName = "Panjim", lat = 15.4989, lng = 73.8278, adjIsha = -4, adjFajr = 3),
        Settings(placeName = "Sydney", lat = -33.8688, lng = 151.2093, zoneId = "Australia/Sydney"), Settings(placeName = "New York", lat = 40.7128, lng = -74.006, zoneId = "America/New_York"),
    )

    @Test fun everyLineReachesAPlaceAtItsOwnMinute() {
        var lines = 0
        for (s in places) for (month in 1..12) {
            val noon = LocalDate.of(2027, month, 11).atTime(12, 0).atZone(s.zone).toInstant()
            for (l in SunLine.around(noon, s)) {
                val name = "${s.placeName} $month ${l.kind}"
                fun past(minutes: Long) = l.past(s.lat, s.lng, Overhead.at(l.at.plusSeconds(minutes * 60)))
                val here = past(0); assertTrue("$name is nowhere at its own minute", here != null)
                assertEquals(name, 0.0, here!!, 0.05)
                // It comes from the east and leaves to the west, about a degree every four minutes.
                val before = past(-8); val after = past(8)
                if (before != null) assertTrue("$name has come too early", before < -0.8)
                if (after != null) assertTrue("$name has not gone on", after > 0.8)
                lines++
            }
        }
        assertEquals(places.size * 12 * 6, lines)
    }

    @Test fun theSunStandsOverheadWhereItShould() {
        // Noon in Greenwich at the solstices and an equinox, each within half a degree of the tropics and the equator.
        for ((day, lat) in listOf("2027-06-21T12:00:00Z" to 23.44, "2027-12-22T12:00:00Z" to -23.44, "2027-03-20T20:25:00Z" to 0.0)) assertTrue(day, abs(Overhead.at(java.time.Instant.parse(day)).lat - lat) < 0.1)
    }
}
