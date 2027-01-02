package com.anaskhan.jantri.ui

import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Ashras
import com.anaskhan.jantri.core.DayTimes
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val longDay = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
private val midDay = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

/** Mercy, forgiveness and freedom from the Fire, in ink that can be read on each design's own ground. */
internal fun tens(skin: Skin): List<Color> = when {
    skin.dark -> listOf(Color(0xFF8BE0BE), Color(0xFFFFD27A), Color(0xFFFFA184))
    skin.design == Design.SAAHUL -> listOf(Color(0xFF3F5230), Color(0xFF6A4300), Color(0xFF9A2A16))
    skin.design == Design.ZEENA -> listOf(Color(0xFF123F37), Color(0xFF4F2C00), Color(0xFF6E1F08))
    else -> listOf(Color(0xFF0F5A45), Color(0xFF7A4E00), Color(0xFF9E3318))
}

/** The month at a glance: how long to wait or which day it is, thirty fasts to tap, and the one that is picked. */
@Composable
internal fun RamadanHero(
    year: Int, start: LocalDate, today: LocalDate, day: Int?, settings: Settings, days: List<Triple<Int, LocalDate, DayTimes>>,
    picked: Int, onPick: (Int) -> Unit, onStart: () -> Unit, onShare: () -> Unit, onAdjust: () -> Unit, top: Dp = 0.dp,
) {
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val page = page()
    val wait = ChronoUnit.DAYS.between(today, start); val round = skin.design == Design.ZAMEEN || skin.design == Design.TASBIH || skin.design == Design.SAAYA
    val (n, date, t) = days[(picked - 1).coerceIn(0, days.lastIndex)]
    // The first view ends where the tabs begin, so nothing is cut in half by them.
    Column(Modifier.heightIn(min = page.height - page.bar + 24.dp).padding(top = top, bottom = 12.dp)) {
        TopLine { Text("Ramadan $year AH", Modifier.weight(1f).padding(start = 6.dp), style = type.headlineSmall.lifted(), color = skin.ink, maxLines = 1) }
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                pushStyle(androidx.compose.ui.text.SpanStyle(color = skin.accent, fontWeight = FontWeight.Bold))
                append(if (day != null) "Day $day" else if (wait == 1L) "1 day to go" else if (wait > 0) "$wait days to go" else "Complete"); pop()
                append(if (day == 30) ", the last day" else if (day == 29) ", 1 day left" else if (day != null) ", ${30 - day} days left" else if (wait > 0) ", from ${start.format(midDay)} if the moon is seen" else "")
            }, Modifier.padding(start = 6.dp, end = 6.dp), style = type.bodyMedium.lifted(), color = skin.ink,
        )
        when (skin.design) {
            Design.TASBIH, Design.ZAMEEN -> MonthRing(day, picked, onPick) { Middle(n, date, t, settings) }
            Design.ZEENA -> Flights(day, picked, onPick); Design.SAAYA -> MonthDial(day, picked, onPick); Design.SAAHUL -> Rails(day, picked, onPick)
        }
        if (round) Tens(picked)
        Spacer(Modifier.height(4.dp))
        DayCard(n, date, t, settings, onAdjust, brief = round && skin.design != Design.SAAYA)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Triple(Icons.Outlined.Edit, "Start date", onStart), Triple(Icons.Outlined.Share, "Share", onShare), Triple(Icons.Outlined.Print, "Print", LocalPrint.current)).forEach { (icon, name, act) ->
                Row(
                    Modifier.weight(if (name == "Start date") 1.35f else 1f).heightIn(min = 46.dp).clip(RoundedCornerShape(23.dp)).background(skin.glass).border(1.dp, skin.rim, RoundedCornerShape(23.dp)).clickable(role = Role.Button, onClick = act).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                ) { androidx.compose.material3.Icon(icon, null, Modifier.size(18.dp), tint = skin.ink); Fit(Modifier.padding(start = 7.dp)) { Text(name, style = type.labelLarge, color = skin.ink, maxLines = 1, softWrap = false) } }
            }
        }
    }
}

