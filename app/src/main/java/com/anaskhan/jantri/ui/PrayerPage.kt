package com.anaskhan.jantri.ui

import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.AvoidTimes
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

internal fun Flower.picture() = when (this) {
    Flower.JASMINE -> R.drawable.flower_jasmine; Flower.LOTUS -> R.drawable.flower_lotus; Flower.SUNFLOWER -> R.drawable.flower_sunflower
    Flower.HIBISCUS -> R.drawable.flower_hibiscus; Flower.ROSE -> R.drawable.flower_rose
}

/** A flower cut out of its picture, turning a very little as if in moving air. */
@Composable
internal fun Bloom(flower: Flower, modifier: Modifier, moving: Boolean = true) {
    val turn = if (moving) rememberInfiniteTransition(label = "air").animateFloat(-1.6f, 1.6f, infiniteRepeatable(tween(4600), RepeatMode.Reverse), label = "turn") else remember { mutableStateOf(0f) }
    Picture(flower.picture(), modifier.graphicsLayer { rotationZ = turn.value; val g = 1f + turn.value * 0.004f; scaleX = g; scaleY = g }, androidx.compose.ui.layout.ContentScale.Fit, Alignment.Center)
}

/** One time on its own: its alert, the minutes that make it agree with the mosque, and the makruh stretch beside it. */
@Composable
internal fun PrayerPage(mark: Mark, date: LocalDate, s: Settings, now: LocalDateTime, onMark: (Mark) -> Unit, onBack: () -> Unit, onChange: (Settings) -> Unit, onAlerts: () -> Unit, top: Dp = 0.dp, moving: Boolean = true) {
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val sky = skin.sky && skin.design != Design.TASBIH; val beads = skin.design == Design.TASBIH
    val all = remember(date, s) { Moments.of(date, s) }
    val here = all.first { it.mark == mark }
    Box(Modifier.fillMaxSize()) {
        if (skin.design == Design.ZAMEEN) EarthAt(mark, date, s, moving = moving) else if (sky) SkyBehind(mark) else Backdrop(0)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = top + 4.dp, bottom = page().bar + 12.dp).padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                GlassButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = onBack)
                Row {
                    val i = Mark.entries.indexOf(mark); val n = Mark.entries.size
                    GlassButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, Mark.entries[(i + n - 1) % n].label) { onMark(Mark.entries[(i + n - 1) % n]) }
                    GlassButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, Mark.entries[(i + 1) % n].label) { onMark(Mark.entries[(i + 1) % n]) }
                }
            }
            Box(Modifier.fillMaxWidth().height(if (sky) 292.dp else 282.dp)) {
                if (skin.design == Design.ZAMEEN) Unit
                else if (beads) OneStone(mark, 138.dp, Modifier.align(Alignment.TopEnd).offset(x = (-3).dp, y = (-6).dp).size(width = 186.dp, height = 246.dp), moving, tail = false)
                else if (sky) Orb(mark, Modifier.matchParentSize(), moving)
                else Bloom(mark.flower, Modifier.align(Alignment.TopEnd).offset(x = 30.dp, y = (-22).dp).size(248.dp), moving)
                Column(Modifier.padding(start = 6.dp, top = 14.dp)) {
                    Text(mark.label, Modifier.semantics { heading() }, style = type.headlineLarge.lifted(), color = skin.ink)
                    val time = PrayerComputer.fmt(here.minute, s.use24Hour); val tail = time.substringAfter(' ', "")
                    Figures(time.substringBefore(' '), figures(if (sky) 88f else 74f), Modifier.offset(x = (-3).dp))
                    Note(Moments.rule(mark, s).let { r -> if (tail.isEmpty()) r else "$tail, ${if (r.startsWith("Fajr")) r else r.replaceFirstChar(Char::lowercase)}" }, if (sky) Modifier else Modifier.padding(end = 168.dp), strong = true)
                }
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp)) { Along(here, all, date, s, now) }
            }

            Moments.rings(mark, s)?.let { on ->
                Panel {
                    val inFast = mark.meal && !s.notifyOutsideRamadan
                    ToggleRow(
                        if (mark.meal) "Alert me when ${if (mark == Mark.SEHRI) "sehri ends" else "it is iftar"}" else "Alert me at ${mark.label}",
                        (if (!s.ringAsAlarm) "One chime" else if (s.alarmSound.isEmpty() && mark != Mark.SEHRI && mark != Mark.TAHAJJUD) "Rings with the azaan" else "Rings like an alarm") + if (inFast) ", in Ramadan" else ", every day",
                        on,
                    ) { onChange(Moments.ring(mark, it, s)) }
                    if (mark.meal) TextButton(onClick = onAlerts, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("Early warnings and sounds") }
                }
            }
            if (mark != Mark.TAHAJJUD) Panel { Match(mark, here.minute, s, onChange) }
            val z = remember(date, s) { AvoidTimes.of(PrayerComputer.compute(date, s), s) }
            when (mark) { Mark.SUNRISE -> z[0]; Mark.DHUHR -> z[1]; Mark.ASR, Mark.MAGHRIB -> z[2]; else -> null }?.let {
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).makruh(RoundedCornerShape(26.dp)).padding(horizontal = 18.dp, vertical = 15.dp)) {
                    Text("Makruh ${PrayerComputer.fmt(it.from, s.use24Hour)} to ${PrayerComputer.fmt(it.to, s.use24Hour)}", style = type.titleMedium, color = Color.White)
                    Text(
                        when (mark) {
                            Mark.SUNRISE -> "Wait until the sun is fully up."
                            Mark.DHUHR -> "The sun is overhead. Dhuhr begins when it has passed."
                            Mark.ASR -> "Pray Asr before the sun turns pale."
                            else -> "Hold back other prayers until the sun has set. If you have not prayed Asr yet, still pray it."
                        }, style = type.bodyMedium, color = Color(0xFFFFEBDD),
                    )
                }
            }
        }
    }
}

