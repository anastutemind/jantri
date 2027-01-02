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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.lerp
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
import com.anaskhan.jantri.core.AvoidTime
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import java.time.LocalDate
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The stone of each time, in the order of [Mark]. */
internal val stones = intArrayOf(
    R.drawable.bead_tahajjud, R.drawable.bead_sehri, R.drawable.bead_fajr, R.drawable.bead_sunrise, R.drawable.bead_dhuhr, R.drawable.bead_asr, R.drawable.bead_maghrib, R.drawable.bead_iftar, R.drawable.bead_isha,
)

private const val SMALL = 25.5f; private const val PASSED = 18.5f; private const val LARGE = 46f
/** The longest day to fit: nothing but the last Isha has passed, and nine times with three makruh ones are still to come. */
private const val LONGEST = 690f

/** One line of the page: a time with its stone, or the makruh minutes [z] with a bead of clay. */
private class Item(val date: LocalDate, val m: Moment, val z: AvoidTime? = null) {
    val key = date.toEpochDay() * 100 + m.mark.ordinal * 2 + if (z != null) 1 else 0
    val from get() = z?.from ?: m.minute
}

/** Where a line lies, from nought down, how far it has come towards being the next, and whether it has passed. */
private class Place(val y: Float, val large: Float, val past: Float)

/** A whole page: every line, the line that marks now, and the counter under it. */
private class Lay(val at: Map<Long, Place>, val now: Float, val counter: Float, val end: Float)

/** The times of a day in the order they come, each makruh stretch where it falls. */
private fun lines(date: LocalDate, s: Settings): List<Item> = Moments.of(date, s).flatMap { m -> listOfNotNull(Item(date, m), m.makruh?.let { Item(date, m, it) }) }.sortedBy { it.from }

/** The day reads down the page. What has passed stands above the line that marks now, close together; what is to come stands below it, the next time large. Only the gaps between lines give way, by [f]. */
private fun lay(all: List<Item>, minute: (Item) -> Int, next: Item, f: Float): Lay {
    val at = HashMap<Long, Place>(); var y = 0f; var now = -1f; var counter = 0f
    // What stands just above: 0 nothing, 1 a time, 2 makruh, 3 the large one, 4 the counter.
    var above = 0; var past = true
    for (q in all) {
        val mk = q.z != null; val gone = minute(q) >= (q.z?.to ?: q.m.minute); val live = mk && !gone && minute(q) >= q.from
        if (past && !gone) {
            past = false; y += when (above) { 0 -> 0f; 2 -> 38f; else -> 43f }; now = y
            if (live) { y += 35f; at[q.key] = Place(y, 0f, 0f) }
            y += 35f; counter = y; y += 42f; above = 4
            if (live) continue
        }
        val large = q === next
        y += when {
            above == 0 -> 0f
            past -> (if (mk && above == 2) 28f else if (mk || above == 2) 31f else 44f) * f
            above == 4 -> if (mk) 49f else if (large) 84f else 54f
            large -> if (above == 2) 64f else 84f
            above == 3 -> if (mk) 64f else 84f
            mk && above == 2 -> 30f * f
            mk || above == 2 -> 37f * f
            else -> 58f * f
        }
        at[q.key] = Place(y, if (large) 1f else 0f, if (gone) 1f else 0f); above = if (large) 3 else if (mk) 2 else 1
    }
    return Lay(at, now, counter, y)
}

/** The strings lie in a slight curve, as if just put down. [x] and [y] are in units of the 412 wide picture. */
private fun curve(y: Float): Float { val q = 4.46f - y / 100; return 74f + 7f * sin(q * 1.05f + 0.6f) + 3.4f * sin(q * 2.7f) }

private class Sprites(val stones: List<ImageBitmap?>, val seed: ImageBitmap?, val clay: ImageBitmap?, val cord: ImageBitmap?, val shades: List<ImageBitmap?>)

/** The words of what has passed, quiet but still easy to read on the cloth. */
internal fun gone(skin: Skin) = skin.soft.copy(alpha = if (skin.dark) 0.82f else 0.96f)

/** A stone that has passed steps back into the cloth, though its colour can still be told. */
internal fun faded(by: Float, dark: Boolean): ColorFilter? {
    if (by <= 0f) return null
    val grey = ColorMatrix().apply { setToSaturation(1 - 0.18f * by) }; val (k, add) = if (dark) (1 - 0.36f * by) to 0f else (1 - 0.42f * by) to 92f * by
    for (row in 0..2) { for (c in 0..2) grey[row, c] *= k; grey[row, 4] = add }
    return ColorFilter.colorMatrix(grey)
}

