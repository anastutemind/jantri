package com.anaskhan.jantri.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.KeyDay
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
    /** Room for the clock and battery, which lie over the sky. */
    top: Dp = 0.dp,
    first: Int = 0,
) {
    val read by rememberUpdatedState(clock)
    var now by remember(settings.zoneId) { mutableStateOf(clock().atZone(settings.zone)) }
    LaunchedEffect(settings.zoneId, ticking) {
        while (ticking) {
            now = read().atZone(settings.zone)
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    val today = now.toLocalDate()
    // The day's figures change once a day; only the countdown runs every second.
    val times = remember(today, settings) { PrayerComputer.compute(today, settings) }
    val month = remember(today, settings) { Ramadan.monthOf(today, settings) }
    val islamicDay = if (now.hour * 60 + now.minute >= times.maghrib) today.plusDays(1) else today
    val hijri = remember(islamicDay, settings) { HijriCalendar.label(islamicDay, settings) }
    val tomorrowSehri = remember(today, settings) {
        val t = PrayerComputer.compute(today.plusDays(1), settings)
        PrayerComputer.at(today.plusDays(1), PrayerComputer.sehriEnd(t, settings), settings.zone)
    }
    val day = Ramadan.dayOf(today, month.start)
    val sehri = PrayerComputer.sehriEnd(times, settings)
    val iftar = PrayerComputer.iftar(times, settings)
    val sehriAt = PrayerComputer.at(today, sehri, settings.zone)
    val iftarAt = PrayerComputer.at(today, iftar, settings.zone)
    val (label, next) = when {
        now.isBefore(sehriAt) -> "Sehri ends in" to sehriAt
        now.isBefore(iftarAt) -> "Iftar in" to iftarAt
        else -> "Next sehri ends in" to tomorrowSehri
    }

    var part by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(first) }
    Column(Modifier.fillMaxWidth()) {
        LiveSky(settings, now, hijri, day, sehri, iftar, label, next, animate = ticking, fromSpace = !settings.skyFromGround, top = top, place = { PlaceLine(settings, onChange) }) { ViewBar(settings, onChange) }
        Text(
            if (settings.skyFromGround) "The real paths of the sun and moon today. Below the line they have set. Drag to see other hours."
            else "Two real orbits, seen from space. The gold ring is the sun's path and the silver ring is the moon's. Not to scale. Drag to see other hours.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        Spacer(Modifier.height(6.dp))
        Choice(listOf("Prayers", "Makruh times", "Day and night"), part, Modifier.fillMaxWidth()) { part = it }
        if (part == 0) SectionCard(title = "Prayer times") {
            DayLine(settings, times, sehri, iftar, now.hour * 60 + now.minute)
            DayLineKey()
            Spacer(Modifier.height(8.dp))
            Text(
                "Fajr ${settings.fajrAngle.short()}°, Isha ${
                    settings.ishaAngle?.let { "${it.short()}°" } ?: "${PrayerComputer.ishaMinutesOn(today, settings)} min after maghrib"
                }, ${if (settings.asr == AsrJuristic.HANAFI) "Hanafi" else "Shafi'i"} Asr",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = LocalPrint.current, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("Print jantri") }
                TextButton(onClick = onOpenSettings, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("Adjust times") }
            }
        }
        if (part == 1) AvoidCard(settings, times, now.hour * 60 + now.minute)
        if (part == 2) LightCard(settings, times, now.hour * 60 + now.minute)
        NextDays(settings, today, onOpenMoon)
        Spacer(Modifier.height(16.dp))
    }
}

private fun Double.short(): String = if (this % 1.0 == 0.0) toInt().toString() else toString()

/** Changes between light and dark; set once at the top of the app. */
val LocalFlip = androidx.compose.runtime.staticCompositionLocalOf { {} }

@Composable
fun ThemeButton(modifier: Modifier = Modifier, tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onBackground) {
    val dark = isDark()
    IconButton(onClick = LocalFlip.current, modifier = modifier) {
        Icon(if (dark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode, if (dark) "Switch to light theme" else "Switch to dark theme", tint = tint)
    }
}

/** A page's name, with the light and dark switch beside it. */
@Composable
fun PageTitle(title: String, onBack: (() -> Unit)? = null) = Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
    Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
    ThemeButton()
}

/** Earth or sky, and light or dark, one tap each. */
@Composable
private fun ViewBar(s: Settings, onChange: (Settings) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Choice(listOf("Earth", "Sky"), if (s.skyFromGround) 1 else 0, Modifier.width(176.dp)) { onChange(s.copy(skyFromGround = it == 1)) }
        Spacer(Modifier.weight(1f))
        ThemeButton()
    }
}

@Composable
private fun NextDays(s: Settings, today: LocalDate, onOpenMoon: () -> Unit) {
    val days by produceState<List<KeyDay>>(emptyList(), s, today) {
        value = withContext(Dispatchers.Default) {
            HijriCalendar.upcoming(s, today).flatMap { it.keyDays }.filter { !it.date.isBefore(today) }.take(4)
        }
    }
    SectionCard(title = "Coming up") {
        days.forEach { k ->
            val away = ChronoUnit.DAYS.between(today, k.date)
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onOpenMoon).padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (k.hijriDay == 1 && k.title == "First fast") "Ramadan begins" else k.title, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (k.night) "Night of ${k.date.minusDays(1).format(shortName)}" else k.date.format(shortName),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val wait = if (k.night) away - 1 else away
                Text(
                    if (wait <= 0) "today" else if (wait == 1L) "tomorrow" else "$wait days",
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Text(
            "Expected dates. The moon decides.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
