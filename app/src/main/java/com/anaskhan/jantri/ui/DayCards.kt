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
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import com.anaskhan.jantri.core.SkyDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    val bad = LocalScene.current.makruh
    fun fmt(m: Int) = PrayerComputer.fmt(m, s.use24Hour)
    SectionCard(title = "Makruh times") {
        Text("When to hold back from prayer", style = type.bodyMedium, color = scheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                on != null -> "${on.name} now. Wait until ${fmt(on.to)}."
                next != null -> "Next: ${next.name} at ${fmt(next.from)}"
                else -> "None left today"
            },
            style = type.titleMedium, color = if (on != null) bad else scheme.primary,
        )
        val grid = scheme.outlineVariant; val soft = scheme.onSurfaceVariant; val card = scheme.surface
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
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(if (now) bad.copy(alpha = 0.14f) else Color.Transparent)
                        .then(if (now) Modifier.border(1.5.dp, bad, RoundedCornerShape(8.dp)) else Modifier).padding(vertical = 10.dp, horizontal = 4.dp),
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
                    Text(z.name, style = type.labelLarge)
                    ArabicWord(z.arabic)
                    Text(z.title, style = type.bodySmall, color = scheme.onSurfaceVariant)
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
                    "Masjid sheets call the midday wait zawal. Strictly, the sun standing overhead is istiwa, and zawal is the moment it starts to come down, when Dhuhr begins.",
                    style = type.bodyMedium, color = scheme.onSurfaceVariant,
                )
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

/** The view outside through the day: a picture of the real light, a strip of the 24 hours to drag along, and the hours themselves. */
@Composable
internal fun LightCard(s: Settings, t: DayTimes, minute: Int) {
    val scheme = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    fun fmt(m: Int) = PrayerComputer.fmt(m, s.use24Hour)
    fun at(angle: Double, morning: Boolean) = PrayerComputer.sunAt(t.date, angle, morning, s)?.let { ((it % 1440) + 1440) % 1440 }
    // Each entry: when it starts, and what the light is from then on.
    val dawn = remember(s, t) { listOf(at(18.0, true) to astro, at(12.0, true) to nautical, at(6.0, true) to civil, at(0.833, true) to daylight) }
    val dusk = remember(s, t) { listOf(at(0.833, false) to civil, at(6.0, false) to nautical, at(12.0, false) to astro, at(18.0, false) to night) }
    val turns = remember(dawn, dusk) { (dawn + dusk).mapNotNull { (m, g) -> m?.let { it to g } }.sortedBy { it.first } }
    val gold = remember(s, t) { listOf(at(4.0, true) to at(-6.0, true), at(-6.0, false) to at(4.0, false)) }
    val tahajjud = remember(s, t) { PrayerComputer.tahajjud(t.date, s) }

    val sky by produceState<SkyDay?>(null, t.date, s.lat, s.lng, s.zoneId) { value = withContext(Dispatchers.Default) { SkyDay.of(t.date, s.zone, s.lat, s.lng) } }
    // The hour being looked at: the present until the picture or the strip is dragged, or the day is played.
    var picked by remember { mutableStateOf<Float?>(null) }
    var moving by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf<Job?>(null) }
    val live by rememberUpdatedState(minute)
    val shown = picked?.toInt()?.coerceIn(0, 1439) ?: minute
    fun stop() { playing?.cancel(); playing = null; moving = false }
    fun look(m: Int?) { stop(); picked = m?.toFloat() }
    fun play() {
        stop(); moving = true
        playing = scope.launch {
            val from = picked ?: live.toFloat()
            try { animate(0f, 1440f, animationSpec = tween(16_000, easing = LinearEasing)) { v, _ -> picked = (from + v) % 1440 }; picked = null } finally { moving = false; playing = null }
        }
    }
    val photo by produceState<ImageBitmap?>(null, sky) {
        val d = sky?.takeIf { it.date == t.date } ?: return@produceState
        val moon = withContext(Dispatchers.IO) { MoonRender.moonTexture(context.resources) }
        snapshotFlow { (picked ?: live.toFloat()) to moving }.conflate().collect { (m, quick) ->
            value = withContext(Dispatchers.Default) { SkyRender.moment(d, m.toDouble(), if (quick) 210 else 540, s.lat, s.lng, moon) }.asImageBitmap()
        }
    }
    val now = turns.lastOrNull { it.first <= shown } ?: turns.lastOrNull()
    val next = turns.firstOrNull { it.first > shown } ?: turns.firstOrNull()
    val morning = shown < t.dhuhr
    fun named(g: Stage, am: Boolean) = if (g === night || g === daylight) g.name else "${g.name} ${if (am) "dawn" else "dusk"}"

    SectionCard(title = "Night, dawn and dusk") {
        var wide by remember { mutableStateOf(1) }
        val drag = Modifier.onSizeChanged { wide = it.width.coerceAtLeast(1) }.pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = { stop(); moving = true; if (picked == null) picked = live.toFloat() },
                onDragEnd = { moving = false }, onDragCancel = { moving = false },
            ) { change, dx -> change.consume(); picked = ((picked ?: live.toFloat()) + dx / wide * 1440f).coerceIn(0f, 1439f) }
        }
        Box(Modifier.fillMaxWidth().padding(top = 4.dp).aspectRatio(SkyRender.SHAPE).clip(RoundedCornerShape(12.dp)).background(Color(0xFF0B1326)).then(drag)) {
            photo?.let { Image(it, "The view outside at ${fmt(shown)}", Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.Medium) }
            Box(Modifier.fillMaxWidth().height(96.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.46f), Color.Transparent))))
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(fmt(shown), style = type.headlineMedium, color = Color.White)
                    Text(named(now?.second ?: night, morning), style = type.titleMedium, color = Color.White)
                }
                if (next != null) Text("${next.second.name}\nfrom ${fmt(next.first)}", style = type.bodyMedium, color = Color.White, textAlign = TextAlign.End)
            }
        }
        LightStrip(sky, shown, gold, Modifier.padding(top = 12.dp).then(drag).pointerInput(Unit) { detectTapGestures { p -> look((p.x / size.width * 1440).toInt().coerceIn(0, 1439)) } })
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { if (playing != null) stop() else play() }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text(if (playing != null) "Pause" else "Play the day") }
            Spacer(Modifier.weight(1f))
            if (picked != null) TextButton(onClick = { look(null) }) { Text("Back to now") }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Lights("Dawn", dawn.map { (m, g) -> Triple(if (g === daylight) "Sunrise" else g.name, g.colour, m) }, ::fmt, ::look, Modifier.weight(1f))
            Lights("Dusk", dusk.map { (m, g) -> Triple(if (g === civil) "Sunset" else if (g === nautical) "Civil ends" else if (g === astro) "Nautical ends" else "Full night", g.colour, m) }, ::fmt, ::look, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Fact("Golden hours", golden, gold.joinToString("\n") { (a, b) -> if (a != null && b != null) "${fmt(a)} to ${fmt(b)}" else "None today" }, Modifier.weight(1f))
            Fact("Tahajjud, last third", night.colour, "${fmt(tahajjud)}\nuntil Fajr, ${fmt(t.fajr)}", Modifier.weight(1f))
        }
    }
}