@Composable
internal fun BeadsToday(v: TodayView) {
    val s = v.s; val now = v.now; val today = now.toLocalDate(); val clock = now.hour * 60 + now.minute
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val scale = LocalDensity.current.fontScale.coerceAtLeast(1f); val page = page()
    val res = LocalContext.current.resources; val mark = nextMark(v.label)
    // The day on which the next time falls: once Isha is in, tomorrow's times come up from below.
    val date = remember(today, s, clock) { listOf(today.minusDays(1), today).firstOrNull { d -> val last = Moments.of(d, s).last().minute; last > clock + if (d == today) 0 else 1440 } ?: today.plusDays(1) }
    fun minute(q: Item) = clock + 1440 * (today.toEpochDay() - q.date.toEpochDay()).toInt()
    // Before the first time of a day the last one of the day before still stands over the line, so that now always has a neighbour on both sides.
    val day = remember(date, s) { lines(date, s) }; val last = remember(date, s) { lines(date.minusDays(1), s).last { it.z == null } }
    val all = if (day.any { minute(it) >= it.from }) day else listOf(last) + day
    val next = day.firstOrNull { it.z == null && it.m.mark == mark && minute(it) < it.m.minute } ?: day.firstOrNull { it.z == null && minute(it) < it.m.minute } ?: day.last { it.z == null }
    /** Changes whenever a line moves from one side of now to the other. */
    val state = all.fold(next.key) { h, q -> h * 31 + q.key * 3 + if (minute(q) >= (q.z?.to ?: q.m.minute)) 2 else if (q.z != null && minute(q) >= q.from) 1 else 0 }
    val sprites = remember {
        Sprites(stones.map { decode(res, it) }, decode(res, R.drawable.bead_seed), decode(res, R.drawable.bead_clay), decode(res, R.drawable.bead_cord),
            listOf(R.drawable.shade_stone, R.drawable.shade_seed, R.drawable.shade_clay, R.drawable.shade_cord).map { decode(res, it) })
    }

    BoxWithConstraints(Modifier.bleed().fillMaxWidth()) {
        val u = (maxWidth.value / 412f).coerceIn(0.84f, 1.25f); val top = v.top + 76.dp * u.coerceAtMost(1f)
        val room = (page.height - page.bar - top).value - 36f
        // Letters and stones keep one size all day. The gaps between the lines take up what is left.
        val z = (room / LONGEST).coerceIn((0.72f * (0.4f + 0.6f * scale)).coerceAtMost(u), u)
        val f = run { val a = lay(all, ::minute, next, 0f).end; val b = lay(all, ::minute, next, 1f).end - a; ((room / z - a) / b.coerceAtLeast(1f)).coerceIn(0.86f, 1.24f) }
        val target = lay(all, ::minute, next, f)
        // A time that comes passes over the line, and the line and the counter go on to the next one.
        class Scene(val state: Long, val items: List<Item>, val lay: Lay)
        val here = Scene(state, all, target); val pull = remember { Animatable(if (v.animate) 0f else 1f) }
        var settled by remember {
            val before = all.lastOrNull { it.z == null && it.date == date && minute(it) >= it.m.minute }
            mutableStateOf(if (v.animate && before != null) Scene(-1, all, lay(all, { q -> if (q.from >= before.m.minute) before.m.minute - 1 else minute(q) }, before, f)) else here)
        }
        val latest by rememberUpdatedState(here)
        LaunchedEffect(state) {
            if (settled.state != state) { pull.snapTo(0f); pull.animateTo(1f, tween(if (settled.state == -1L) 1500 else 1200, delayMillis = 350, easing = FastOutSlowInEasing)) }
            settled = latest; pull.snapTo(1f)
        }
        val p = if (settled.state == state) 1f else pull.value; val was = if (p >= 1f) here else settled
        val tall = maxOf(page.height, top + ((target.end + 36f) * z).dp + page.bar)
        fun y(at: Float): Dp = top + (at * z).dp
        fun mix(a: Float, b: Float) = a + (b - a) * p
        /** Each line with its place now, on its way from where it was. */
        class Spot(val q: Item, val at: Float, val large: Float, val past: Float, val seen: Float)
        val span = LONGEST * 0.9f
        val spots = all.map { q -> val b = target.at.getValue(q.key); val a = was.lay.at[q.key]; if (a == null) Spot(q, b.y + span * (1 - p), b.large, b.past, p) else Spot(q, mix(a.y, b.y), mix(a.large, b.large), mix(a.past, b.past), 1f) } +
            (if (p < 1f) was.items.filter { it.key !in target.at }.map { q -> val a = was.lay.at.getValue(q.key); Spot(q, a.y - span * p, a.large, a.past, 1 - p) } else emptyList())
        val line = mix(was.lay.now, target.now); val firm = f.coerceAtMost(1f)
        fun size(q: Spot) = if (q.q.z != null) 9.5f else { val r = (SMALL + (PASSED - SMALL) * q.past) * firm; r + (LARGE - r) * q.large }
        // A finger can slide a stone along the cord. It pushes the ones it meets, the names stay where they are, and the string settles when it is let go.
        val tug = remember { Animatable(0f) }; var held by remember { mutableLongStateOf(-1L) }; val scope = rememberCoroutineScope(); val play = LocalPlay.current
        fun pushed(by: Float): Pair<List<Float>, Int> {
            val order = spots.sortedBy { it.at }; val g = order.indexOfFirst { it.q.key == held }; if (g < 0 || by == 0f) return spots.map { it.at } to 0
            val at = order.map { it.at }.toFloatArray(); var met = 0
            fun near(i: Int) = minOf((size(order[i]) + size(order[i + 1])) * 1.10f, order[i + 1].at - order[i].at)
            val need = FloatArray(order.size - 1) { near(it) }
            at[g] += 74f * kotlin.math.tanh(by / 90f)
            for (i in g - 1 downTo 0) { val most = at[i + 1] - need[i]; if (at[i] > most) { at[i] = most; met++ } else break }
            for (i in g + 1 until at.size) { val least = at[i - 1] + need[i - 1]; if (at[i] < least) { at[i] = least; met++ } else break }
            return spots.map { q -> at[order.indexOf(q)] } to met
        }
        val (lies, touching) = pushed(tug.value); val met = remember { intArrayOf(0) }
        androidx.compose.runtime.SideEffect { if (touching > met[0]) play.hit(Sfx.BEADS, (0.55f + 0.12f * touching).coerceAtMost(1f)); met[0] = touching }
        // One small bead for every ten minutes still to go, five at most.
        val parts = v.left.split(":").map { it.toIntOrNull() ?: 0 }; val togo = parts[0] * 60 + parts[1] + if (parts[2] > 0) 1 else 0; val seeds = ((togo + 9) / 10).coerceIn(0, 5)

        Box(Modifier.fillMaxWidth().height(tall).clipToBounds().background(skin.base)) {
            Picture(if (skin.dark) R.drawable.tasbih_cloth else R.drawable.tasbih_cloth_light, Modifier.matchParentSize())
            Canvas(Modifier.matchParentSize()) {
                val dp = density; val wide = u * dp; val dusk = if (skin.dark) 0.92f else 0.55f
                fun x(py: Float) = curve(py / dp / u) * wide
                fun turn(py: Float) = Math.toDegrees(-atan(((x(py + 4 * dp) - x(py - 4 * dp)) / (8 * dp)).toDouble())).toFloat()
                fun put(im: ImageBitmap?, py: Float, side: Float, high: Float = side, filter: ColorFilter? = null) {
                    im ?: return; val c = Offset(x(py), py)
                    rotate(turn(py), c) { drawImage(im, dstOffset = IntOffset((c.x - side / 2).roundToInt(), (c.y - high / 2).roundToInt()), dstSize = IntSize(side.roundToInt(), high.roundToInt()), colorFilter = filter, filterQuality = FilterQuality.Medium) }
                }
                /** A shadow keeps its direction whichever way the string turns. */
                fun shade(im: ImageBitmap?, py: Float, side: Float) { im ?: return; drawImage(im, dstOffset = IntOffset((x(py) - side / 2).roundToInt(), (py - side / 2).roundToInt()), dstSize = IntSize(side.roundToInt(), side.roundToInt()), alpha = dusk, filterQuality = FilterQuality.Medium) }
                val unit = 100 * z * dp
                class Thing(val kind: Int, val at: Float, val r: Float, val i: Int = 0, val past: Float = 0f)
                val things = mutableListOf<Thing>()
                spots.forEachIndexed { i, q -> things += Thing(if (q.q.z != null) 2 else 0, y(lies[i]).toPx(), size(q) / 100 * unit, q.q.m.mark.ordinal, q.past) }
                // The small beads hang over whatever comes next, up to the line.
                val low = spots.indices.filter { spots[it].at > line && !(spots[it].q.z?.holds(minute(spots[it].q)) ?: false) }.minByOrNull { lies[it] }
                if (low != null && p >= 1f) {
                    val foot = y(lies[low]).toPx() - size(spots[low]) / 100 * unit * if (spots[low].q.z != null) 1.25f else 1.30f
                    val head = maxOf(y(line).toPx() + 9 * z * dp, spots.indices.filter { lies[it] < lies[low] }.maxOfOrNull { y(lies[it]).toPx() + size(spots[it]) / 100 * unit * 1.3f } ?: 0f)
                    val step = 16.6f * z * dp; for (i in 0 until seeds) { val py = foot - step * (i + 0.5f); if (py - step / 2 >= head) things += Thing(1, py, 0f) }
                }
                // Shadows first, so that none falls on a stone; then the cord; then the stones.
                val twist = 0.1848f * unit; var c = -twist
                while (c < size.height) {
                    // Edge to edge, to the pixel: a shadow laid twice would show as a line.
                    val a0 = c.roundToInt(); val a1 = (c + twist).roundToInt(); val side = 0.983f * unit
                    sprites.shades[3]?.let { drawImage(it, dstOffset = IntOffset((x(c + twist / 2) - side / 2).roundToInt(), a0), dstSize = IntSize(side.roundToInt(), a1 - a0), alpha = dusk, filterQuality = FilterQuality.Low) }; c += twist
                }
                things.forEach { t -> when (t.kind) { 0 -> shade(sprites.shades[0], t.at, t.r * 9.565f); 1 -> shade(sprites.shades[1], t.at, 1.4f * unit); else -> shade(sprites.shades[2], t.at, 1.8f * unit) } }
                // The line that marks now runs behind the cord, and leaves it a little room.
                val ny = y(line).toPx(); val nx = x(ny); val free = 9 * z * dp; val thick = 2 * dp
                drawRect(skin.accent, Offset(0f, ny - thick / 2), Size(nx - free, thick)); drawRect(skin.accent, Offset(nx + free, ny - thick / 2), Size(size.width - nx - free, thick))
                c = -twist; while (c < size.height) { put(sprites.cord, c, 0.1215f * unit, twist + 1.5f); c += twist }
                things.filter { it.kind != 0 }.forEach { t -> if (t.kind == 1) put(sprites.seed, t.at, 0.24f * unit) else put(sprites.clay, t.at, 0.42f * unit, filter = faded(t.past, skin.dark)) }
                things.filter { it.kind == 0 }.sortedBy { it.r }.forEach { t -> put(sprites.stones[t.i], t.at, t.r * 3.043f, filter = faded(t.past, skin.dark)) }
                drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.55f to skin.base.copy(alpha = 0.92f), 1f to skin.base, startY = size.height - page.bar.toPx() - 44.dp.toPx(), endY = size.height))
            }
            val pad = (134 * u).dp; val fit = scale.coerceAtMost(1.22f) / scale
            DayLine(v, Modifier.padding(top = v.top, start = pad, end = 16.dp))
            Box(
                Modifier.width(pad - 4.dp).fillMaxHeight().pointerInput(z, top) {
                    detectVerticalDragGestures(
                        onDragStart = { o -> held = spots.filter { it.q.z == null }.minByOrNull { abs(y(it.at).toPx() - o.y) }?.q?.key ?: -1L; scope.launch { tug.snapTo(0f) } },
                        onDragEnd = { scope.launch { val from = tug.value; var back = false; tug.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessLow)) { if (!back && value * from <= 0) { back = true; play.hit(Sfx.BEADS, 0.6f) } } } },
                        onDragCancel = { scope.launch { tug.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow)) } },
                    ) { c, dy -> c.consume(); scope.launch { tug.snapTo(tug.value + dy / density / z) } }
                },
            )
            spots.forEach { q ->
                // Passing under the place and the date, or over the line that marks now, the words fade out.
                val seen = ((y(q.at) - v.top - 42.dp) / 18.dp).coerceIn(0f, 1f) * q.seen * if (p < 1f) ((abs(q.at - line) - 18f) / 14f).coerceIn(0f, 1f) else 1f; if (seen == 0f || y(q.at) > tall) return@forEach
                val m = q.q.z
                if (m == null) BeadRow(q.q, q.large, q.past, v, y(q.at), pad, z * fit, (42 * firm).coerceAtMost(42f).dp * z, seen) else {
                    val live = m.holds(minute(q.q)); val high = 26.dp * z
                    Row(Modifier.fillMaxWidth().offset(y = y(q.at) - high / 2).height(high).alpha(seen).padding(start = pad, end = 20.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                        val st = type.bodyMedium.copy(fontSize = (14 * z * fit).sp, lineHeight = (18 * z * fit).sp, fontWeight = FontWeight.Bold); val red = lerp(if (live) skin.redSheet else skin.red, gone(skin), q.past)
                        Text(if (live) "Makruh now" else "Makruh", style = st, color = red, maxLines = 1, softWrap = false)
                        Spacer(Modifier.weight(1f).padding(horizontal = 8.dp).height(2.dp).drawBehind { drawLine(red.copy(alpha = 0.45f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))) })
                        Text(Moments.span(m, s), style = st, color = red, maxLines = 1, softWrap = false)
                    }
                }
            }
            val pill = 29.dp * z
            Box(Modifier.align(Alignment.TopEnd).padding(end = 16.dp).offset(y = y(line) - pill / 2).height(pill).background(skin.accent, CircleShape).padding(horizontal = 12.dp * z), contentAlignment = Alignment.Center) {
                Text("Now ${PrayerComputer.fmt(clock, s.use24Hour).substringBefore(' ')}", style = type.bodyMedium.copy(fontSize = (15 * z * fit).sp, lineHeight = (18 * z * fit).sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = skin.onKey, maxLines = 1, softWrap = false)
            }
            // The counter fades while the line goes on and comes back with the new time.
            val more = scale * fit - 1; val left = short(v.left); val size = (if (left.length <= 5) 70f else if (left.length == 7) 66f else 58f) * z / scale * (1 - 0.45f * more)
            Box(Modifier.graphicsLayer { alpha = if (p >= 1f) 1f else ((p - 0.86f) / 0.14f).coerceIn(0f, 1f) }) {
                val word = 44.dp * z; val figures = 84.dp * z
                Box(Modifier.padding(start = pad).offset(y = y(target.counter) - word / 2).height(word), contentAlignment = Alignment.CenterStart) { Text(v.label, style = type.titleMedium.copy(fontSize = (22 * z * fit * (25f / (v.label.length * (scale * fit)).coerceAtLeast(25f))).sp, lineHeight = (27 * z * fit).sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp), color = skin.accent, maxLines = 1, softWrap = false) }
                Box(Modifier.padding(start = pad).offset(x = (-2).dp, y = y(target.counter + 42f + 20f * more) - figures / 2).height(figures), contentAlignment = Alignment.CenterStart) {
                    Figures(left, TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.SemiBold, fontSize = size.sp, lineHeight = (size * 0.88f).sp, letterSpacing = (-size * 0.02f).sp), Modifier, skin.ink)
                }
            }
        }
    }
}