/** What the three tens are called, under the round they colour. */
@Composable
private fun Tens(picked: Int) {
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val tens = tens(skin)
    // The three spread out over the width; where large letters fill it, the whole line gets a little smaller.
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) { Fit { Row(Modifier.widthIn(min = maxWidth), horizontalArrangement = Arrangement.SpaceBetween) {
        Ashras.all.forEachIndexed { k, a ->
            val on = (picked - 1) / 10 == k
            Row(Modifier.padding(end = if (k < 2) 12.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).background(tens[k], androidx.compose.foundation.shape.CircleShape))
                Text(if (a.number == 3) "Freedom from the Fire" else a.name.substringBefore(" from"), Modifier.padding(start = 6.dp), style = type.labelMedium.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium).lifted(), color = if (on) skin.ink else skin.soft, maxLines = 1, softWrap = false)
            }
        }
    } } }
}

/** The fast that is picked, in the open middle of the month. */
@Composable
private fun Middle(n: Int, date: LocalDate, t: DayTimes, s: Settings) {
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val earth = skin.design == Design.ZAMEEN; val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
    val ink = if (earth) Color.White else skin.ink; val quiet = if (earth) Color(0xFFE3EBF8) else skin.soft; val shade = if (earth) androidx.compose.ui.graphics.Shadow(Color(0xF0030A18), Offset(0f, 1f), 12f) else null
    val size = 31f * scale.coerceAtMost(1.12f) / scale
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Day $n", style = type.headlineSmall.copy(shadow = shade), color = ink, maxLines = 1)
        Text(date.format(middle), style = type.bodyMedium.copy(shadow = shade), color = quiet, maxLines = 1)
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
            listOf("Sehri ends" to PrayerComputer.sehriEnd(t, s), "Iftar" to PrayerComputer.iftar(t, s)).forEach { (name, at) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(name, style = type.bodyMedium.copy(shadow = shade), color = quiet, maxLines = 1)
                    Text(PrayerComputer.fmt(at, s.use24Hour).substringBefore(' '), style = type.displaySmall.copy(fontSize = size.sp, lineHeight = (size * 1.15f).sp, shadow = shade, fontFeatureSettings = "tnum"), color = ink, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
private val middle = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)

/** A month is once round: thirty moons about the Earth, or thirty beads on a string. A finger drawn along it goes from day to day. */
@Composable
private fun MonthRing(day: Int?, picked: Int, onPick: (Int) -> Unit, content: @Composable () -> Unit) {
    val skin = LocalSkin.current; val res = LocalContext.current.resources; val type = MaterialTheme.typography; val tens = tens(skin); val play = LocalPlay.current; val earth = skin.design == Design.ZAMEEN; val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
    val dusk = dusk(); val stone = remember { if (earth) emptyList() else listOf(Mark.SEHRI, Mark.ASR, Mark.MAGHRIB).map { decode(res, stones[it.ordinal]) } }; val wood = remember { if (earth) null else decode(res, R.drawable.bead_seed) }
    val shade = remember { if (earth) null else decode(res, R.drawable.shade_stone) }; val cord = remember { if (earth) null else decode(res, R.drawable.bead_cord) }
    val faces by produceState<List<ImageBitmap>>(emptyList(), skin) { if (earth) value = withContext(Dispatchers.Default) {
        val photo = MoonRender.moonTexture(res); (1..30).map { d -> val round = (d - 0.4) / 29.53 * 360; MoonRender.disc(photo, 96, if (round > 180) 360 - round else round, -12.0, if (round > 180) 250.0 else 110.0, day = !skin.dark).asImageBitmap() }
    } }
    val come = remember { Animatable(0f) }; LaunchedEffect(Unit) { come.animateTo(1f, tween(1400, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    val pick by androidx.compose.runtime.rememberUpdatedState(onPick); val now by androidx.compose.runtime.rememberUpdatedState(picked)
    BoxWithConstraints(Modifier.bleed().fillMaxWidth()) {
        val r = (maxWidth / 2 - 30.dp).coerceAtMost(186.dp); val side = r * 2 + 58.dp; val gap = r * 0.2094f; val b = gap * (if (earth) 0.41f else 0.43f)
        Box(Modifier.align(Alignment.Center).size(side).pointerInput(Unit) {
            val c = this.size.width / 2f; fun dayAt(p: Offset) = ((Math.toDegrees(kotlin.math.atan2((p.x - c).toDouble(), (c - p.y).toDouble())) + 360) % 360 / 12).toInt().coerceIn(0, 29) + 1
            fun near(p: Offset) = kotlin.math.abs((p - Offset(c, c)).getDistance() - r.toPx()) < 30.dp.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(); if (!near(down.position)) return@awaitEachGesture
                fun on(p: Offset) { val d = dayAt(p); if (d != now) { play.hit(if (earth) Sfx.EARTH else Sfx.BEADS, 0.6f); pick(d) } }
                on(down.position); drag(down.id) { on(it.position); it.consume() }
            }
        }, contentAlignment = Alignment.Center) {
            if (earth) SmallEarth(r - b - 25.dp)
            Canvas(Modifier.matchParentSize()) {
                val c = center; val q = r.toPx(); val e = b.toPx(); val turn = (1 - come.value) * -70f
                fun at(d: Float, far: Float): Offset { val a = Math.toRadians((d - 0.5) * 12.0 + turn); return Offset(c.x + (kotlin.math.sin(a) * far).toFloat(), c.y - (kotlin.math.cos(a) * far).toFloat()) }
                fun arc(k: Int, far: Float, wide: Float) = drawArc(tens[k], -90f + k * 120 + 3f + turn, 114f, false, Offset(c.x - far, c.y - far), androidx.compose.ui.geometry.Size(far * 2, far * 2), style = androidx.compose.ui.graphics.drawscope.Stroke(wide, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                val rim = q + e + 7.dp.toPx(); for (k in 0..2) arc(k, rim, 2.4.dp.toPx())
                for (d in 21..29 step 2) drawCircle(tens[2], 4.2.dp.toPx(), at(d.toFloat(), rim))
                if (!earth) {
                    val unit = e / 0.30f; for (d in 1..30) shade?.let { shadow(it, at(d.toFloat(), q), e * 9.565f, dusk * 0.80f) }
                    val twist = 0.1848f * unit; val parts = (2 * Math.PI * q / twist).toInt(); cord?.let { for (i in 0 until parts) { val a = i * 30f / parts + 0.5f; put(it, at(a, q), 0.1215f * unit, twist + 1.5f, turn = (a - 0.5f) * 12f + turn + 90f) } }
                }
                for (d in 1..30) {
                    val p = at(d.toFloat(), q); val on = d == picked; val past = day != null && d < day; val k = (d - 1) / 10
                    if (earth) faces.getOrNull(d - 1)?.let { put(it, p, e * 2 * (if (on) 1.12f else 1f), alpha = if (past && !on) (if (skin.dark) 0.5f else 0.62f) else 1f) }
                    else if (day != null && d > day) wood?.let { put(it, p, e * 2.55f) } else stone[k]?.let { put(it, p, e * 3.043f, turn = (d - 0.5f) * 12f + turn) }
                    if (on) drawCircle(skin.ink, e * (if (earth) 1.12f else 1f) + 3.dp.toPx(), p, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx())) else if (d == day) drawCircle(tens[k], e + 2.5.dp.toPx(), p, style = androidx.compose.ui.graphics.drawscope.Stroke(1.6.dp.toPx()))
                }
            }
            // The numbers stand inside the round, each by its own day.
            for (d in 1..30) {
                val a = Math.toRadians((d - 0.5) * 12.0); val on = d == picked; val far = r - b - (if (on) 15 else 12).dp
                Box(Modifier.offset(x = far * kotlin.math.sin(a).toFloat(), y = far * -kotlin.math.cos(a).toFloat()).size(24.dp).semantics { selected = on; contentDescription = "Day $d" }.clickable(role = Role.Button, interactionSource = null, indication = null) { onPick(d) }, contentAlignment = Alignment.Center) {
                    Text("$d", style = type.labelMedium.copy(fontSize = (12.5f / scale).sp, lineHeight = (15f / scale).sp, fontWeight = if (on || d == day) FontWeight.Bold else FontWeight.Medium, fontFeatureSettings = "tnum").lifted(), color = if (on) skin.accent else if (d > 20 && d % 2 == 1) tens[2] else skin.ink, maxLines = 1, softWrap = false)
                }
            }
            content()
        }
    }
}

/** The Earth at the moment the sun sets where you are. */
@Composable
internal fun SmallEarth(r: Dp) {
    val s = LocalPlaceNow.current; val res = LocalContext.current.resources; val skin = LocalSkin.current; val px = with(androidx.compose.ui.platform.LocalDensity.current) { (r * 2.1f).roundToPx() }
    val picture by produceState<ImageBitmap?>(null, s, px, skin.dark) {
        val eye = EarthEye.over(s.first, s.second, px * 0.5, px / 2.1, px / 2.0, px / 2.0); val now = java.time.Instant.parse("2026-12-30T06:00:00Z")
        // The hour at which its setting line runs through your place.
        val at = generateSequence(now) { it.plusSeconds(120) }.take(720).first { com.anaskhan.jantri.core.Overhead.at(it).height(s.first, s.second) < -0.8 && com.anaskhan.jantri.core.Overhead.at(it.minusSeconds(120)).height(s.first, s.second) >= -0.8 }
        value = EarthArt.of(res, px, px, eye).lit(com.anaskhan.jantri.core.Overhead.at(at), emptyList(), emptyList(), 1.5, 1, !skin.dark).asImageBitmap()
    }
    val seen by androidx.compose.animation.core.animateFloatAsState(if (picture != null) 1f else 0f, tween(500), label = "earth")
    Canvas(Modifier.size(r * 2.1f)) {
        val q = size.width / 2.1f
        drawCircle(Brush.radialGradient(0.90f to Color(0xFF6FB3FF).copy(alpha = if (skin.dark) 0.35f else 0.55f), 1f to Color.Transparent, radius = q * 1.12f), q * 1.12f)
        picture?.let { im -> clipPath(androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, q)) }) { drawImage(im, dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()), alpha = seen) } }
        drawCircle(Brush.radialGradient(0f to Color(0xFF040B1C).copy(alpha = 0.46f), 0.62f to Color(0xFF040B1C).copy(alpha = 0.34f), 1f to Color.Transparent, radius = q), q)
    }
}

/** The fast that is picked, whole: when it starts and ends, how long it is, and the five prayers. */
@Composable
private fun DayCard(n: Int, date: LocalDate, t: DayTimes, s: Settings, onAdjust: () -> Unit, brief: Boolean = false) {
    val type = MaterialTheme.typography; val scheme = MaterialTheme.colorScheme
    val a = PrayerComputer.sehriEnd(t, s); val b = PrayerComputer.iftar(t, s); val length = "${(b - a) / 60} h ${(b - a) % 60} min"
    Panel {
        if (!brief) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Day $n, ${date.format(longDay)}", Modifier.weight(1f), style = type.titleMedium)
            Text(if (n == 1) "First fast" else "", style = type.bodyMedium, color = scheme.onSurfaceVariant)
        }
        DayStrip("$length of fasting", Modifier.padding(top = if (brief) 0.dp else 12.dp, bottom = if (brief) 2.dp else 10.dp))
        if (!brief) Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Column(Modifier.weight(1f)) { Text("Sehri ends", style = type.bodyMedium, color = scheme.onSurfaceVariant); Text(PrayerComputer.fmt(a, s.use24Hour), style = type.headlineSmall) }
            Column(horizontalAlignment = Alignment.End) { Text("Iftar", style = type.bodyMedium, color = scheme.onSurfaceVariant); Text(PrayerComputer.fmt(b, s.use24Hour), style = type.headlineSmall) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("Fajr" to t.fajr, "Dhuhr" to t.dhuhr, "Asr" to t.asr, "Maghrib" to t.maghrib, "Isha" to t.isha).forEach { (name, at) ->
                Column { Text(name, style = type.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1); Text(PrayerComputer.fmt(at, s.use24Hour).substringBefore(' '), style = type.titleSmall, maxLines = 1) }
            }
        }
        Link("Adjust times", onClick = onAdjust)
    }
}

