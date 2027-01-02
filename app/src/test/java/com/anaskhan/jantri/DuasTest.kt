package com.anaskhan.jantri

import com.anaskhan.jantri.core.Ashras
import com.anaskhan.jantri.core.AvoidTimes
import com.anaskhan.jantri.core.Duas
import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.Tajweed
import com.anaskhan.jantri.core.TajweedRule
import com.anaskhan.jantri.core.TajweedRule.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DuasTest {
    private fun rules(text: String): List<Pair<Char, TajweedRule>> = Tajweed.spans(text).map { text[it.start] to it.rule }

    @Test
    fun `noon and tanween follow the letter after them`() {
        assertEquals(listOf('ن' to IKHFA), rules("أَنْتَ"))
        assertEquals(listOf('ن' to IDGHAM), rules("مِنْ رَبِّ").filter { it.first == 'ن' })
        assertEquals(listOf('ن' to IQLAB), rules("مِنْ بَعْدِ").filter { it.first == 'ن' })
        assertEquals("clear before a throat letter", emptyList<Any>(), rules("مِنْ عِلْمِ"))
        assertEquals("clear inside one word", listOf<Any>(), rules("دُنْيَا"))
        assertEquals(listOf('ة' to IDGHAM), rules("حَسَنَةً وَفِي"))
        assertEquals("the alif under a tanween is skipped", listOf('د' to IQLAB), rules("أَحَدًا بِهِ"))
    }

    @Test
    fun `meem, bounce, hum and stretch`() {
        assertEquals(listOf('م' to IKHFA), rules("هُمْ بِهِ"))
        assertEquals(listOf('م' to IDGHAM), rules("لَهُمْ مَا"))
        assertEquals(listOf('ب' to QALQALAH), rules("عَبْدُكَ"))
        assertEquals(listOf('ن' to GHUNNAH), rules("إِنَّكَ"))
        assertEquals(listOf('ا' to MADD), rules("شَاءَ"))
        assertEquals("stretch before a hamza in the next word", listOf('ا' to MADD), rules("لَا إِلَهَ"))
        assertEquals("an ordinary long vowel is left alone", emptyList<Any>(), rules("كِتَابُهُ"))
    }

    @Test
    fun `every dua is complete, sourced and coloured in order`() {
        assertEquals(Duas.all.size, Duas.all.map { it.id }.toSet().size)
        Duas.all.forEach { d ->
            assertTrue(d.id, d.source.isNotBlank() && d.translation.isNotBlank() && d.transliteration.isNotBlank())
            assertTrue(d.id, d.source.any(Char::isDigit))
            val spans = Tajweed.spans(d.arabic)
            spans.zipWithNext { a, b -> assertTrue(d.id, a.end <= b.start) }
        }
    }

    @Test
    fun `starting and breaking the fast come first and cite Bukhari`() {
        assertEquals(listOf("niyyah", "iftar"), Duas.all.take(2).map { it.id })
        Duas.all.take(2).forEach { assertTrue(it.id, it.source.startsWith("Sahih al-Bukhari") && it.note != null && it.recitation == null) }
    }

    @Test
    fun `the three tens cover the month and only suggest sound duas`() {
        assertEquals((1..30).toList(), Ashras.all.flatMap { it.days })
        Ashras.all.forEach { a ->
            assertTrue(a.name, a.duas.isNotEmpty()); a.duas.forEach(Duas::of)
        }
        assertEquals(listOf(21, 23, 25, 27, 29), (1..30).filter(Ashras::oddNight))
    }

    @Test
    fun `times to avoid sit against sunrise, dhuhr and sunset all year`() {
        listOf(Settings(), Settings(lat = 51.5, lng = -0.13, zoneId = "Europe/London", methodId = "mwl")).forEach { s ->
            (0L..360L step 15).forEach { n ->
                val t = PrayerComputer.compute(LocalDate.of(2026, 1, 1).plusDays(n), s)
                val (rise, noon, set) = AvoidTimes.of(t, s)
                assertEquals(t.sunrise, rise.from); assertEquals(15, rise.to - rise.from)
                assertEquals(t.dhuhr, noon.to)
                assertEquals(t.maghrib.toDouble(), set.to.toDouble(), 1.0)
                assertTrue(rise.to < noon.from && noon.to < t.asr && set.from < set.to)
            }
        }
    }

    @Test
    fun `the midday makruh ends with the sun, however late or early Dhuhr is prayed`() {
        val goa = Settings(lat = 15.49, lng = 73.83)
        listOf(-20, -5, 0, 5, 32, 60).forEach { shift ->
            (0L..360L step 15).forEach { n ->
                val day = LocalDate.of(2027, 1, 2).plusDays(n); val sun = PrayerComputer.compute(day, goa)
                val s = goa.copy(adjDhuhr = shift); val t = PrayerComputer.compute(day, s); val noon = AvoidTimes.of(t, s)[1]
                assertEquals(sun.dhuhr + shift, t.dhuhr)
                assertEquals(sun.dhuhr, noon.to); assertEquals(sun.dhuhr - 10, noon.from)
            }
        }
        val s = goa.copy(adjDhuhr = 32); val noon = AvoidTimes.of(PrayerComputer.compute(LocalDate.of(2027, 1, 2), s), s)[1]
        assertTrue("${noon.to}", noon.to in 12 * 60 + 37..12 * 60 + 40)
    }

    @Test
    fun `a year runs from Muharram to Dhul Hijjah without a gap`() {
        val year = HijriCalendar.year(1448, Settings())
        assertEquals((1..12).toList(), year.map { it.month })
        assertTrue(year.all { it.year == 1448 })
        year.zipWithNext { a, b -> assertEquals(b.start, a.start.plusDays(a.days.toLong())) }
        assertEquals("Muharram", year.first().name)
    }
}
