package com.anaskhan.jantri.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Design
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// The wall of the print page. The sheet that will be printed hangs on it, in a way of its own in every design, and is printed there.

/** Everything on the wall is measured in parts of the sheet: it is [WIDE] of them across. */
private const val WIDE = 260f

/** The room a design's things need around the sheet, in the same parts: above, below, left and right. */
internal class Around(val top: Float, val foot: Float, val left: Float, val right: Float)

internal fun around(d: Design) = when (d) {
    Design.ZAMEEN -> Around(38f, 21f, 18f, 18f)
    Design.TASBIH -> Around(38f, 73f, 54f, 54f)
    Design.ZEENA -> Around(32f, 12f, 12f, 132f)
    Design.SAAYA -> Around(40f, 18f, 24f, 24f)
    Design.SAAHUL -> Around(38f, 66f, 28f, 62f)
}

/** Where the sheet goes: as large as [room] allows with its [tall] shape and the things around it, in the middle of what is left. */
internal fun hang(d: Design, room: Rect, tall: Float): Rect {
    val a = around(d)
    val u = min(room.width / (WIDE + a.left + a.right), room.height / (WIDE * tall + a.top + a.foot)).coerceAtLeast(0.01f)
    val x = room.left + (room.width - (WIDE + a.left + a.right) * u) / 2 + a.left * u
    val y = room.top + (room.height - (WIDE * tall + a.top + a.foot) * u) / 2 + a.top * u
    return Rect(Offset(x, y), Size(WIDE * u, WIDE * tall * u))
}

/** How a printing stands. [part] is how much of the sheet is printed, [ready] how far the page has gone from hanging finished, nought, to printing, one. */
internal class Press(val part: Float, val ready: Float) {
    /** For a sheet that folds or rolls away by itself: how much of it is out. */
    val out get() = maxOf(part, 1f - ready)
    val still get() = ready <= 0f
}

/** The pictures a design's wall is put together from. */
private class Props(private val of: Map<Int, ImageBitmap>) { operator fun get(id: Int) = of[id] }

private fun parts(d: Design, dark: Boolean) = listOf(R.drawable.wall_cast, R.drawable.wall_shade) + when (d) {
    Design.ZAMEEN -> listOf(R.drawable.wall_rail_z, R.drawable.wall_foot_z)
    Design.TASBIH -> listOf(R.drawable.wall_rail_t, R.drawable.wall_foot_t, R.drawable.wall_string, R.drawable.wall_beads)
    Design.ZEENA -> if (dark) listOf(R.drawable.wall_shelf, R.drawable.wall_step, R.drawable.wall_step_red, R.drawable.wall_ball) else listOf(R.drawable.wall_shelf_light, R.drawable.wall_step_light, R.drawable.wall_step_red_light, R.drawable.wall_ball_light)
    Design.SAAYA -> listOf(R.drawable.wall_pin, R.drawable.wall_hand)
    Design.SAAHUL -> if (dark) listOf(R.drawable.wall_roll, R.drawable.wall_batten, R.drawable.wall_weight) else listOf(R.drawable.wall_roll_light, R.drawable.wall_batten_light, R.drawable.wall_weight_light)
}

private val Blank = Color(0xFFFBF8F1)

/**
 * The wall with the sheet on it. [sheet] is the page as it will print, or nothing while it is being drawn; [place] is read only
 * while drawing, so a printing redraws the wall and lays nothing out again. [swipe] moves the sheet with a finger.
 */
