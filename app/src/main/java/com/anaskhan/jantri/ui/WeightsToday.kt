package com.anaskhan.jantri.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/** The picture of the room is 412 by 892: the rail's underside, the back and the front edge of the shelf. */
private const val RAIL = 230f; private const val BACK = 607f; private const val FLOOR = 640f

/** Each time has a clay of its own, so that its weight is known at any height. */
internal fun clay(m: Mark, dark: Boolean) = when (m) {
    Mark.TAHAJJUD -> if (dark) Color(0xFFD8C6AD) else Color(0xFFF3ECDF); Mark.FAJR, Mark.SEHRI -> if (dark) Color(0xFFC58A3F) else Color(0xFFE0AA50); Mark.SUNRISE -> if (dark) Color(0xFF9E604A) else Color(0xFFD69A7A)
    Mark.DHUHR -> if (dark) Color(0xFF7A8361) else Color(0xFF8B9B78); Mark.ASR -> if (dark) Color(0xFFD8C6AD) else Color(0xFFF3ECDF); Mark.MAGHRIB, Mark.IFTAR -> if (dark) Color(0xFFD05A38) else Color(0xFFCB4A33); Mark.ISHA -> if (dark) Color(0xFF5A7C94) else Color(0xFF466580)
}

/** How high a weight hangs above the shelf, nought to one, [left] minutes before its time: quick near the end, slow far from it. */
internal fun height(left: Int) = ((1 - exp(-left / 400.0)) / (1 - exp(-1440 / 400.0))).toFloat().coerceIn(0f, 1f)

internal class Clay(val weight: ImageBitmap?, val cast: ImageBitmap?)
@Composable
internal fun rememberClay(): Clay {
    val res = LocalContext.current.resources; val dark = LocalSkin.current.dark
    return remember(dark) { Clay(decode(res, if (dark) R.drawable.saahul_weight else R.drawable.saahul_weight_light), decode(res, R.drawable.saahul_cast)) }
}

/**
 * One weight on its string. [top] is where the string is tied, [foot] the middle of its flat base, [h] how tall it is.
 * The light comes from the upper left, so the shadow stands a little to the right of it and lower, on the wall right behind.
 */
internal fun DrawScope.hung(c: Clay, tint: Color, top: Offset, foot: Offset, h: Float, dark: Boolean, turn: Float = 0f, floor: Float = Float.MAX_VALUE, still: Boolean = false, alpha: Float = 1f) {
    val im = c.weight ?: return; val w = h * im.width / im.height; val string = if (dark) Color(0xFFE6D5BC) else Color(0xFF4A4640); val dx = h * 0.17f; val dy = h * 0.24f
    if (!still) clipRect(bottom = floor.coerceAtMost(size.height * 4), left = -size.width, right = size.width * 2) {
        rotate(turn, top + Offset(dx, dy)) {
            drawLine(Color.Black.copy(alpha = (if (dark) 0.26f else 0.13f) * alpha), top + Offset(dx, 0f), Offset(foot.x + dx, foot.y - h * 0.90f + dy), h * 0.030f)
            c.cast?.let { val q = h * 1.6f; drawImage(it, dstOffset = IntOffset((foot.x + dx - q / 2).roundToInt(), (foot.y + dy - h / 2 - q / 2).roundToInt()), dstSize = IntSize(q.roundToInt(), q.roundToInt()), alpha = (if (dark) 0.52f else 0.27f) * alpha, filterQuality = FilterQuality.Medium) }
        }
    }
    rotate(turn, top) {
        if (!still) drawLine(string.copy(alpha = alpha), top, Offset(foot.x, foot.y - h * 0.985f), h * 0.026f)
        drawImage(im, dstOffset = IntOffset((foot.x - w / 2).roundToInt(), (foot.y - h).roundToInt()), dstSize = IntSize(w.roundToInt(), h.roundToInt()), alpha = alpha, filterQuality = FilterQuality.Medium, colorFilter = ColorFilter.tint(tint, BlendMode.Modulate))
    }
}