private val stripLight = listOf(
    -20f to Color(0xFF0A1230), -14f to Color(0xFF18265A), -8f to Color(0xFF45508F), -4f to Color(0xFFB0708A),
    -0.8f to Color(0xFFF08A55), 4f to Color(0xFFF7C478), 12f to Color(0xFF9CCBEA), 40f to Color(0xFF5BA6E2),
)

/** The colour of the sky when the sun stands [altitude] degrees up. */
internal fun skyLight(altitude: Double): Color {
    val a = altitude.toFloat().coerceIn(stripLight.first().first, stripLight.last().first)
    val k = stripLight.indexOfLast { it.first <= a }.coerceAtMost(stripLight.size - 2)
    return lerp(stripLight[k].second, stripLight[k + 1].second, (a - stripLight[k].first) / (stripLight[k + 1].first - stripLight[k].first))
}

/** Midnight to midnight in the colours of the sky, with the hour being looked at marked on it. */
@Composable
private fun LightStrip(sky: SkyDay?, minute: Int, gold: List<Pair<Int?, Int?>>, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val colours = remember(sky) {
        if (sky == null) null else List(97) { i -> skyLight(sky.sunAt(i * 15.0).altitude) }
    }
    Canvas(modifier.fillMaxWidth().height(44.dp).semantics { contentDescription = "The 24 hours. Drag to change the hour" }) {
        val top = 8.dp.toPx(); val tall = 22.dp.toPx(); val round = CornerRadius(tall / 2)
        if (colours != null) drawRoundRect(Brush.horizontalGradient(colours), Offset(0f, top), Size(size.width, tall), round)
        else drawRoundRect(scheme.surfaceVariant, Offset(0f, top), Size(size.width, tall), round)
        for ((a, b) in gold) if (a != null && b != null) drawLine(golden, Offset(a / 1440f * size.width, top + tall + 7.dp.toPx()), Offset(b / 1440f * size.width, top + tall + 7.dp.toPx()), 3.5.dp.toPx(), StrokeCap.Round)
        val x = (minute / 1440f * size.width).coerceIn(tall / 2, size.width - tall / 2); val c = Offset(x, top + tall / 2)
        drawCircle(Color.Black.copy(alpha = 0.25f), 16.dp.toPx(), c); drawCircle(Color.White, 14.5.dp.toPx(), c)
        drawCircle(colours?.get((minute / 15).coerceAtMost(96)) ?: scheme.primary, 10.dp.toPx(), c)
    }
}

@Composable
private fun Lights(title: String, rows: List<Triple<String, Color, Int?>>, fmt: (Int) -> String, look: (Int) -> Unit, modifier: Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        rows.forEach { (name, colour, m) ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(enabled = m != null) { m?.let(look) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(colour))
                Spacer(Modifier.width(10.dp))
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
    Column(modifier.padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(colour)); Spacer(Modifier.width(6.dp))
            Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
    }
}
