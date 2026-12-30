package com.anaskhan.jantri.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.core.AvoidTimes
import com.anaskhan.jantri.core.DayTimes
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.SkyDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Runs a picture out to both edges of the screen from inside a page with [side] margins. */
fun Modifier.bleed(side: Dp = 16.dp): Modifier = layout { m, c ->
    val more = side.roundToPx() * 2
    val p = m.measure(c.copy(minWidth = c.maxWidth + more, maxWidth = c.maxWidth + more))
    layout(p.width - more, p.height) { p.place(-more / 2, 0) }
}

/** Once a page under a full-width picture is scrolled, its lettering must not run into the clock and battery. */
@Composable
fun StatusStrip(top: Dp, scrolled: () -> Int) {
    val page = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxWidth().height(top).drawBehind { drawRect(page.copy(alpha = (scrolled() / 48.dp.toPx()).coerceIn(0f, 1f))) })
}

internal class Stop(val minute: Int, val name: String, val meal: Boolean = false, val quiet: Boolean = false)

/**
 * Where each row goes so that none covers another: at its own minute when there is room,
 * otherwise as near as its neighbours allow. Everything is in the same unit.
 */
internal fun spread(at: List<Float>, row: Float, tall: Float): List<Float> {
    val y = at.toMutableList()
    repeat(60) {
        for (i in 1 until y.size) {
            val short = row - (y[i] - y[i - 1])
            if (short > 0f) { y[i - 1] -= short / 2; y[i] += short / 2 }
        }
        if (y.isNotEmpty()) { y[0] = y[0].coerceAtLeast(row / 2); y[y.lastIndex] = y[y.lastIndex].coerceAtMost(tall - row / 2) }
    }
    for (i in 1 until y.size) y[i] = maxOf(y[i], y[i - 1] + row)
    return y
}

/** The whole day as one line in the colours of the sky outside, with the fast marked on it and every time at its true place. */
@Composable
internal fun DayLine(s: Settings, t: DayTimes, sehri: Int, iftar: Int, minute: Int) {
    val scheme = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val scene = LocalScene.current
    val sky by produceState<SkyDay?>(null, t.date, s.lat, s.lng, s.zoneId) { value = withContext(Dispatchers.Default) { SkyDay.of(t.date, s.zone, s.lat, s.lng) } }
    val stops = remember(t, sehri, iftar) {
        listOf(
            Stop(sehri, "Sehri ends", meal = true), Stop(t.fajr, "Fajr"), Stop(t.sunrise, "Sunrise", quiet = true), Stop(t.dhuhr, "Dhuhr"),
            Stop(t.asr, "Asr"), Stop(iftar, "Iftar", meal = true), Stop(t.maghrib, "Maghrib"), Stop(t.isha, "Isha"),
        ).sortedBy { it.minute }
    }
    val held = remember(t, s) { AvoidTimes.of(t, s) }
    val from = stops.first().minute - 45; val to = stops.last().minute + 45
    val row = 34.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val tall = maxOf(470.dp, row * stops.size + 40.dp)
    fun y(m: Int): Dp = tall * ((m - from).toFloat() / (to - from))
    val rows = remember(stops, row) { spread(stops.map { y(it.minute).value }, row.value, tall.value) }
    val colours = remember(sky, from, to) { sky?.let { d -> List(61) { i -> skyLight(d.sunAt((from + (to - from) * i / 60.0).coerceIn(0.0, 1439.0)).altitude) } } }
    val next = stops.firstOrNull { it.minute > minute }

    Box(
        Modifier.fillMaxWidth().height(tall).drawBehind {
            val wide = 30.dp.toPx(); val round = CornerRadius(8.dp.toPx())
            val rail = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, Size(wide, size.height)), round)) }
            clipPath(rail) {
                if (colours != null) drawRect(Brush.verticalGradient(colours), size = Size(wide, size.height)) else drawRect(scheme.surfaceVariant, size = Size(wide, size.height))
                // The stretches when prayer is held back, edged in white so that no hour of the sky runs into them.
                for (h in held) {
                    val a = y(h.from).toPx(); val b = maxOf(y(h.to).toPx(), a + 5.dp.toPx())
                    val edge = 1.5.dp.toPx()
                    drawRect(Color.White, Offset(0f, a - edge), Size(wide, b - a + edge * 2))
                    drawRect(scene.makruh, Offset(0f, a), Size(wide, b - a))
                }
            }
            // The fast, from the last bite to the first.
            val gold = scene.sunRing; val x = wide + 9.dp.toPx(); val a = y(sehri).toPx(); val b = y(iftar).toPx()
            drawLine(gold.copy(alpha = 0.35f), Offset(x, a), Offset(x, b), 5.dp.toPx(), StrokeCap.Round)
            if (minute > sehri) drawLine(gold, Offset(x, a), Offset(x, y(minOf(minute, iftar)).toPx()), 5.dp.toPx(), StrokeCap.Round)
            stops.forEachIndexed { i, stop ->
                val at = y(stop.minute).toPx(); val line = rows[i].dp.toPx(); val ink = if (stop === next) scheme.primary else scheme.outline
                drawLine(ink, Offset(x + 7.dp.toPx(), at), Offset(x + 21.dp.toPx(), line), 1.5.dp.toPx(), StrokeCap.Round)
            }
            if (minute in from..to) {
                val c = Offset(wide / 2, y(minute).toPx())
                drawCircle(Color.Black.copy(alpha = 0.3f), 12.dp.toPx(), c); drawCircle(Color.White, 10.5.dp.toPx(), c)
                drawCircle(if (minute in t.sunrise..t.maghrib) Color(0xFFF2A81D) else Color(0xFF33468C), 7.5.dp.toPx(), c)
            }
        },
    ) {
        stops.forEachIndexed { i, stop ->
            val on = stop === next
            val ink = when { on -> scheme.primary; stop.quiet || stop.minute < minute -> scheme.onSurfaceVariant; else -> scheme.onSurface }
            Row(
                Modifier.fillMaxWidth().offset(y = rows[i].dp - row / 2).height(row).padding(start = 66.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(stop.name, style = if (stop.meal) type.titleLarge else type.bodyLarge, color = ink, maxLines = 1)
                    if (on) Text("  in ${wait(stop.minute - minute)}", style = type.bodyMedium, color = ink, maxLines = 1)
                }
                Text(PrayerComputer.fmt(stop.minute, s.use24Hour), style = if (stop.meal) type.titleLarge else type.titleMedium, color = ink, maxLines = 1)
            }
        }
    }
}

private fun wait(m: Int) = if (m < 60) "$m min" else "${m / 60} h ${m % 60} min"

/** What the bars and lines in [DayLine] stand for. */
@Composable
internal fun DayLineKey() {
    val scene = LocalScene.current; val scheme = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 12.dp)) {
        for ((colour, text) in listOf(scene.sunRing to "The fast, from sehri to iftar", scene.makruh to "Makruh times, explained below")) Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.padding(end = 10.dp).drawBehind { drawLine(colour, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 5.dp.toPx(), StrokeCap.Round) }.layout { m, c -> val p = m.measure(c); layout(18.dp.roundToPx(), 18.dp.roundToPx()) { p.place(0, 0) } })
            Text(text, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
    }
}