/** The mark a weight leaves on the shelf when it stands on it or is almost down. */
internal fun DrawScope.contact(foot: Offset, h: Float, lift: Float, dark: Boolean) {
    val near = (1 - lift / (h * 1.1f)).coerceIn(0f, 1f); if (near <= 0f) return
    val w = h * (0.62f + 0.12f * (1 - near)); val x = foot.x + h * 0.10f + lift * 0.17f; val y = foot.y + lift - h * 0.045f; val ink = Color.Black.copy(alpha = (if (dark) 0.55f else 0.30f) * near * near)
    drawOval(Brush.radialGradient(0f to ink, 0.62f to ink.copy(alpha = ink.alpha * 0.72f), 1f to Color.Transparent, center = Offset(x, y), radius = w * 0.72f), Offset(x - w * 0.72f, y - h * 0.13f), Size(w * 1.44f, h * 0.26f))
}

/** How far apart the middles of two neighbours must stay: side by side they touch, and one that hangs lower is only passed by a string. */
private fun apart(a: Float, b: Float, tall: Float, wide: Float) = if (abs(a - b) < tall * 0.92f) wide * 0.97f else wide * 0.56f

/** A push: the swing dies away by itself, slower on a long string. [t] is seconds since. */
internal fun sway(t: Float, long: Float, push: Float): Float = push * exp(-0.85f * t) * sin(2 * PI.toFloat() * t / (0.75f + 1.15f * sqrt(long.coerceIn(0.02f, 1f)))) * (1 - t / SWAY).coerceIn(0f, 1f)
internal const val SWAY = 6f

