package com.anaskhan.jantri.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.core.AsrJuristic
import com.anaskhan.jantri.core.Look
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.KeyDay
import com.anaskhan.jantri.core.NextTimes
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Ramadan
import com.anaskhan.jantri.core.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val shortName = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)

@Composable
fun HomeScreen(
    settings: Settings,
    onOpenSettings: () -> Unit,
    onOpenMoon: () -> Unit = {},
    onChange: (Settings) -> Unit = {},
    clock: () -> LocalDateTime = { LocalDateTime.now(settings.zone) },
    ticking: Boolean = true,
    /** Room for the clock and battery, which lie over the picture. */
    top: Dp = 0.dp,
    first: Int = 0,
    onOpenTime: (Mark, LocalDate) -> Unit = { _, _ -> },
    onOpenSky: () -> Unit = {},
) {
    val now = ticking(settings, clock, ticking)
    val today = now.toLocalDate()
    // The day's figures change once a day; only the countdown runs every second.
    val times = remember(today, settings) { PrayerComputer.compute(today, settings) }
    val month = remember(today, settings) { Ramadan.monthOf(today, settings) }
    val islamicDay = if (now.hour * 60 + now.minute >= times.maghrib) today.plusDays(1) else today
    val hijri = remember(islamicDay, settings) { HijriCalendar.label(islamicDay, settings) }
    val day = Ramadan.dayOf(today, month.start)
    val ahead = remember(today, settings) { NextTimes.around(today, settings, fasting = day != null) }
    val (label, next) = NextTimes.after(now, ahead)
    val left = ChronoUnit.SECONDS.between(now, next).coerceAtLeast(0)

    var part by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf((first - 1).coerceAtLeast(0)) }
    Column(Modifier.fillMaxWidth()) {
        TodayHero(TodayView(
            settings, now, hijri.removeSuffix(" AH"), if (day != null) "Ramadan day $day. $label" else label,
            String.format(Locale.ENGLISH, "%d:%02d:%02d", left / 3600, left % 3600 / 60, left % 60), onOpenTime, onOpenSky, onChange, ticking, top,
        ))
        Panel(inside = 14.dp) {
            Text(
                "Fajr ${settings.fajrAngle.short()}°, Isha ${
                    settings.ishaAngle?.let { "${it.short()}°" } ?: "${PrayerComputer.ishaMinutesOn(today, settings)} min after maghrib"
                }, ${if (settings.asr == AsrJuristic.HANAFI) "Hanafi" else "Shafi'i"} Asr",
                Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onOpenSettings, modifier = Modifier.weight(1f)) { Fit { Text("Adjust times", maxLines = 1, softWrap = false) } }
                FilledTonalButton(onClick = LocalPrint.current, modifier = Modifier.weight(1f)) { Fit { Text("Print jantri", maxLines = 1, softWrap = false) } }
            }
            FilledTonalButton(onClick = onOpenSky, modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) { Fit { Text("The sun and moon now", maxLines = 1, softWrap = false) } }
        }
        Choice(listOf("Makruh times", "Day and night"), part, Modifier.fillMaxWidth().padding(vertical = 6.dp)) { part = it }
        if (part == 0) AvoidCard(settings, times, now.hour * 60 + now.minute) else LightCard(settings, times, now.hour * 60 + now.minute)
        NextDays(settings, today, onOpenMoon)
        Spacer(Modifier.height(16.dp))
    }
}

