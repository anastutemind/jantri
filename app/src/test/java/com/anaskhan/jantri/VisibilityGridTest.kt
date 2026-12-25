package com.anaskhan.jantri

import com.anaskhan.jantri.core.Crescent
import com.anaskhan.jantri.core.EveningSky
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs

class VisibilityGridTest {

    private val places = listOf(
        "Bhopal" to (23.2547 to 77.4029), "Makkah" to (21.4225 to 39.8262),
        "Jakarta" to (-6.2 to 106.8), "London" to (51.5 to -0.13), "New York" to (40.7 to -74.0),
        "Cape Town" to (-33.9 to 18.4), "Honolulu" to (21.3 to -157.9), "Auckland" to (-36.8 to 174.8),
    )

    /** The fast map and the careful single-city search must tell the same story. */
    @Test
    fun mapAgreesWithTheCityVerdictEverywhere() {
        var worst = 0.0
        for (first in listOf(LocalDate.of(2027, 2, 6), LocalDate.of(2027, 3, 8), LocalDate.of(2026, 2, 17), LocalDate.of(2030, 1, 4))) {
            for (i in 0..2L) {
                val date = first.plusDays(i)
                val sky = EveningSky(date)
                for ((name, at) in places) {
                    val zone = ZoneOffset.ofHours(Math.round(at.second / 15.0).toInt())
                    val slow = Crescent.evening(at.first, at.second, 0.0, date, zone)
                    val fast = sky.point(at.first, at.second)!!
                    println("$date $name slow=${slow.zone} ${"%.2f".format(slow.v)} fast=${fast.zone} ${"%.2f".format(fast.v)} lag=${"%.1f".format(slow.lagMinutes)}/${"%.1f".format(fast.lagHours * 60)}")
                    if (slow.zone == Crescent.Zone.NONE || fast.zone == Crescent.Zone.NONE) {
                        assertEquals("$date $name", slow.zone, fast.zone)
                    } else worst = maxOf(worst, abs(slow.v - fast.v))
                }
            }
        }
        assertTrue("worst disagreement in V: $worst", worst < 0.08)
    }

    /** Longitude 180 and -180 are one meridian but a day apart, so the map seam is a date line. */
    @Test
    fun worldMapIsFastEnoughToDrawLive() {
        EveningSky(LocalDate.of(2027, 2, 7)).field()
        val t = System.nanoTime()
        val f = EveningSky(LocalDate.of(2027, 2, 8)).field()
        val ms = (System.nanoTime() - t) / 1e6
        println("world map: ${f.cols}x${f.rows} in $ms ms")
        assertTrue("took $ms ms", ms < 1500)
    }

    /** Ramadan 1447: nothing on 17 February 2026, plain across India the next evening. */
    @Test
    fun indiaSaw1447OnTheEighteenth() {
        assertTrue(EveningSky(LocalDate.of(2026, 2, 17)).point(23.25, 77.4)!!.zone.let { it == Crescent.Zone.NONE || it == Crescent.Zone.D })
        assertTrue(EveningSky(LocalDate.of(2026, 2, 18)).point(23.25, 77.4)!!.zone.byEye)
    }
}
