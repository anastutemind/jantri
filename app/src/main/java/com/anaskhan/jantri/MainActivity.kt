package com.anaskhan.jantri

import androidx.compose.ui.graphics.toArgb
import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import com.anaskhan.jantri.core.Look
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import com.anaskhan.jantri.ui.BAR
import com.anaskhan.jantri.ui.Backdrop
import com.anaskhan.jantri.ui.LocalPage
import com.anaskhan.jantri.ui.LocalSkin
import com.anaskhan.jantri.ui.Mark
import com.anaskhan.jantri.ui.Page
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.Store
import com.anaskhan.jantri.notify.Scheduler
import com.anaskhan.jantri.ui.DuasScreen
import com.anaskhan.jantri.ui.HomeScreen
import com.anaskhan.jantri.ui.JantriTheme
import com.anaskhan.jantri.ui.MoonScreen
import com.anaskhan.jantri.ui.SettingsPage
import com.anaskhan.jantri.ui.SettingsScreen
import com.anaskhan.jantri.ui.TableScreen

private val tabs = listOf(
    "Today" to Icons.Filled.WbTwilight,
    "Ramadan" to Icons.Filled.TableChart,
    "Moon" to Icons.Filled.DarkMode,
    "Duas" to Icons.Filled.AutoStories,
    "Settings" to Icons.Filled.Tune,
)

class MainActivity : ComponentActivity() {

    /** The widgets to choose from, or nothing where the phone cannot place one for the person. */
    private fun widgetsOffered(): List<android.appwidget.AppWidgetProviderInfo> {
        val widgets = getSystemService(android.appwidget.AppWidgetManager::class.java); val all = com.anaskhan.jantri.notify.PictureWidget.all.map { it.javaClass.name }.let { order -> widgets.getInstalledProvidersForPackage(packageName, null).sortedBy { order.indexOf(it.provider.className) } }
        if (!widgets.isRequestPinAppWidgetSupported || all.isEmpty()) byHand()
        return if (widgets.isRequestPinAppWidgetSupported) all else emptyList()
    }

    private fun byHand() = android.widget.Toast.makeText(this, "Hold an empty part of the home screen, then choose Widgets", android.widget.Toast.LENGTH_LONG).show()

    private fun place(widget: android.appwidget.AppWidgetProviderInfo) {
        if (!runCatching { getSystemService(android.appwidget.AppWidgetManager::class.java).requestPinAppWidget(widget.provider, null, null) }.getOrDefault(false)) byHand()
    }

