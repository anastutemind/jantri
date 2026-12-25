package com.anaskhan.jantri.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.core.AsrJuristic
import com.anaskhan.jantri.core.AvoidTimes
import com.anaskhan.jantri.core.DayTimes
import com.anaskhan.jantri.core.Grade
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
    onOpenTable: () -> Unit,
    onOpenMoon: () -> Unit = {},
    onChange: (Settings) -> Unit = {},
    clock: () -> LocalDateTime = { LocalDateTime.now(settings.zone) },
    ticking: Boolean = true,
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
    val hijri = remember(today, settings) { HijriCalendar.label(today, settings) }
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

    Column(Modifier.fillMaxWidth()) {
        ViewBar(settings, onChange)
        LiveSky(settings, now, hijri, day, sehri, iftar, label, next, animate = ticking, fromSpace = !settings.skyFromGround)
        Text(
            if (settings.skyFromGround) "The sun and moon where they stand in your sky. Drag to see other hours."
            else "Day and night on the Earth now, with the directions of the sun and moon. Sizes and distances are not to scale. Drag to see other hours.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
        )
        Spacer(Modifier.height(8.dp))
        NextDays(settings, today, onOpenMoon)

        SectionCard(title = "Prayer times") {
            PrayerLine("Fajr", times.fajr, settings)
            PrayerLine("Sunrise", times.sunrise, settings, quiet = true)
            PrayerLine("Dhuhr", times.dhuhr, settings)
            PrayerLine("Asr", times.asr, settings)
            PrayerLine("Maghrib", times.maghrib, settings)
            PrayerLine("Isha", times.isha, settings)
            Spacer(Modifier.height(8.dp))
            Text(
                "Fajr ${settings.fajrAngle.short()}°, Isha ${
                    settings.ishaAngle?.let { "${it.short()}°" } ?: "${PrayerComputer.ishaMinutesOn(today, settings)} min after maghrib"
                }, ${if (settings.asr == AsrJuristic.HANAFI) "Hanafi" else "Shafi'i"} Asr",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onOpenTable) { Text("Ramadan timetable") }
                TextButton(onClick = onOpenSettings) { Text("Adjust times") }
            }
        }
        AvoidCard(settings, times, now.hour * 60 + now.minute)
        LightCard(settings, today)
        Spacer(Modifier.height(16.dp))
    }
}

private fun Double.short(): String = if (this % 1.0 == 0.0) toInt().toString() else toString()

/** Earth or sky, and light or dark, one tap each. */
@Composable
private fun ViewBar(s: Settings, onChange: (Settings) -> Unit) {
    val dark = isDark()
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Choice(listOf("Earth", "Sky"), if (s.skyFromGround) 1 else 0, Modifier.width(176.dp)) { onChange(s.copy(skyFromGround = it == 1)) }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = { onChange(s.copy(look = if (dark) Look.LIGHT else Look.DARK)) }) {
            Icon(
                if (dark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                if (dark) "Switch to light theme" else "Switch to dark theme", tint = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

/** The three times prayer is held back, and which of them is running. */
@Composable
private fun AvoidCard(s: Settings, t: DayTimes, minute: Int) {
    val times = remember(t, s) { AvoidTimes.of(t, s) }
    val scheme = MaterialTheme.colorScheme
    SectionCard(title = "Times to avoid prayer") {
        times.forEach { a ->
            val on = a.holds(minute)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(if (on) scheme.error.copy(alpha = 0.12f) else Color.Transparent)
                    .padding(horizontal = if (on) 10.dp else 0.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (on) "${a.title}, now" else a.title, style = MaterialTheme.typography.bodyLarge, color = if (on) scheme.error else scheme.onSurface)
                    Text(a.detail, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    "${PrayerComputer.fmt(a.from, s.use24Hour)}\nto ${PrayerComputer.fmt(a.to, s.use24Hour)}",
                    style = MaterialTheme.typography.titleMedium, textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    color = if (on) scheme.error else scheme.onSurface,
                )
            }
        }
        SourceLine("Sahih Muslim 831", Grade.SAHIH)
        Spacer(Modifier.height(12.dp))
        Text(
            "Voluntary prayer is also held back after you pray Fajr until sunrise, and after you pray Asr until sunset. If you have not prayed Asr yet, still pray it before the sun sets.",
            style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        SourceLine("Sahih al-Bukhari 581, 579", Grade.SAHIH)
        Spacer(Modifier.height(8.dp))
        Text(
            "Mosque sheets allow 10 to 20 minutes at sunrise and sunset. Change yours in Settings. Schools differ on some details, so follow your own.",
            style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PrayerLine(label: String, minutes: Int, settings: Settings, quiet: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f),
            color = if (quiet) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            PrayerComputer.fmt(minutes, settings.use24Hour), style = MaterialTheme.typography.titleMedium,
            color = if (quiet) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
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

/** The stages of dawn and dusk, and the last third of the night. */
@Composable
private fun LightCard(s: Settings, today: LocalDate) {
    val rows = remember(s, today) {
        fun t(angle: Double, morning: Boolean) = PrayerComputer.sunAt(today, angle, morning, s)
        listOf(
            Triple("Tahajjud", "Last third of the night, until Fajr", PrayerComputer.tahajjud(today, s) to null),
            Triple("Astronomical dawn", "First light, sun 18° below", t(18.0, true) to null),
            Triple("Nautical dawn", "Horizon shows, sun 12° below", t(12.0, true) to null),
            Triple("Civil dawn", "Bright enough to read, sun 6° below", t(6.0, true) to null),
            Triple("Morning golden hour", "Soft, warm light", t(4.0, true) to t(-6.0, true)),
            Triple("Evening golden hour", "Soft, warm light", t(-6.0, false) to t(4.0, false)),
            Triple("Civil dusk", "Sun 6° below", t(6.0, false) to null),
            Triple("Nautical dusk", "Sun 12° below", t(12.0, false) to null),
            Triple("Astronomical dusk", "Full night, sun 18° below", t(18.0, false) to null),
        )
    }
    SectionCard(title = "Night, dawn and dusk") {
        rows.forEach { (name, detail, at) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.bodyLarge)
                    Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val a = at.first?.let { PrayerComputer.fmt(it, s.use24Hour) } ?: "None today"
                val b = at.second?.let { PrayerComputer.fmt(it, s.use24Hour) }
                Text(
                    if (b != null) "$a\nto $b" else a, style = MaterialTheme.typography.titleMedium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                )
            }
        }
        Text(
            "Sehri ends at Fajr, which most methods place near astronomical dawn, not nautical dawn.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
