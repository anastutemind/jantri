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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val longDay = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
private val midDay = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

/** Mercy, forgiveness and freedom from the Fire. */
private val tens = listOf(Color(0xFF8BE0BE), Color(0xFFFFD27A), Color(0xFFFFA184))

/** Where each day's bud grows on the painted tree, 412 wide. */
private val buds = intArrayOf(
    38, 519, 86, 539, 134, 531, 182, 551, 230, 537, 278, 545, 326, 525, 374, 533, 34, 452, 83, 472, 132, 465, 181, 485, 230, 471, 279, 479, 328, 459, 377, 466,
    58, 389, 107, 410, 156, 402, 205, 422, 254, 402, 303, 410, 352, 390, 80, 328, 129, 348, 178, 340, 227, 355, 276, 335, 325, 343, 198, 284,
)

/** The month at a glance: how long to wait or which day it is, thirty fasts to tap, and the one that is picked. */
@Composable
internal fun RamadanHero(
    year: Int, start: LocalDate, today: LocalDate, day: Int?, settings: Settings, days: List<Triple<Int, LocalDate, DayTimes>>,
    picked: Int, onPick: (Int) -> Unit, onStart: () -> Unit, onShare: () -> Unit, onAdjust: () -> Unit, top: Dp = 0.dp,
) {
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val sky = skin.sky
    val wait = ChronoUnit.DAYS.between(today, start)
    Column(Modifier.padding(top = top + 6.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Ramadan $year AH", Modifier.weight(1f), style = type.titleMedium.lifted(), color = skin.ink)
            GlassButton(Icons.Outlined.Print, "Print", onClick = LocalPrint.current)
            GlassButton(Icons.Outlined.Share, "Share", onClick = onShare)
            GlassButton(Icons.Outlined.Edit, "Change start date", onClick = onStart)
        }
        Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (wait < 0 && day == null) Text("Complete", style = type.displaySmall.lifted(), color = skin.ink)
            else Text(if (day != null) "$day" else "$wait", style = figures(if (sky) 112f else 96f), color = skin.ink, maxLines = 1, softWrap = false)
            Column(Modifier.padding(start = 14.dp)) {
                Text(if (day != null) "Day $day" else if (wait == 1L) "day to go" else if (wait > 0) "days to go" else "", style = type.titleLarge.lifted(), color = skin.ink)
                if (day != null) { Note(Ashras.of(day)?.name.orEmpty()); Note("${30 - day} days left") }
                else { Note("First fast ${start.format(midDay)},"); Note("when the moon is seen") }
            }
        }
        if (skin.design == Design.TASBIH) Beads(day, picked, onPick) else if (sky) Moons(day, picked, onPick) else Tree(day, picked, onPick)
        val (n, date, t) = days[(picked - 1).coerceIn(0, days.lastIndex)]
        DayCard(n, date, t, settings, onAdjust)
    }
}

/** The moon grows and wanes with the month, so each fast has its own. */
@Composable
private fun Moons(day: Int?, picked: Int, onPick: (Int) -> Unit) {
    val res = LocalContext.current.resources; val type = MaterialTheme.typography; val skin = LocalSkin.current
    val faces by produceState<List<ImageBitmap>>(emptyList()) {
        value = withContext(Dispatchers.Default) {
            val photo = MoonRender.moonTexture(res)
            (1..30).map { d -> val round = (d - 0.4) / 29.53 * 360; MoonRender.disc(photo, 84, if (round > 180) 360 - round else round, -12.0, if (round > 180) 250.0 else 110.0).asImageBitmap() }
        }
    }
    Column(Modifier.padding(top = 6.dp)) {
        Ashras.all.forEachIndexed { k, a ->
            Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 3.dp)) {
                Text(a.name.substringBefore(" from").let { if (a.number == 3) "Freedom from the Fire" else it }, Modifier.weight(1f), style = type.titleSmall.lifted(), color = tens[k])
                Text("${a.days.first} to ${a.days.last}", style = type.bodyMedium.lifted(), color = tens[k])
            }
            Row(Modifier.fillMaxWidth()) {
                a.days.forEach { d ->
                    val on = d == picked; val shape = RoundedCornerShape(18.dp)
                    Column(
                        Modifier.weight(1f).clip(shape).background(if (on) Color.White.copy(alpha = 0.16f) else Color.Transparent).border(1.5.dp, if (on) Color.White else if (d == day) tens[k] else Color.Transparent, shape)
                            .clickable(role = Role.Button) { onPick(d) }.semantics { selected = on; contentDescription = "Day $d" }.padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // A fast that is behind you is dimmed.
                        Box(Modifier.fillMaxWidth().aspectRatio(1f).padding(2.dp)) { faces.getOrNull(d - 1)?.let { Image(it, null, Modifier.fillMaxWidth(), alpha = if (day != null && d < day) 0.45f else 1f) } }
                        Text("$d", style = type.labelMedium.copy(fontWeight = if (on || d == day) FontWeight.Bold else FontWeight.Medium), color = skin.ink, maxLines = 1)
                        // The odd nights of the last ten.
                        Box(Modifier.padding(top = 1.dp).size(5.dp).background(if (d > 20 && d % 2 == 1) tens[2] else Color.Transparent, androidx.compose.foundation.shape.CircleShape))
                    }
                }
            }
        }
    }
}

