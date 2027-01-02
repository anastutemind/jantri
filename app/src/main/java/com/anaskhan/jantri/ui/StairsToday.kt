package com.anaskhan.jantri.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.PrayerComputer
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/** The stairs with the ball on step nought, one, two and so on, each with the step after it in clay red. */
internal val lightStairs = intArrayOf(R.drawable.zeena_1_light, R.drawable.zeena_2_light, R.drawable.zeena_3_light, R.drawable.zeena_4_light, R.drawable.zeena_5_light, R.drawable.zeena_6_light)
internal val darkStairs = intArrayOf(R.drawable.zeena_1, R.drawable.zeena_2, R.drawable.zeena_3, R.drawable.zeena_4, R.drawable.zeena_5, R.drawable.zeena_6)

/** The pictures are 412 by 892. The first step's face begins at [HEAD], each face is [PITCH] high, and a step's top is [TREAD] deep. */
internal const val HEAD = 262f; internal const val PITCH = 57f; internal const val TREAD = 29f; internal const val STEPS = 9
/** How far out each step stands, when the ball is on step [now]. */
internal fun stepEdges(now: Int): FloatArray {
    val e = FloatArray(STEPS); e[0] = 178f
    for (i in 1 until STEPS) e[i] = e[i - 1] + if (i == now) 104f else if (i < now) 14f else 16f
    e[STEPS - 1] = 412f; return e
}
/** The ball: half its width, and how far its middle stands above the front edge of the step it is on. */
internal const val BALL = 21.5f; internal const val SEAT = 33.5f
/** The painted ribs that stand for the makruh minutes take this much of a step. */
private const val RIBS = 30f

internal class Step(val m: Moment, val date: LocalDate)

/** The day as stairs: which times, in which order, and the step the ball is on. After Isha the stairs begin with Isha, and the morning follows. */
internal class Stairs(val steps: List<Step>, val now: Int) {
    /** The step in red is the time the counter runs to. Sunrise is no such time, so from the step of Fajr that is Dhuhr. */
    val next get() = if (steps[now].m.mark == Mark.FAJR) now + 2 else now + 1
}

internal fun stairs(now: java.time.LocalDateTime, label: String, s: com.anaskhan.jantri.core.Settings): Stairs {
    val today = now.toLocalDate(); val minute = now.hour * 60 + now.minute; val mark = nextMark(label)
    fun day(d: LocalDate) = Moments.of(d, s).map { Step(it, d) }
    if (mark == Mark.TAHAJJUD) {
        val first = if (minute < day(today).first().m.minute) today else today.plusDays(1)
        return Stairs(day(first.minusDays(1)).takeLast(2) + day(first).dropLast(2), 1)
    }
    // Past midnight, but Isha still to come: the evening belongs to the day before.
    val d = if (mark == Mark.ISHA && day(today.minusDays(1)).last().m.minute - 1440 > minute) today.minusDays(1) else today; val all = day(d).toMutableList()
    // On a fast the counter runs straight to iftar, so its step comes before Maghrib's.
    val a = all.indexOfFirst { it.m.mark == Mark.MAGHRIB }; if (mark == Mark.IFTAR && minute < all[a].m.minute) all.add(a, all.removeAt(a + 1))
    val at = all.indexOfFirst { it.m.mark == mark }
    val on = if (mark == Mark.DHUHR && minute < all[at - 1].m.minute) at - 2 else (at - 1).coerceIn(0, STEPS - 2)
    // The ball never stands on the top step, where it would cover the countdown: the evening before goes above it.
    // Nor is the coming time ever the lowest step, whose colour would run on under the makruh line and the tabs: the night's first step goes below it.
    return when { on == 0 -> Stairs(listOf(day(d.minusDays(1)).last()) + all.dropLast(1), 1); on > STEPS - 3 -> Stairs(all.drop(1) + day(d.plusDays(1)).first(), on - 1); else -> Stairs(all, on) }
}

/** Where along its step the ball is, nought to one: slower over the painted ribs, which are drawn wider than those minutes are. */
internal fun Stairs.along(minute: Float, date: LocalDate): Float {
    val a = steps[now]; val b = steps[now + 1]; fun at(s: Step, m: Int) = m + (s.date.toEpochDay() - date.toEpochDay()) * 1440f
    val from = at(a, a.m.minute); val to = at(b, b.m.minute).coerceAtLeast(from + 1); return ((minute - from) / (to - from)).coerceIn(0f, 1f)
}

