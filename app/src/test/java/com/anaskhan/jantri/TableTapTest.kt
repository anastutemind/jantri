package com.anaskhan.jantri

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getAlignmentLinePosition
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.ui.SettingsPage
import com.anaskhan.jantri.ui.SettingsScreen
import com.anaskhan.jantri.ui.TableScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** Tapping a day of the timetable opens its five prayers under it, one day at a time. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h900dp-xhdpi")
class TableTapTest {
    @get:Rule val rule = createComposeRule()
    private val settings = Settings(ramadanStartOverride = "2026-02-19")
    private val names = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")

    private fun tap(name: String, dark: Boolean = false) {
        lateinit var view: View
        rule.setContent { view = LocalView.current; Stage(dark, tab = 1) {
            TableScreen(settings, {}, todayOverride = LocalDate.of(2026, 2, 21))
        } }
        val list = rule.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(1); rule.waitForIdle()
        // The day at the top of the page also names its prayers, so count from what is there before a tap.
        fun named(n: String) = rule.onAllNodesWithText(n).fetchSemanticsNodes().size
        val before = names.associateWith(::named)
        rule.onNodeWithText("20 Feb").performClick(); rule.waitForIdle()
        val t = PrayerComputer.compute(LocalDate.of(2026, 2, 20), settings)
        names.zip(listOf(t.fajr, t.dhuhr, t.asr, t.maghrib, t.isha)).forEach { (n, at) ->
            check(named(n) == before.getValue(n) + 1) { "$n is not under the day" }
            check(rule.onAllNodesWithText(PrayerComputer.fmt(at, settings.use24Hour)).fetchSemanticsNodes().isNotEmpty()) { "$n has no time" }
        }
        // The number, the date, sehri and iftar of a day stand on one line, open or closed.
        fun line(text: String) = rule.onAllNodesWithText(text, useUnmergedTree = true)[0].let {
            it.fetchSemanticsNode().positionInRoot.y + with(rule.density) { it.getAlignmentLinePosition(FirstBaseline).toPx() }
        }
        val sehri = PrayerComputer.fmt(PrayerComputer.sehriEnd(t, settings), settings.use24Hour)
        listOf("2", sehri).forEach { check(kotlin.math.abs(line(it) - line("20 Feb")) <= 1f) { "$it is not level with the date" } }
        // Another day closes the first; the same day again closes itself.
        rule.onNodeWithText("21 Feb").performClick(); rule.waitForIdle()
        names.forEach { check(named(it) == before.getValue(it) + 1) { "$it: ${named(it)}" } }
        File("build/screenshots").mkdirs()
        rule.runOnIdle {
            val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888); view.draw(Canvas(picture))
            File("build/screenshots/tap-$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        rule.onNodeWithText("21 Feb").performClick(); rule.waitForIdle()
        names.forEach { check(named(it) == before.getValue(it)) { "$it: ${named(it)}" } }
    }

    /** Each minute changes the time shown under the prayer, and one press takes all of them back. */
    @Test @Config(qualifiers = "w411dp-h1500dp-xhdpi") fun adjust() {
        val s = mutableStateOf(settings); lateinit var view: View
        rule.setContent { view = LocalView.current; Stage(true, tab = 4) {
            SettingsScreen(s.value, { s.value = it }, {}, SettingsPage.TIMES)
        } }
        fun shown() = PrayerComputer.compute(LocalDate.now(s.value.zone), s.value)
        val before = shown().fajr
        rule.onAllNodesWithText("Set all back to 0").assertCountEquals(0)
        s.value = s.value.copy(adjFajr = 3, adjIsha = -5); rule.waitForIdle()
        check(shown().fajr == before + 3)
        rule.onAllNodesWithText("${PrayerComputer.fmt(before + 3, false)} today").assertCountEquals(1)
        rule.runOnIdle {
            val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888); view.draw(Canvas(picture))
            File("build/screenshots").mkdirs(); File("build/screenshots/tap-adjust.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        rule.onNodeWithText("Set all back to 0").performClick(); rule.waitForIdle()
        check(s.value == settings)
    }

    @Test fun light() = tap("light")
    @Test fun dark() = tap("dark", true)
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi") fun narrow() = tap("narrow", true)
    @Test @Config(qualifiers = "w411dp-h900dp-xhdpi", fontScale = 1.5f) fun largeText() = tap("large")
}