@Composable
private fun BeadRow(b: Item, large: Float, past: Float, v: TodayView, at: Dp, pad: Dp, f0: Float, tall: Dp, seen: Float) {
    val skin = LocalSkin.current; val s = v.s; val m = b.m; val rings = Moments.rings(m.mark, s); val ink = lerp(lerp(skin.ink, gone(skin), past), skin.accent, large)
    val time = PrayerComputer.fmt(m.minute, s.use24Hour).substringBefore(' ')
    // The large stone's line keeps to the page, however long its name and large the phone's letters.
    val f = f0 * (1 - large * (1 - (13.6f / (m.mark.label.length + time.length)).coerceAtMost(1f) / LocalDensity.current.fontScale.coerceIn(1f, 1.22f)))
    val name = MaterialTheme.typography.bodyLarge.copy(fontSize = ((20 + 9 * large - 2 * past) * f).sp, lineHeight = ((26 + 10 * large) * f).sp, fontWeight = if (large > 0.5f) FontWeight.Bold else FontWeight.Medium, letterSpacing = 0.sp)
    val high = tall + (10 * large).dp
    Row(
        Modifier.fillMaxWidth().offset(y = at - high / 2).height(high).alpha(seen).padding(start = pad + (12 * large).dp, end = 8.dp).clickable(role = Role.Button, onClickLabel = "Open ${m.mark.label}") { v.onOpen(m.mark, b.date) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(m.mark.label, style = name, color = ink, maxLines = 1, softWrap = false)
        Spacer(Modifier.weight(1f))
        Text(time, style = name.copy(fontSize = ((22 + 7 * large - 2 * past) * f).sp, fontWeight = if (past > 0.5f) FontWeight.Medium else FontWeight.Bold), color = ink, maxLines = 1, softWrap = false)
        if (rings != null) PlainBell(rings, m.mark.label, ink, (19 + 2 * large - past).dp, Modifier.width(42.dp).fillMaxHeight()) { v.onChange(Moments.ring(m.mark, !rings, s)) } else Spacer(Modifier.width(42.dp))
    }
}
