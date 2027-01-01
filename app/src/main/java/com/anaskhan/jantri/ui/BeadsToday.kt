package com.anaskhan.jantri.ui

import kotlin.math.abs
import kotlinx.coroutines.launch
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.PrayerComputer
import java.time.LocalDate
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The stone of each time, in the order of [Mark]. */
internal val stones = intArrayOf(
    R.drawable.bead_tahajjud, R.drawable.bead_sehri, R.drawable.bead_fajr, R.drawable.bead_sunrise, R.drawable.bead_dhuhr, R.drawable.bead_asr, R.drawable.bead_maghrib, R.drawable.bead_iftar, R.drawable.bead_isha,
)

private const val STEP = 58f; private const val CLAY = 14f; private const val LIFT = 26f; private const val GAP = 128f; private const val SMALL = 25.5f; private const val LARGE = 46f
/** From the first stone to the last, with one of them large and the counter under it. */
private const val STRING = 8 * STEP + 3 * CLAY + LIFT + GAP

/** One stone of one day, somewhere on the string. */
private class Bead(val m: Moment, val date: LocalDate)

/** Where the stones of a day lie, top down from nought, once [next] of them have come down. The last time of the day is at the top. */
private class Lay(val y: FloatArray, val counter: Float)

private fun lay(day: List<Bead>, next: Int): Lay {
    val y = FloatArray(day.size); var at = 0f; var counter = 0f
    for (i in day.indices.reversed()) {
        if (i == next && i < day.size - 1) at += LIFT
        y[i] = at
        val tail = if (day[i].m.makruh != null) CLAY else 0f
        if (i == next) { counter = at + 53f + tail; at += STEP + GAP + tail } else at += STEP + tail
    }
    return Lay(y, counter)
}

/** The strings lie in a slight curve, as if just put down. [x] and [y] are in units of the 412 wide picture. */
private fun curve(y: Float): Float { val q = 4.46f - y / 100; return 74f + 7f * sin(q * 1.05f + 0.6f) + 3.4f * sin(q * 2.7f) }

private class Sprites(val stones: List<ImageBitmap?>, val seed: ImageBitmap?, val clay: ImageBitmap?, val cord: ImageBitmap?, val tassel: ImageBitmap?, val shades: List<ImageBitmap?>)

