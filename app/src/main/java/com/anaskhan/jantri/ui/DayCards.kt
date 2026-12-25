package com.anaskhan.jantri.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.core.AvoidTimes
import com.anaskhan.jantri.core.DayTimes
import com.anaskhan.jantri.core.Grade
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val SUN = Color(0xFFF2A81D)

/** The day as one curve of the sun, with the three times prayer is held back marked on it. */
@Composable
internal fun AvoidCard(s: Settings, t: DayTimes, minute: Int) {
    val times = remember(t, s) { AvoidTimes.of(t, s) }
    val scheme = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    val on = times.firstOrNull { it.holds(minute) }
    val next = times.firstOrNull { it.from > minute }
    var open by rememberSaveable { mutableStateOf(false) }
    fun fmt(m: Int) = PrayerComputer.fmt(m, s.use24Hour)
    SectionCard(title = "Times to avoid prayer") {
        Text(
            when {
                on != null -> "${on.title}, now. Wait until ${fmt(on.to)}."
                next != null -> "Next: ${next.title.lowercase()} at ${fmt(next.from)}"
                else -> "None left today"
            },
            style = type.titleMedium, color = if (on != null) scheme.error else scheme.primary,
        )
        val grid = scheme.outlineVariant; val soft = scheme.onSurfaceVariant; val bad = scheme.error; val card = scheme.surface
        val measurer = rememberTextMeasurer()
        Canvas(Modifier.fillMaxWidth().height(138.dp).padding(top = 10.dp).semantics { contentDescription = "The sun's path with three times marked" }) {
            val rise = times.first().from.toFloat(); val set = times.last().to.toFloat()
            val a = rise - 40; val b = set + 40
            val line = size.height * 0.80f; val tall = line - 16.dp.toPx()
            fun x(m: Float) = (m - a) / (b - a) * size.width
            fun y(m: Float) = line - tall * sin((m - rise) / (set - rise) * PI).toFloat().coerceAtLeast(-0.2f)
            fun curve(from: Float, to: Float) = Path().apply {
                var m = from; moveTo(x(m), y(m)); while (m < to) { m = min(m + 6, to); lineTo(x(m), y(m)) }
            }
            clipRect(bottom = line) {
                val fill = curve(rise, set).apply { lineTo(x(set), line); lineTo(x(rise), line); close() }
                drawPath(fill, Brush.verticalGradient(listOf(SUN.copy(alpha = 0.30f), SUN.copy(alpha = 0.03f)), 0f, line))
            }
            for (z in times) {
                val mid = (z.from + z.to) / 2f; val half = max(x(z.to.toFloat()) - x(z.from.toFloat()), 12.dp.toPx()) / 2
                drawRoundRect(bad.copy(alpha = 0.16f), Offset(x(mid) - half, 2.dp.toPx()), Size(half * 2, line - 2.dp.toPx()), CornerRadius(6.dp.toPx()))
            }
            drawLine(grid, Offset(0f, line), Offset(size.width, line), 1.5.dp.toPx())
            drawPath(curve(rise, set), SUN, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            for (z in times) drawPath(curve(z.from.toFloat(), max(z.to.toFloat(), z.from + 14f)), bad, style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
            for ((m, end) in listOf(rise to false, (t.dhuhr.toFloat()) to false, set to true)) {
                val w = measurer.measure(fmt(m.toInt()), type.labelSmall.copy(color = soft))
                drawText(w, topLeft = Offset((x(m) - w.size.width / 2f).coerceIn(0f, size.width - w.size.width), line + 7.dp.toPx()))
            }
            if (minute > a && minute < b) {
                val p = Offset(x(minute.toFloat()), y(minute.toFloat()))
                drawCircle(SUN.copy(alpha = 0.25f), 14.dp.toPx(), p); drawCircle(card, 9.dp.toPx(), p); drawCircle(if (on != null) bad else SUN, 7.dp.toPx(), p)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            times.forEachIndexed { i, z ->
                val now = z === on
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(if (now) bad.copy(alpha = 0.14f) else scheme.surfaceVariant)
                        .then(if (now) Modifier.border(1.5.dp, bad, RoundedCornerShape(14.dp)) else Modifier).padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.size(30.dp, 22.dp)) {
                        // The sun half up, at the top of its path, and half gone.
                        val base = size.height * 0.78f; val c = Offset(size.width / 2, if (i == 1) size.height * 0.42f else base)
                        clipRect(bottom = if (i == 1) size.height else base) {
                            drawCircle(SUN, 6.dp.toPx(), c)
                            for (k in 0 until 12) {
                                val q = k * PI / 6; val d = Offset(cos(q).toFloat(), sin(q).toFloat())
                                drawLine(SUN, c + d * 8.dp.toPx(), c + d * 10.5.dp.toPx(), 1.6.dp.toPx(), StrokeCap.Round)
                            }
                        }
                        if (i != 1) drawLine(soft, Offset(0f, base), Offset(size.width, base), 1.6.dp.toPx(), StrokeCap.Round)
                    }
                    Text(z.title, style = type.labelLarge)
                    Text("${fmt(z.from)}\nto ${fmt(z.to)}", style = type.bodyMedium, textAlign = TextAlign.Center, color = if (now) bad else scheme.onSurfaceVariant)
                }
            }
        }
        TextButton(onClick = { open = !open }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text(if (open) "Hide details" else "Details and sources") }
        AnimatedVisibility(open) {
            Column {
                SourceLine("Sahih Muslim 831", Grade.SAHIH)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Voluntary prayer is also held back after you pray Fajr until sunrise, and after you pray Asr until sunset. If you have not prayed Asr yet, still pray it before the sun sets.",
                    style = type.bodyMedium, color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                SourceLine("Sahih al-Bukhari 581, 579", Grade.SAHIH)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Mosque sheets allow 10 to 20 minutes at sunrise and sunset. Change yours in Settings. Schools differ on some details, so follow your own.",
                    style = type.bodyMedium, color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

private class Stage(val name: String, val colour: Color)

private val night = Stage("Night", Color(0xFF33468C))
private val astro = Stage("Astronomical", Color(0xFF5769B8))
private val nautical = Stage("Nautical", Color(0xFF8E95DB))
private val civil = Stage("Civil", Color(0xFFE88F6A))
private val daylight = Stage("Daylight", Color(0xFFFFD36B))
private val golden = Color(0xFFE8960C)

/** The whole day as a clock face, midnight at the foot and noon at the top, coloured by the light outside. */
@Composable
internal fun LightCard(s: Settings, t: DayTimes, minute: Int) {
    val scheme = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    fun fmt(m: Int) = PrayerComputer.fmt(m, s.use24Hour)
    fun at(angle: Double, morning: Boolean) = PrayerComputer.sunAt(t.date, angle, morning, s)?.let { ((it % 1440) + 1440) % 1440 }
    // Each entry: when it starts, and what the light is from then on.
    val dawn = remember(s, t) { listOf(at(18.0, true) to astro, at(12.0, true) to nautical, at(6.0, true) to civil, at(0.833, true) to daylight) }
    val dusk = remember(s, t) { listOf(at(0.833, false) to civil, at(6.0, false) to nautical, at(12.0, false) to astro, at(18.0, false) to night) }
    val turns = remember(dawn, dusk) { (dawn + dusk).mapNotNull { (m, g) -> m?.let { it to g } }.sortedBy { it.first } }
    val gold = remember(s, t) { listOf(at(4.0, true) to at(-6.0, true), at(-6.0, false) to at(4.0, false)) }
    val tahajjud = remember(s, t) { PrayerComputer.tahajjud(t.date, s) }
    val now = turns.lastOrNull { it.first <= minute } ?: turns.lastOrNull()
    val next = turns.firstOrNull { it.first > minute } ?: turns.firstOrNull()
    val morning = minute < t.dhuhr
    fun named(g: Stage, am: Boolean) = if (g === night || g === daylight) g.name else "${g.name} ${if (am) "dawn" else "dusk"}"

    SectionCard(title = "Night, dawn and dusk") {
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
            val measurer = rememberTextMeasurer(); val soft = scheme.onSurfaceVariant; val ink = scheme.onSurface; val card = scheme.surface
            Canvas(Modifier.fillMaxWidth(0.82f).aspectRatio(1f).semantics { contentDescription = "A clock of the day's light" }) {
                val wide = 26.dp.toPx(); val r = size.minDimension / 2 - 24.dp.toPx(); val c = center
                fun turn(m: Int) = m / 1440f * 360f + 90f
                fun arc(from: Int, to: Int, colour: Color, radius: Float, width: Float) = drawArc(
                    colour, turn(from), ((to - from + 1440) % 1440) / 4f, false, Offset(c.x - radius, c.y - radius), Size(radius * 2, radius * 2), style = Stroke(width),
                )
                if (turns.isEmpty()) drawCircle(night.colour, r, c, style = Stroke(wide))
                turns.forEachIndexed { i, (from, g) -> arc(from, turns[(i + 1) % turns.size].first, g.colour, r, wide) }
                for ((from, to) in gold) if (from != null && to != null) arc(from, to, golden, r - wide / 2 - 5.dp.toPx(), 4.dp.toPx())
                fun point(m: Int, d: Float): Offset { val q = Math.toRadians(turn(m).toDouble()); return Offset(c.x + (cos(q) * d).toFloat(), c.y + (sin(q) * d).toFloat()) }
                for ((m, name) in listOf(0 to "12 AM", 360 to "6 AM", 720 to "12 PM", 1080 to "6 PM")) {
                    val w = measurer.measure(if (s.use24Hour) "%02d".format(m / 60) else name.replace(" ", "\n").takeIf { m % 720 != 0 } ?: name, type.labelSmall.copy(color = soft, textAlign = TextAlign.Center))
                    val p = point(m, r + wide / 2 + (if (m % 720 == 0) 11.dp else 13.dp).toPx())
                    drawText(w, topLeft = Offset(p.x - w.size.width / 2f, p.y - w.size.height / 2f))
                }
                val p = point(minute, r)
                drawLine(ink, point(minute, r - wide / 2 - 11.dp.toPx()), p, 2.5.dp.toPx(), StrokeCap.Round)
                drawCircle(card, 10.dp.toPx(), p); drawCircle(ink, 10.dp.toPx(), p, style = Stroke(2.5.dp.toPx()))
                drawCircle(now?.second?.colour ?: night.colour, 6.dp.toPx(), p)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Now", style = type.labelMedium, color = scheme.onSurfaceVariant)
                Text(named(now?.second ?: night, morning).replace(" ", "\n"), style = type.titleLarge, textAlign = TextAlign.Center)
                if (next != null) Text("until ${fmt(next.first)}", style = type.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Lights("Dawn", dawn.map { (m, g) -> Triple(if (g === daylight) "Sunrise" else g.name, g.colour, m) }, ::fmt, Modifier.weight(1f))
            Lights("Dusk", dusk.map { (m, g) -> Triple(if (g === civil) "Sunset" else if (g === nautical) "Civil ends" else if (g === astro) "Nautical ends" else "Full night", g.colour, m) }, ::fmt, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Fact("Golden hours", golden, gold.joinToString("\n") { (a, b) -> if (a != null && b != null) "${fmt(a)} – ${fmt(b)}" else "None today" }, Modifier.weight(1f))
            Fact("Tahajjud, last third", night.colour, "${fmt(tahajjud)}\nuntil Fajr, ${fmt(t.fajr)}", Modifier.weight(1f))
        }
    }
}

@Composable
private fun Lights(title: String, rows: List<Triple<String, Color, Int?>>, fmt: (Int) -> String, modifier: Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        rows.forEach { (name, colour, m) ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp, 32.dp).clip(CircleShape).background(colour))
                Spacer(Modifier.width(9.dp))
                Column {
                    Text(name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(m?.let(fmt) ?: "None today", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun Fact(title: String, colour: Color, text: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(colour)); Spacer(Modifier.width(6.dp))
            Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
    }
}