@Composable
internal fun PrintWall(sheet: ImageBitmap?, place: () -> Rect, press: () -> Press, says: String, modifier: Modifier = Modifier, swipe: Modifier = Modifier) {
    val skin = LocalSkin.current; val d = skin.design; val dark = skin.dark; val res = LocalContext.current.resources
    val props by produceState<Props?>(null, d, dark) { value = withContext(Dispatchers.Default) { Props(parts(d, dark).mapNotNull { id -> decode(res, id)?.let { id to it } }.toMap()) } }
    val p = props
    Box(modifier.fillMaxSize()) {
        if (d == Design.ZAMEEN) Picture(if (dark) R.drawable.wall_night else R.drawable.wall_day, Modifier.fillMaxSize(), androidx.compose.ui.layout.ContentScale.FillBounds)
        if (p == null) return@Box
        val path = remember { Path() }
        Canvas(Modifier.fillMaxSize()) { val r = place(); if (r.width > 1) Wall(this, p, r, press(), path, dark).behind(d) }
        // A swipe carries the sheet with what it hangs from, where that belongs to the sheet.
        Canvas(Modifier.fillMaxSize().then(swipe).semantics { contentDescription = says }) { val r = place(); if (r.width > 1) Wall(this, p, r, press(), path, dark).sheet(d, sheet) }
        Canvas(Modifier.fillMaxSize()) { val r = place(); if (r.width > 1) Wall(this, p, r, press(), path, dark).front(d) }
        if (d == Design.ZAMEEN) Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) { val r = place(); if (r.width > 1) Wall(this, p, r, press(), path, dark).daybreak() }
    }
}

private fun mix(a: Float, b: Float, k: Float) = a + (b - a) * k
private fun ease(k: Float): Float { val x = k.coerceIn(0f, 1f); return x * x * (3 - 2 * x) }

private class Wall(private val s: DrawScope, private val props: Props, private val r: Rect, private val press: Press, private val path: Path, private val dark: Boolean) {
    private val u = r.width / WIDE

    /** A picture of [w] by [h] parts with its corner at [x], [y] parts from the sheet's own. */
    private fun put(id: Int, x: Float, y: Float, w: Float, h: Float, from: Offset = r.topLeft, alpha: Float = 1f) {
        val b = props[id] ?: return; val l = from.x + x * u; val t = from.y + y * u
        s.image(b, IntOffset.Zero, IntSize(b.width, b.height), l, t, l + w * u, t + h * u, alpha)
    }

    /** The sheet's shadow on the wall, for a sheet of any height: its ends keep their shape and the middle stretches. */
    private fun cast(high: Float, alpha: Float = 1f) {
        val b = props[R.drawable.wall_cast] ?: return; val k = b.width / 320f; val head = (80 * k).roundToInt(); val foot = (100 * k).roundToInt()
        val l = r.left - 20 * u; val e = l + 320 * u; val t = r.top - 20 * u; val end = t + 60 * u + high
        // A short sheet has no middle; its ends then shrink together.
        val fit = min(1f, (high + 60 * u) / (180 * u)); val a = (t + 80 * u * fit).roundToInt().toFloat(); val z = (end - 100 * u * fit).roundToInt().toFloat()
        s.image(b, IntOffset.Zero, IntSize(b.width, head), l, t, e, a, alpha)
        if (z > a) s.image(b, IntOffset(0, head), IntSize(b.width, b.height - head - foot), l, a, e, z, alpha)
        s.image(b, IntOffset(0, b.height - foot), IntSize(b.width, foot), l, z, e, end, alpha)
    }
    private fun paper(high: Float = r.height) = s.drawRect(Blank, r.topLeft, Size(r.width, high))
    private fun print(b: ImageBitmap?, alpha: Float = 1f) { if (b != null && alpha > 0f) s.image(b, IntOffset.Zero, IntSize(b.width, b.height), r.left, r.top, r.right, r.bottom, alpha) }
    /** The light on a sheet that hangs a little hollow. */
    private fun shade(high: Float = r.height) { props[R.drawable.wall_shade]?.let { s.image(it, IntOffset.Zero, IntSize(it.width, it.height), r.left, r.top, r.right, r.top + high, 1f) } }

    fun behind(d: Design) { if (d == Design.ZEENA) stairs() }

