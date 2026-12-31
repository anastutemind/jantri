package com.anaskhan.jantri

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.graphics.ColorUtils
import com.anaskhan.jantri.core.AvoidTimes
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.PrayerAlert
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.ui.HomeScreen
import com.anaskhan.jantri.ui.Moments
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

/** What Today really draws: the words over the counter, the makruh times beside their prayers, and the bells. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h900dp-xhdpi")
class TodayTest {
    @get:Rule val rule = createComposeRule()
    private val s = Settings(placeName = "Panjim, Goa", lat = 15.4989, lng = 73.8278, skyFromGround = true, placeAsked = true, ramadanStartOverride = "2026-02-19")
    private lateinit var view: View

    private fun show(dark: Boolean, design: Design = Design.ZAMEEN, content: @Composable () -> Unit) = rule.setContent {
        view = LocalView.current
        Stage(dark, design) { content() }
    }

    @Test fun `the Earth counts down to the closest time all day`() = countsDown(Design.ZAMEEN)
    @Test fun `the beads count down to the closest time all day`() = countsDown(Design.TASBIH)
    @Test fun `the sky counts down to the closest time all day`() = countsDown(Design.AASMAN)
    @Test fun `the garden counts down to the closest time all day`() = countsDown(Design.BAGH)

    private fun countsDown(design: Design) {
        val at = mutableStateOf(LocalDateTime.of(2026, 12, 30, 0, 30))
        show(dark = true, design = design) { androidx.compose.runtime.key(at.value) { HomeScreen(s, {}, clock = { at.value }, ticking = false) } }
        fun check(now: LocalDateTime, label: String, minute: Int, date: LocalDate = now.toLocalDate()) {
            at.value = now; rule.waitForIdle()
            val left = Duration.between(now, date.atStartOfDay().plusMinutes(minute.toLong())).seconds
            val words = when (design) {
                // The Earth says which line is on its way, the beads which stone comes down.
                Design.ZAMEEN -> when (label) { "Tahajjud in" -> "Tahajjud begins in"; "Sehri ends in" -> label; "Ramadan day 14. Iftar in" -> "Iftar in"; else -> label.removeSuffix(" in") + " reaches you in" }
                Design.TASBIH -> "until this bead comes down"
                else -> label
            }
            rule.onNodeWithText(words).assertIsDisplayed()
            val long = "%d:%02d:%02d".format(left / 3600, left % 3600 / 60, left % 60)
            val plain = "%d:%02d".format(left / 60, left % 60)
            rule.onNodeWithText(if (design in Design.offered && left < 3600) plain else long).assertIsDisplayed()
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

    @Test fun makruhStandsOutInTheSky() = makruhStandsOut(Design.AASMAN)
    @Test fun makruhStandsOutInTheGarden() = makruhStandsOut(Design.BAGH)

    /** Every makruh time is named on Today, in white that can be read, on a colour far from the picture around it. */
    private fun makruhStandsOut(design: Design) {
        show(dark = true, design = design) { HomeScreen(s, {}, clock = { LocalDateTime.of(2026, 12, 30, 9, 8) }, ticking = false) }
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        repeat(20) { rule.waitForIdle(); view.draw(Canvas(picture)); Thread.sleep(50) }
        fun apart(a: Int, b: Int): Double {
            val r = Color.red(a) - Color.red(b); val g = Color.green(a) - Color.green(b); val l = Color.blue(a) - Color.blue(b)
            return sqrt((r * r + g * g + l * l).toDouble())
        }
        for (z in AvoidTimes.of(PrayerComputer.compute(LocalDate.of(2026, 12, 30), s), s)) {
            val tag = rule.onNodeWithText("Makruh ${Moments.span(z, s)}", useUnmergedTree = true).assertIsDisplayed()
            val at = tag.fetchSemanticsNode().boundsInRoot; val mid = at.center.y.toInt()
            // The words begin eight in from the edge of the colour, so four before them is colour and thirteen is past it.
            val inside = picture.getPixel((at.left - 8).toInt(), mid); val beside = listOf(picture.getPixel((at.left - 26).toInt(), mid), picture.getPixel((at.right + 26).toInt(), mid))
            println("makruh $design ${z.name} %06X beside %06X %06X".format(inside and 0xFFFFFF, beside[0] and 0xFFFFFF, beside[1] and 0xFFFFFF))
            assertTrue("${z.name}: white on it is hard to read", ColorUtils.calculateContrast(Color.WHITE, inside or (0xFF shl 24)) >= 4.5)
            beside.forEach { assertTrue("${z.name} is too close to what is beside it", apart(inside, it) > 70) }
        }
    }

    @Test fun makruhStandsOutOnTheEarth() = makruhIsRead(Design.ZAMEEN)
    @Test fun makruhStandsOutOnTheBeads() = makruhIsRead(Design.TASBIH)

    /** The Earth names the next makruh time, the beads all three, in letters that can be read on what is behind them. */
    private fun makruhIsRead(design: Design) {
        show(dark = true, design = design) { HomeScreen(s, {}, clock = { LocalDateTime.of(2026, 12, 30, 9, 8) }, ticking = false) }
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        repeat(20) { rule.waitForIdle(); view.draw(Canvas(picture)); Thread.sleep(50) }
        val all = AvoidTimes.of(PrayerComputer.compute(LocalDate.of(2026, 12, 30), s), s)
        val words = if (design == Design.TASBIH) all.map { Moments.span(it, s) } else all.first { it.to > 9 * 60 + 8 }.let { listOf("Makruh", "to " + PrayerComputer.fmt(it.to, false).substringBefore(' ')) }
        for (w in words) {
            val box = rule.onNodeWithText(w, useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val behind = picture.getPixel((box.left - 3).toInt(), box.center.y.toInt()) or (0xFF shl 24); var best = 0.0
            for (x in box.left.toInt() until box.right.toInt()) for (y in box.top.toInt() until box.bottom.toInt()) best = maxOf(best, ColorUtils.calculateContrast(picture.getPixel(x, y) or (0xFF shl 24), behind))
            println("makruh $design '$w' %.1f on %06X".format(best, behind and 0xFFFFFF))
            assertTrue("$design: '$w' is hard to read, $best", best >= 4.5)
        }
    }

    /** A bell on Today is the same alert as the one in Settings. */
    @Test fun aBellTurnsItsAlertOn() = aBell(Design.ZAMEEN)
    @Test fun aBellBesideABeadTurnsItsAlertOn() = aBell(Design.TASBIH)

    private fun aBell(design: Design) {
        val now = mutableStateOf(s.copy(prayerAlerts = emptySet()))
        show(dark = true, design = design) { HomeScreen(now.value, {}, onChange = { now.value = it }, clock = { LocalDateTime.of(2026, 12, 30, 9, 8) }, ticking = false) }
        rule.onNodeWithContentDescription("Alert for Asr, off").performClick(); rule.waitForIdle()
        assertTrue(now.value.prayerAlerts == setOf(PrayerAlert.ASR))
        rule.onNodeWithContentDescription("Alert for Asr, on").assertIsDisplayed()
    }
}