    /** Tells the phone which colours the app is in, for what it paints itself: the first moment of opening the app, and what lies behind the page. */
    private fun dress(look: Look, design: com.anaskhan.jantri.core.Design, dark: Boolean) {
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(com.anaskhan.jantri.ui.skinOf(design, dark).base.toArgb()))
        if (android.os.Build.VERSION.SDK_INT < 31) return
        getSystemService(android.app.UiModeManager::class.java).setApplicationNightMode(when (look) { Look.LIGHT -> android.app.UiModeManager.MODE_NIGHT_NO; Look.DARK -> android.app.UiModeManager.MODE_NIGHT_YES; Look.SYSTEM -> android.app.UiModeManager.MODE_NIGHT_AUTO })
        splashScreen.setSplashScreenTheme(when (design) {
            com.anaskhan.jantri.core.Design.ZAMEEN -> R.style.Theme_Jantri_Zameen; com.anaskhan.jantri.core.Design.TASBIH -> R.style.Theme_Jantri_Tasbih; com.anaskhan.jantri.core.Design.ZEENA -> R.style.Theme_Jantri_Zeena
            com.anaskhan.jantri.core.Design.SAAYA -> R.style.Theme_Jantri_Saaya; com.anaskhan.jantri.core.Design.SAAHUL -> R.style.Theme_Jantri_Saahul
        })
    }

    private var sounds: com.anaskhan.jantri.notify.Sounds? = null

    /** Nothing goes on sounding once the app is left. */
    override fun onStop() { sounds?.turn(-1f); super.onStop() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = Store(this)
        // What was chosen by a long press on the app's icon.
        val go = if (savedInstanceState == null) intent.getStringExtra("go") else null
        setContent {
            var settings by remember { mutableStateOf(store.load()) }
            var widgets by remember { mutableStateOf(if (go == "widget") widgetsOffered() else emptyList()) }
            val dark = when (settings.look) {
                Look.SYSTEM -> isSystemInDarkTheme()
                Look.LIGHT -> false
                Look.DARK -> true
            }
            // The clock, the battery and the phone's own buttons are dark on a light page and light on a dark one.
            var showSky by rememberSaveable { mutableStateOf(false) }
            var showQibla by rememberSaveable { mutableStateOf(go == "qibla") }
            DisposableEffect(dark) {
                val clear = android.graphics.Color.TRANSPARENT; val bars = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                enableEdgeToEdge(bars, bars)
                onDispose { }
            }
            LaunchedEffect(settings.look, settings.design, dark) { dress(settings.look, settings.design, dark) }
            val view = androidx.compose.ui.platform.LocalView.current; val live by rememberUpdatedState(settings)
            val sounds = remember { com.anaskhan.jantri.notify.Sounds(applicationContext, view) { live } }
            DisposableEffect(Unit) { this@MainActivity.sounds = sounds; onDispose { this@MainActivity.sounds = null; sounds.close() } }
            JantriTheme(dark, settings.design) { com.anaskhan.jantri.ui.Restyling({ settings = settings.copy(design = it); store.save(settings); Scheduler.refresh(this@MainActivity, settings) }) { androidx.compose.runtime.CompositionLocalProvider(com.anaskhan.jantri.ui.LocalFlip provides {
                settings = settings.copy(look = if (dark) Look.LIGHT else Look.DARK); store.save(settings); Scheduler.refresh(this@MainActivity, settings)
            }, com.anaskhan.jantri.ui.LocalPlaceNow provides (settings.lat to settings.lng), com.anaskhan.jantri.ui.LocalPlay provides sounds) {
                if (widgets.isNotEmpty()) com.anaskhan.jantri.ui.WidgetChooser(widgets.map { it.loadLabel(packageManager) }, { widgets = emptyList() }) { i -> place(widgets[i]); widgets = emptyList() }
                var tab by rememberSaveable { mutableIntStateOf(when (go) { "ramadan" -> 1; "duas" -> 3; else -> 0 }) }
                var printing by rememberSaveable { mutableStateOf(go == "print") }
                androidx.compose.runtime.CompositionLocalProvider(com.anaskhan.jantri.ui.LocalPrint provides { printing = true }, com.anaskhan.jantri.ui.LocalQibla provides { showQibla = true }, com.anaskhan.jantri.ui.LocalWidgets provides remember { com.anaskhan.jantri.notify.WidgetsHere(this@MainActivity) { widgets = widgetsOffered() } }) {
                // Each tab keeps its place on the page, and Back leads to Today before it leaves the app.
                val places = rememberSaveableStateHolder()
                BackHandler(enabled = tab != 0) { tab = 0 }
                var page by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
                fun settingsAt(at: SettingsPage?) { page = at; tab = 4 }
                BackHandler(enabled = tab == 4 && page != null) { page = null }

                val notifLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { }

                // One question at a time: the place first, then notifications.
                LaunchedEffect(settings.placeAsked) {
                    if (settings.placeAsked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                val current by rememberUpdatedState(settings)
                LifecycleResumeEffect(Unit) {
                    Scheduler.refresh(this@MainActivity, current)
                    onPauseOrDispose { }
                }

                fun update(newSettings: Settings) {
                    settings = newSettings
                    store.save(newSettings)
                    Scheduler.refresh(this@MainActivity, newSettings)
                }

                fun askNotifications() {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }

                // An alert that has just been turned on is no use to a phone that may not show it.
                fun ringing(newSettings: Settings) {
                    fun count(s: Settings) = s.prayerAlerts.size + listOf(s.notifySehriEndEnabled, s.notifyIftarEnabled).count { it }
                    if (count(newSettings) > count(settings) && !com.anaskhan.jantri.notify.Notifications.allowed(this@MainActivity)) askNotifications()
                    update(newSettings)
                }

                if (!settings.placeAsked) com.anaskhan.jantri.ui.PlaceQuestion(settings) { update(it) }

                // One time opened from Today, by its name and its date.
                var time by rememberSaveable { mutableStateOf<String?>(null) }
                fun leave() { printing = false; showSky = false; showQibla = false; time = null }
                val bars = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + BAR
                val top = WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
                BoxWithConstraints(Modifier.fillMaxSize()) { androidx.compose.runtime.CompositionLocalProvider(
                    LocalPage provides Page(maxHeight, bars), LocalContentColor provides LocalSkin.current.ink,
                ) {
                    Backdrop()
                    val at = time
                    val over = if (printing) "print" else if (showSky) "sky" else if (showQibla) "qibla" else if (at != null) "time" else ""
                    AnimatedContent(
                        over to tab, Modifier.fillMaxSize(), label = "page",
                        transitionSpec = { (fadeIn(tween(260)) + scaleIn(tween(320), 0.97f)) togetherWith fadeOut(tween(160)) },
                    ) { (cover, shown) ->
                        // Lying down, the phone's own buttons or its camera stand at a side. Nothing to read or press goes under them.
                        val side = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        when (cover) {
                            "print" -> { BackHandler { printing = false }; com.anaskhan.jantri.ui.PrintScreen(settings, { printing = false }, top) }
                            "sky" -> {
                                BackHandler { showSky = false }
                                Column(side.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = bars)) { com.anaskhan.jantri.ui.SkyScreen(settings, { update(it) }, { showSky = false }, top = top) }
                            }
                            "qibla" -> {
                                BackHandler { showQibla = false }
                                val compass = com.anaskhan.jantri.notify.rememberCompass(settings.lat, settings.lng)
                                Column(side.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                                    com.anaskhan.jantri.ui.QiblaPage(settings, compass, { showQibla = false }, { showQibla = false; settingsAt(SettingsPage.PLACE) }, top)
                                }
                            }
                            "time" -> {
                                BackHandler { time = null }
                                // Kept while the page fades away.
                                val last = remember { at ?: "ASR ${java.time.LocalDate.now(settings.zone)}" }; val (name, day) = (time ?: last).split(" ")
                                val now by produceState(java.time.LocalDateTime.now(settings.zone), settings.zoneId) { while (true) { value = java.time.LocalDateTime.now(settings.zone); kotlinx.coroutines.delay(15_000) } }
                                Box(side) { com.anaskhan.jantri.ui.PrayerPage(
                                    Mark.valueOf(name), java.time.LocalDate.parse(day), settings, now, { time = "${it.name} $day" }, { time = null }, { ringing(it) }, { time = null; settingsAt(SettingsPage.ALERTS) }, top,
                                ) }
                            }
                            else -> places.SaveableStateProvider(shown) { when (shown) {
                                0 -> Box {
                                    val scroll = rememberScrollState()
                                    Column(side.verticalScroll(scroll).padding(horizontal = 16.dp).padding(bottom = bars)) {
                                        HomeScreen(
                                            settings = settings,
                                            onOpenSettings = { settingsAt(SettingsPage.TIMES) },
                                            onOpenMoon = { tab = 2 },
                                            onChange = { ringing(it) },
                                            top = top,
                                            onOpenTime = { mark, day -> time = "${mark.name} $day" },
                                            onOpenSky = { showSky = true },
                                        )
                                    }
                                    com.anaskhan.jantri.ui.StatusStrip(top) { scroll.value }
                                }
                                1 -> Column(side.padding(horizontal = 16.dp)) {
                                    TableScreen(settings = settings, onOpenSettings = { settingsAt(SettingsPage.DATES) }, top = top, onAdjust = { settingsAt(SettingsPage.TIMES) })
                                }
                                2 -> Box {
                                    val scroll = rememberScrollState()
                                    Column(side.verticalScroll(scroll).padding(horizontal = 16.dp).padding(bottom = bars)) {
                                        MoonScreen(settings = settings, onChange = { update(it) }, onOpenRules = { settingsAt(SettingsPage.DATES) }, top = top)
                                    }
                                    com.anaskhan.jantri.ui.StatusStrip(top) { scroll.value }
                                }
                                3 -> Box {
                                    val scroll = rememberScrollState()
                                    Column(side.verticalScroll(scroll).padding(top = top, bottom = bars).padding(horizontal = 16.dp)) { DuasScreen() }
                                    com.anaskhan.jantri.ui.StatusStrip(top) { scroll.value }
                                }
                                else -> Box {
                                    val scroll = androidx.compose.runtime.key(page) { rememberScrollState() }
                                    // The place page paints up to the top edge and down to the bar by itself.
                                    val whole = page == SettingsPage.PLACE
                                    Column(side.verticalScroll(scroll).padding(top = if (whole) 0.dp else top, bottom = if (whole) 0.dp else bars).padding(horizontal = 16.dp)) {
                                        SettingsScreen(
                                            settings = settings,
                                            onChange = { update(it) },
                                            page = page, onPage = { page = it },
                                            onRequestNotifications = { askNotifications() },
                                            onQibla = { showQibla = true }, top = top,
                                        )
                                    }
                                    com.anaskhan.jantri.ui.StatusStrip(top) { scroll.value }
                                }
                            } }
                        }
                    }
                    com.anaskhan.jantri.ui.BottomBar(tabs, tab, Modifier.align(Alignment.BottomCenter), edge = tab != 0 || over != "") { if (it == tab) page = null; tab = it; leave() }
                } }
                }
            } } }
        }
    }
}