    fun sheet(d: Design, b: ImageBitmap?) {
        when (d) {
            Design.ZAMEEN, Design.TASBIH, Design.SAAYA -> {
                cast(r.height); paper()
                if (!press.still) s.clipRect(r.left, r.top, r.right, r.bottom) {
                    when (d) {
                        Design.ZAMEEN -> { val (q, n) = line(); half(q - 2 * u, n); clipPath(path) { print(b) } }
                        Design.TASBIH -> clipRect(r.left, r.top, r.right, string()) { print(b) }
                        else -> if (press.part >= 1f) print(b) else { sector(); clipPath(path) { print(b) } }
                    }
                }
                print(b, if (press.still) 1f else 1f - press.ready)
                shade()
                // The rods hold the paper by its very edge, so that nothing on it is hidden.
                if (d == Design.ZAMEEN) { put(R.drawable.wall_rail_z, -16f, -44.8f, 306f, 60f); put(R.drawable.wall_foot_z, -16f, -7.5f, 306f, 36f, r.bottomLeft) }
                if (d == Design.TASBIH) { put(R.drawable.wall_rail_t, -16f, -44.8f, 306f, 60f); put(R.drawable.wall_foot_t, -16f, -7.5f, 306f, 36f, r.bottomLeft) }
            }
            Design.ZEENA -> folds(b)
            Design.SAAHUL -> {
                val high = (r.height * press.out).coerceAtLeast(10 * u); cast(high)
                if (b != null) { val top = (b.height * (1 - high / r.height)).roundToInt().coerceIn(0, b.height - 1); s.image(b, IntOffset(0, top), IntSize(b.width, b.height - top), r.left, r.top, r.right, r.top + high, 1f) } else paper(high)
                shade(high)
                put(if (dark) R.drawable.wall_batten else R.drawable.wall_batten_light, -14f, -5.9f, 298f, 70f, Offset(r.left, r.top + high))
            }
        }
    }

    fun front(d: Design) {
        when (d) {
            Design.TASBIH -> beads()
            Design.ZEENA -> shelf()
            Design.SAAYA -> { hand(); put(R.drawable.wall_pin, 114f, -21f, 36f, 36f) }
            Design.SAAHUL -> weight()
            Design.ZAMEEN -> Unit
        }
    }

    // Zameen: the line between day and night goes across the sheet, and where it is day the print is there.