@Composable
internal fun StairsToday(v: TodayView) {
    val s = v.s; val skin = LocalSkin.current; val type = MaterialTheme.typography; val scale = LocalDensity.current.fontScale.coerceAtLeast(1f); val page = page(); val play = LocalPlay.current
    val res = LocalContext.current.resources; val today = v.now.toLocalDate(); val minute = v.now.hour * 60 + v.now.minute + v.now.second / 60f
    val st = remember(v.label, today, s, minute.toInt()) { stairs(v.now.toLocalDateTime(), v.label, s) }; val here = st.steps[st.now].let { it.date.toEpochDay() * 9 + it.m.mark.ordinal }.toInt()
    // The picture follows the ball, not the clock: it changes when the ball has landed.
    var shown by remember { mutableStateOf(st) }; var key by remember { mutableIntStateOf(here) }
    val stay = here == key; if (stay && shown !== st) shown = st
    val now = shown.now; val edge = stepEdges(now); val left = edge[now - 1]
    val picture = remember(now, skin.dark) { decode(res, (if (skin.dark) darkStairs else lightStairs)[now - 1]) }
    val ball = remember(skin.dark) { decode(res, if (skin.dark) R.drawable.zeena_ball else R.drawable.zeena_ball_light) }
    val cast = remember { decode(res, R.drawable.zeena_cast) }
    val rest = left + BALL + 3 + (edge[now] - left - 2 * BALL - 5) * (if (stay) shown.along(minute, today) else 1f)

    /** A way for the ball to go: from place to place, with a hop between them. x, then how far down in steps. */
    val run = remember { Animatable(1f) }; var way by remember { mutableStateOf<List<Hop>>(emptyList()) }; val scope = rememberCoroutineScope()
    var home by remember { mutableStateOf(false) }
    suspend fun go(hops: List<Hop>) {
        var heard = 0; way = hops; run.snapTo(0f)
        run.animateTo(1f, tween((hops.last().at * 1000).roundToInt(), easing = LinearEasing)) {
            val t = value * hops.last().at
            while (heard < hops.size && hops[heard].at <= t) { val h = hops[heard++]; if (h.loud > 0) play.hit(Sfx.BALL, h.loud) }
        }
        way = emptyList()
    }
    LaunchedEffect(Unit) { if (v.animate && !home) { home = true; go(fall(edge, now, rest)) } }
    LaunchedEffect(here) {
        if (here != key) {
            // The time has come: over the edge and down one step.
            if (v.animate && st.now == shown.now + 1) go(listOf(Hop(edge[now] - 6, now.toFloat(), 0f, 0.35f, 0f), Hop(edge[now] + 9, now + 1f, 0.12f, 0.75f, 1f), Hop(edge[now] + 13, now + 1f, 0.16f, 1.05f, 0.35f)))
            shown = st; key = here
        }
    }

    BoxWithConstraints(Modifier.bleed().fillMaxWidth()) {
        val u = maxWidth.value / 412f; val z = u.coerceIn(0.84f, 1.2f); val fit = scale.coerceAtMost(1.18f) / scale; val big = scale.coerceAtMost(1.18f)
        val label = v.top + 52.dp; val count = short(v.left); val digits = (if (count.length <= 5) 108f else if (count.length == 7) 82f else 70f) * z * (page.height / (maxWidth * 2.05f)).coerceIn(0.78f, 1f)
        val head = label + (26 * z * big).dp + (digits * 1.02f).dp + (12 * z).dp + (TREAD * u).dp
        // The last step's face, then a line for the makruh time, then the tabs.
        val foot = (34 * big).dp; val tall = maxOf(page.height, head + (PITCH * 0.68f * u * STEPS * (0.5f + 0.5f * big)).dp + foot + page.bar)
        val pitch = ((tall - page.bar - foot - head) / STEPS).coerceAtMost((PITCH * 1.22f * u).dp); val top = tall - page.bar - foot - pitch * STEPS
        LongPage(tall > page.height + 1.dp)
        Box(Modifier.fillMaxWidth().height(tall).clipToBounds()) {
            Canvas(Modifier.matchParentSize()) {
                val im = picture ?: return@Canvas; val px = im.width / 412f; val w = size.width.roundToInt()
                fun strip(from: Float, to: Float, y0: Float, y1: Float) = drawImage(im, IntOffset(0, (from * px).roundToInt()), IntSize(im.width, ((to - from) * px).roundToInt()), IntOffset(0, y0.roundToInt()), IntSize(w, y1.roundToInt() - y0.roundToInt()), filterQuality = FilterQuality.Medium)
                val a = top.toPx() - TREAD * 1.1f * pitch.toPx() / PITCH; val b = top.toPx() + pitch.toPx() * STEPS
                strip(0f, HEAD - TREAD * 1.1f, 0f, a); strip(HEAD - TREAD * 1.1f, HEAD + PITCH * STEPS, a, b); strip(HEAD + PITCH * STEPS, 892f, b, size.height)
            }
            // The ball and its shadow, alone on a layer of their own so that nothing else is drawn again while it moves.
            Canvas(Modifier.matchParentSize()) {
                val hops = way; val t = run.value * (hops.lastOrNull()?.at ?: 0f); val (x, y) = if (hops.isEmpty()) rest to now.toFloat() else place(hops, t)
                val c = Offset(x * u * density, (top + pitch * y).toPx() - SEAT * u * density); val r = BALL * u * density
                cast?.let { put(it, c, r * CAST, alpha = if (skin.dark) 0.66f else 0.55f) }; ball?.let { put(it, c, r * 2 * 1.04f) }
            }
            if (way.isEmpty()) Box(
                Modifier.offset(x = (rest * u).dp - 30.dp, y = top + pitch * now - (SEAT * u).dp - 30.dp).size(60.dp).clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Let the ball bounce down the stairs", interactionSource = null, indication = null) { scope.launch { go(tumble(edge, now, rest)) } }.semantics { contentDescription = "The ball, on ${st.steps[st.now].m.mark.label}" },
            )
            Column(Modifier.fillMaxWidth().padding(top = v.top, start = 20.dp, end = 16.dp)) {
                DayLine(v)
                Text(v.label, style = type.titleLarge.copy(fontSize = (20 * z * fit).sp, lineHeight = (26 * z * fit).sp), color = skin.ink, maxLines = 1, softWrap = false)
                Figures(count, figures(digits / scale), Modifier.offset(x = (-5 * z).dp))
            }
            shown.steps.forEachIndexed { i, q -> StepRow(q, i == shown.next, i < now, v, Modifier.offset(y = top + pitch * i).height(pitch).width((edge[i] * u).dp), z * fit * (pitch.value / (PITCH * z)).coerceAtMost(1f), if (i == STEPS - 1) 20.dp else 12.dp, (edge[i] * u).dp) }
            Row(Modifier.offset(y = top + pitch * STEPS).fillMaxWidth().height(foot).padding(start = 20.dp, end = 20.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                val m = makruhNext(shown.steps.map { it.m }, minute.toInt()); val live = m.holds(minute.toInt()); val style = type.titleSmall.copy(fontSize = (15 * z * fit).sp)
                Canvas(Modifier.width(19.dp).height(13.dp)) { for (i in 0 until 4) drawRoundRect(if (skin.dark) Color(0xFFC9603A) else Color(0xFFB5472A), Offset(i * 5.2.dp.toPx(), 0f), androidx.compose.ui.geometry.Size(2.6.dp.toPx(), this.size.height), androidx.compose.ui.geometry.CornerRadius(1.dp.toPx())) }
                Text(if (live) "Makruh now" else "Makruh", Modifier.padding(start = 9.dp), style = style, color = skin.redSheet, maxLines = 1)
                Spacer(Modifier.weight(1f)); Text(Moments.span(m, s), style = style, color = skin.redSheet, maxLines = 1)
            }
        }
    }
}

/** How much wider than the ball the picture of its shadow is. */
internal const val CAST = 7.4f

/** One leg of the ball's way: it is at [x] on step [y] at second [at], having risen [up] steps on the way, and lands [loud]. */
private class Hop(val x: Float, val y: Float, val up: Float, val at: Float, val loud: Float)

private fun place(hops: List<Hop>, t: Float): Pair<Float, Float> {
    val i = hops.indexOfFirst { it.at >= t }.let { if (it < 0) hops.lastIndex else it }; val b = hops[i]; val a = hops.getOrNull(i - 1) ?: return b.x to b.y
    val k = ((t - a.at) / (b.at - a.at).coerceAtLeast(0.001f)).coerceIn(0f, 1f)
    if (b.up == 0f && a.y == b.y) return (a.x + (b.x - a.x) * k * (2 - k)) to b.y
    // A throw: up by [up] and down to the next place, falling faster and faster.
    val rise = b.up; val drop = b.y - a.y + rise; val tr = kotlin.math.sqrt(rise) / (kotlin.math.sqrt(rise) + kotlin.math.sqrt(drop.coerceAtLeast(0.0001f)))
    val y = if (k < tr) { val q = 1 - k / tr; a.y - rise * (1 - q * q) } else { val q = (k - tr) / (1 - tr).coerceAtLeast(0.001f); a.y - rise + drop * q * q }
    return (a.x + (b.x - a.x) * k) to y
}

/** In from the side, below the countdown, against the top step and down to where the ball belongs. */
private fun fall(edge: FloatArray, now: Int, rest: Float): List<Hop> = buildList {
    var t = 0f; add(Hop(470f, 0.55f, 0f, t, 0f))
    t += 0.52f; add(Hop((edge[0] + BALL + 3).let { if (now == 1) it.coerceAtMost(rest) else it }, 1f, 0.22f, t, 0.9f))
    for (i in 2..now) { t += 0.23f; add(Hop(if (i == now) (edge[i - 1] + BALL + 3).coerceAtMost(rest) else edge[i] - 6, i.toFloat(), 0.42f, t, 0.75f)) }
    val on = last().x; t += 0.20f; add(Hop(on + (rest - on) * 0.35f, now.toFloat(), 0.16f, t, 0.35f)); t += 0.45f; add(Hop(rest, now.toFloat(), 0f, t, 0f))
}

/** Tapped: off its step, down to the floor and out, then in again from the side. */
private fun tumble(edge: FloatArray, now: Int, rest: Float): List<Hop> = buildList {
    var t = 0f; add(Hop(rest, now.toFloat(), 0f, t, 0f)); t += 0.30f; add(Hop(rest, now.toFloat(), 0.5f, t, 0.5f)); t += 0.30f; add(Hop(edge[now] - 4, now.toFloat(), 0.35f, t, 0.5f))
    for (i in now + 1 until STEPS) { t += 0.25f; add(Hop(edge[i - 1] + 10, i.toFloat(), 0.45f, t, 0.85f)) }
    t += 0.35f; add(Hop(470f, STEPS + 0.6f, 0.4f, t, 0f)); val back = t + 0.25f; add(Hop(470f, 0.55f, 0f, back, 0f))
    fall(edge, now, rest).drop(1).forEach { add(Hop(it.x, it.y, it.up, back + it.at, it.loud)) }
}

@Composable
private fun StepRow(q: Step, next: Boolean, past: Boolean, v: TodayView, modifier: Modifier, f: Float, end: Dp, wide: Dp) {
    val skin = LocalSkin.current; val s = v.s; val m = q.m; val rings = Moments.rings(m.mark, s); val ink = if (next) Color(0xFFFFF6EC) else skin.ink; val density = LocalDensity.current
    val time = PrayerComputer.fmt(m.minute, s.use24Hour).substringBefore(' ')
    // A narrow step keeps its name, bell and time apart, whatever the size of the letters.
    val face = MaterialTheme.typography.titleMedium; val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    fun label(g: Float) = face.copy(fontSize = ((if (next) 20f else 17f) * g).sp, lineHeight = (26 * g).sp, fontWeight = if (next) FontWeight.Bold else FontWeight.Medium)
    fun clock(g: Float) = label(g).copy(fontSize = ((if (next) 24f else 19f) * g).sp, fontWeight = if (next) FontWeight.Bold else FontWeight.SemiBold, fontFeatureSettings = "tnum")
    val g = remember(time, wide, end, f, next, density, face) {
        fun w(s: String, st: androidx.compose.ui.text.TextStyle) = measurer.measure(s, st, softWrap = false, maxLines = 1).size.width / density.density
        f * ((wide - end).value - 20 - (if (rings != null) 38 else 0) - 8).div(w(m.mark.label, label(f)) + w(time, clock(f))).coerceIn(0.3f, 1f)
    }
    val name = label(g)
    Row(modifier.clickable(role = Role.Button, onClickLabel = "Open ${m.mark.label}") { v.onOpen(m.mark, q.date) }.padding(start = 20.dp, end = end), verticalAlignment = Alignment.CenterVertically) {
        Text(m.mark.label, style = name, color = ink, maxLines = 1, softWrap = false)
        if (rings != null) PlainBell(rings, m.mark.label, ink, (17 * f * density.fontScale.coerceAtMost(1.18f)).dp, Modifier.width(38.dp).fillMaxHeight()) { v.onChange(Moments.ring(m.mark, !rings, s)) }
        Spacer(Modifier.weight(1f))
        Text(time, style = clock(g), color = ink, maxLines = 1, softWrap = false)
    }
}
