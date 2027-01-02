package com.anaskhan.jantri

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.core.graphics.ColorUtils
import com.anaskhan.jantri.core.AvoidTimes
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.PrayerAlert
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.ui.HomeScreen
import com.anaskhan.jantri.ui.Moments
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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
    @Test fun `the stairs count down to the closest time all day`() = countsDown(Design.ZEENA)
    @Test fun `the dial counts down to the closest time all day`() = countsDown(Design.SAAYA)
    @Test fun `the weights count down to the closest time all day`() = countsDown(Design.SAAHUL)

    private fun countsDown(design: Design) {
        val at = mutableStateOf(LocalDateTime.of(2026, 12, 30, 0, 30))
        show(dark = true, design = design) { androidx.compose.runtime.key(at.value) { HomeScreen(s, {}, clock = { at.value }, ticking = false) } }
        fun check(now: LocalDateTime, label: String, minute: Int, date: LocalDate = now.toLocalDate()) {
            rule.runOnIdle { at.value = now }; rule.waitForIdle()
            val left = Duration.between(now, date.atStartOfDay().plusMinutes(minute.toLong())).seconds
            val words = when (design) {
                // The Earth says which line is on its way.
                Design.ZAMEEN -> when (label) { "Tahajjud in" -> "Tahajjud begins in"; "Sehri ends in" -> label; "Ramadan day 14. Iftar in" -> "Iftar in"; else -> label.removeSuffix(" in") + " reaches you in" }
                else -> label
            }
            rule.onNodeWithText(words).assertIsDisplayed()
            val long = "%d:%02d:%02d".format(left / 3600, left % 3600 / 60, left % 60)
            val plain = "%d:%02d".format(left / 60, left % 60)
            rule.onNodeWithText(if (left < 3600) plain else long).assertIsDisplayed()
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

    /** In the beads the day reads down the page: what has passed over the line that marks now, what is to come under it, and the mark touches no other words. */
    @Test fun theBeadsReadDownThePage() = readsDown(1f)
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun theBeadsReadDownASmallPage() = readsDown(1.3f)

    private fun readsDown(letters: Float) {
        val late = s.copy(adjDhuhr = 32); val at = mutableStateOf(LocalDateTime.of(2027, 1, 2, 0, 5))
        show(dark = true, design = Design.TASBIH) {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, letters)) {
                androidx.compose.runtime.key(at.value) { HomeScreen(late, {}, clock = { at.value }, ticking = false) }
            }
        }
        val days = listOf(LocalDate.of(2027, 1, 2), LocalDate.of(2027, 2, 20), LocalDate.of(2027, 6, 21))
        for (day in days) for (now in (0 until 1440 step 47) + listOf(421, 428, 748, 757, 758, 765, 789, 790, 1079, 1094, 1095)) {
            rule.runOnIdle { at.value = day.atTime(now / 60, now % 60, 20) }; rule.waitForIdle()
            fun box(text: String) = rule.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().map { androidx.compose.ui.geometry.Rect(it.positionInRoot, androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())) }
            val mark = box("Now " + PrayerComputer.fmt(now, false).substringBefore(' ')).single()
            val isha = Moments.of(day, late).last().minute; val shown = if (now >= isha) day.plusDays(1) else day; val clock = if (now >= isha) now - 1440 else now
            var above = -1f
            for (m in Moments.of(shown, late)) {
                // After Isha, and until the first time of the day, the last Isha stands on top too; and the cards further down name some of them again.
                val all = box(m.mark.label).sortedBy { it.center.y }; val b = all.firstOrNull { it.center.y > above }
                assertTrue("$day $now: ${m.mark} is not under the one before it, at $above: $all", b != null && b.center.y - above < 700f); above = b!!.center.y
                assertTrue("$day $now: ${m.mark} is on the wrong side of now", if (m.minute <= clock) b.center.y < mark.center.y else b.center.y > mark.center.y)
                assertTrue("$day $now: ${m.mark} touches the mark", b.bottom <= mark.top || b.top >= mark.bottom)
            }
            for (z in AvoidTimes.of(PrayerComputer.compute(shown, late), late)) box(Moments.span(z, late)).minBy { it.center.y }.let { b ->
                assertTrue("$day $now: ${z.title} is on the wrong side of now", if (z.to <= clock) b.center.y < mark.center.y else b.center.y > mark.center.y)
                assertTrue("$day $now: ${z.title} touches the mark", b.bottom <= mark.top || b.top >= mark.bottom)
            }
        }
    }

    @Test fun makruhStandsOutOnTheEarth() = makruhIsRead(Design.ZAMEEN)
    @Test fun makruhStandsOutOnTheBeads() = makruhIsRead(Design.TASBIH)
    @Test fun makruhStandsOutOnTheStairs() = makruhIsRead(Design.ZEENA)
    @Test fun makruhStandsOutUnderTheDial() = makruhIsRead(Design.SAAYA)
    @Test fun makruhStandsOutUnderTheWeights() = makruhIsRead(Design.SAAHUL)
    @Test fun makruhStandsOutOnTheEarthByDay() = makruhIsRead(Design.ZAMEEN, false)
    @Test fun makruhStandsOutOnTheBeadsByDay() = makruhIsRead(Design.TASBIH, false)
    @Test fun makruhStandsOutOnTheStairsByDay() = makruhIsRead(Design.ZEENA, false)
    @Test fun makruhStandsOutUnderTheDialByDay() = makruhIsRead(Design.SAAYA, false)
    @Test fun makruhStandsOutUnderTheWeightsByDay() = makruhIsRead(Design.SAAHUL, false)

    /** The beads name all three makruh times, the others the next one, in letters that can be read on what is behind them. */
    private fun makruhIsRead(design: Design, dark: Boolean = true) {
        show(dark = dark, design = design) { HomeScreen(s, {}, clock = { LocalDateTime.of(2026, 12, 30, 9, 8) }, ticking = false) }
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        repeat(20) { rule.waitForIdle(); view.draw(Canvas(picture)); Thread.sleep(50) }
        val all = AvoidTimes.of(PrayerComputer.compute(LocalDate.of(2026, 12, 30), s), s)
        val next = all.first { it.to > 9 * 60 + 8 }
        val words = when (design) { Design.TASBIH -> all.map { Moments.span(it, s) }; Design.ZAMEEN -> listOf("Makruh", "to " + PrayerComputer.fmt(next.to, false).substringBefore(' ')); else -> listOf("Makruh", Moments.span(next, s)) }
        for (w in words) {
            val box = rule.onNodeWithText(w, useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val behind = picture.getPixel((box.left - 3).toInt(), box.center.y.toInt()) or (0xFF shl 24); var best = 0.0
            for (x in box.left.toInt() until box.right.toInt()) for (y in box.top.toInt() until box.bottom.toInt()) best = maxOf(best, ColorUtils.calculateContrast(picture.getPixel(x, y) or (0xFF shl 24), behind))
            println("makruh $design ${if (dark) "dark" else "light"} '$w' %.1f on %06X".format(best, behind and 0xFFFFFF))
            assertTrue("$design: '$w' is hard to read, $best", best >= 4.5)
        }
    }

    /** A bell on Today is the same alert as the one in Settings. */
    @Test fun aBellTurnsItsAlertOn() = aBell(Design.ZAMEEN)
    @Test fun aBellBesideABeadTurnsItsAlertOn() = aBell(Design.TASBIH)
    @Test fun aBellOnAStepTurnsItsAlertOn() = aBell(Design.ZEENA)
    @Test fun aBellOnTheDialTurnsItsAlertOn() = aBell(Design.SAAYA)
    @Test fun aBellUnderAWeightTurnsItsAlertOn() = aBell(Design.SAAHUL)

    private fun aBell(design: Design) {
        val now = mutableStateOf(s.copy(prayerAlerts = emptySet()))
        show(dark = true, design = design) { HomeScreen(now.value, {}, onChange = { now.value = it }, clock = { LocalDateTime.of(2026, 12, 30, 9, 8) }, ticking = false) }
        rule.onNodeWithContentDescription("Alert for Asr, off").performClick(); rule.waitForIdle()
        assertTrue(now.value.prayerAlerts == setOf(PrayerAlert.ASR))
        rule.onNodeWithContentDescription("Alert for Asr, on").assertIsDisplayed()
    }

    /** A finger may move the picture, and never a time or an alert. */
    @Test fun playOnTheEarthChangesNothing() = play(Design.ZAMEEN)
    @Test fun playOnTheBeadsChangesNothing() = play(Design.TASBIH)
    @Test fun playOnTheStairsChangesNothing() = play(Design.ZEENA)
    @Test fun playOnTheDialChangesNothing() = play(Design.SAAYA)
    @Test fun playOnTheWeightsChangesNothing() = play(Design.SAAHUL)

    private fun play(design: Design) {
        var changed = 0
        show(dark = true, design = design) { HomeScreen(s, {}, onChange = { changed++ }, clock = { LocalDateTime.of(2026, 12, 30, 14, 0) }, ticking = false) }
        fun times() = rule.onRoot(useUnmergedTree = true).fetchSemanticsNode().let { root ->
            val out = mutableListOf<String>(); fun walk(n: SemanticsNode) { n.config.getOrNull(SemanticsProperties.Text)?.forEach { out += it.text }; n.children.forEach(::walk) }; walk(root); out.sorted()
        }
        rule.waitForIdle(); val before = times()
        rule.onRoot().performTouchInput { swipe(Offset(width * 0.45f, height * 0.60f), Offset(width * 0.20f, height * 0.58f), 400) }
        rule.onRoot().performTouchInput { swipe(Offset(width * 0.16f, height * 0.45f), Offset(width * 0.16f, height * 0.36f), 400) }
        if (design == Design.ZEENA) rule.onNodeWithContentDescription("The ball", substring = true).performClick()
        if (design == Design.SAAHUL) rule.onNodeWithContentDescription("The weight of Maghrib").performClick()
        rule.mainClock.advanceTimeBy(9000); rule.waitForIdle()
        assertEquals("$design does not come back to now", before, times()); assertEquals("$design changed a setting", 0, changed)
    }
}
