package com.anaskhan.jantri.ui

import androidx.compose.foundation.Canvas
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.anaskhan.jantri.core.Ashra
import com.anaskhan.jantri.core.Ashras
import com.anaskhan.jantri.core.Duas
import com.anaskhan.jantri.core.Grade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.core.DayTimes
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Ramadan
import com.anaskhan.jantri.core.Settings
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val nightDate = DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.ENGLISH)
private val rowDate = DateTimeFormatter.ofPattern("d MMM", java.util.Locale.ENGLISH)

/** The printed sheet, rebuilt for the real sighting date and for this exact location. */
@Composable
fun TableScreen(settings: Settings, onOpenSettings: () -> Unit, todayOverride: LocalDate? = null, top: androidx.compose.ui.unit.Dp = 0.dp, first: Int = 0, onAdjust: () -> Unit = {}) {
    val context = LocalContext.current
    val today = todayOverride ?: LocalDate.now(settings.zone)
    val month = Ramadan.monthOf(today, settings)
    val days = remember(month, settings) { (0 until month.days).map { i ->
        val date = month.start.plusDays(i.toLong())
        Triple(i + 1, date, PrayerComputer.compute(date, settings))
    } }
    val todayDay = Ramadan.dayOf(today, month.start)
    // Every fast is drawn to one scale, so the month shows how the days are growing or shrinking.
    val reach = remember(days) { days.minOf { PrayerComputer.sehriEnd(it.third, settings) } to days.maxOf { PrayerComputer.iftar(it.third, settings) } }

    val roomy = roomy(); val speaker = rememberSpeaker()
    val nowIn = todayDay?.let { Ashras.of(it) }
    var open by rememberSaveable(month.year) { mutableIntStateOf(nowIn?.number ?: 1) }

    var part by rememberSaveable { mutableIntStateOf(first) }
    // The day whose five prayers are showing; 0 is none.
    var shown by rememberSaveable(month.year) { mutableIntStateOf(0) }
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    Box {
    LazyColumn(Modifier.fillMaxWidth(), state = list) {
        item(key = "top") {
            Column {
                RamadanHero(month.year, month.start, month.days, today, todayDay, settings.placeName, todayDay?.let { d ->
                    val t = days[d - 1].third
                    PrayerComputer.fmt(PrayerComputer.sehriEnd(t, settings), settings.use24Hour) to PrayerComputer.fmt(PrayerComputer.iftar(t, settings), settings.use24Hour)
                }, top)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onOpenSettings, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("Change start date") }
                    TextButton(onClick = LocalPrint.current, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("Print") }
                    TextButton(contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp), onClick = {
                        val text = buildString {
                            appendLine("RAMADAN ${month.year} AH, ${settings.placeName}")
                            appendLine("Day 1: ${month.start}")
                            appendLine("Day | Date | Sehri ends | Iftar")
                            days.forEach { (d, date, t) ->
                                appendLine(
                                    "$d | ${date.format(rowDate)} | " +
                                        PrayerComputer.fmt(PrayerComputer.sehriEnd(t, settings), settings.use24Hour) + " | " +
                                        PrayerComputer.fmt(PrayerComputer.iftar(t, settings), settings.use24Hour)
                                )
                            }
                            appendLine("Calculated on-device with Jantri (Fajr ${settings.fajrAngle}°, " +
                                "Isha ${settings.ishaAngle?.let { "$it°" } ?: "${settings.method.ishaMinutes ?: 90} min after maghrib"}). Moon sighting may shift the start by a day.")
                        }
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Ramadan timetable, ${settings.placeName}")
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(send, "Share timetable"))
                    }) { Text("Share") }
                }
                Choice(listOf("Timetable", "The three ashras"), part, Modifier.fillMaxWidth()) { part = it }
                if (part == 0) Text(
                    "Tap a day to see all five prayers", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
        if (part == 1) Ashras.all.forEach { ashra ->
            item(key = "about${ashra.number}") { AshraCard(ashra, month.start, open == ashra.number, nowIn == ashra, speaker) { open = if (open == ashra.number) 0 else ashra.number } }
        } else Ashras.all.forEach { ashra ->
            item(key = "ashra${ashra.number}") {
                Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
                    Text(ashra.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Text("Days ${ashra.days.first} to ${ashra.days.last}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    HeaderCell("Day", 0.5f)
                    HeaderCell("Date", 1.05f)
                    HeaderCell("Sehri ends", if (roomy) 2f else 1.6f)
                    HeaderCell("Iftar", if (roomy) 0.95f else 1.3f, Modifier.padding(start = 8.dp))
                }
            }
            items(days.filter { it.first in ashra.days }, key = { it.first }) { (dayNo, date, times) ->
                val isToday = todayDay == dayNo; val over = settings.fadePast && date.isBefore(today); val hair = MaterialTheme.colorScheme.outlineVariant
                val wide = shown == dayNo
                Column(
                    Modifier
                        .fillMaxWidth()
                        .alpha(if (over) 0.42f else 1f)
                        .drawBehind { if (!isToday) drawLine(hair, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isToday) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                        .clickable(onClickLabel = if (wide) "Hide the prayers" else "Show the five prayers", role = Role.Button) { shown = if (wide) 0 else dayNo }
                        .semantics { stateDescription = if (wide) "Open" else "Closed" },
                ) {
                // The number, the date and both times stand on one line; the weekday hangs under the date.
                val middle = with(LocalDensity.current) { 6.sp.roundToPx() }
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp)) {
                    Box(Modifier.weight(0.5f).alignByBaseline()) {
                        Text(
                            dayNo.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Box(Modifier.weight(1.05f).alignByBaseline()) {
                        Column {
                            Text(
                                date.format(rowDate),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                date.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (Ashras.oddNight(dayNo + 1)) Text(
                                "Tonight: ${dayNo + 1}${nth(dayNo + 1)} night", style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Box(Modifier.weight(if (roomy) 1f else 1.25f).alignByBaseline()) {
                        Text(
                            PrayerComputer.fmt(PrayerComputer.sehriEnd(times, settings), settings.use24Hour),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (over) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                        )
                    }
                    FastBar(PrayerComputer.sehriEnd(times, settings), PrayerComputer.iftar(times, settings), reach, if (isToday) 1f else 0.5f, Modifier.weight(if (roomy) 1f else 0.35f).alignBy { it.measuredHeight / 2 + middle })
                    Box(Modifier.weight(if (roomy) 0.95f else 1.3f).alignByBaseline().padding(start = 8.dp)) {
                        Text(
                            PrayerComputer.fmt(PrayerComputer.iftar(times, settings), settings.use24Hour),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (over) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                AnimatedVisibility(wide) { FivePrayers(times, settings, onAdjust) }
                }
            }
        }
        item(key = "note") {
            if (part == 1) SectionCard(title = "About the three ashras") {
                Text(Ashras.HONEST, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
    Box(Modifier.bleed()) { StatusStrip(top) { if (list.firstVisibleItemIndex > 0) 9999 else list.firstVisibleItemScrollOffset } }
    }
}

/** Whether a row of times fits across the screen with letters of the chosen size. */
@Composable
private fun roomy() = LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale >= 350f

/** The five prayers of a day: side by side, or one under another where the letters are too large for that. */
@Composable
private fun FivePrayers(t: DayTimes, settings: Settings, onAdjust: () -> Unit) = Column(Modifier.padding(horizontal = 12.dp)) {
    val five = listOf("Fajr" to t.fajr, "Dhuhr" to t.dhuhr, "Asr" to t.asr, "Maghrib" to t.maghrib, "Isha" to t.isha)
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant; val ink = MaterialTheme.colorScheme.onSurface
    if (roomy()) {
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            five.forEach { (name, at) ->
                Column {
                    Text(name, style = MaterialTheme.typography.bodySmall, color = quiet, maxLines = 1)
                    Text(PrayerComputer.fmt(at, settings.use24Hour), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1)
                }
            }
        }
    } else Column(Modifier.fillMaxWidth()) {
        five.forEach { (name, at) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text(name, style = MaterialTheme.typography.bodyMedium, color = quiet, modifier = Modifier.weight(1f))
                Text(PrayerComputer.fmt(at, settings.use24Hour), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = ink)
            }
        }
    }
    TextButton(onClick = onAdjust, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("Adjust times") }
}

/** One day's fast between the longest reach either side: the same gold line as on Today. The differences between days are stretched, or a minute a day would not show. */
@Composable
private fun FastBar(sehri: Int, iftar: Int, reach: Pair<Int, Int>, strength: Float, modifier: Modifier) {
    val gold = LocalScene.current.sunRing
    Canvas(modifier.height(10.dp)) {
        val inset = size.width * 0.30f; val most = maxOf(sehri - reach.first, reach.second - iftar, 1)
        val spare = maxOf(60, most)
        val a = inset * (sehri - reach.first) / spare; val b = size.width - inset * (reach.second - iftar) / spare
        val thick = 5.dp.toPx()
        drawRoundRect(gold.copy(alpha = strength), Offset(a, (size.height - thick) / 2), androidx.compose.ui.geometry.Size(b - a, thick), androidx.compose.ui.geometry.CornerRadius(thick / 2))
    }
}

private fun nth(n: Int) = when { n % 100 in 11..13 -> "th"; n % 10 == 1 -> "st"; n % 10 == 2 -> "nd"; n % 10 == 3 -> "rd"; else -> "th" }

/** What these ten days are for: why they matter, what to do and what to say. */
@Composable
private fun AshraCard(a: Ashra, start: LocalDate, open: Boolean, now: Boolean, speaker: Speaker, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    SectionCard(container = if (now) scheme.primaryContainer else scheme.surface) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onToggle)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${a.number}${nth(a.number)} ashra, days ${a.days.first} to ${a.days.last}" + if (now) ", now" else "",
                        style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                    )
                    Text(a.name, style = MaterialTheme.typography.headlineMedium, color = scheme.onSurface)
                    Text(
                        "${a.meaning}, ${start.plusDays(a.days.first - 1L).format(rowDate)} to ${start.plusDays(a.days.last - 1L).format(rowDate)}",
                        style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                    )
                }
                Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (open) "Show less" else "Show what to do")
            }
        }
        AnimatedVisibility(open) {
            Column {
                Spacer(Modifier.height(14.dp))
                Text(a.why, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
                SourceLine(a.whySource, Grade.SAHIH)
                Spacer(Modifier.height(18.dp))
                Text("What to do", style = MaterialTheme.typography.titleLarge)
                a.deeds.forEach {
                    Spacer(Modifier.height(10.dp))
                    Text(it.text, style = MaterialTheme.typography.bodyLarge)
                    Text(it.source, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                if (a.number == 3) {
                    Spacer(Modifier.height(18.dp))
                    Text("The odd nights", style = MaterialTheme.typography.titleLarge)
                    a.days.filter(Ashras::oddNight).forEach { n ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                            Text("$n${nth(n)} night", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Text("after maghrib, ${start.plusDays(n - 2L).format(nightDate)}", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text("What to say", style = MaterialTheme.typography.titleLarge)
                a.duas.forEach { Spacer(Modifier.height(12.dp)); DuaBody(Duas.of(it), speaker) }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.HeaderCell(text: String, weight: Float, inner: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.weight(weight).then(inner),
    )
}