/** The day laid on its side, from dawn to dusk, in the design's own colours. */
@Composable
internal fun DayStrip(text: String, modifier: Modifier = Modifier) {
    val skin = LocalSkin.current
    val colours = when (skin.design) {
        Design.TASBIH -> listOf(Color(0xFF24344A), Color(0xFF9A5B4E), Color(0xFF3F7D7A), Color(0xFF3F7D7A), Color(0xFF8E6A2C), Color(0xFFA84A26), Color(0xFF1E2C46))
        Design.ZEENA -> listOf(Color(0xFF1C2A33), Color(0xFF7D4A36), Color(0xFF1F4E79), Color(0xFF1F4E79), Color(0xFF8F5B1C), Color(0xFFA33A1E), Color(0xFF1C2A33))
        Design.SAAYA -> listOf(Color(0xFF2A2D30), Color(0xFF6B625A), Color(0xFF7A7265), Color(0xFF7A7265), Color(0xFF8A6A45), Color(0xFFA5381C), Color(0xFF2A2D30))
        Design.SAAHUL -> listOf(Color(0xFF24333F), Color(0xFF9E604A), Color(0xFF5D7050), Color(0xFF5D7050), Color(0xFF9A6A22), Color(0xFFB5412B), Color(0xFF24333F))
        Design.ZAMEEN -> listOf(Color(0xFF122350), Color(0xFFB0652C), Color(0xFF2C73AE), Color(0xFF2C73AE), Color(0xFFA66F1E), Color(0xFFC4512A), Color(0xFF10204A))
    }
    Box(modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp)).background(Brush.horizontalGradient(colours)), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = Color.White)
    }
}