/** The time at the chosen place, once a second. */
@Composable
private fun ticking(settings: Settings, clock: () -> LocalDateTime, on: Boolean): java.time.ZonedDateTime {
    val read by rememberUpdatedState(clock)
    var now by remember(settings.zoneId) { mutableStateOf(clock().atZone(settings.zone)) }
    LaunchedEffect(settings.zoneId, on) {
        while (on) {
            now = read().atZone(settings.zone)
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    return now
}

/** Where the sun and moon really are: from space, or from where you stand. */
@Composable
fun SkyScreen(
    settings: Settings, onChange: (Settings) -> Unit = {}, onClose: () -> Unit = {},
    clock: () -> LocalDateTime = { LocalDateTime.now(settings.zone) }, ticking: Boolean = true, top: Dp = 0.dp,
) {
    val now = ticking(settings, clock, ticking); val today = now.toLocalDate()
    val times = remember(today, settings) { PrayerComputer.compute(today, settings) }
    val month = remember(today, settings) { Ramadan.monthOf(today, settings) }
    val islamicDay = if (now.hour * 60 + now.minute >= times.maghrib) today.plusDays(1) else today
    val hijri = remember(islamicDay, settings) { HijriCalendar.label(islamicDay, settings) }
    val day = Ramadan.dayOf(today, month.start)
    val ahead = remember(today, settings) { NextTimes.around(today, settings, fasting = day != null) }
    val (label, next) = NextTimes.after(now, ahead)
    Column(Modifier.fillMaxWidth()) {
        LiveSky(
            settings, now, hijri, day, PrayerComputer.sehriEnd(times, settings), PrayerComputer.iftar(times, settings), label, next,
            animate = ticking, fromSpace = !settings.skyFromGround, top = top, place = { PlaceLine(settings, onChange) },
        ) { ViewBar(settings, onChange, onClose) }
        Panel {
            Text(
                if (settings.skyFromGround) "The real paths of the sun and moon today. Below the line they have set. Drag to see other hours."
                else "Two real orbits, seen from space. The gold ring is the sun's path and the silver ring is the moon's. Not to scale. Drag to see other hours.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun Double.short(): String = if (this % 1.0 == 0.0) toInt().toString() else toString()

/** Changes between light and dark; set once at the top of the app. */
val LocalFlip = androidx.compose.runtime.staticCompositionLocalOf { {} }

@Composable
fun ThemeButton(modifier: Modifier = Modifier) {
    val dark = LocalSkin.current.dark
    val flip = LocalFlip.current; val play = LocalPlay.current
    IconButton(onClick = { play.hit(Sfx.TOUCH, 0.8f); flip() }, modifier = modifier.size(48.dp)) {
        Icon(if (dark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode, if (dark) "Switch to light theme" else "Switch to dark theme", Modifier.size(24.dp), tint = LocalSkin.current.ink)
    }
}

/** A page's name, with the light and dark switch at the end of its line. */
@Composable
fun PageTitle(title: String, onBack: (() -> Unit)? = null) = TopLine {
    if (onBack != null) IconButton(onClick = onBack, Modifier.offset(x = (-8).dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = LocalSkin.current.ink) }
    Text(title, style = MaterialTheme.typography.headlineLarge.lifted(), color = LocalSkin.current.ink, modifier = Modifier.weight(1f).padding(start = if (onBack == null) 6.dp else 0.dp))
}

/** Earth or sky, and light or dark, one tap each. */
@Composable
private fun ViewBar(s: Settings, onChange: (Settings) -> Unit, onClose: () -> Unit) {
    val ink = LocalScene.current.ink
    TopLine {
        IconButton(onClick = onClose, Modifier.offset(x = (-8).dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = ink) }
        Choice(listOf("Earth", "Sky"), if (s.skyFromGround) 1 else 0, Modifier.width(176.dp)) { onChange(s.copy(skyFromGround = it == 1)) }
        Spacer(Modifier.weight(1f))
    }
}

/** Where the longer sums are done, off the thread that draws. A test does them in place, so that no answer comes back while it is laying the page out. */
val LocalWork = androidx.compose.runtime.staticCompositionLocalOf<kotlin.coroutines.CoroutineContext> { Dispatchers.Default }

@Composable
private fun NextDays(s: Settings, today: LocalDate, onOpenMoon: () -> Unit) {
    val work = LocalWork.current
    val days by produceState<List<KeyDay>>(emptyList(), s, today) {
        value = withContext(work) {
            HijriCalendar.upcoming(s, today).flatMap { it.keyDays }.filter { !it.date.isBefore(today) }.take(6)
        }
    }
    SectionCard(title = "Coming up") {
        days.forEach { k ->
            val away = ChronoUnit.DAYS.between(today, k.date)
            Row(Modifier.fillMaxWidth().clickable(onClick = onOpenMoon).padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                val wait = if (k.night) away - 1 else away; val soft = MaterialTheme.colorScheme.onSurfaceVariant
                if (wait <= 1) Box(Modifier.width(108.dp)) { Fit { Text(if (wait <= 0) "Today" else "Tomorrow", softWrap = false, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) } }
                else {
                    Box(Modifier.width(66.dp), contentAlignment = Alignment.CenterEnd) { Fit { Text("$wait", style = figures(34f).copy(shadow = null), color = MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false) } }
                    Whole(Modifier.width(42.dp).padding(start = 8.dp)) { Text("days\nto go", style = MaterialTheme.typography.bodySmall, color = soft) }
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(if (k.hijriDay == 1 && k.title == "First fast") "Ramadan begins" else k.title, style = MaterialTheme.typography.titleMedium)
                    Text(if (k.night) "Night of ${k.date.minusDays(1).format(shortName)}" else k.date.format(shortName), style = MaterialTheme.typography.bodyMedium, color = soft)
                }
            }
        }
        Text(
            "Expected dates. The moon decides.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
