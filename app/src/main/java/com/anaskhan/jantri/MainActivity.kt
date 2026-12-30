package com.anaskhan.jantri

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

    /** Lets one of this app's widgets be chosen, and asks the home screen to take it. */
    private fun offerWidget() {
        val widgets = getSystemService(android.appwidget.AppWidgetManager::class.java)
        val all = widgets.getInstalledProvidersForPackage(packageName, null)
        fun byHand() = android.widget.Toast.makeText(this, "Hold an empty part of the home screen, then choose Widgets", android.widget.Toast.LENGTH_LONG).show()
        if (!widgets.isRequestPinAppWidgetSupported || all.isEmpty()) return byHand()
        val look = if (!com.anaskhan.jantri.notify.WidgetArt(this, Store(this).load()).dark) android.R.style.Theme_DeviceDefault_Light_Dialog_Alert else android.R.style.Theme_DeviceDefault_Dialog_Alert
        android.app.AlertDialog.Builder(this, look).setTitle("Add a widget").setItems(all.map { it.loadLabel(packageManager) }.toTypedArray()) { _, i ->
            if (!runCatching { widgets.requestPinAppWidget(all[i].provider, null, null) }.getOrDefault(false)) byHand()
        }.setNegativeButton("Cancel", null).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = Store(this)
        // What was chosen by a long press on the app's icon.
        val go = if (savedInstanceState == null) intent.getStringExtra("go") else null
        if (go == "widget") offerWidget()
        setContent {
            var settings by remember { mutableStateOf(store.load()) }
            val dark = when (settings.look) {
                Look.SYSTEM -> isSystemInDarkTheme()
                Look.LIGHT -> false
                Look.DARK -> true
            }
            // The clock and battery lie over a picture, which is dark at the top except where the live sky is shown in the light theme.
            var showSky by rememberSaveable { mutableStateOf(false) }
            val pale = showSky && !dark
            DisposableEffect(pale) {
                val clear = android.graphics.Color.TRANSPARENT
                enableEdgeToEdge(if (pale) SystemBarStyle.light(clear, clear) else SystemBarStyle.dark(clear), SystemBarStyle.dark(clear))
                onDispose { }
            }
            JantriTheme(dark, settings.design) { com.anaskhan.jantri.ui.Restyling({ settings = settings.copy(design = it); store.save(settings); Scheduler.refresh(this@MainActivity, settings) }) { androidx.compose.runtime.CompositionLocalProvider(com.anaskhan.jantri.ui.LocalFlip provides {
                settings = settings.copy(look = if (dark) Look.LIGHT else Look.DARK); store.save(settings)
            }) {
                var tab by rememberSaveable { mutableIntStateOf(when (go) { "ramadan" -> 1; "duas" -> 3; else -> 0 }) }
                var printing by rememberSaveable { mutableStateOf(go == "print") }
                androidx.compose.runtime.CompositionLocalProvider(com.anaskhan.jantri.ui.LocalPrint provides { printing = true }) {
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
                fun leave() { printing = false; showSky = false; time = null }
                val bars = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + BAR
                val top = WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
                BoxWithConstraints(Modifier.fillMaxSize()) { androidx.compose.runtime.CompositionLocalProvider(
                    LocalPage provides Page(maxHeight, bars), LocalContentColor provides LocalSkin.current.ink,
                ) {
                    Backdrop(tab)
                    val at = time
                    val over = if (printing) "print" else if (showSky) "sky" else if (at != null) "time" else ""
                    AnimatedContent(
                        over to tab, Modifier.fillMaxSize(), label = "page",
                        transitionSpec = { (fadeIn(tween(260)) + scaleIn(tween(320), 0.97f)) togetherWith fadeOut(tween(160)) },
                    ) { (cover, shown) ->
                        val side = Modifier.fillMaxSize()
                        when (cover) {
                            "print" -> { BackHandler { printing = false }; com.anaskhan.jantri.ui.PrintScreen(settings, { printing = false }, top) }
                            "sky" -> {
                                BackHandler { showSky = false }
                                Column(side.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = bars)) { com.anaskhan.jantri.ui.SkyScreen(settings, { update(it) }, { showSky = false }, top = top) }
                            }
                            "time" -> {
                                BackHandler { time = null }
                                // Kept while the page fades away.
                                val last = remember { at ?: "ASR ${java.time.LocalDate.now(settings.zone)}" }; val (name, day) = (time ?: last).split(" ")
                                val now by produceState(java.time.LocalDateTime.now(settings.zone), settings.zoneId) { while (true) { value = java.time.LocalDateTime.now(settings.zone); kotlinx.coroutines.delay(15_000) } }
                                com.anaskhan.jantri.ui.PrayerPage(
                                    Mark.valueOf(name), java.time.LocalDate.parse(day), settings, now, { time = "${it.name} $day" }, { time = null }, { ringing(it) }, { time = null; settingsAt(SettingsPage.ALERTS) }, top,
                                )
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
                                    Column(side.verticalScroll(scroll).padding(top = top, bottom = bars).padding(horizontal = 16.dp)) {
                                        SettingsScreen(
                                            settings = settings,
                                            onChange = { update(it) },
                                            page = page, onPage = { page = it },
                                            onRequestNotifications = { askNotifications() },
                                        )
                                    }
                                    com.anaskhan.jantri.ui.StatusStrip(top) { scroll.value }
                                }
                            } }
                        }
                    }
                    com.anaskhan.jantri.ui.BottomBar(tabs, tab, Modifier.align(Alignment.BottomCenter)) { if (it == tab) page = null; tab = it; leave() }
                } }
                }
            } } }
        }
    }
}
