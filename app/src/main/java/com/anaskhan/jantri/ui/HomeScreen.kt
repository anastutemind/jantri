package com.anaskhan.jantri.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.core.AsrJuristic
import com.anaskhan.jantri.core.Crescent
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
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val dayName = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)
private val shortName = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)

@Composable
fun HomeScreen(
    settings: Settings,
    onOpenSettings: () -> Unit,
    onOpenTable: () -> Unit,
    onOpenMoon: () -> Unit = {},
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
        Hero(settings, today, now, hijri, day, sehri, iftar, times.sunrise, label, next)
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
        LightCard(settings, today)
        Spacer(Modifier.height(16.dp))
    }
}

private fun Double.short(): String = if (this % 1.0 == 0.0) toInt().toString() else toString()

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

/** Sky colours for how high the sun is, so the card feels like the hour outside. */
private fun skyFor(minute: Int, sunrise: Int, sunset: Int): List<Color> = when {
    minute < sunrise - 80 || minute > sunset + 80 -> listOf(Color(0xFF060B18), Color(0xFF0E1A30), Color(0xFF17294A))
    minute < sunrise + 25 -> listOf(Color(0xFF142347), Color(0xFF44507A), Color(0xFFA8735F))
    minute < sunset - 45 -> listOf(Color(0xFF0F4C6B), Color(0xFF1F6D85), Color(0xFF35838C))
    else -> listOf(Color(0xFF16244A), Color(0xFF584A73), Color(0xFFB06A4C))
}

@Composable
private fun Hero(
    s: Settings, today: LocalDate, now: ZonedDateTime, hijri: String, day: Int?,
    sehri: Int, iftar: Int, sunrise: Int, label: String, next: ZonedDateTime,
) {
    val context = LocalContext.current
    val minute = now.hour * 60 + now.minute
    val disc by produceState<Bitmap?>(null, today, s.lat < 0) {
        value = withContext(Dispatchers.Default) {
            val phase = Crescent.phaseDegrees(today.atTime(20, 0).atZone(s.zone).toInstant())
            val waxing = phase < 180
            val south = s.lat < 0
            MoonRender.disc(
                MoonRender.moonTexture(context.resources), 260, if (waxing) phase else 360 - phase,
                if (south) 180.0 else 0.0, if (waxing != south) 90.0 else 270.0,
            )
        }
    }
    val left = ChronoUnit.SECONDS.between(now, next).coerceAtLeast(0)
    val countdown = String.format(Locale.ENGLISH, "%d:%02d:%02d", left / 3600, left % 3600 / 60, left % 60)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(skyFor(minute, sunrise, iftar)))
            .padding(22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(hijri, style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(today.format(dayName), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
                Text(s.placeName, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
            }
            Box(Modifier.size(64.dp)) {
                disc?.let { b -> Image(remember(b) { b.asImageBitmap() }, "Tonight's moon", Modifier.size(64.dp)) }
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.85f))
        Text(
            countdown, fontSize = 52.sp, lineHeight = 58.sp, fontWeight = FontWeight.Light, color = Color.White,
            style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
        )
        if (day != null) Text("Ramadan, day $day", style = MaterialTheme.typography.titleMedium, color = JantriGoldLight)
        Spacer(Modifier.height(10.dp))
        FastArc(minute, sehri, iftar)
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Sehri ends", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
                Text(PrayerComputer.fmt(sehri, s.use24Hour), fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Iftar", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
                Text(PrayerComputer.fmt(iftar, s.use24Hour), fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
        }
    }
}

/** The fast as the sun's path from one end to the other. */
@Composable
private fun FastArc(minute: Int, from: Int, to: Int) {
    val f = ((minute - from).toFloat() / (to - from).coerceAtLeast(1)).coerceIn(0f, 1f)
    Canvas(Modifier.fillMaxWidth().height(64.dp).padding(vertical = 6.dp)) {
        val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
        val inset = 8.dp.toPx()
        val box = Size(size.width - 2 * inset, (size.height - inset) * 2)
        val at = Offset(inset, inset)
        drawArc(Color.White.copy(alpha = 0.25f), 180f, 180f, false, at, box, style = stroke)
        if (f > 0f) drawArc(JantriGoldLight, 180f, 180f * f, false, at, box, style = stroke)
        if (f > 0f && f < 1f) {
            val a = Math.toRadians(180.0 + 180.0 * f)
            val c = Offset(
                (at.x + box.width / 2 * (1 + kotlin.math.cos(a))).toFloat(),
                (at.y + box.height / 2 * (1 + kotlin.math.sin(a))).toFloat(),
            )
            drawCircle(JantriGoldLight.copy(alpha = 0.3f), 9.dp.toPx(), c)
            drawCircle(Color(0xFFFFF1C4), 5.dp.toPx(), c)
        }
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