/** The numbers under a row of ten, each with its stone above it to press. */
@Composable
private fun Numbers(days: IntRange, day: Int?, picked: Int, now: Color, odd: Color, above: androidx.compose.ui.unit.Dp, onPick: (Int) -> Unit) {
    val skin = LocalSkin.current; val type = MaterialTheme.typography
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        days.forEach { d ->
            val on = d == picked
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button) { onPick(d) }.semantics { selected = on; contentDescription = "Day $d" }.padding(top = above, bottom = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("$d", style = type.labelMedium.copy(fontWeight = if (on || d == day) FontWeight.Bold else FontWeight.Medium), color = if (d == day) now else skin.ink, maxLines = 1)
                // The odd nights of the last ten.
                Box(Modifier.padding(top = 1.dp).size(5.dp).background(if (d > 20 && d % 2 == 1) odd else Color.Transparent, androidx.compose.foundation.shape.CircleShape))
            }
        }
    }
}

/** The month on the stone: thirty days round the rim, and the shadow on the one that is picked. */
@Composable
private fun MonthDial(day: Int?, picked: Int, onPick: (Int) -> Unit) {
    val res = LocalContext.current.resources; val type = MaterialTheme.typography; val skin = LocalSkin.current; val tens = tens(skin); val play = LocalPlay.current
    val disc = remember(skin.dark) { decode(res, if (skin.dark) R.drawable.saaya_dial else R.drawable.saaya_dial_light) }; val pin = remember(skin.dark) { decode(res, if (skin.dark) R.drawable.saaya_pin else R.drawable.saaya_pin_light) }; val cast = remember { decode(res, R.drawable.saaya_cast) }
    // Day one stands just right of the top, and the month runs round with the clock; the dial's own minutes run the same way from the foot.
    fun turn(d: Float) = 720f + (d - 0.5f) * 48f
    val at = remember { Animatable(turn(1f) - 60f) }; LaunchedEffect(picked) { at.animateTo(turn(picked.toFloat()), tween(700, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        val r = (maxWidth / 2 - 6.dp).coerceAtMost(170.dp); val high = r * 2 * LEAN + 14.dp; val mid = maxWidth / 2
        Canvas(Modifier.fillMaxWidth().height(high)) {
            val c = Offset(size.width / 2, r.toPx() * LEAN + 2.dp.toPx()); val q = r.toPx(); stone(c, q, skin, disc, at.value, emptyList(), null)
            // Each ten days have an arc of their own on the rim.
            for (k in 0..2) for (i in 0 until 40) { val a = c + dial(turn(k * 10 + 1f) - 21f + i * 11.55f, q * 0.965f); val b = c + dial(turn(k * 10 + 1f) - 21f + (i + 1) * 11.55f, q * 0.965f); drawLine(tens[k], a, b, 3.5.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round) }
            pin(c, q, skin, at.value, pin, cast)
        }
        for (d in 1..30) {
            val p = dial(turn(d.toFloat()), r.value * 0.835f); val on = d == picked; val past = day != null && d < day; val k = (d - 1) / 10
            Box(
                Modifier.offset(x = mid + p.x.dp - 17.dp, y = r * LEAN + 2.dp + p.y.dp - 17.dp).size(34.dp).clip(androidx.compose.foundation.shape.CircleShape).then(if (on) Modifier.background(skin.key) else if (d == day) Modifier.border(1.5.dp, tens[k], androidx.compose.foundation.shape.CircleShape) else Modifier)
                    .clickable(role = Role.Button) { if (d != picked) play.hit(Sfx.STONE, 0.7f); onPick(d) }.semantics { selected = on; contentDescription = "Day $d" }, contentAlignment = Alignment.Center,
            ) {
                Text("$d", style = type.titleSmall.copy(fontWeight = if (on || d == day) FontWeight.SemiBold else FontWeight.Medium), color = if (on) skin.onKey else if (d > 20 && d % 2 == 1) tens[2] else skin.ink.copy(alpha = if (past) 0.55f else 1f), maxLines = 1, softWrap = false)
            }
        }
    }
}

/** Three flights of ten steps. The ball lies on the step of the day; in the month itself a step still to come is bare. */
@Composable
private fun Flights(day: Int?, picked: Int, onPick: (Int) -> Unit) {
    val res = LocalContext.current.resources; val type = MaterialTheme.typography; val skin = LocalSkin.current; val tens = tens(skin); val play = LocalPlay.current; val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
    val ball = remember(skin.dark) { decode(res, if (skin.dark) R.drawable.zeena_ball else R.drawable.zeena_ball_light) }; val cast = remember { decode(res, R.drawable.zeena_cast) }
    val face = if (skin.dark) listOf(Color(0xFF2F6B5C), Color(0xFF96671F), Color(0xFF9C4526)) else listOf(Color(0xFF2B6658), Color(0xFFA36A14), Color(0xFF9E3A1E)); val bare = if (skin.dark) Color(0xFF43565F) else Color(0xFFEBDFCD)
    val rise = 3.6.dp; val high = 42.dp; val head = 36.dp
    val x = remember { Animatable(picked.toFloat()) }; val hop = remember { Animatable(0f) }
    LaunchedEffect(picked) {
        if (x.value == picked.toFloat()) return@LaunchedEffect
        if ((x.value.toInt() - 1) / 10 != (picked - 1) / 10) x.snapTo(picked.toFloat()) else launch { x.animateTo(picked.toFloat(), tween(360, easing = androidx.compose.animation.core.LinearEasing)) }
        hop.animateTo(1f, tween(180, easing = { 1 - (1 - it) * (1 - it) })); hop.animateTo(0f, tween(180, easing = { it * it })); play.hit(Sfx.BALL, 0.7f)
    }
    Column(Modifier.padding(top = 2.dp)) {
        Ashras.all.forEachIndexed { k, a ->
            Box(Modifier.bleed().fillMaxWidth()) {
                // The name stands where the steps are low, clear of the ball.
                Row(Modifier.fillMaxWidth().padding(end = 22.dp, top = 8.dp), horizontalArrangement = Arrangement.End) {
                    Text(if (a.number == 3) "Freedom from the Fire" else a.name.substringBefore(" from"), style = type.titleSmall, color = tens[k])
                    Text("${a.days.first} to ${a.days.last}", Modifier.padding(start = 10.dp), style = type.bodyMedium, color = tens[k])
                }
                Canvas(Modifier.fillMaxWidth().height(head + high + rise * 9)) {
                    val w = size.width / 10; val y0 = head.toPx(); val foot = size.height
                    for (i in 9 downTo 0) {
                        val d = a.days.first + i; val c = if (day != null && d > day) bare else face[k]; val y = y0 + rise.toPx() * i; val left = w * i
                        drawRect(androidx.compose.ui.graphics.lerp(c, Color.White, if (skin.dark) 0.22f else 0.34f), Offset(left, y - 7.dp.toPx()), androidx.compose.ui.geometry.Size(w + 0.5f, 7.5.dp.toPx()))
                        drawRect(Brush.verticalGradient(listOf(c, androidx.compose.ui.graphics.lerp(c, Color.Black, 0.16f)), y, foot), Offset(left, y), androidx.compose.ui.geometry.Size(w + 0.5f, foot - y))
                        // The side of the step before it, in its shade.
                        if (i > 0) drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent), left, left + 9.dp.toPx()), Offset(left, y - 7.dp.toPx()), androidx.compose.ui.geometry.Size(9.dp.toPx(), foot - y + 7.dp.toPx()))
                    }
                    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.20f), Color.Transparent), foot - 0.5f, foot + 9.dp.toPx()), Offset(0f, foot - 0.5f), androidx.compose.ui.geometry.Size(size.width, 9.dp.toPx()))
                    if ((picked - 1) / 10 == k) {
                        val i = x.value - a.days.first; val r = w * 0.30f; val c = Offset(w * (i + 0.5f), y0 + rise.toPx() * i - 3.dp.toPx() - r - hop.value * 20.dp.toPx())
                        cast?.let { put(it, c + Offset(0f, hop.value * 8.dp.toPx()), r * 7.4f, alpha = if (skin.dark) 0.60f else 0.42f) }; ball?.let { put(it, c, r * 2.08f) }
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    a.days.forEachIndexed { i, d ->
                        val on = d == picked; val c = if (day != null && d > day) skin.ink else Color(0xFFFFF6EC)
                        Column(Modifier.weight(1f).height(head + high + rise * 9).clickable(role = Role.Button, interactionSource = null, indication = null) { onPick(d) }.semantics { selected = on; contentDescription = "Day $d" }.padding(top = head + rise * i + 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$d", style = type.titleMedium.copy(fontSize = (17f / scale).sp, lineHeight = (20f / scale).sp, fontWeight = if (on || d == day) FontWeight.Bold else FontWeight.Medium, fontFeatureSettings = "tnum"), color = c, maxLines = 1, softWrap = false)
                            // The odd nights of the last ten, and a bar under today.
                            if (d > 20 && d % 2 == 1) Box(Modifier.padding(top = 4.dp).size(6.dp).background(c, androidx.compose.foundation.shape.CircleShape))
                            if (d == day) Box(Modifier.padding(top = 4.dp).size(width = 16.dp, height = 3.dp).background(c, RoundedCornerShape(2.dp)))
                        }
                    }
                }
            }
        }
    }
}