@Composable
internal fun BeadsToday(v: TodayView) {
    val s = v.s; val now = v.now; val today = now.toLocalDate(); val minute = now.hour * 60 + now.minute
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val scale = LocalDensity.current.fontScale.coerceAtLeast(1f); val page = page()
    val res = LocalContext.current.resources; val mark = nextMark(v.label)
    fun beads(date: LocalDate): List<Bead> {
        val all = Moments.of(date, s).toMutableList(); val a = all.indexOfFirst { it.mark == Mark.MAGHRIB }
        // On a fast the counter runs straight to iftar, so its stone hangs under Maghrib's and the two come down together.
        if (mark == Mark.IFTAR && minute < all[a].minute) { val m = all.removeAt(a); all.add(a + 1, m) }
        return all.map { Bead(it, date) }
    }
    // The string of the day on which the next time falls: once Isha is in, tomorrow's comes down.
    val date = remember(today, s, minute) { listOf(today.minusDays(1), today).firstOrNull { d -> val last = Moments.of(d, s).last().minute; last > minute + if (d == today) 0 else 1440 } ?: today.plusDays(1) }
    val day = remember(date, s, mark == Mark.IFTAR) { beads(date) }; val before = remember(date, s) { beads(date.minusDays(1)) }
    val next = day.indexOfFirst { it.m.mark == mark }.coerceAtLeast(0)
    val here = (date.toEpochDay() * 9).toInt() + next
    // The string is pulled down a stone when a time comes, and once when the page opens.
    var from by remember { mutableIntStateOf(if (v.animate) here - 1 else here) }; var to by remember { mutableIntStateOf(here) }
    val pull = remember { Animatable(if (v.animate) 0f else 1f) }
    LaunchedEffect(here) {
        if (here != to) { from = to; to = here; pull.snapTo(0f) }
        if (pull.value < 1f) pull.animateTo(1f, tween(if (from == here - 1) 1900 else 1200, delayMillis = 350, easing = FastOutSlowInEasing))
    }
    val sprites = remember {
        Sprites(stones.map { decode(res, it) }, decode(res, R.drawable.bead_seed), decode(res, R.drawable.bead_clay), decode(res, R.drawable.bead_cord), decode(res, R.drawable.bead_tassel),
            listOf(R.drawable.shade_stone, R.drawable.shade_seed, R.drawable.shade_clay, R.drawable.shade_cord, R.drawable.shade_tassel).map { decode(res, it) })
    }
    // Until the pull has begun the string still lies as it did, and once it is over the old one is gone.
    val p = if (here != to) 0f else pull.value; val old = if (p >= 1f) to else if (here != to) to else from
    val a = Math.floorMod(old, 9); val crossing = Math.floorDiv(old, 9) != Math.floorDiv(here, 9)
    val target = lay(day, next)

    BoxWithConstraints(Modifier.bleed().fillMaxWidth()) {
        val u = (maxWidth.value / 412f).coerceIn(0.84f, 1.25f); val top = v.top + 74.dp * u.coerceAtMost(1f)
        val room = (page.height - page.bar - top).value - 34f
        // Stones, rows and gaps shrink together on a short phone and spread on a tall one.
        val k = (room / STRING).coerceIn(0.74f * (0.4f + 0.6f * scale), 1.18f * u); val z = minOf(u, k * 1.04f)
        val tall = maxOf(page.height, top + (STRING * k).dp + 34.dp + page.bar)
        fun y(at: Float): Dp = top + (at * k).dp
        val span = STRING + 190f
        /** Each stone of a string with its place, its size and how far it has come towards being the next. */
        class Spot(val b: Bead, val i: Int, val at: Float, val large: Float)
        val spots: List<Spot> = if (!crossing) {
            val was = lay(day, a); day.indices.map { i -> Spot(day[i], i, was.y[i] + (target.y[i] - was.y[i]) * p, if (i == next) (if (i == a) 1f else p) else if (i == a) 1 - p else 0f) }
        } else {
            val was = lay(before, a.coerceAtMost(before.size - 1))
            day.indices.map { i -> Spot(day[i], i, target.y[i] - span * (1 - p), if (i == next) 1f else 0f) } + before.indices.map { i -> Spot(before[i], i, was.y[i] + span * p, if (i == a) 1f else 0f) }
        }
        // A finger can slide a stone along the cord. It pushes the ones it meets, the names stay where they are, and the string settles when it is let go.
        val tug = remember { Animatable(0f) }; var held by remember { mutableIntStateOf(-1) }; val scope = rememberCoroutineScope(); val play = LocalPlay.current
        fun size(q: Spot) = (SMALL + (LARGE - SMALL) * q.large) * z / k * 1.10f
        fun pushed(by: Float): Pair<List<Float>, Int> {
            val order = spots.sortedBy { it.at }; val g = order.indexOfFirst { it.b.m.mark.ordinal == held && it.b.date == date }; if (g < 0 || by == 0f) return spots.map { it.at } to 0
            val at = order.map { it.at }.toFloatArray(); at[g] += 74f * kotlin.math.tanh(by / 90f); var met = 0
            for (i in g - 1 downTo 0) { val most = at[i + 1] - size(order[i]) - size(order[i + 1]) - if (order[i].b.m.makruh != null) CLAY * 0.7f else 0f; if (at[i] > most) { at[i] = most; met++ } else break }
            for (i in g + 1 until at.size) { val least = at[i - 1] + size(order[i]) + size(order[i - 1]) + if (order[i - 1].b.m.makruh != null) CLAY * 0.7f else 0f; if (at[i] < least) { at[i] = least; met++ } else break }
            return spots.map { q -> at[order.indexOf(q)] } to met
        }
        val (lies, touching) = pushed(tug.value); val met = remember { intArrayOf(0) }
        androidx.compose.runtime.SideEffect { if (touching > met[0]) play.hit(Sfx.BEADS, (0.55f + 0.12f * touching).coerceAtMost(1f)); met[0] = touching }
        val counter = target.counter
        // One small bead for every ten minutes still to go, five at most.
        val parts = v.left.split(":").map { it.toIntOrNull() ?: 0 }; val togo = parts[0] * 60 + parts[1] + if (parts[2] > 0) 1 else 0; val seeds = ((togo + 9) / 10).coerceIn(0, 5)

        Box(Modifier.fillMaxWidth().height(tall).clipToBounds().background(skin.base)) {
            Picture(if (skin.dark) R.drawable.tasbih_cloth else R.drawable.tasbih_cloth_light, Modifier.matchParentSize())
            Canvas(Modifier.matchParentSize()) {
                val dp = density; val wide = u * dp; val dusk = if (skin.dark) 0.92f else 0.55f
                fun x(py: Float) = curve(py / dp / k.coerceAtLeast(0.01f)) * wide
                fun turn(py: Float) = Math.toDegrees(-atan(((x(py + 4 * dp) - x(py - 4 * dp)) / (8 * dp)).toDouble())).toFloat()
                fun put(im: ImageBitmap?, py: Float, side: Float, high: Float = side, drop: Float = 0f, alpha: Float = 1f) {
                    im ?: return; val c = Offset(x(py), py)
                    rotate(turn(py), c) { drawImage(im, dstOffset = IntOffset((c.x - side / 2).roundToInt(), (c.y + drop - high / 2).roundToInt()), dstSize = IntSize(side.roundToInt(), high.roundToInt()), alpha = alpha, filterQuality = FilterQuality.Medium) }
                }
                /** A shadow keeps its direction whichever way the string turns. */
                fun shade(im: ImageBitmap?, py: Float, side: Float, high: Float = side, drop: Float = 0f) { im ?: return; drawImage(im, dstOffset = IntOffset((x(py) - side / 2).roundToInt(), (py + drop - high / 2).roundToInt()), dstSize = IntSize(side.roundToInt(), high.roundToInt()), alpha = dusk, filterQuality = FilterQuality.Medium) }
                val unit = 100 * z * dp
                class Thing(val kind: Int, val at: Float, val r: Float, val i: Int = 0)
                val things = mutableListOf<Thing>()
                val moved = spots.indices.map { Spot(spots[it].b, spots[it].i, lies[it], spots[it].large) }
                moved.forEach { q ->
                    val r = (SMALL + (LARGE - SMALL) * q.large) / 100 * unit; val py = y(q.at).toPx()
                    things += Thing(0, py, r, q.b.m.mark.ordinal)
                    if (q.b.m.makruh != null) things += Thing(2, py + r + (10.5f * z) * dp, 0f)
                }
                val end = moved.maxBy { it.at }.let { y(it.at + if (it.large > 0.5f) STEP + GAP - 14 else 46f + if (it.b.m.makruh != null) CLAY else 0f).toPx() }
                // The small beads hang between the counter's stone and the one that came down last.
                val near = moved.filter { it.b.date == date }.maxByOrNull { it.large }
                if (near != null) for (i in 0 until seeds) {
                    val low = moved.filter { it.at > near.at && it.b.date == near.b.date }.minByOrNull { it.at }?.let { y(it.at).toPx() - SMALL / 100 * unit * 1.36f } ?: (end - 22 * z * dp)
                    val high = y(near.at).toPx() + LARGE / 100 * unit * 1.30f + if (near.b.m.makruh != null) 17 * z * dp else 0f
                    val step = minOf((low - high) / 5.1f, 16.6f * z * dp); val py = low - step * (i + 0.5f); if (py > high) things += Thing(1, py, 0f)
                }
                val first = moved.minBy { it.at }.let { y(it.at).toPx() - (SMALL + (LARGE - SMALL) * it.large) / 100 * unit * 1.4f }
                var up = first - 8 * z * dp; while (up > -20 * dp) { things += Thing(1, up, 0f); up -= 16.6f * z * dp }
                // Shadows first, so that none falls on a stone; then the cord; then the stones.
                val twist = 0.1848f * unit; var c = -twist
                while (c < end) {
                    // Edge to edge, to the pixel: a shadow laid twice would show as a line.
                    val a0 = c.roundToInt(); val a1 = (c + twist).roundToInt(); val side = 0.983f * unit
                    sprites.shades[3]?.let { drawImage(it, dstOffset = IntOffset((x(c + twist / 2) - side / 2).roundToInt(), a0), dstSize = IntSize(side.roundToInt(), a1 - a0), alpha = dusk, filterQuality = FilterQuality.Low) }; c += twist
                }
                shade(sprites.shades[4], end, 3.2f * unit, drop = 0.8f * unit)
                things.forEach { t -> when (t.kind) { 0 -> shade(sprites.shades[0], t.at, t.r * 9.565f); 1 -> shade(sprites.shades[1], t.at, 1.4f * unit); else -> shade(sprites.shades[2], t.at, 1.8f * unit) } }
                c = -twist; while (c < end) { put(sprites.cord, c, 0.1215f * unit, twist + 1.5f); c += twist }
                put(sprites.tassel, end, unit, 2 * unit, drop = 0.8f * unit)
                things.filter { it.kind != 0 }.forEach { t -> if (t.kind == 1) put(sprites.seed, t.at, 0.24f * unit) else put(sprites.clay, t.at, 0.44f * unit) }
                things.filter { it.kind == 0 }.sortedBy { it.r }.forEach { t -> put(sprites.stones[t.i], t.at, t.r * 3.043f) }
                drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.55f to skin.base.copy(alpha = 0.92f), 1f to skin.base, startY = size.height - page.bar.toPx() - 44.dp.toPx(), endY = size.height))
            }
            val pad = (134 * u).dp;  val fit = scale.coerceAtMost(1.22f) / scale
            DayLine(v, Modifier.padding(top = v.top, start = pad, end = 16.dp))
            Box(
                Modifier.width(pad - 4.dp).fillMaxHeight().pointerInput(k, top) {
                    detectVerticalDragGestures(
                        onDragStart = { o -> val g = spots.filter { it.b.date == date }.minByOrNull { abs(y(it.at).toPx() - o.y) }; held = g?.b?.m?.mark?.ordinal ?: -1; scope.launch { tug.snapTo(0f) } },
                        onDragEnd = { scope.launch { val from = tug.value; var back = false; tug.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessLow)) { if (!back && value * from <= 0) { back = true; play.hit(Sfx.BEADS, 0.6f) } } } },
                        onDragCancel = { scope.launch { tug.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow)) } },
                    ) { c, dy -> c.consume(); scope.launch { tug.snapTo(tug.value + dy / density / k) } }
                },
            )
            spots.forEach { q ->
                val r = (SMALL + (LARGE - SMALL) * q.large) * z
                // Passing under the place and the date, a line fades out.
                val seen = ((y(q.at) - v.top - 42.dp) / 18.dp).coerceIn(0f, 1f); if (seen == 0f || y(q.at) > tall) return@forEach
                BeadRow(q.b, q.large, v, y(q.at), pad, z * fit, 40.dp * z, Modifier.alpha(seen))
                q.b.m.makruh?.let { m ->
                    val live = q.b.date == today && m.holds(minute); val at = y(q.at) + (r + 10.5f * z).dp; val tall2 = 22.dp * z
                    Row(Modifier.fillMaxWidth().alpha(seen).offset(y = at - tall2 / 2).height(tall2).padding(start = pad, end = 20.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                        val st = type.bodyMedium.copy(fontSize = (14 * z * fit).sp, lineHeight = (18 * z * fit).sp, fontWeight = FontWeight.Bold); val red = if (live) skin.redSheet else skin.red
                        Text(if (live) "Makruh now" else "Makruh", style = st, color = red, maxLines = 1, softWrap = false)
                        Spacer(Modifier.weight(1f).padding(horizontal = 8.dp).height(2.dp).drawBehind { drawLine(red.copy(alpha = 0.45f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))) })
                        Text(Moments.span(m, s), style = st, color = red, maxLines = 1, softWrap = false)
                    }
                }
            }
            // The counter fades while the string runs and comes back with the new time.
            val left = short(v.left); val size = (if (left.length <= 5) 80f else if (left.length == 7) 66f else 58f) * z / scale
            Column(Modifier.padding(start = pad).offset(y = y(counter) - (6 * z).dp).graphicsLayer { alpha = if (p >= 1f) 1f else ((p - 0.86f) / 0.14f).coerceIn(0f, 1f) }) {
                Figures(left, TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.SemiBold, fontSize = size.sp, lineHeight = (size * 0.88f).sp, letterSpacing = (-size * 0.02f).sp), Modifier.offset(x = (-3).dp), skin.ink)
                Text("until this bead comes down", style = type.bodyMedium.copy(fontSize = (16 * z * fit).sp, lineHeight = (20 * z * fit).sp), color = skin.soft, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun BeadRow(b: Bead, large: Float, v: TodayView, at: Dp, pad: Dp, f0: Float, tall: Dp, modifier: Modifier) {
    val skin = LocalSkin.current; val s = v.s; val m = b.m; val rings = Moments.rings(m.mark, s); val ink = androidx.compose.ui.graphics.lerp(skin.ink, skin.accent, large)
    val time = PrayerComputer.fmt(m.minute, s.use24Hour).substringBefore(' ')
    // The large stone's line keeps to the page, however long its name and large the phone's letters.
    val f = f0 * (1 - large * (1 - (13.6f / (m.mark.label.length + time.length)).coerceAtMost(1f) / LocalDensity.current.fontScale.coerceIn(1f, 1.22f)))
    val name = MaterialTheme.typography.bodyLarge.copy(fontSize = ((20 + 9 * large) * f).sp, lineHeight = ((26 + 10 * large) * f).sp, fontWeight = if (large > 0.5f) FontWeight.Bold else FontWeight.Medium, letterSpacing = 0.sp)
    val high = tall + (10 * large).dp
    Row(
        modifier.fillMaxWidth().offset(y = at - high / 2).height(high).padding(start = pad + (12 * large).dp, end = 8.dp).clickable(role = Role.Button, onClickLabel = "Open ${m.mark.label}") { v.onOpen(m.mark, b.date) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(m.mark.label, style = name, color = ink, maxLines = 1, softWrap = false)
        Spacer(Modifier.weight(1f))
        Text(time, style = name.copy(fontSize = ((22 + 7 * large) * f).sp, fontWeight = FontWeight.Bold), color = ink, maxLines = 1, softWrap = false)
        if (rings != null) PlainBell(rings, m.mark.label, ink, (19 + 2 * large).dp, Modifier.width(42.dp).fillMaxHeight()) { v.onChange(Moments.ring(m.mark, !rings, s)) } else Spacer(Modifier.width(42.dp))
    }
}
