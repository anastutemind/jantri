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
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = Store(this)
        setContent {
            var settings by remember { mutableStateOf(store.load()) }
            val dark = when (settings.look) {
                Look.SYSTEM -> isSystemInDarkTheme()
                Look.LIGHT -> false
                Look.DARK -> true
            }
            // The clock and battery must stay readable whatever the phone itself is set to.
            DisposableEffect(dark) {
                val clear = android.graphics.Color.TRANSPARENT
                enableEdgeToEdge(SystemBarStyle.auto(clear, clear) { dark }, SystemBarStyle.auto(clear, clear) { dark })
                onDispose { }
            }
            JantriTheme(dark) { androidx.compose.runtime.CompositionLocalProvider(com.anaskhan.jantri.ui.LocalFlip provides {
                settings = settings.copy(look = if (dark) Look.LIGHT else Look.DARK); store.save(settings)
            }) {
                var tab by rememberSaveable { mutableIntStateOf(0) }
                var printing by rememberSaveable { mutableStateOf(false) }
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

                if (!settings.placeAsked) com.anaskhan.jantri.ui.PlaceQuestion(settings) { update(it) }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        com.anaskhan.jantri.ui.BottomBar(tabs, tab) { if (it == tab) page = null; tab = it; printing = false }
                    },
                ) { inner ->
                    val top = inner.calculateTopPadding()
                    if (printing) {
                        BackHandler { printing = false }
                        Box(Modifier.fillMaxSize().padding(bottom = inner.calculateBottomPadding())) { com.anaskhan.jantri.ui.PrintScreen(settings, { printing = false }, top) }
                    } else Box(Modifier.fillMaxSize().padding(bottom = inner.calculateBottomPadding())) {
                        Crossfade(tab, animationSpec = tween(220), label = "tab") { shown -> places.SaveableStateProvider(shown) { when (shown) {
                            0 -> Box {
                            val scroll = rememberScrollState()
                            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 16.dp)) {
                                HomeScreen(
                                    settings = settings,
                                    onOpenSettings = { settingsAt(SettingsPage.TIMES) },
                                    onOpenMoon = { tab = 2 },
                                    onChange = { update(it) },
                                    top = top,
                                )
                            }
                            com.anaskhan.jantri.ui.StatusStrip(top) { scroll.value }
                            }
                            1 -> Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                                TableScreen(settings = settings, onOpenSettings = { settingsAt(SettingsPage.DATES) }, top = top)
                            }
                            2 -> Column(Modifier.fillMaxSize().padding(top = top).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                                com.anaskhan.jantri.ui.PageTitle("Moon")
                                MoonScreen(
                                    settings = settings,
                                    onChange = { update(it) },
                                    onOpenRules = { settingsAt(SettingsPage.DATES) },
                                )
                            }
                            3 -> Column(Modifier.fillMaxSize().padding(top = top).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                                DuasScreen()
                            }
                            else -> Column(Modifier.fillMaxSize().padding(top = top).verticalScroll(androidx.compose.runtime.key(page) { rememberScrollState() }).padding(horizontal = 16.dp)) {
                                SettingsScreen(
                                    settings = settings,
                                    onChange = { update(it) },
                                    page = page, onPage = { page = it },
                                    onRequestNotifications = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    },
                                )
                            }
                        } } }
                    }
                }
                }
            } }
        }
    }
}
