package com.anaskhan.jantri

import android.app.Application
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.Look
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.notify.MoonWidget
import com.anaskhan.jantri.notify.NextWidget
import com.anaskhan.jantri.notify.WidgetArt
import com.anaskhan.jantri.notify.WidgetLook
import com.anaskhan.jantri.notify.WidgetLooks
import com.anaskhan.jantri.notify.WidgetWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h731dp-xxhdpi")
class WidgetTest {
    private val s = Settings(); private val day = LocalDate.of(2026, 12, 27)
    private fun at(m: Int) = day.atStartOfDay().plusMinutes(m.toLong())
    private fun save(name: String, b: Bitmap) = File("build/screenshots").apply { mkdirs() }.resolve("w-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    @Test fun `the next time is always ahead and never more than a day away`() {
        for (m in 0 until 1440 step 7) {
            val t = WidgetWords.of(s, at(m)); val left = ChronoUnit.MINUTES.between(at(m).atZone(s.zone), t.firstAt)
            assertTrue("$m: $left", left in 1..1440)
        }
    }

    @Test fun `it turns over exactly at sehri and iftar`() {
        val t = PrayerComputer.compute(day, s); val sehri = PrayerComputer.sehriEnd(t, s); val iftar = PrayerComputer.iftar(t, s)
        assertEquals("Sehri ends", WidgetWords.of(s, at(sehri - 1)).first); assertEquals("Iftar", WidgetWords.of(s, at(sehri)).first)
        assertEquals("Iftar", WidgetWords.of(s, at(iftar - 1)).first); assertEquals("Sehri ends", WidgetWords.of(s, at(iftar)).first)
    }

    @Test fun `after Isha the next prayer is Fajr`() {
        val t = PrayerComputer.compute(day, s)
        assertEquals(4, WidgetWords.of(s, at(t.isha - 1)).next); assertEquals(0, WidgetWords.of(s, at(t.isha)).next)
    }

    @Test fun `the countdown reaches one and then counts the fasts`() {
        val start = (0L..400L).map { day.plusDays(it) }.first { WidgetWords.countdown(s, it.atTime(12, 0)).under == "first day" }
        assertEquals("1 day to go", WidgetWords.countdown(s, start.minusDays(1).atTime(12, 0)).let { "${it.big} ${it.under}" })
        assertEquals("2 day of Ramadan", WidgetWords.countdown(s, start.plusDays(1).atTime(12, 0)).let { "${it.big} ${it.under}" })
    }

    @Test fun `the week moves on after iftar`() {
        val iftar = PrayerComputer.iftar(PrayerComputer.compute(day, s), s)
        assertEquals("27 Dec", WidgetWords.week(s, at(iftar - 1))[0].date); assertEquals("28 Dec", WidgetWords.week(s, at(iftar))[0].date); assertEquals(7, WidgetWords.week(s, at(iftar)).size)
    }

    @Test fun `a widget keeps the design chosen for it, and goes with the app until one is`() {
        val context = ApplicationProvider.getApplicationContext<Application>(); val looks = WidgetLooks(context, MoonWidget::class.java); val app = Settings(design = Design.SAAYA, look = Look.LIGHT)
        assertEquals(null, looks.of(7))
        looks.keep(7, WidgetLook(Design.TASBIH, Look.DARK)); looks.keep(8, WidgetLook(Design.ZEENA, Look.SYSTEM))
        looks.of(7)!!.on(app).let { assertEquals(Design.TASBIH, it.design); assertEquals(Look.DARK, it.look); assertEquals(app, it.copy(design = app.design, look = app.look)) }
        // A new phone hands out the numbers again: what was 8 is now 7.
        looks.move(intArrayOf(7, 8), intArrayOf(9, 7))
        assertEquals(Design.TASBIH, looks.of(9)!!.design); assertEquals(Design.ZEENA, looks.of(7)!!.design); assertEquals(null, looks.of(8))
        assertEquals(null, WidgetLooks(context, NextWidget::class.java).of(7))
        looks.keep(9, null); looks.forget(intArrayOf(7)); assertEquals(null, looks.of(9)); assertEquals(null, looks.of(7))
    }

    @Test fun pictures() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        for ((n, m) in listOf("dawn" to 400, "noon" to 760, "dusk" to 1052, "night" to 1300)) save("today-$n", WidgetArt(app, s).today(340, 170, at(m), WidgetWords.of(s, at(m))))
        save("today-small", WidgetArt(app, s).today(300, 90, at(760), WidgetWords.of(s, at(760))))
        for (look in listOf(Look.LIGHT, Look.DARK)) { val v = s.copy(look = look); save("prayers-tall-$look", WidgetArt(app, v).prayers(340, 220, at(900), WidgetWords.of(v, at(900)))); save("prayers-$look", WidgetArt(app, v).prayers(340, 120, at(900), WidgetWords.of(v, at(900)))) }
        for (look in listOf(Look.LIGHT, Look.DARK)) { val v = s.copy(look = look); val days = WidgetWords.week(v, at(900)); save("week-$look", WidgetArt(app, v).week(340, 200, days)); save("week-low-$look", WidgetArt(app, v).week(300, 110, days)) }
        for (d in com.anaskhan.jantri.core.Design.entries - s.design) for (look in listOf(Look.LIGHT, Look.DARK)) {
            val v = s.copy(design = d, look = look); val art = WidgetArt(app, v); val w = WidgetWords.of(v, at(900)); val n = "${d.name.lowercase()}-$look"
            save("$n-today", art.today(340, 170, at(900), w)); save("$n-prayers", art.prayers(340, 220, at(900), w)); save("$n-next", art.next(165, 170, at(900), w)); save("$n-ramadan", art.ramadan(165, 170, WidgetWords.countdown(v, at(900))))
        }
        save("next", WidgetArt(app, s).next(165, 170, at(900), WidgetWords.of(s, at(900)))); save("ramadan", WidgetArt(app, s).ramadan(165, 170, WidgetWords.countdown(s, at(900))))
        save("moon", WidgetArt(app, s).moon(165, 170, at(1300), WidgetWords.of(s, at(1300))))
    }

    @Test fun theIslamicDateChangesAtMaghrib() {
        val day = java.time.LocalDate.of(2026, 12, 27); val s = Settings(); val m = com.anaskhan.jantri.core.PrayerComputer.compute(day, s).maghrib
        val before = WidgetWords.of(s, day.atTime((m - 1) / 60, (m - 1) % 60)).date; val after = WidgetWords.of(s, day.atTime(m / 60, m % 60)).date
        val morning = WidgetWords.of(s, day.plusDays(1).atTime(9, 0)).date
        org.junit.Assert.assertNotEquals(before, after); org.junit.Assert.assertEquals(morning, after)
    }

    @Test fun theEveOfRamadanSaysSo() {
        val s = Settings(); val first = com.anaskhan.jantri.core.HijriCalendar.start(1448, 9, s)
        org.junit.Assert.assertEquals("Ramadan tomorrow", WidgetWords.of(s, first.minusDays(1).atTime(12, 0)).ramadan)
        org.junit.Assert.assertEquals("First fast tomorrow", WidgetWords.of(s, first.minusDays(1).atTime(21, 0)).ramadan)
        org.junit.Assert.assertEquals("Ramadan day 1", WidgetWords.of(s, first.atTime(12, 0)).ramadan)
    }
}