/** Thirty fasts on three strings, a stone for each ten days. Once the month has begun, a fast still to come is plain wood. */
@Composable
private fun Beads(day: Int?, picked: Int, onPick: (Int) -> Unit) {
    val res = LocalContext.current.resources; val type = MaterialTheme.typography; val skin = LocalSkin.current
    val stone = remember { listOf(Mark.SEHRI, Mark.ASR, Mark.MAGHRIB).map { decode(res, stones[it.ordinal]) } }; val wood = remember { decode(res, R.drawable.bead_seed) }
    val shade = remember { decode(res, R.drawable.shade_stone) }; val cord = remember { decode(res, R.drawable.bead_cord) }
    val come = remember { Animatable(0f) }; LaunchedEffect(Unit) { come.animateTo(1f, tween(1300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    Column(Modifier.padding(top = 4.dp)) {
        Ashras.all.forEachIndexed { k, a ->
            Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 8.dp)) {
                Text(if (a.number == 3) "Freedom from the Fire" else a.name.substringBefore(" from"), Modifier.weight(1f), style = type.titleSmall, color = tens[k])
                Text("${a.days.first} to ${a.days.last}", style = type.bodyMedium, color = tens[k])
            }
            Box(Modifier.bleed().fillMaxWidth()) {
                Canvas(Modifier.matchParentSize()) {
                    val pad = 16.dp.toPx(); val step = (size.width - 2 * pad) / 10; val r = step * 0.385f; val y = 25.dp.toPx(); val unit = r / 0.30f
                    // The string is drawn in from the right, one after the other.
                    val late = (1 - ((come.value * 1.5f - k * 0.25f).coerceIn(0f, 1f))) * size.width * 0.8f
                    fun x(i: Int) = pad + step * (i + 0.5f) + late
                    for (i in 0 until 10) shade?.let { shadow(it, Offset(x(i), y), r * 9.565f, 0.8f) }
                    val twist = 0.1848f * unit; var c = -twist; cord?.let { while (c < size.width + twist) { put(it, Offset(c, y), 0.1215f * unit, twist + 1.5f, turn = 90f); c += twist } }
                    for (i in 0 until 10) {
                        val d = a.days.first + i; val p = Offset(x(i), y)
                        if (day != null && d > day) wood?.let { put(it, p, r * 2.55f) } else stone[k]?.let { put(it, p, r * 3.043f, turn = 90f) }
                        if (d == picked) drawCircle(skin.ink, r + 4.5.dp.toPx(), p, style = androidx.compose.ui.graphics.drawscope.Stroke(2.2.dp.toPx()))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    a.days.forEach { d ->
                        val on = d == picked
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button) { onPick(d) }.semantics { selected = on; contentDescription = "Day $d" }.padding(top = 45.dp, bottom = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("$d", style = type.labelMedium.copy(fontWeight = if (on || d == day) FontWeight.Bold else FontWeight.Medium), color = if (d == day) tens[k] else skin.ink, maxLines = 1)
                            Box(Modifier.padding(top = 1.dp).size(5.dp).background(if (d > 20 && d % 2 == 1) tens[2] else Color.Transparent, androidx.compose.foundation.shape.CircleShape))
                        }
                    }
                }
            }
        }
    }
}

/** One tree with thirty buds. A bud opens for every fast that has come. */
@Composable
private fun Tree(day: Int?, picked: Int, onPick: (Int) -> Unit) {
    val res = LocalContext.current.resources; val type = MaterialTheme.typography
    val tree = remember { decode(res, R.drawable.bagh_tree) }
    val grow = remember { Animatable(0.35f) }; LaunchedEffect(Unit) { grow.animateTo(1f, tween(1100)) }
    Note("One blossom opens for every fast", Modifier.padding(start = 6.dp, top = 2.dp), strong = true)
    BoxWithConstraints(Modifier.bleed().fillMaxWidth()) {
        val u = maxWidth / 412f; val from = 236; val tall = u * (650 - from)
        Canvas(Modifier.fillMaxWidth().height(tall).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            val p = tree ?: return@Canvas; val px = p.width / 412f
            drawImage(
                p, srcOffset = androidx.compose.ui.unit.IntOffset(0, (from * px).toInt()), srcSize = androidx.compose.ui.unit.IntSize(p.width, ((650 - from) * px).toInt()),
                dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
            )
            drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.10f to Color.Black, 0.88f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
        }
        for (d in 1..30) {
            val x = u * buds[d * 2 - 2]; val y = u * (buds[d * 2 - 1] - from); val on = d == picked; val open = day != null && d <= day
            val flower = if (d <= 10) Flower.JASMINE else if (d <= 20) Flower.LOTUS else Flower.ROSE
            Box(
                Modifier.offset(x = x - 23.dp, y = y - 24.dp).size(width = 46.dp, height = 52.dp).clickable(role = Role.Button) { onPick(d) }.semantics { selected = on; contentDescription = "Day $d" },
                contentAlignment = Alignment.TopCenter,
            ) {
                if (open && d > 1) Picture(flower.picture(), Modifier.offset(y = (-6).dp).size(42.dp * grow.value), ContentScale.Fit, Alignment.Center)
                Text(
                    "$d", Modifier.align(Alignment.BottomCenter).then(if (on) Modifier.background(LocalSkin.current.on, RoundedCornerShape(9.dp)).padding(horizontal = 6.dp) else Modifier),
                    style = type.labelLarge.lifted().let { if (on) it.copy(shadow = null) else it }, color = if (on) LocalSkin.current.onInk else Color.White, textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The fast that is picked, whole: when it starts and ends, how long it is, and the five prayers. */
@Composable
private fun DayCard(n: Int, date: LocalDate, t: DayTimes, s: Settings, onAdjust: () -> Unit) {
    val type = MaterialTheme.typography; val scheme = MaterialTheme.colorScheme; val sky = LocalSkin.current.sky
    val a = PrayerComputer.sehriEnd(t, s); val b = PrayerComputer.iftar(t, s); val length = "${(b - a) / 60} h ${(b - a) % 60} min"
    Panel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Day $n, ${date.format(longDay)}", Modifier.weight(1f), style = type.titleMedium)
            Text(if (sky) (if (n == 1) "First fast" else "") else length, style = type.bodyMedium, color = scheme.onSurfaceVariant)
        }
        if (sky) DayStrip("$length of fasting", Modifier.padding(top = 12.dp, bottom = 10.dp))
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Column(Modifier.weight(1f)) { Text("Sehri ends", style = type.bodyMedium, color = scheme.onSurfaceVariant); Text(PrayerComputer.fmt(a, s.use24Hour), style = type.headlineSmall) }
            Column(horizontalAlignment = Alignment.End) { Text("Iftar", style = type.bodyMedium, color = scheme.onSurfaceVariant); Text(PrayerComputer.fmt(b, s.use24Hour), style = type.headlineSmall, color = if (sky) scheme.onSurface else scheme.primary) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("Fajr" to t.fajr, "Dhuhr" to t.dhuhr, "Asr" to t.asr, "Maghrib" to t.maghrib, "Isha" to t.isha).forEach { (name, at) ->
                Column { Text(name, style = type.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1); Text(PrayerComputer.fmt(at, s.use24Hour).substringBefore(' '), style = type.titleSmall, maxLines = 1) }
            }
        }
        TextButton(onClick = onAdjust, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("Adjust times") }
    }
}

/** The painted day laid on its side, from dawn to dusk. */
@Composable
internal fun DayStrip(text: String, modifier: Modifier = Modifier) {
    val res = LocalContext.current.resources; val strip = if (LocalSkin.current.bare) null else remember { decode(res, R.drawable.aasman_day) }
    Box(modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp)), contentAlignment = Alignment.Center) {
        val skin = LocalSkin.current
        if (skin.bare) Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
            if (skin.design == Design.TASBIH) listOf(Color(0xFF24344A), Color(0xFFB9796B), Color(0xFF5E9C99), Color(0xFF5E9C99), Color(0xFFB98D48), Color(0xFFA84A26), Color(0xFF1E2C46))
            else listOf(Color(0xFF122350), Color(0xFFD98A4A), Color(0xFF3E8FD0), Color(0xFF3E8FD0), Color(0xFFE0A24C), Color(0xFFC4512A), Color(0xFF10204A)),
        )))
        else Canvas(Modifier.matchParentSize()) {
            val p = strip ?: return@Canvas; val px = p.width / 412f; val a = 312 * px; val b = 740 * px
            val k = size.width / (b - a)
            drawContext.canvas.save()
            // A quarter turn, so that the top of the picture comes to the left.
            drawContext.transform.rotate(-90f, Offset.Zero); drawContext.transform.scale(-1f, 1f, Offset.Zero)
            drawImage(p, srcOffset = androidx.compose.ui.unit.IntOffset(0, a.toInt()), srcSize = androidx.compose.ui.unit.IntSize((size.height / k).toInt().coerceAtMost(p.width), (b - a).toInt()),
                dstSize = androidx.compose.ui.unit.IntSize(size.height.toInt() + 1, size.width.toInt() + 1))
            drawContext.canvas.restore()
        }
        Text(text, style = MaterialTheme.typography.titleSmall.lifted(), color = Color.White)
    }
}
