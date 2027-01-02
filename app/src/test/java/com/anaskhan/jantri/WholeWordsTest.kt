package com.anaskhan.jantri

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import androidx.test.core.app.ApplicationProvider
import com.anaskhan.jantri.core.Cities
import com.anaskhan.jantri.core.Compass
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.notify.WidgetKind
import com.anaskhan.jantri.ui.AlarmScreen
import com.anaskhan.jantri.ui.DuasScreen
import com.anaskhan.jantri.ui.HomeScreen
import com.anaskhan.jantri.ui.JantriTheme
import com.anaskhan.jantri.ui.MoonScreen
import com.anaskhan.jantri.ui.PlacePage
import com.anaskhan.jantri.ui.PlaceQuestion
import com.anaskhan.jantri.ui.QiblaPage
import com.anaskhan.jantri.ui.SettingsPage
import com.anaskhan.jantri.ui.SettingsScreen
import com.anaskhan.jantri.ui.SkyScreen
import com.anaskhan.jantri.ui.TableScreen
import com.anaskhan.jantri.ui.WidgetChooser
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

/** No word in the app is cut short, broken in the middle or black on a dark ground: in every design, on a small phone with large letters, with a long town and the longest month. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class WholeWordsTest {
    @get:Rule val rule = createComposeRule()
    private val long = Settings(placeName = "Thiruvananthapuram, Kerala", lat = 8.52, lng = 76.94, placeAsked = true, placeIsGuess = false)
    private val delhi = Settings(placeName = "New Delhi, Delhi", lat = 28.61, lng = 77.21, placeAsked = true, placeIsGuess = false)
    /** 8 Jumada al-Thani 1448, the month with the longest name. */
    private val day = LocalDate.of(2026, 11, 18)

    private fun texts() = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes(atLeastOneRootRequired = false)
        .flatMap { n -> mutableListOf<TextLayoutResult>().also { n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(it) } }

    /** Waits for the page's words, some of which are worked out away from the thread that draws. */
    private fun settle() {
        rule.waitForIdle(); rule.waitUntil(20_000) { texts().isNotEmpty() }
        var n = -1; var still = 0
        while (still < 2) { Thread.sleep(60); rule.waitForIdle(); val m = texts().size; if (m == n) still++ else { n = m; still = 0 } }
    }

    private fun faults(dark: Boolean) = texts().mapNotNull { r ->
        val t = r.layoutInput.text.text; val ink = r.layoutInput.style.color
        val lines = 0 until r.lineCount; val slack = 0.04f * r.size.height + 2
        when {
            lines.any { r.isLineEllipsized(it) || r.getLineRight(it) - r.getLineLeft(it) > r.size.width + 2f } || r.multiParagraph.didExceedMaxLines || r.multiParagraph.height > r.size.height + slack -> "cut: $t"
            lines.any { i -> i < r.lineCount - 1 && r.getLineEnd(i).let { e -> e in 1 until t.length && t[e - 1].isLetterOrDigit() && t[e].isLetterOrDigit() && t[e].code < 0x590 } } -> "broken: $t"
            dark && ink != Color.Unspecified && ink.alpha > 0.3f && ink.red + ink.green + ink.blue == 0f -> "black: $t"
            else -> null
        }
    }.distinct()

    private fun pages(s: Settings): List<Pair<String, @Composable () -> Unit>> = buildList {
        add("today" to { HomeScreen(s, {}, clock = { day.atTime(16, 52, 10) }, ticking = false) })
        add("today, day and night" to { HomeScreen(s, {}, clock = { day.atTime(16, 52, 10) }, ticking = false, first = 1) })
        add("today, a guessed place" to { HomeScreen(s.copy(placeIsGuess = true), {}, clock = { LocalDateTime.of(2027, 2, 20, 17, 40) }, ticking = false) })
        for (f in 0..1) add("ramadan $f" to { Box(Modifier.height(2600.dp)) { TableScreen(s, {}, LocalDate.of(2027, 2, 20), first = f) } })
        for (f in 0..2) add("moon $f" to { MoonScreen(s, day, first = f) })
        for (f in 0..2) add("duas $f" to { DuasScreen(f) })
        add("settings" to { SettingsScreen(s, {}, {}) })
        for (p in SettingsPage.entries) add("settings, ${p.title}" to { SettingsScreen(s, {}, {}, p) })
        add("place" to { PlacePage(s, {}, {}, {}, 24.dp) })
        add("qibla" to { QiblaPage(s, mutableStateOf(Compass(Compass.State.NONE)), {}, {}, 24.dp) })
        add("sky" to { SkyScreen(s, clock = { day.atTime(16, 52) }, ticking = false) })
    }

    private fun whole(design: Design) {
        val sets = listOf(Triple(1.3f, true, long), Triple(1f, false, delhi)); val at = mutableStateOf(0 to 0); val found = ArrayList<String>()
        val all = sets.map { pages(it.third.copy(design = design)) }
        rule.setContent {
            val (k, i) = at.value; val (scale, dark, _) = sets[k]
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                key(k, i) { Stage(dark, design) { Column(Modifier.verticalScroll(rememberScrollState())) { all[k][i].second() } } }
            }
        }
        for (k in sets.indices) for (i in all[k].indices) {
            rule.runOnIdle { at.value = k to i }; settle()
            faults(sets[k].second).forEach { found += "${all[k][i].first} at ${sets[k].first}: $it" }
        }
        assertEquals(emptyList<String>(), found.distinct())
    }

    @Test fun `Zameen shows every word whole`() = whole(Design.ZAMEEN)
    @Test fun `Tasbih shows every word whole`() = whole(Design.TASBIH)
    @Test fun `Zeena shows every word whole`() = whole(Design.ZEENA)
    @Test fun `Saaya shows every word whole`() = whole(Design.SAAYA)
    @Test fun `Saahul shows every word whole`() = whole(Design.SAAHUL)

    /** An alarm and the boxes open outside the page, so nothing of the page's own colours reaches them. */
    @Test fun `alarms and boxes are whole and never black on dark`() {
        val at = mutableStateOf(Design.ZAMEEN to 0)
        val things: List<Pair<String, @Composable (Design) -> Unit>> = listOf(
            "Add a widget" to { _ -> WidgetChooser(WidgetKind.entries.map { it.title }, {}) {} },
            "Where are you?" to { d -> PlaceQuestion(long.copy(design = d, placeAsked = false)) {} },
            "Fajr" to { d -> AlarmScreen("FAJR", long.copy(design = d), day.atTime(5, 15), {}, {}) },
        )
        rule.setContent { key(at.value) { JantriTheme(dark = true, design = at.value.first) { things[at.value.second].second(at.value.first) } } }
        val found = ArrayList<String>()
        for (d in Design.entries) for (i in things.indices) {
            rule.runOnIdle { at.value = d to i }; rule.waitForIdle()
            assertTrue("$d ${things[i].first} does not show", texts().any { things[i].first in it.layoutInput.text.text })
            faults(true).forEach { found += "$d ${things[i].first}: $it" }
        }
        assertEquals(emptyList<String>(), found)
    }

    /** The longest names of the list, beside the longest date. */
    @Test fun `the longest towns stand whole on Today`() {
        val towns = Cities.all(ApplicationProvider.getApplicationContext()).map { it.label }.distinct().sortedByDescending { it.substringBefore(',').length }.take(12) + "New Delhi, Delhi" + "New York City, United States"
        val at = mutableStateOf(Design.ZAMEEN to 0); val found = ArrayList<String>()
        rule.setContent { key(at.value) { Stage(true, at.value.first) { Column(Modifier.verticalScroll(rememberScrollState())) { HomeScreen(delhi.copy(design = at.value.first, placeName = towns[at.value.second]), {}, clock = { day.atTime(16, 52, 10) }, ticking = false) } } } }
        for (d in Design.entries) for (i in towns.indices) {
            rule.runOnIdle { at.value = d to i }; rule.waitForIdle()
            val name = towns[i].substringBefore(','); assertTrue("$d does not show $name", texts().any { name in it.layoutInput.text.text })
            faults(true).forEach { found += "$d ${towns[i]}: $it" }
        }
        assertEquals(emptyList<String>(), found)
    }

    /** The check itself sees a cut, a broken and a black word. */
    @Test fun `the check finds what it looks for`() {
        rule.setContent { JantriTheme(dark = true, design = Design.TASBIH) { Box { Column(Modifier.width(60.dp)) {
            Text("Jumada al-Awwal", maxLines = 1, overflow = TextOverflow.Ellipsis); Text("Jumada al-Thani", maxLines = 1, softWrap = false)
            Text("Thiruvananthapuram"); Text("Ink", color = Color.Black); Text("Fine", color = Color.White)
        } } } }
        val seen = texts().joinToString { r -> "${r.layoutInput.text.text} ${r.size} of ${r.layoutInput.constraints}, lines ${(0 until r.lineCount).map { r.getLineRight(it) - r.getLineLeft(it) }}" }
        assertEquals(seen, listOf("cut: Jumada al-Awwal", "cut: Jumada al-Thani", "broken: Thiruvananthapuram", "black: Ink"), faults(true))
    }
}
