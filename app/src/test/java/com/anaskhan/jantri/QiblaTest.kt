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

    /** A phone turned [way] degrees from north and tipped up by [tip], as the matrix Android gives: the phone's axes in the columns, and east, north and up in the rows. */
    private fun held(way: Double, tip: Double): FloatArray {
        val w = Math.toRadians(way); val t = Math.toRadians(tip)
        val right = doubleArrayOf(cos(w), -sin(w), 0.0); val up = doubleArrayOf(sin(w) * cos(t), cos(w) * cos(t), sin(t)); val out = doubleArrayOf(-sin(w) * sin(t), -cos(w) * sin(t), cos(t))
        return FloatArray(9) { i -> listOf(right, up, out)[i % 3][i / 3].toFloat() }
    }

    @Test fun pointsTheSameWayFlatAndHeldUp() {
        for (way in 0..350 step 10) for (tip in 0..90 step 15) assertEquals("$way tipped $tip", 0f, Qibla.turn(Qibla.pointing(held(way.toDouble(), tip.toDouble())), way.toDouble()), 0.05f)
    }

    @Test fun namesTheWay() {
        assertEquals("a little north of west", Qibla.plain(285.6)); assertEquals("due west", Qibla.plain(270.4)); assertEquals("due north", Qibla.plain(359.0))
        assertEquals("southeast", Qibla.plain(135.0)); assertEquals("northeast", Qibla.plain(58.5)); assertEquals("a little south of east", Qibla.plain(100.0))
    }

    @Test fun theNeedleMovesTheShortWay() {
        assertEquals(0f, Qibla.ease(350f, 10f, 0.5f), 0.01f); assertEquals(350f, Qibla.ease(350f, 10f, 0f), 0.01f); assertEquals(10f, Qibla.ease(350f, 10f, 1f), 0.01f)
    }
}