    /** How far the line has gone, along the way it goes, and that way. */
    private fun line(): Pair<Float, Offset> {
        val a = 24f / 180f * PI.toFloat(); val n = Offset(cos(a), -sin(a)); fun q(o: Offset) = o.x * n.x + o.y * n.y
        return mix(q(r.bottomLeft) - 12 * u, q(r.topRight) + 12 * u, press.part) to n
    }
    /** All that lies before [q] along [n]. */
    private fun half(q: Float, n: Offset) {
        val far = s.size.width + s.size.height; val o = Offset(n.x * q, n.y * q); val t = Offset(-n.y, n.x) * far; val a = o + t; val b = o - t; val c = b - n * (2 * far); val e = a - n * (2 * far)
        path.reset(); path.moveTo(a.x, a.y); path.lineTo(b.x, b.y); path.lineTo(c.x, c.y); path.lineTo(e.x, e.y); path.close()
    }
    fun daybreak() {
        if (press.still) return
        val (q, n) = line(); val o = Offset(n.x * q, n.y * q); val k = press.ready; val night = if (dark) Color(0xFF050B1C) else Color(0xFF14264A); val deep = if (dark) 0.58f else 0.46f
        fun band(from: Float, to: Float, vararg c: Pair<Float, Color>) = Brush.linearGradient(*c, start = o + n * (from * u), end = o + n * (to * u))
        // Night lies on the sheet, and more thinly on the wall around it.
        fun dark(most: Float) = band(-16f, 22f, 0f to night.copy(alpha = 0f), 0.45f to night.copy(alpha = most * 0.55f * k), 1f to night.copy(alpha = most * k))
        s.clipRect(r.left, r.top, r.right, r.bottom, androidx.compose.ui.graphics.ClipOp.Difference) { drawRect(dark(deep * if (dark) 0.6f else 0.3f)) }
        s.clipRect(r.left, r.top, r.right, r.bottom) { drawRect(dark(deep)) }
        // Near the line the air itself is lit: gold on the day's side, red on the night's.
        val red = Color(0xFFE0531A); val gold = Color(0xFFFFB46A); val core = Color(0xFFFFE3BC)
        s.drawRect(band(-64f, 52f, 0f to gold.copy(alpha = 0f), 0.30f to gold.copy(alpha = 0.10f * k), 0.50f to gold.copy(alpha = 0.46f * k), 0.545f to core.copy(alpha = 0.86f * k), 0.575f to gold.copy(alpha = 0.62f * k), 0.66f to red.copy(alpha = 0.34f * k), 0.82f to red.copy(alpha = 0.10f * k), 1f to red.copy(alpha = 0f)))
        // It fades before it reaches the words at the top of the page and the sheet of buttons.
        val top = r.top - 33 * u; val foot = r.bottom + 16 * u
        s.drawRect(Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = top - 12 * u, endY = top + 40 * u), blendMode = BlendMode.DstIn)
        s.drawRect(Brush.verticalGradient(0f to Color.Black, 1f to Color.Transparent, startY = foot - 30 * u, endY = foot + 62 * u), blendMode = BlendMode.DstIn)
    }

    // Tasbih: a string of beads rolls down the sheet, and then hangs under it.

    /** Where the middle of the string is. Finished, it hangs a little under the sheet's foot. */
    private fun string() = mix(r.bottom + 27 * u, mix(r.top + 8 * u, r.bottom, press.part), ease(press.ready))
    private fun beads() {
        val y = string(); val at = Offset(r.left, y)
        // Two short cords carry it while it hangs.
        val cords = ((y - r.bottom) / (27 * u)).coerceIn(0f, 1f)
        if (cords > 0f) for (x in floatArrayOf(-3f, 263f)) { val cx = r.left + x * u
            s.drawLine(Color.Black.copy(alpha = 0.16f * cords), Offset(cx + 6 * u, r.bottom + 11 * u), Offset(cx + 7 * u, y + 5 * u), 3.2f * u, StrokeCap.Round)
            s.drawLine(Color(0xFF6E2A1E).copy(alpha = cords), Offset(cx, r.bottom + 7 * u), Offset(cx, y), 2.9f * u, StrokeCap.Round); s.drawLine(Color(0xFF9C4534).copy(alpha = cords), Offset(cx - 0.45f * u, r.bottom + 7 * u), Offset(cx - 0.45f * u, y), 1.3f * u, StrokeCap.Round) }
        put(R.drawable.wall_string, -52f, -22f, 364f, 72f, at)
        val b = props[R.drawable.wall_beads] ?: return
        // A bead is about 74 parts round, so that is one full turn.
        val turn = (y - r.top) / (74 * u); val i = ((turn - floor(turn)) * TURNS).toInt().coerceIn(0, TURNS - 1); val high = b.height / TURNS
        s.image(b, IntOffset(0, i * high), IntSize(b.width, high), r.left - 4 * u, y - 19 * u, r.right + 4 * u, y + 19 * u, 1f)
    }

    // Zeena: the sheet is folded like stairs and falls open a fold at a time, while the ball comes down beside it.

    private fun fold(j: Int) = ease((press.out * FOLDS - j).coerceIn(0f, 1f))
    private fun folds(b: ImageBitmap?) {
        val full = r.height / FOLDS; var y = r.top; val edges = FloatArray(FOLDS + 1); edges[0] = y
        for (j in 0 until FOLDS) { y += full * mix(if (j % 2 == 0) 0.30f else 0.24f, 1f, fold(j)); edges[j + 1] = y }
        cast(y - r.top); val k = if (b == null) 0f else b.height / FOLDS.toFloat()
        for (j in 0 until FOLDS) {
            val o = fold(j); val t = if (j == 0) edges[j] else edges[j].roundToInt().toFloat(); val e = edges[j + 1].roundToInt().toFloat().coerceAtLeast(t + 1); val size = Size(r.width, e - t)
            s.drawRect(Color(0xFFF3E9DB), Offset(r.left, t), size)
            if (b != null && o > 0f) { val from = (j * k).roundToInt(); s.image(b, IntOffset(0, from), IntSize(b.width, ((j + 1) * k).roundToInt() - from), r.left, t, r.right, e, ease(o * 1.6f - 0.6f)) }
            // A fold that leans back looks up into the light; one that leans out is turned from it.
            val lean = if (j % 2 == 0) mix(0.02f, 0.006f, o) else mix(0.34f, 0.045f, o)
            s.drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = lean), Color.Black.copy(alpha = lean * 0.72f)), t, e), Offset(r.left, t), size)
        }
        shade(y - r.top)
    }
    private fun step(i: Int) = r.right + (22f + (3 - i) * 27f) * u
    private fun stairs() {
        val high = r.height / 4; val now = (press.out * 4 - 0.001f).coerceIn(0f, 3.999f); val at = floor(now).toInt()
        for (i in 0..3) {
            val y = r.top + high * i; val x = step(i)
            // The step the ball is on is the red one; the colour passes on as it drops.
            val red = if (i == at) 1f else if (i == at - 1) 1f - ease((now - at) * 6) else 0f
            block(if (dark) R.drawable.wall_step else R.drawable.wall_step_light, x, y, high, 1f); if (red > 0f) block(if (dark) R.drawable.wall_step_red else R.drawable.wall_step_red_light, x, y, high, red)
        }
        // It waits on a step while two folds open, then hops to the next.
        val f = now - at; val hop = if (at < 3) ((f - 0.84f) / 0.16f).coerceIn(0f, 1f) else 0f
        val x = mix(step(at), if (at < 3) step(at + 1) else 0f, hop) + 13.2f * u; val floor = r.top + high * at
        val y = if (hop < 0.35f) floor - sin(hop / 0.35f * PI.toFloat() / 2) * 9 * u else { val k = (hop - 0.35f) / 0.65f; floor - 9 * u + (high + 9 * u) * k * k }
        put(if (dark) R.drawable.wall_ball else R.drawable.wall_ball_light, -18f, -28.2f, 48f, 40f, Offset(x, y))
    }
    /** One step, from [x] to the edge of the screen. */
    private fun block(id: Int, x: Float, y: Float, high: Float, alpha: Float) {
        val b = props[id] ?: return; val k = high / 100f; val l = x - 16 * u; val t = y - 8 * k; val e = t + 150 * k
        // Where the picture ends its last column goes on, and both meet on a whole pixel so that no line shows.
        val end = (l + 120 * u).roundToInt().toFloat(); s.image(b, IntOffset.Zero, IntSize(b.width, b.height), l, t, end, e, alpha)
        if (end < s.size.width) s.image(b, IntOffset(b.width - 2, 0), IntSize(1, b.height), end, t, ceil(s.size.width), e, alpha)
    }
    private fun shelf() {
        val b = props[if (dark) R.drawable.wall_shelf else R.drawable.wall_shelf_light] ?: return; val l = (r.left - 76 * u).roundToInt().toFloat(); val t = r.top - 24 * u; val end = r.left + 304 * u; val e = t + 52 * u
        // The sheet hangs nearer to the light than the wall does, so the shelf's shadow on it is short and stays clear of its title.
        s.clipRect(r.left, r.top, r.right, e, androidx.compose.ui.graphics.ClipOp.Difference) {
            image(b, IntOffset.Zero, IntSize(b.width, b.height), l, t, end, e, 1f)
            if (l > 0) image(b, IntOffset(1, 0), IntSize(1, b.height), 0f, t, l, e, 1f)
        }
        val k = b.width / 380f; val row = (24 * b.height / 52f).roundToInt(); val col = (76 * k).roundToInt()
        s.image(b, IntOffset(col, row), IntSize((WIDE * k).roundToInt().coerceAtMost(b.width - col), (19 * b.height / 52f).roundToInt().coerceAtMost(b.height - row)), r.left, r.top, r.right, r.top + 5.5f * u, 0.9f)
    }

    // Saaya: one pin holds the sheet. Its shadow goes round like the hand of a clock, and what it has passed is printed.

    /** The way the shadow points, in degrees: nought is to the right, ninety down. Finished, it lies short and to the right, above the sheet. */
    private fun angle() = if (press.ready >= 1f) mix(183f, -3f, press.part) else mix(-21f, if (press.part >= 1f) -3f else -177f, ease(press.ready))
    /** The pin stands just over the sheet's edge, so that it covers nothing printed. */
    private fun pivot() = Offset(r.left + 130 * u, r.top - 5 * u)
    private fun sector() {
        val c = pivot(); val far = r.height * 2; path.reset(); path.moveTo(c.x, c.y); val to = mix(183f, -3f, press.part) + 0.6f; var a = 200f
        while (true) { val q = a / 180f * PI.toFloat(); path.lineTo(c.x + cos(q) * far, c.y + sin(q) * far); if (a <= to) break; a = maxOf(to, a - 12f) }
        path.close()
    }
    private fun hand() {
        val b = props[R.drawable.wall_hand] ?: return; val c = pivot(); val long = mix(0.215f, 1f, ease(press.ready)) * r.height * 1.26f; val wide = mix(0.62f, 1f, ease(press.ready)) * 30 * u
        s.rotate(angle(), c) { image(b, IntOffset.Zero, IntSize(b.width, b.height), c.x, c.y - wide / 2, c.x + long, c.y + wide / 2, if (dark && press.still) 0.9f else 1f) }
    }

    // Saahul: the sheet comes down from a roll, and the red weight on its own cord goes down with it.

    private fun weight() {
        val x = r.right + 34 * u; val y = r.top + 38 * u + (r.height - 60 * u) * press.out; val rod = r.top - 11 * u
        s.drawLine(Color.Black.copy(alpha = 0.15f), Offset(x + 13 * u, rod + 14 * u), Offset(x + 13 * u, y + 14 * u), 2.4f * u)
        s.drawLine(if (dark) Color(0xFFD9C7AE) else Color(0xFF4A4640), Offset(x, rod), Offset(x, y + 1 * u), 1.5f * u)
        put(if (dark) R.drawable.wall_weight else R.drawable.wall_weight_light, -24f, -1f, 56f, 76f, Offset(x, y))
        val b = props[if (dark) R.drawable.wall_roll else R.drawable.wall_roll_light] ?: return; val l = r.left - 28 * u; val t = r.top - 31.1f * u; val e = t + 50 * u
        s.clipRect(r.left, r.top, r.right, e, androidx.compose.ui.graphics.ClipOp.Difference) { image(b, IntOffset.Zero, IntSize(b.width, b.height), l, t, l + 344 * u, e, 1f) }
        // On the sheet just under it the roll's shadow is short, and even from side to side.
        val row = (32 * b.height / 50f).roundToInt(); s.image(b, IntOffset(b.width / 2, row), IntSize(1, b.height - row), r.left, r.top, r.right, r.top + 11 * u, 0.9f)
    }

    companion object { const val FOLDS = 8; const val TURNS = 20 }
}

/** A part of a picture on a part of the screen, to the fraction of a pixel where it moves. */
private fun DrawScope.image(b: ImageBitmap, from: IntOffset, size: IntSize, l: Float, t: Float, r: Float, e: Float, alpha: Float) {
    val w = r - l; val h = e - t; if (w <= 0.5f || h <= 0.5f || size.width <= 0 || size.height <= 0) return
    drawContext.canvas.save(); drawContext.canvas.translate(l, t); drawContext.canvas.scale(w / size.width, h / size.height)
    drawImage(b, from, size, IntOffset.Zero, size, alpha.coerceIn(0f, 1f), filterQuality = FilterQuality.High)
    drawContext.canvas.restore()
}