/** How far this time has run, between it and the one that ends it. */
@Composable
private fun Along(here: Moment, all: List<Moment>, date: LocalDate, s: Settings, now: LocalDateTime) {
    val skin = LocalSkin.current
    val m = java.time.Duration.between(date.atStartOfDay(), now).toMinutes().toInt()
    val until = when (here.mark) {
        Mark.TAHAJJUD, Mark.SEHRI -> all.first { it.mark == Mark.FAJR }; Mark.FAJR -> all.first { it.mark == Mark.SUNRISE }; Mark.SUNRISE -> all.first { it.mark == Mark.DHUHR }
        Mark.DHUHR -> all.first { it.mark == Mark.ASR }; Mark.ASR -> all.first { it.mark == Mark.MAGHRIB }; Mark.MAGHRIB, Mark.IFTAR -> all.first { it.mark == Mark.ISHA }; Mark.ISHA -> null
    }
    val name = if (here.mark == Mark.SEHRI) "Sehri" else here.mark.label
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Note(
            if (m < here.minute) "In ${Moments.minutes(here.minute - m)}" else if (until != null && here.mark != Mark.SEHRI && m >= until.minute) "$name ended at ${PrayerComputer.fmt(until.minute, s.use24Hour)}" else if (here.mark == Mark.SEHRI) "Ended ${Moments.minutes(m - here.minute)} ago" else "$name began ${Moments.minutes(m - here.minute)} ago",
            Modifier.weight(1f), strong = true,
        )
        if (until != null) Note("${until.mark.label} ${PrayerComputer.fmt(until.minute, s.use24Hour)}", strong = true)
    }
    if (until != null) {
        val part = ((m - here.minute).toFloat() / (until.minute - here.minute).coerceAtLeast(1)).coerceIn(0f, 1f)
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.28f))) { Box(Modifier.fillMaxWidth(part).fillMaxHeight().background(skin.on, CircleShape)) }
    }
}

