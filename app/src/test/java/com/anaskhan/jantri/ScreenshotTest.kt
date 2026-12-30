package com.anaskhan.jantri

import android.app.Application
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.ui.DuasScreen
import com.anaskhan.jantri.ui.HomeScreen
import com.anaskhan.jantri.ui.MoonScreen
import com.anaskhan.jantri.ui.SettingsScreen
import com.anaskhan.jantri.ui.SkyScreen
import com.anaskhan.jantri.ui.TableScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Renders the real composables through the real Android runtime (Robolectric native
 * graphics) at phone dimensions and writes the PNGs out. These are the store screenshots;
 * nothing here is drawn by hand, it is the app's own UI.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h731dp-xxhdpi")
class ScreenshotTest {

    private val outDir = File(System.getenv("JANTRI_SHOTS") ?: "build/screenshots")
    private val settings = Settings(ramadanStartOverride = "2026-02-19")

    private fun shoot(name: String, dark: Boolean = false, design: Design = Design.AASMAN, tab: Int = 0, content: @Composable () -> Unit) {
        // A blank screen, so nothing of the app's own can end up in the picture.
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    Stage(dark, design, tab) { content() }
                }
                // The moon screen draws off the main thread; give it time to land.
                repeat(110) {
                    shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50))
                    Thread.sleep(25)
                }
                val metrics = activity.resources.displayMetrics
                val w = metrics.widthPixels
                val h = metrics.heightPixels
                val root: View = activity.window.decorView
                root.measure(
                    View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
                )
                root.layout(0, 0, w, h)
                shadowOf(Looper.getMainLooper()).idle()
                root.measure(
                    View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
                )
                root.layout(0, 0, w, h)
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                root.draw(Canvas(bitmap))
                outDir.mkdirs()
                FileOutputStream(File(outDir, "$name.png")).use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
        }
    }

    /** Through the day, in both views, no label may touch the Earth, a path, a disc or another label. */
    @Test
    fun skyLabelsStayClear() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        val touching = ArrayList<String>(); var drawn = 0
        for (ground in listOf(false, true)) for (day in listOf("2026-12-28", "2027-02-08", "2027-06-21")) {
            val at = androidx.compose.runtime.mutableStateOf(LocalDate.parse(day).atTime(0, 20))
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario -> scenario.onActivity { a ->
                a.setContent { Stage(false) { Column(Modifier.verticalScroll(rememberScrollState())) { SkyScreen(settings.copy(skyFromGround = ground), clock = { at.value }) } } }
                val w = a.resources.displayMetrics.widthPixels; val h = a.resources.displayMetrics.heightPixels
                val root: View = a.window.decorView; val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                fun settle(n: Int) = repeat(n) { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50)); Thread.sleep(12) }
                settle(90)
                for (hour in 0..23 step 2) {
                    at.value = LocalDate.parse(day).atTime(hour, 20); settle(24)
                    val seen = ArrayList<String>(); com.anaskhan.jantri.ui.Labels.crowded = seen
                    root.draw(Canvas(bitmap)); com.anaskhan.jantri.ui.Labels.crowded = null; drawn++
                    seen.distinct().forEach { touching += "${if (ground) "sky" else "earth"} $day $hour:20 $it" }
                    if (hour % 6 == 0) { outDir.mkdirs(); FileOutputStream(File(outDir, "label-${if (ground) "sky" else "earth"}-$day-$hour.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }
                }
            } }
        }
        File(outDir, "labels.txt").writeText(touching.joinToString("\n"))
        check(drawn == 72 && touching.isEmpty()) { "$drawn drawn: $touching" }
    }

    /** The pictures use a blank screen, so check here that the real one opens. */
    @Test
    fun appOpens() {
        ActivityScenario.launch(MainActivity::class.java).use {
            it.onActivity { a -> check(a.window.decorView.isAttachedToWindow) }
            // Closing it mid-calculation would leave the shared test dispatcher waiting for ever.
            it.onActivity { repeat(80) { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50)); Thread.sleep(25) } }
        }
    }

    private fun alarm(name: String, kind: String, at: LocalDateTime) = shoot(name, dark = true) {
        com.anaskhan.jantri.ui.AlarmScreen(kind, settings, at, {}, {})
    }

    @Test fun alarmSehri() = alarm("40-alarm-sehri", "sehri_lead", LocalDateTime.of(2026, 3, 4, 5, 8))
    @Test fun alarmIftar() = alarm("41-alarm-iftar", "iftar", LocalDateTime.of(2026, 3, 4, 18, 26))
    @Test fun alarmDhuhr() = alarm("42-alarm-dhuhr", "DHUHR", LocalDateTime.of(2026, 3, 4, 12, 35))

    @Test
    fun home() = shoot("01-today") {
        HomeScreen(
            settings = settings,
            onOpenSettings = {},
            clock = { LocalDateTime.of(2026, 3, 4, 17, 52) },
            ticking = false,
        )
    }

    @Test
    fun table() = shoot("02-jantri") {
        TableScreen(settings = settings, onOpenSettings = {}, todayOverride = LocalDate.of(2026, 3, 4))
    }

    @Test
    fun duas() = shoot("03-duas") { DuasScreen() }

    private val eve = LocalDate.of(2026, 12, 25)

    @Test
    fun moon() = shoot("05-moon") {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { MoonScreen(settings, eve) }
    }

    /** The whole scrolling page in one picture, for looking over rather than for the store. */
    @Test
    @Config(qualifiers = "w411dp-h4300dp-xhdpi")
    fun moonWhole() = shoot("06-moon-whole") { MoonScreen(settings, eve) }

    @Test
    @Config(qualifiers = "w411dp-h2700dp-xhdpi")
    fun homeWhole() = shoot("07-home-whole") {
        HomeScreen(settings, {}, clock = { LocalDateTime.of(2026, 12, 25, 21, 10) }, ticking = false)
    }

    @Test
    @Config(qualifiers = "w411dp-h3300dp-xhdpi")
    fun settingsWhole() = shoot("08-settings-whole") {
        SettingsScreen(settings = settings, onChange = {}, onRequestNotifications = {})
    }

    @Test
    fun timings() = shoot("04-timing") {
        SettingsScreen(settings = settings, onChange = {}, onRequestNotifications = {})
    }

    private fun sky(name: String, at: LocalDateTime, s: Settings = settings.copy(skyFromGround = true)) = shoot(name) { SkyScreen(s, clock = { at }, ticking = false) }

    private fun space(name: String, at: LocalDateTime, s: Settings = settings) = shoot(name, dark = true) { SkyScreen(s, clock = { at }, ticking = false) }
    @Test fun spaceDay() = space("20-space-noon", LocalDateTime.of(2026, 6, 20, 13, 0))
    @Test fun spaceNight() = space("21-space-night", LocalDateTime.of(2026, 12, 25, 23, 50))
    @Test fun spaceDusk() = space("22-space-dusk", LocalDateTime.of(2027, 2, 9, 18, 0))
    @Test fun spaceSouth() = space("23-space-south", LocalDateTime.of(2026, 12, 21, 9, 0), Settings(lat = -33.87, lng = 151.21, zoneId = "Australia/Sydney", placeName = "Sydney"))

    @Test @Config(qualifiers = "w411dp-h4200dp-xhdpi")
    fun ramadanWhole() = shoot("24-ramadan-whole") { TableScreen(settings, {}, LocalDate.of(2026, 3, 13)) }

    @Test @Config(qualifiers = "w411dp-h5200dp-xhdpi")
    fun duasWhole() = shoot("25-duas-whole") { DuasScreen() }

    @Test @Config(qualifiers = "w411dp-h5200dp-xhdpi")
    fun duasDark() = shoot("26-duas-dark", dark = true) { DuasScreen() }

    @Test fun skyDawn() = sky("10-sky-dawn", LocalDateTime.of(2026, 12, 25, 6, 20))
    @Test fun skyNoon() = sky("11-sky-noon", LocalDateTime.of(2026, 6, 20, 13, 0))
    @Test fun skyDusk() = sky("12-sky-dusk", LocalDateTime.of(2027, 2, 9, 18, 24))
    @Test fun skyNight() = sky("13-sky-night", LocalDateTime.of(2026, 12, 25, 21, 40))
    @Test fun skySouth() = sky("14-sky-south", LocalDateTime.of(2026, 12, 21, 9, 0), Settings(lat = -33.87, lng = 151.21, zoneId = "Australia/Sydney", placeName = "Sydney", skyFromGround = true))

    // Every screen again in the other theme, so nothing stays dark in light or light in dark.
    @Test @Config(qualifiers = "w411dp-h2700dp-xhdpi")
    fun homeWholeDark() = shoot("30-home-dark", dark = true) { HomeScreen(settings, {}, clock = { LocalDateTime.of(2026, 12, 25, 17, 24) }, ticking = false) }
    @Test @Config(qualifiers = "w411dp-h4300dp-xhdpi")
    fun moonWholeDark() = shoot("31-moon-dark", dark = true) { MoonScreen(settings, eve) }
    @Test @Config(qualifiers = "w411dp-h1500dp-xhdpi")
    fun waitLight() = shoot("32-wait-light") { TableScreen(Settings(), {}, eve) }
    @Test @Config(qualifiers = "w411dp-h1500dp-xhdpi")
    fun waitDark() = shoot("33-wait-dark", dark = true) { TableScreen(Settings(), {}, eve) }
    @Test fun spaceLight() = shoot("34-space-light") { SkyScreen(settings, clock = { LocalDateTime.of(2026, 12, 25, 10, 30) }, ticking = false) }
    @Test fun skyDarkNight() = shoot("35-sky-dark", dark = true) { SkyScreen(settings.copy(skyFromGround = true), clock = { LocalDateTime.of(2026, 12, 25, 21, 40) }, ticking = false) }
    @Test fun skyDarkDusk() = shoot("36-sky-dark-dusk", dark = true) { SkyScreen(settings.copy(skyFromGround = true), clock = { LocalDateTime.of(2027, 2, 9, 17, 50) }, ticking = false) }

    // The counter on Today at the hours that are easy to get wrong, one of them past midnight.
    private val panjim = Settings(placeName = "Panjim, Goa", lat = 15.4989, lng = 73.8278, skyFromGround = true, placeAsked = true)
    private fun counter(name: String, at: LocalDateTime, dark: Boolean) = shoot("60-counter-$name-${if (dark) "dark" else "light"}", dark) { HomeScreen(panjim, {}, clock = { at }, ticking = false) }
    @Test fun counterMorning() = counter("morning", LocalDateTime.of(2026, 12, 30, 9, 8, 34), true)
    @Test fun counterMorningLight() = counter("morning", LocalDateTime.of(2026, 12, 30, 9, 8, 34), false)
    @Test fun counterMaghrib() = counter("maghrib", LocalDateTime.of(2026, 12, 30, 17, 40), true)
    @Test fun counterRamadan() = counter("ramadan", LocalDateTime.of(2027, 2, 20, 17, 40), false)
    @Test fun counterPastMidnight() = counter("past-midnight", LocalDateTime.of(2026, 12, 31, 0, 30), true)

    @Test fun printPage() = shoot("50-print") { com.anaskhan.jantri.ui.PrintScreen(settings, {}, today = LocalDate.of(2026, 12, 28)) }
    @Test fun printPageDark() = shoot("51-print-dark", dark = true) { com.anaskhan.jantri.ui.PrintScreen(settings, {}, today = LocalDate.of(2026, 12, 28)) }

    // Every part of every page, long enough to see where each ends.
    private fun part(name: String, dark: Boolean = false, content: @Composable () -> Unit) = shoot("p-$name", dark) { content() }
    private val late = { LocalDateTime.of(2026, 12, 25, 21, 10) }
    @Test @Config(qualifiers = "w411dp-h1500dp-xhdpi") fun partToday1() = part("today1") { HomeScreen(settings, {}, clock = late, ticking = false, first = 1) }
    @Test @Config(qualifiers = "w411dp-h1500dp-xhdpi") fun partToday2() = part("today2", true) { HomeScreen(settings, {}, clock = late, ticking = false, first = 2) }
    @Test @Config(qualifiers = "w411dp-h1500dp-xhdpi") fun partFast0() = part("fast0") { TableScreen(settings.copy(fadePast = true), {}, LocalDate.of(2026, 3, 1)) }
    @Test @Config(qualifiers = "w411dp-h1500dp-xhdpi") fun partFast1() = part("fast1", true) { TableScreen(settings, {}, LocalDate.of(2026, 3, 13), first = 1) }
    @Test @Config(qualifiers = "w411dp-h1500dp-xhdpi") fun partMoon0() = part("moon0") { MoonScreen(settings.copy(fadePast = true), eve) }
    @Test @Config(qualifiers = "w411dp-h1500dp-xhdpi") fun partMoon1() = part("moon1", true) { MoonScreen(settings, eve, first = 1) }
    @Test @Config(qualifiers = "w411dp-h1500dp-xhdpi") fun partMoon2() = part("moon2") { MoonScreen(settings.copy(fadePast = true), eve, first = 2) }
    @Test @Config(qualifiers = "w411dp-h1500dp-xhdpi") fun partDuas1() = part("duas1", true) { DuasScreen(1) }
    @Test @Config(qualifiers = "w411dp-h1500dp-xhdpi") fun partPrint() = part("print") { com.anaskhan.jantri.ui.PrintScreen(settings, {}, today = LocalDate.of(2026, 12, 28), first = 2) }
    @Test @Config(qualifiers = "w411dp-h900dp-xhdpi") fun partMenu() = part("set", false) { SettingsScreen(settings, {}, {}) }
    @Test @Config(qualifiers = "w411dp-h900dp-xhdpi") fun partMenuDark() = part("setdark", true) { SettingsScreen(settings, {}, {}) }
    @Test @Config(qualifiers = "w411dp-h1500dp-xhdpi") fun partSettings() { for (p in com.anaskhan.jantri.ui.SettingsPage.entries) part("set-${p.name}", p.ordinal % 2 == 1) { SettingsScreen(settings, {}, {}, p) } }

    // The whole app, bar and all, on the phones people have: both designs, both dresses, a small screen, large letters and a phone turned on its side.
    private fun app(name: String, tab: Int, s: Settings) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        com.anaskhan.jantri.core.Store(app).save(s)
        ActivityScenario.launch(MainActivity::class.java).use { scenario -> scenario.onActivity { a ->
            fun settle(n: Int) = repeat(n) { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50)); Thread.sleep(20) }
            settle(60)
            val w = a.resources.displayMetrics.widthPixels; val h = a.resources.displayMetrics.heightPixels; val root: View = a.window.decorView
            if (tab > 0) {
                val y = h - 40 * a.resources.displayMetrics.density; val x = w * (tab + 0.5f) / 5; val at = android.os.SystemClock.uptimeMillis()
                for (e in listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP)) root.dispatchTouchEvent(android.view.MotionEvent.obtain(at, at + 40, e, x, y, 0))
                settle(80)
            }
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); root.draw(Canvas(bitmap)); outDir.mkdirs()
            FileOutputStream(File(outDir, "app-$name-$tab.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } }
    }
    private fun tabs(name: String, s: Settings) = (0..4).forEach { app(name, it, s) }
    private fun his(design: Design, look: com.anaskhan.jantri.core.Look) = settings.copy(design = design, look = look, placeAsked = true, ramadanStartOverride = null)
    @Test fun appSkyDark() = tabs("sky-dark", his(Design.AASMAN, com.anaskhan.jantri.core.Look.DARK))
    @Test fun appSkyLight() = tabs("sky-light", his(Design.AASMAN, com.anaskhan.jantri.core.Look.LIGHT))
    @Test fun appGardenDark() = tabs("garden-dark", his(Design.BAGH, com.anaskhan.jantri.core.Look.DARK))
    @Test fun appGardenLight() = tabs("garden-light", his(Design.BAGH, com.anaskhan.jantri.core.Look.LIGHT))
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.3f) fun appSmall() { app("small-sky", 0, his(Design.AASMAN, com.anaskhan.jantri.core.Look.DARK)); app("small-garden", 0, his(Design.BAGH, com.anaskhan.jantri.core.Look.DARK)) }
    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi") fun appSideways() { app("side-sky", 0, his(Design.AASMAN, com.anaskhan.jantri.core.Look.DARK)); app("side-garden", 0, his(Design.BAGH, com.anaskhan.jantri.core.Look.DARK)) }

    @Test fun gardenAlarm() = shoot("43-alarm-garden", dark = true, design = Design.BAGH) { com.anaskhan.jantri.ui.AlarmScreen("iftar", settings.copy(design = Design.BAGH), LocalDateTime.of(2026, 3, 4, 18, 26), {}, {}) }
    @Test @Config(qualifiers = "w411dp-h2700dp-xhdpi") fun gardenWhole() = shoot("70-garden-home", dark = true, design = Design.BAGH) { HomeScreen(settings.copy(design = Design.BAGH), {}, clock = { LocalDateTime.of(2026, 12, 25, 16, 52) }, ticking = false) }
    @Test @Config(qualifiers = "w411dp-h2700dp-xhdpi") fun gardenWholeLight() = shoot("71-garden-home-light", design = Design.BAGH) { HomeScreen(settings.copy(design = Design.BAGH), {}, clock = { LocalDateTime.of(2026, 12, 25, 16, 52) }, ticking = false) }
    @Test @Config(qualifiers = "w411dp-h4200dp-xhdpi") fun gardenRamadan() = shoot("72-garden-ramadan", design = Design.BAGH, tab = 1) { TableScreen(settings.copy(design = Design.BAGH), {}, LocalDate.of(2026, 3, 13)) }
}