/** Three rails of ten small weights. A fast that is done stands on its shelf; the others hang, the nearest lowest. */
@Composable
private fun Rails(day: Int?, picked: Int, onPick: (Int) -> Unit) {
    val type = MaterialTheme.typography; val skin = LocalSkin.current; val tens = tens(skin); val clay = rememberClay(); val play = LocalPlay.current; val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
    val tint = listOf(Mark.DHUHR, Mark.FAJR, Mark.MAGHRIB).map { clay(it, skin.dark) }
    val come = remember { Animatable(0f) }; LaunchedEffect(Unit) { come.animateTo(1f, tween(1500, easing = androidx.compose.animation.core.LinearEasing)) }
    val swing = remember { Animatable(SWAY) }; LaunchedEffect(picked) { swing.snapTo(0f); play.hit(Sfx.CLAY, 0.4f); swing.animateTo(SWAY, tween((SWAY * 1000).toInt(), easing = androidx.compose.animation.core.LinearEasing)) }
    Column(Modifier.padding(top = 2.dp)) {
        Ashras.all.forEachIndexed { k, a ->
            Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 4.dp)) {
                Text(if (a.number == 3) "Freedom from the Fire" else a.name.substringBefore(" from"), Modifier.weight(1f), style = type.titleSmall, color = tens[k])
                Text("${a.days.first} to ${a.days.last}", style = type.bodyMedium, color = tens[k])
            }
            Box(Modifier.bleed().fillMaxWidth()) {
                Canvas(Modifier.fillMaxWidth().height(76.dp)) {
                    val pad = 14.dp.toPx(); val step = (size.width - 2 * pad) / 10; val rail = 7.dp.toPx(); val h = step * 0.98f; val shelf = size.height - 5.dp.toPx(); val reach = shelf - rail - h - 5.dp.toPx(); val slab = androidx.compose.ui.graphics.lerp(skin.foot, Color.White, if (skin.dark) 0.10f else 0.35f)
                    drawRect(slab, Offset.Zero, androidx.compose.ui.geometry.Size(size.width, rail)); drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = if (skin.dark) 0.34f else 0.20f), Color.Transparent), rail, rail + 13.dp.toPx()), Offset(0f, rail), androidx.compose.ui.geometry.Size(size.width, 13.dp.toPx()))
                    drawRect(slab, Offset(0f, shelf - 4.dp.toPx()), androidx.compose.ui.geometry.Size(size.width, 4.dp.toPx())); drawRect(skin.foot, Offset(0f, shelf), androidx.compose.ui.geometry.Size(size.width, 5.dp.toPx()))
                    for (i in 0 until 10) {
                        val d = a.days.first + i; val done = day != null && d <= day; val left = d - (day ?: 0)
                        val up = if (done) 0f else reach * (0.16f + 0.84f * (1 - kotlin.math.exp(-left / 7f))); val g = smooth((come.value * 1.6f - (k * 10 + i) * 0.02f).coerceIn(0f, 1f)); val at = up * g + reach * (1 - g); val c = Offset(pad + step * (i + 0.5f), shelf - 2.dp.toPx() - at)
                        contact(c, h, at, skin.dark); hung(clay, tint[k], Offset(c.x, rail - 1), c, h, skin.dark, if (d == picked && at > 1f) sway(swing.value, 0.3f, 7f) else 0f, shelf - 4.dp.toPx())
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                    a.days.forEach { d ->
                        val on = d == picked
                        Column(Modifier.weight(1f).clickable(role = Role.Button, interactionSource = null, indication = null) { onPick(d) }.semantics { selected = on; contentDescription = "Day $d" }.padding(top = 79.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(width = 28.dp, height = 22.dp).then(if (on) Modifier.background(skin.key, RoundedCornerShape(11.dp)) else if (d == day) Modifier.border(1.5.dp, tens[k], RoundedCornerShape(11.dp)) else Modifier), contentAlignment = Alignment.Center) {
                                Text("$d", style = type.labelMedium.copy(fontSize = (13.5f / scale).sp, lineHeight = (17f / scale).sp, fontWeight = if (on || d == day) FontWeight.Bold else FontWeight.Medium, fontFeatureSettings = "tnum"), color = if (on) skin.onKey else if (d > 20 && d % 2 == 1) tens[2] else skin.ink, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}