/** A ruler of minutes. The time it gives is written under it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Match(mark: Mark, minute: Int, s: Settings, onChange: (Settings) -> Unit) {
    val scheme = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val skin = LocalSkin.current
    val now = when (mark) {
        Mark.SEHRI -> -s.sehriSafetyMin; Mark.IFTAR -> s.iftarSafetyMin; Mark.FAJR -> s.adjFajr; Mark.SUNRISE -> s.adjSunrise
        Mark.DHUHR -> s.adjDhuhr; Mark.ASR -> s.adjAsr; Mark.MAGHRIB -> s.adjMaghrib; else -> s.adjIsha
    }
    val reach = when (mark) { Mark.SEHRI -> -30..15; Mark.IFTAR -> -15..30; else -> max(15, abs(now)).let { -it..it } }
    var held by remember(mark, now) { mutableFloatStateOf(now.toFloat()) }
    val to = held.roundToInt()
    fun set(n: Int) = onChange(when (mark) {
        Mark.SEHRI -> s.copy(sehriSafetyMin = -n); Mark.IFTAR -> s.copy(iftarSafetyMin = n); Mark.FAJR -> s.copy(adjFajr = n); Mark.SUNRISE -> s.copy(adjSunrise = n)
        Mark.DHUHR -> s.copy(adjDhuhr = n); Mark.ASR -> s.copy(adjAsr = n); Mark.MAGHRIB -> s.copy(adjMaghrib = n); else -> s.copy(adjIsha = n)
    })
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Match my mosque", Modifier.weight(1f), style = type.titleMedium)
        Text(if (to == 0) "0 min" else "${if (to > 0) "+" else ""}$to min", style = type.titleMedium, color = scheme.primary)
    }
    val garden = skin.design == Design.BAGH; val ink = scheme.onSurface
    Slider(
        held, { held = it }, Modifier.fillMaxWidth().semantics { contentDescription = "Minutes for ${mark.label}" }, onValueChangeFinished = { if (to != now) set(to) },
        valueRange = reach.first.toFloat()..reach.last.toFloat(), steps = reach.last - reach.first - 1,
        thumb = {
            if (skin.design == Design.TASBIH) Picture(stones[mark.ordinal], Modifier.size(46.dp).graphicsLayer { rotationZ = 90f }, androidx.compose.ui.layout.ContentScale.Fit, Alignment.Center)
            else if (garden) Picture(mark.flower.picture(), Modifier.size(46.dp), androidx.compose.ui.layout.ContentScale.Fit, Alignment.Center)
            else Box(Modifier.size(28.dp).background(scheme.primary, CircleShape).border(3.dp, scheme.surface, CircleShape))
        },
        track = {
            Canvas(Modifier.fillMaxWidth().height(30.dp)) {
                val n = reach.last - reach.first; val gap = size.width / n; val every = if (n > 60) 5 else 1
                for (i in 0..n step every) {
                    val at = reach.first + i; val tall = if (at % 5 == 0) 0.88f else 0.52f
                    drawLine(ink.copy(alpha = if (at % 5 == 0) 0.85f else 0.42f), Offset(i * gap, size.height * (1 - tall) / 2), Offset(i * gap, size.height * (1 + tall) / 2), (if (at % 5 == 0) 2f else 1.2f).dp.toPx(), StrokeCap.Round)
                }
            }
        },
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("${-reach.first} earlier", style = type.bodySmall, color = scheme.onSurfaceVariant)
        val then = minute + to - now
        Text(if (to == now) "Now ${PrayerComputer.fmt(minute, s.use24Hour)}" else "${PrayerComputer.fmt(minute, s.use24Hour)} becomes ${PrayerComputer.fmt(then, s.use24Hour)}", style = type.labelMedium)
        Text("${reach.last} later", style = type.bodySmall, color = scheme.onSurfaceVariant)
    }
    if (mark == Mark.FAJR) Text("Sehri moves with Fajr.", Modifier.padding(top = 6.dp), style = type.bodySmall, color = scheme.onSurfaceVariant)
    if (mark == Mark.MAGHRIB) Text("Iftar moves with Maghrib.", Modifier.padding(top = 6.dp), style = type.bodySmall, color = scheme.onSurfaceVariant)
}

/** The sky at a time: day, dusk or night. */
@Composable
internal fun SkyBehind(mark: Mark) = Box(Modifier.fillMaxSize().background(Color(0xFF04081C))) {
    Picture(
        when (mark) { Mark.SUNRISE, Mark.DHUHR, Mark.ASR -> R.drawable.aasman_noon; Mark.TAHAJJUD, Mark.ISHA -> R.drawable.aasman_night; else -> R.drawable.aasman_page },
        Modifier.fillMaxSize(), androidx.compose.ui.layout.ContentScale.FillBounds,
    )
}

/** The sun as high as it stands at a prayer, or a few stars that come and go. */
@Composable
private fun Orb(mark: Mark, modifier: Modifier, moving: Boolean) {
    val breath = if (moving) rememberInfiniteTransition(label = "orb").animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Reverse), label = "breath") else remember { mutableStateOf(0.5f) }
    val spots = remember { java.util.Random(11).let { r -> List(16) { Triple(r.nextFloat(), r.nextFloat(), r.nextFloat()) } } }
    val day = when (mark) { Mark.SUNRISE -> 0.70f; Mark.DHUHR -> 0.20f; Mark.ASR -> 0.52f; else -> null }
    Canvas(modifier) {
        val b = breath.value
        if (day == null) { spots.forEach { (x, y, p) -> drawCircle(Color.White.copy(alpha = 0.15f + 0.65f * abs(b - p)), (0.7f + p).dp.toPx(), Offset(x * size.width, y * size.height)) }; return@Canvas }
        val c = Offset(size.width * 0.80f, size.height * day); val far = 190.dp.toPx() * (0.97f + 0.05f * b); val r = 20.dp.toPx()
        drawCircle(Brush.radialGradient(0f to Color(0xF2FFF0C8), 0.12f to Color(0x99FFE2A0), 0.30f to Color(0x4DFFD58A), 0.6f to Color(0x1AFFCB80), 1f to Color.Transparent, center = c, radius = far), far, c, blendMode = androidx.compose.ui.graphics.BlendMode.Screen)
        drawCircle(Brush.radialGradient(0f to Color.White, 0.5f to Color.White, 0.75f to Color(0xFFFFF3CF), 1f to Color(0x00FFF3CF), center = c, radius = r * 1.3f), r * 1.3f, c)
    }
}
