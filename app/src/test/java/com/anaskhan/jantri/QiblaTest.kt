package com.anaskhan.jantri

import com.anaskhan.jantri.core.Qibla
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class QiblaTest {
    private val towns = mapOf(
        "Panjim" to (15.4989 to 73.8278), "Delhi" to (28.652 to 77.23), "London" to (51.5074 to -0.1278), "New York" to (40.7128 to -74.006),
        "Jakarta" to (-6.2088 to 106.8456), "Cape Town" to (-33.9249 to 18.4241), "Suva" to (-18.1416 to 178.4419), "Anchorage" to (61.2181 to -149.9003),
    )

    /** Worked out another way: set out on the bearing for that distance, and the Kaaba is where you arrive. */
    @Test fun followingTheBearingArrivesAtTheKaaba() = towns.forEach { (name, at) ->
        val (lat, lng) = at; val a = Math.toRadians(lat); val b = Math.toRadians(Qibla.bearing(lat, lng)); val d = Qibla.kilometres(lat, lng) / 6371.0088
        val la = asin(sin(a) * cos(d) + cos(a) * sin(d) * cos(b))
        val lo = Math.toDegrees(Math.toRadians(lng) + atan2(sin(b) * sin(d) * cos(a), cos(d) - sin(a) * sin(la)))
        assertEquals(name, Qibla.KAABA_LAT, Math.toDegrees(la), 0.02)
        assertEquals(name, 0.0, ((lo - Qibla.KAABA_LNG) % 360 + 540) % 360 - 180, 0.02)
    }

    @Test fun turnsTheShortWay() {
        assertEquals(38f, Qibla.turn(247.6f, 285.6), 0.01f)
        assertEquals(-10f, Qibla.turn(5f, 355.0), 0.01f)
        assertEquals(10f, Qibla.turn(355f, 5.0), 0.01f)
        assertEquals(180f, Qibla.turn(0f, 180.0), 0.01f)
        for (h in 0..359) for (b in 0..359 step 7) assertTrue(abs(Qibla.turn(h.toFloat(), b.toDouble())) <= 180f)
    }

    @Test fun saysItPlainly() {
        assertEquals("Turn right 38°", Qibla.words(38.2f)); assertEquals("Turn left 12°", Qibla.words(-12f))
        assertEquals("Turn around", Qibla.words(-175f)); assertEquals("Facing the qibla", Qibla.words(-2.9f))
    }

    @Test fun magneticNorthIsPutRight() {
        assertEquals(0.5f, Qibla.trueHeading(350.5f, 10f), 0.01f); assertEquals(355f, Qibla.trueHeading(5f, -10f), 0.01f)
    }

    @Test fun noDirectionAtTheKaabaItself() {
        assertFalse(Qibla.hasDirection(Qibla.KAABA_LAT, Qibla.KAABA_LNG)); assertTrue(Qibla.hasDirection(15.4989, 73.8278))
    }
}
