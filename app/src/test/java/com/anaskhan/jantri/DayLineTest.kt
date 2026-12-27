package com.anaskhan.jantri

import com.anaskhan.jantri.ui.spread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DayLineTest {
    @Test
    fun `rows with room stay at their own minute`() = assertEquals(listOf(50f, 200f, 400f), spread(listOf(50f, 200f, 400f), 34f, 500f))

    @Test
    fun `crowded rows never cover each other or leave the line`() {
        val y = spread(listOf(20f, 21f, 70f, 230f, 340f, 392f, 393f, 440f), 34f, 470f)
        y.zipWithNext { a, b -> assertTrue("$a then $b", b - a >= 33.9f) }
        assertTrue(y.first() >= 16.9f && y.last() <= 454f)
    }
}