/** Every time of the day hangs from a rail and comes down as it gets nearer. The one that has come stands on the shelf. */
@Composable
internal fun WeightsToday(v: TodayView) {
    val s = v.s; val skin = LocalSkin.current; val type = MaterialTheme.typography; val density = LocalDensity.current; val scale = density.fontScale.coerceAtLeast(1f); val page = page(); val play = LocalPlay.current
    val res = LocalContext.current.resources; val today = v.now.toLocalDate(); val minute = v.now.hour * 60 + v.now.minute; val next = nextMark(v.label); val all = remember(today, s) { Moments.of(today, s) }; val hung = all.filter { !it.mark.meal }
    val room = remember(skin.dark) { decode(res, if (skin.dark) R.drawable.saahul_room else R.drawable.saahul_room_light) }; val clay = rememberClay()
    // The last one to have come is down until the next one is.
    fun ago(m: Moment) = (minute - m.minute).mod(1440)
    val down = hung.minBy { ago(it) }.mark
    fun lift(m: Moment) = if (m.mark == down) 0f else height((m.minute - minute).mod(1440))
    val come = remember { Animatable(if (v.animate) 0f else 1f) }; val swings = remember { List(7) { Animatable(SWAY) } }; val ways = remember { FloatArray(7) { 1f } }; val scope = rememberCoroutineScope()
    fun push(i: Int, by: Float) { ways[i] = by; scope.launch { swings[i].snapTo(0f); swings[i].animateTo(SWAY, tween((SWAY * 1000).toInt(), easing = LinearEasing)) } }
    LaunchedEffect(Unit) { if (v.animate) { hung.indices.forEach { i -> push(i, if (i % 2 == 0) 3.2f else -3.2f) }; come.animateTo(1f, tween(1700, easing = LinearEasing)) } }
    LaunchedEffect(down) { if (come.value == 1f) play.hit(Sfx.CLAY, 1f) }

    BoxWithConstraints(Modifier.bleed().fillMaxWidth()) {
        val u = maxWidth.value / 412f; val z = u.coerceIn(0.84f, 1.2f); val fit = scale.coerceAtMost(1.18f) / scale; val big = scale.coerceAtMost(1.18f)
        val count = short(v.left); val digits = (if (count.length <= 5) 92f else if (count.length == 7) 82f else 72f) * z * (page.height / (maxWidth * 2.05f)).coerceIn(0.78f, 1f)
        val rail = v.top + 52.dp + (24 * z * big).dp + (digits * 1.02f).dp + 50.dp * u.coerceAtMost(1.1f)
        val line = (36 * z * big).dp; val under = (106 * z * big).dp + line * 2 + 4.dp
        val tall = maxOf(page.height, rail + 148.dp + under + page.bar); val floor = tall - page.bar - under
        // The first and the last keep clear of the edges of a narrow phone, whatever the size of the letters.
        val half = maxOf((36 * u).dp, (24.5f * z * big).dp + 10.dp); val step = (maxWidth - half * 2) / 6; val h = minOf(72f * z, step.value * 1.30f).dp
        val reach = floor - rail - h - (26 * u).dp
        LongPage(tall > page.height + 1.dp)
        // A weight that swings into the one beside it knocks it on.
        fun strike(i: Int, by: Float) {
            push(i, by); val n = i - by.sign.toInt(); if (n !in 0..6 || hung[n].mark == down) return
            val rope = (floor - 9.dp - rail - h / 2 - reach * lift(hung[i])).value; val swing = rope * sin(Math.toRadians(abs(by).toDouble())).toFloat() * 0.85f
            val gap = step.value - apart((reach * lift(hung[i])).value, (reach * lift(hung[n])).value, h.value, h.value * (clay.weight?.let { it.width.toFloat() / it.height } ?: 1f))
            if (swing > gap && abs(by) > 2.5f) scope.launch { delay((kotlin.math.asin(gap / swing) / (2 * PI) * 1000 * (0.75f + 1.15f * sqrt((1 - lift(hung[i])).coerceIn(0.02f, 1f)))).toLong()); play.hit(Sfx.CLAY, 0.35f); strike(n, by * 0.6f) }
        }
        Box(Modifier.fillMaxWidth().height(tall).clipToBounds()) {
            Canvas(Modifier.matchParentSize()) {
                val im = room ?: return@Canvas; val px = im.width / 412f; val w = size.width.roundToInt(); val k = size.width / 412f
                fun strip(from: Float, to: Float, y0: Float, y1: Float) = drawImage(im, IntOffset(0, (from * px).roundToInt()), IntSize(im.width, ((to - from) * px).roundToInt()), IntOffset(0, y0.roundToInt()), IntSize(w, (y1.roundToInt() - y0.roundToInt()).coerceAtLeast(1)), filterQuality = FilterQuality.Medium)
                val r = rail.toPx(); val f = floor.toPx()
                strip(0f, 186f, 0f, r - 44 * k); strip(186f, 280f, r - 44 * k, r + 50 * k); strip(280f, 590f, r + 50 * k, f - 50 * k); strip(590f, 660f, f - 50 * k, f + 20 * k); strip(660f, 892f, f + 20 * k, size.height)
            }
            Canvas(Modifier.matchParentSize()) {
                val top = rail.toPx() - 3; val f = floor.toPx() - 9.dp.toPx() * u; val back = f - (FLOOR - BACK - 9) * size.width / 412f; val hp = h.toPx()
                // Where each would hang and how far each would swing, before they are kept from passing through one another.
                val wide = clay.weight?.let { hp * it.width / it.height } ?: hp; val far = FloatArray(7); val long = FloatArray(7); val low = FloatArray(7); val held = BooleanArray(7)
                hung.forEachIndexed { i, m -> val k = smooth(((come.value * 1.5f) - i * 0.07f).coerceIn(0f, 1f)); low[i] = 1.12f * reach.toPx() * (1 - k) + lift(m) * reach.toPx() * k; long[i] = f - low[i] - hp / 2 - top; held[i] = m.mark == down && k == 1f; far[i] = if (held[i]) 0f else -long[i] * sin(Math.toRadians(sway(swings[i].value, 1 - lift(m), ways[i]).toDouble())).toFloat() }
                val side = half.toPx() - wide * 0.52f
                repeat(3) { far[0] = maxOf(far[0], -side); far[6] = minOf(far[6], side); for (i in 0 until 6) { val miss = apart(low[i], low[i + 1], hp, wide) - (step.toPx() + far[i + 1] - far[i]); if (miss > 0) { val share = if (held[i]) 0f else if (held[i + 1]) 1f else 0.5f; far[i] -= miss * share; far[i + 1] += miss * (1 - share) } } }
                hung.forEachIndexed { i, m ->
                    val x = (half + step * i).toPx(); val k = smooth(((come.value * 1.5f) - i * 0.07f).coerceIn(0f, 1f)); val up = lift(m) * reach.toPx(); val at = 1.12f * reach.toPx() * (1 - k) + up * k; val stands = m.mark == down && k == 1f
                    val turn = -Math.toDegrees(kotlin.math.asin((far[i] / long[i].coerceAtLeast(1f)).coerceIn(-0.5f, 0.5f)).toDouble()).toFloat(); contact(Offset(x, f - at), hp, at, skin.dark)
                    hung(clay, clay(m.mark, skin.dark), Offset(x, top), Offset(x, f - at), hp, skin.dark, turn, back)
                }
            }
            hung.forEachIndexed { i, m ->
                val y = floor - 9.dp - reach * lift(m) - h
                Box(Modifier.offset(x = half + step * i - step / 2, y = y - 6.dp).size(width = step, height = h + 12.dp).clickable(role = Role.Button, onClickLabel = "Let it swing", interactionSource = null, indication = null) {
                    strike(i, if (i % 2 == 0) 9f else -9f); play.hit(Sfx.CLAY, 0.5f)
                }.semantics { contentDescription = "The weight of ${m.mark.label}" })
            }
            Column(Modifier.fillMaxWidth().padding(top = v.top, start = 20.dp, end = 16.dp)) {
                DayLine(v)
                Text(v.label, style = type.titleLarge.copy(fontSize = (19 * z * fit).sp, lineHeight = (24 * z * fit).sp), color = skin.accent, maxLines = 1, softWrap = false)
                Figures(count, figures(digits / scale), Modifier.offset(x = (-4 * z).dp))
            }
            val f = fit * z; val name = type.labelMedium.copy(fontSize = (12.5f * f).sp, lineHeight = (16 * f).sp, letterSpacing = (-0.2).sp)
            hung.forEachIndexed { i, m ->
                val on = m.mark == next || next == Mark.SEHRI && m.mark == Mark.FAJR || next == Mark.IFTAR && m.mark == Mark.MAGHRIB; val ink = if (on) skin.accent else skin.ink; val rings = Moments.rings(m.mark, s)
                Column(
                    Modifier.offset(x = half + step * i - step / 2, y = floor + 6.dp).width(step).height((96 * z * big).dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClickLabel = "Open ${m.mark.label}") { v.onOpen(m.mark, today) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // A red bar over a time that has makruh minutes beside it.
                    Canvas(Modifier.padding(top = 3.dp).width(26.dp).height(4.dp)) { if (m.makruh != null) drawRoundRect(skin.makruhFrom, cornerRadius = CornerRadius(size.height / 2)) }
                    Fit(Modifier.padding(top = 5.dp, start = 1.dp, end = 1.dp)) { Text(m.mark.label, style = name.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium), color = ink, maxLines = 1, softWrap = false) }
                    Fit(Modifier.padding(horizontal = 2.dp)) { Text(PrayerComputer.fmt(m.minute, s.use24Hour).substringBefore(' '), style = type.titleMedium.copy(fontSize = (19 * f).sp, lineHeight = (24 * f).sp, letterSpacing = (-0.4).sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = ink, maxLines = 1, softWrap = false) }
                    if (rings != null) PlainBell(rings, m.mark.label, ink, (18 * z).dp, Modifier.fillMaxWidth().weight(1f), Alignment.TopCenter) { v.onChange(Moments.ring(m.mark, !rings, s)) }
                }
            }
            val style = type.titleMedium.copy(fontSize = (16.5f * f).sp, fontWeight = FontWeight.Normal); val strong = style.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
            Column(Modifier.offset(y = floor + under - line * 2 - 4.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(skin.ink.copy(alpha = 0.16f)))
                Row(Modifier.fillMaxWidth().height(line), horizontalArrangement = Arrangement.SpaceBetween) {
                    all.filter { it.mark.meal }.forEach { m ->
                        val on = m.mark == next; val ink = if (on) skin.accent else skin.ink; val rings = Moments.rings(m.mark, s)!!
                        Row(Modifier.fillMaxHeight().clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClickLabel = "Open ${m.mark.label}") { v.onOpen(m.mark, today) }, verticalAlignment = Alignment.CenterVertically) {
                            Text(m.mark.label, style = style, color = ink, maxLines = 1, softWrap = false)
                            Text(PrayerComputer.fmt(m.minute, s.use24Hour).substringBefore(' '), Modifier.padding(start = 8.dp), style = strong, color = ink, maxLines = 1, softWrap = false)
                            PlainBell(rings, m.mark.label, ink, (17 * z).dp, Modifier.width(32.dp).fillMaxHeight()) { v.onChange(Moments.ring(m.mark, !rings, s)) }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().height(line).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                    val m = makruhNext(all, minute); val live = m.holds(minute)
                    Canvas(Modifier.width(18.dp).height(4.dp)) { drawRoundRect(skin.makruhFrom, cornerRadius = CornerRadius(size.height / 2)) }
                    Text(if (live) "Makruh now" else "Makruh", Modifier.padding(start = 9.dp), style = style, color = skin.red, maxLines = 1); Spacer(Modifier.weight(1f)); Text(Moments.span(m, s), style = strong, color = skin.red, maxLines = 1)
                }
            }
        }
    }
}

/** One weight alone, let down from above when its page opens. Under an alarm it swings to and fro until it is stopped. */
@Composable
internal fun OneWeight(mark: Mark, high: Dp, modifier: Modifier, moving: Boolean, ringing: Boolean = false, rail: Boolean = false) {
    val skin = LocalSkin.current; val clay = rememberClay(); val dark = LocalSkin.current.dark; val drop = remember(mark) { Animatable(if (moving) 1f else 0f) }; val swing = remember { Animatable(SWAY) }; val play = LocalPlay.current; val scope = rememberCoroutineScope()
    LaunchedEffect(mark) { if (moving) { launch { swing.snapTo(0f); do { swing.animateTo(if (ringing) 1.9f else SWAY, tween(if (ringing) 1900 else 6000, easing = LinearEasing)); if (ringing) swing.snapTo(0f) } while (ringing) }; drop.animateTo(0f, tween(900, easing = { 1 - (1 - it) * (1 - it) * (1 - it) })) } }
    Canvas(modifier.clickable(role = Role.Button, onClickLabel = "Let it swing", interactionSource = null, indication = null) { play.hit(Sfx.CLAY, 0.5f); scope.launch { swing.snapTo(0f); swing.animateTo(SWAY, tween(6000, easing = LinearEasing)) } }) {
        val h = high.toPx(); val x = size.width / 2; val foot = size.height - h * 0.30f - drop.value * size.height * 0.75f; val top = Offset(x, if (rail) 9.dp.toPx() else -size.height * 0.45f)
        hung(clay, clay(mark, dark), top, Offset(x, foot), h, dark, if (ringing) 7.5f * sin(2 * PI.toFloat() * swing.value / 1.9f) else sway(swing.value, 0.9f, 7f))
        if (rail) { slab(Offset(-size.width * 4, 4.dp.toPx()), Size(size.width * 9, 9.dp.toPx()), skin); drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = if (dark) 0.40f else 0.20f), Color.Transparent), 13.dp.toPx(), 30.dp.toPx()), Offset(-size.width * 4, 13.dp.toPx()), Size(size.width * 9, 17.dp.toPx())) }
    }
}
