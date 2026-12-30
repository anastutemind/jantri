package com.anaskhan.jantri

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.core.AvoidTimes
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.ui.DayLine
import com.anaskhan.jantri.ui.HomeScreen
import com.anaskhan.jantri.ui.JantriTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.sqrt

/** What Today really draws: the words over the counter, and the makruh stretches on the day line. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h900dp-xhdpi")
class TodayTest {
    @get:Rule val rule = createComposeRule()
    private val s = Settings(placeName = "Panjim, Goa", lat = 15.4989, lng = 73.8278, skyFromGround = true, placeAsked = true, ramadanStartOverride = "2026-02-19")
    private lateinit var view: View

    private fun show(dark: Boolean, content: @Composable () -> Unit) = rule.setContent {
        view = LocalView.current
        JantriTheme(dark = dark) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Box(Modifier.padding(horizontal = 16.dp)) { content() } } }
    }

    @Test
    fun `the screen counts down to the closest time all day`() {
        val at = mutableStateOf(LocalDateTime.of(2026, 12, 30, 0, 30))
        show(dark = true) { androidx.compose.runtime.key(at.value) { HomeScreen(s, {}, clock = { at.value }, ticking = false) } }
        fun check(now: LocalDateTime, label: String, minute: Int, date: LocalDate = now.toLocalDate()) {
            at.value = now; rule.waitForIdle()
            val left = Duration.between(now, date.atStartOfDay().plusMinutes(minute.toLong())).seconds
            rule.onNodeWithText(label).assertIsDisplayed()
            rule.onNodeWithText("%d:%02d:%02d".format(left / 3600, left % 3600 / 60, left % 60)).assertIsDisplayed()
        }
        val day = LocalDate.of(2026, 12, 30); val t = PrayerComputer.compute(day, s)
        check(day.atTime(0, 30), "Tahajjud in", PrayerComputer.tahajjud(day, s))
        check(day.atTime(4, 0), "Sehri ends in", t.fajr - 2)
        check(day.atTime(9, 8, 34), "Dhuhr in", t.dhuhr)
        check(day.atTime(14, 0), "Asr in", t.asr)
        check(day.atTime(17, 40), "Maghrib in", t.maghrib)
        check(day.atTime(18, 30), "Isha in", t.isha)
        check(day.atTime(23, 0), "Tahajjud in", PrayerComputer.tahajjud(day.plusDays(1), s), day.plusDays(1))
        val fast = LocalDate.of(2026, 3, 4)
        check(fast.atTime(17, 52), "Ramadan day 14. Iftar in", PrayerComputer.iftar(PrayerComputer.compute(fast, s), s))
    }

    @Test fun makruhStandsOutInLight() = makruhStandsOut(dark = false)
    @Test fun makruhStandsOutInDark() = makruhStandsOut(dark = true)

    /** At sunrise and sunset the sky is orange, so the makruh colour must be far from it on both sides. */
    private fun makruhStandsOut(dark: Boolean) {
        val day = LocalDate.of(2026, 12, 30); val t = PrayerComputer.compute(day, s)
        val sehri = PrayerComputer.sehriEnd(t, s)
        show(dark) { DayLine(s, t, sehri, PrayerComputer.iftar(t, s), t.dhuhr + 120) }
        val px = view.resources.displayMetrics.density
        val from = sehri - 45; val to = t.isha + 45
        fun y(minute: Int, dp: Int = 0) = ((470f * (minute - from) / (to - from) + dp) * px).toInt()
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        fun colour(y: Int) = picture.getPixel((31 * px).toInt(), y)
        // The sky is worked out off the screen's own thread; the night at the top is dark blue once it is there.
        for (i in 0 until 100) {
            rule.waitForIdle(); view.draw(Canvas(picture))
            if (colour(y(from, 12)).let { Color.blue(it) < 90 && Color.blue(it) > Color.red(it) + 20 }) break
            Thread.sleep(50)
        }
        fun apart(a: Int, b: Int): Double {
            val r = Color.red(a) - Color.red(b); val g = Color.green(a) - Color.green(b); val l = Color.blue(a) - Color.blue(b)
            return sqrt((r * r + g * g + l * l).toDouble())
        }
        val seen = AvoidTimes.of(t, s).associate { z ->
            // Midday is so short that it is drawn at least five high, so look just under its first minute.
            val mark = colour(y(z.from, 3)); val end = maxOf(y(z.to), y(z.from, 5))
            // Three away is the first of the sky past the white edge, which is one and a half wide.
            z.name to listOf(mark, colour(y(z.from, -3)), colour(end + (3 * px).toInt()), colour(y(z.from, -1)))
        }
        println("makruh dark=$dark " + seen.map { (n, c) -> n + c.joinToString(" ", " ") { "%06X".format(it and 0xFFFFFF) } + " apart %.0f %.0f".format(apart(c[0], c[1]), apart(c[0], c[2])) })
        for ((name, c) in seen) {
            assertTrue("$name is too close to the sky beside it", apart(c[0], c[1]) > 120 && apart(c[0], c[2]) > 120)
            assertTrue("$name has no white edge", apart(c[3], Color.WHITE) < 10)
        }
    }
}
