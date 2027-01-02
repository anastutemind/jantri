package com.anaskhan.jantri.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.AvoidTime
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** The dial is seen a little from the front, so it is not quite as high as it is wide. */
internal const val LEAN = 0.956f
/** The place of a minute on a dial of 24 hours: midnight at the foot, noon at the top, the morning on the left as the shadow runs in the north. */
internal fun dial(minute: Float, r: Float): Offset { val a = Math.toRadians(minute / 4.0); return Offset((-sin(a) * r).toFloat(), (cos(a) * r * LEAN).toFloat()) }

/** A name on the dial: the middle of its two lines, how large it is, and where it wants to be. */
internal class Name(val mark: Mark, val minute: Int, val half: Size, val want: Offset) { var at = want }

/** Moves the names off one another, off the pin, inside the rim and off the shadow at minute [shade]: a time that has passed stands behind the shadow and one to come ahead of it. Each keeps as near its own mark as it can. */
internal fun settle(tags: List<Name>, inner: Float, gap: Float, shade: Int) {
    val turn = Math.toRadians(shade / 4.0); val ahead = Offset(-cos(turn).toFloat(), -sin(turn).toFloat()); val along = Offset(-sin(turn).toFloat(), cos(turn).toFloat())
    repeat(160) { round ->
        for (a in tags) a.at += (a.want - a.at) * (if (round < 130) 0.05f else 0f)
        for (i in tags.indices) for (j in i + 1 until tags.size) {
            val a = tags[i]; val b = tags[j]; val d = b.at - a.at
            val ox = a.half.width + b.half.width + gap - abs(d.x); val oy = a.half.height + b.half.height + gap * 0.4f - abs(d.y); if (ox <= 0 || oy <= 0) continue
            val push = if (ox < oy) Offset(if (d.x < 0) -ox / 2 else ox / 2, 0f) else Offset(0f, if (d.y < 0) -oy / 2 else oy / 2); a.at -= push; b.at += push
        }
        for (a in tags) {
            // Every corner stays inside the rim; the middle is kept for the pin.
            for (sx in listOf(-1, 1)) for (sy in listOf(-1, 1)) { val c = Offset(a.at.x + sx * a.half.width, (a.at.y + sy * a.half.height) / LEAN); val far = hypot(c.x, c.y); if (far > inner) a.at -= Offset(c.x, c.y * LEAN) * ((far - inner) / far) }
            val side = ((a.minute - shade + 720).mod(1440)) - 720
            if (abs(side) < 330 && a.at.x * along.x + a.at.y * along.y > 0) {
                val way = if (side > 0) ahead else -ahead; val free = abs(way.x) * a.half.width + abs(way.y) * a.half.height + gap * 1.5f; val off = a.at.x * way.x + a.at.y * way.y; if (off < free) a.at += way * (free - off)
            }
            val near = Offset(a.at.x.coerceIn(-a.half.width, a.half.width).let { a.at.x - it }, a.at.y.coerceIn(-a.half.height, a.half.height).let { a.at.y - it }); val d = hypot(near.x, near.y); val keep = inner * 0.20f
            if (d < keep) { val l = hypot(a.at.x, a.at.y).coerceAtLeast(1f); a.at += a.at / l * (keep - d) }
        }
    }
}

/** The bare stone and its shadow on the ground. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.slab(c: Offset, r: Float, skin: Skin, disc: androidx.compose.ui.graphics.ImageBitmap?, turn: Float) {
    val away = dial(turn, 1f); val black = Color.Black.copy(alpha = if (skin.dark) 0.50f else 0.26f)
    withTransform({ translate(away.x * r * 0.115f, away.y * r * 0.115f + r * 0.03f); scale(1f, LEAN, c) }) { drawCircle(Brush.radialGradient(0f to black, 0.90f to black, 0.955f to black.copy(alpha = black.alpha * 0.45f), 1f to Color.Transparent, center = c, radius = r * 1.075f), r * 1.075f, c) }
    disc?.let { put(it, c + Offset(0f, r * DISC_DROP), r * 2 * DISC, r * 2 * DISC) }
}
/** Lays a round picture on the stone as it is seen, a little from the front. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.withLean(c: Offset, draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) = withTransform({ scale(1f, LEAN, c) }, draw)

/** The stone, its shadow on the ground, the marks on its rim. [turn] is the minute its shadow points to. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.stone(c: Offset, r: Float, skin: Skin, disc: androidx.compose.ui.graphics.ImageBitmap?, turn: Float, all: List<Moment>, next: Mark?) {
    slab(c, r, skin, disc, turn)
    fun p(m: Float, k: Float) = c + dial(m, r * k)
    for (h in 0 until 1440 step 30) drawLine(skin.ink.copy(alpha = if (h % 60 == 0) 0.80f else 0.42f), p(h.toFloat(), 0.968f), p(h.toFloat(), if (h % 60 == 0) 0.945f else 0.955f), r * 0.0085f)
    all.forEach { m ->
        m.makruh?.let { z ->
            val path = Path(); val n = 8; for (i in 0..n) p(z.from + (z.to - z.from) * i / n.toFloat(), 0.968f).let { if (i == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) }
            for (i in n downTo 0) p(z.from + (z.to - z.from) * i / n.toFloat(), 0.865f).let { path.lineTo(it.x, it.y) }; path.close(); drawPath(path, if (skin.dark) Color(0xFFE0704A) else Color(0xFFB5472A))
        }
    }
    all.filter { !it.mark.meal }.forEach { m -> val on = m.mark == next; drawLine(if (on) skin.accent else skin.ink, p(m.minute.toFloat(), 0.968f), p(m.minute.toFloat(), 0.865f), r * (if (on) 0.020f else 0.0115f)) }
}
/** The picture of the stone is a little larger than the stone, and its thickness shows below. */
internal const val DISC = 1.024f; internal const val DISC_DROP = 0.0f

/** The pin's shadow, soft at its far end, then the pin. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.pin(c: Offset, r: Float, skin: Skin, turn: Float, pin: androidx.compose.ui.graphics.ImageBitmap?, cast: androidx.compose.ui.graphics.ImageBitmap?, long: Float = 0.80f) {
    cast?.let { withTransform({ scale(1f, LEAN, c); rotate(turn / 4f, c) }) { drawImage(it, dstOffset = androidx.compose.ui.unit.IntOffset((c.x - r * 0.10f).roundToInt(), c.y.roundToInt()), dstSize = androidx.compose.ui.unit.IntSize((r * 0.20f).roundToInt(), (r * long).roundToInt()), alpha = if (skin.dark) 0.66f else 0.50f) } }
    pin?.let { val h = r * PIN; val w = h * it.width / it.height; drawImage(it, dstOffset = androidx.compose.ui.unit.IntOffset((c.x - w / 2).roundToInt(), (c.y + r * 0.0357f - h).roundToInt()), dstSize = androidx.compose.ui.unit.IntSize(w.roundToInt(), h.roundToInt())) }
}
private const val PIN = 0.2177f

/** The day on a stone dial. The shadow of the pin points to the time now; a finger can carry it to any other and it comes back. */
@Composable
internal fun DialToday(v: TodayView) {
    val s = v.s; val skin = LocalSkin.current; val type = MaterialTheme.typography; val density = LocalDensity.current; val scale = density.fontScale.coerceAtLeast(1f); val page = page(); val play = LocalPlay.current
    val res = LocalContext.current.resources; val today = v.now.toLocalDate(); val minute = v.now.hour * 60 + v.now.minute; val next = nextMark(v.label)
    val all = remember(today, s) { Moments.of(today, s) }; val live by rememberUpdatedState(minute + v.now.second / 60f)
    val disc = remember(skin.dark) { decode(res, if (skin.dark) R.drawable.saaya_dial else R.drawable.saaya_dial_light) }; val pin = remember(skin.dark) { decode(res, if (skin.dark) R.drawable.saaya_pin else R.drawable.saaya_pin_light) }; val cast = remember { decode(res, R.drawable.saaya_cast) }
    /** How far the shadow stands from now, in minutes: on opening it runs up from the last quarter of a day, and a finger takes it anywhere. */
    val off = remember { Animatable(if (v.animate) -300f else 0f) }; var held by remember { mutableStateOf(false) }; val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { if (v.animate) off.animateTo(0f, tween(2000, easing = FastOutSlowInEasing)) }
    val shown by remember { derivedStateOf { (live + off.value).mod(1440f) } }

    BoxWithConstraints(Modifier.bleed().fillMaxWidth()) {
        val full = maxWidth; val u = full.value / 412f; val z = u.coerceIn(0.84f, 1.2f); val fit = scale.coerceAtMost(1.18f) / scale; val big = scale.coerceAtMost(1.18f)
        val count = short(v.left); val digits = (if (count.length <= 5) 96f else if (count.length == 7) 82f else 72f) * z
        val words = v.top + 52.dp + (25 * z * big).dp + (digits * 1.06f).dp; val line = (38 * z * big).dp; val foot = line * 2 + 18.dp
        val r = minOf(186f * u, ((page.height - page.bar - words - foot).value - 34f) / 2 / LEAN).coerceAtLeast(150f * u * (0.6f + 0.4f * big))
        val tall = maxOf(page.height, words + (r * 2 * LEAN).dp + 34.dp + foot + page.bar); val cy = words + (tall - page.bar - foot - words) / 2
        val measurer = rememberTextMeasurer(); val f = fit * (r / 186f)
        val name = type.titleMedium.copy(fontSize = (17 * f).sp, lineHeight = (20 * f).sp, fontWeight = FontWeight.Medium); val time = name.copy(fontSize = (21 * f).sp, lineHeight = (24 * f).sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
        val bell = (17 * r / 186f).dp
        val tags = remember(all, s, r, scale, skin.design, minute) {
            all.filter { !it.mark.meal }.map { m ->
                val a = measurer.measure(m.mark.label, name).size; val b = measurer.measure(PrayerComputer.fmt(m.minute, s.use24Hour).substringBefore(' '), time).size
                val w = with(density) { maxOf(a.width.toDp(), b.width.toDp() + (if (m.mark.prayer != null) bell + 5.dp else 0.dp)) }.value / 2; val h = with(density) { (a.height + b.height).toDp() }.value / 2
                // As near the rim as its own corners let it be.
                val dir = dial(m.minute.toFloat(), 1f); var k = r * 0.86f; fun out(sx: Int, sy: Int) = hypot(dir.x * k + sx * w, (dir.y * k + sy * h) / LEAN) > r * 0.835f
                while (k > r * 0.3f && (out(-1, -1) || out(-1, 1) || out(1, -1) || out(1, 1))) k -= r * 0.01f
                Name(m.mark, m.minute, Size(w, h), dir * k)
            }.also { settle(it, r * 0.84f, 5f, minute) }
        }
        Box(
            // On the page itself, so that a finger that comes down on a name can carry the shadow too.
            Modifier.fillMaxWidth().height(tall).clipToBounds().pointerInput(cy, r) {
                    val c = Offset(this.size.width / 2f, cy.toPx()); val rim = r.dp.toPx(); fun minuteAt(p: Offset) = (Math.toDegrees(atan2(-(p.x - c.x), (p.y - c.y) / LEAN).toDouble()) * 4).toFloat().mod(1440f)
                    fun apart(a: Float, b: Float): Float = ((a - b + 720f).mod(1440f)) - 720f
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false); val far = (down.position - c).getDistance(); if (far > rim || far < rim * 0.10f || abs(apart(minuteAt(down.position), shown)) > 75f) return@awaitEachGesture
                        val go = awaitTouchSlopOrCancellation(down.id) { ch, _ -> ch.consume() } ?: return@awaitEachGesture
                        held = true; var last = minuteAt(go.position); var mark = (shown / 60).toInt(); scope.launch { off.snapTo(off.value + apart(last, shown)) }
                        drag(go.id) { ch ->
                            val m = minuteAt(ch.position); val d = apart(m, last); last = m; ch.consume(); scope.launch { off.snapTo(off.value + d) }
                            val h = (m / 60).toInt(); if (h != mark) { mark = h; play.hit(Sfx.STONE, if (h % 6 == 0) 1f else 0.55f) }
                        }
                        held = false; val back = apart(live + off.value, live); scope.launch { off.snapTo(back); off.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessVeryLow * 1.3f)) }
                    }
                },
        ) {
            Canvas(Modifier.matchParentSize()) { stone(Offset(this.size.width / 2, cy.toPx()), r.dp.toPx(), skin, disc, shown, all, next) }
            // Names that had to move away from their marks are tied to them.
            Canvas(Modifier.matchParentSize()) {
                val c = Offset(this.size.width / 2, cy.toPx())
                tags.forEach { t ->
                    val mark = dial(t.minute.toFloat(), r * 0.862f); val near = Offset(mark.x.coerceIn(t.at.x - t.half.width - 3, t.at.x + t.half.width + 3), mark.y.coerceIn(t.at.y - t.half.height - 1, t.at.y + t.half.height + 1)); val gap = (mark - near).getDistance()
                    fun q(o: Offset) = c + Offset(o.x.dp.toPx(), o.y.dp.toPx())
                    if (gap > 16) { val d = (mark - near) / gap; drawLine((if (t.mark == next) skin.accent else skin.ink).copy(alpha = 0.50f), q(near + d * 4f), q(mark), 1.2.dp.toPx()) }
                }
            }
            Canvas(Modifier.matchParentSize()) { pin(Offset(this.size.width / 2, cy.toPx()), r.dp.toPx(), skin, shown, pin, cast) }
            // The whole stone can be stroked round; a tap goes through to the names, and an up or down stroke away from the shadow still moves the page.
            Box(
                Modifier.offset(x = full / 2 - r.dp, y = cy - r.dp).size((r * 2).dp).semantics { contentDescription = "A dial of the day. The shadow points to ${PrayerComputer.fmt(minute, s.use24Hour)}" },
            )
            tags.forEach { t -> androidx.compose.runtime.key(t.mark) {
                val on = t.mark == next; val ink = if (on) skin.accent else skin.ink; val rings = Moments.rings(t.mark, s); val at by androidx.compose.animation.core.animateOffsetAsState(t.at, tween(700), label = "name"); val x = full / 2 + (at.x - t.half.width).dp; val y = cy + (at.y - t.half.height).dp
                Column(Modifier.offset(x = x - 6.dp, y = y - 4.dp).width((t.half.width * 2 + 12).dp).clickable(role = Role.Button, onClickLabel = "Open ${t.mark.label}", interactionSource = null, indication = null) { v.onOpen(t.mark, today) }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(t.mark.label, style = name.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium), color = ink, maxLines = 1, softWrap = false)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(PrayerComputer.fmt(t.minute, s.use24Hour).substringBefore(' '), style = time, color = ink, maxLines = 1, softWrap = false)
                        // The bell's own ground is larger than the bell, so that it can be hit at the first try.
                        if (rings != null) Box(Modifier.size(bell)) { PlainBell(rings, t.mark.label, ink, bell, Modifier.requiredSize(40.dp)) { v.onChange(Moments.ring(t.mark, !rings, s)) } }
                    }
                }
            } }
            if (held) Look(shown, all, s, full, cy, r)
            Column(Modifier.fillMaxWidth().padding(top = v.top, start = 20.dp, end = 16.dp)) { DayLine(v) }
            Column(Modifier.fillMaxWidth().padding(top = v.top + 52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(v.label, style = type.titleLarge.copy(fontSize = (20 * z * fit).sp, lineHeight = (25 * z * fit).sp, fontWeight = FontWeight.Medium), color = skin.accent, maxLines = 1, softWrap = false)
                Figures(count, figures(digits / scale))
            }
            val style = type.titleMedium.copy(fontSize = (17 * z * fit).sp, fontWeight = FontWeight.Normal); val strong = style.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
            Column(Modifier.offset(y = tall - page.bar - foot).fillMaxWidth().padding(horizontal = 24.dp)) {
                Row(Modifier.fillMaxWidth().height(line), horizontalArrangement = Arrangement.SpaceBetween) {
                    all.filter { it.mark.meal }.forEach { m ->
                        val on = m.mark == next; val ink = if (on) skin.accent else skin.ink; val rings = Moments.rings(m.mark, s)!!
                        Row(Modifier.fillMaxHeight().clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClickLabel = "Open ${m.mark.label}") { v.onOpen(m.mark, today) }, verticalAlignment = Alignment.CenterVertically) {
                            Text(m.mark.label, style = style, color = ink, maxLines = 1, softWrap = false)
                            Text(PrayerComputer.fmt(m.minute, s.use24Hour).substringBefore(' '), Modifier.padding(start = 8.dp), style = strong, color = ink, maxLines = 1, softWrap = false)
                            PlainBell(rings, m.mark.label, ink, bell, Modifier.width(32.dp).fillMaxHeight()) { v.onChange(Moments.ring(m.mark, !rings, s)) }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(skin.ink.copy(alpha = 0.16f)))
                Row(Modifier.fillMaxWidth().height(line).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                    val m = makruhNext(all, minute)
                    Box(Modifier.size((12 * z).dp).background(if (skin.dark) Color(0xFFE0704A) else Color(0xFFB5472A), RoundedCornerShape(2.dp)))
                    Text(if (m.holds(minute)) "Makruh now" else "Makruh", Modifier.padding(start = 9.dp).weight(1f), style = style.copy(fontWeight = FontWeight.Medium), color = skin.red, maxLines = 1)
                    Text(Moments.span(m, s), Modifier.padding(end = 8.dp), style = strong, color = skin.red, maxLines = 1)
                }
            }
        }
    }
}

/** While a finger holds the shadow, the time it points to and what that time is stand on a small sheet under the dial. The counter goes on with the real time. */
@Composable
private fun Look(at: Float, all: List<Moment>, s: Settings, wide: Dp, cy: Dp, r: Float) {
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val m = at.toInt()
    val zone: AvoidTime? = all.mapNotNull { it.makruh }.firstOrNull { it.holds(m) }; val now = all.lastOrNull { !it.mark.meal && it.minute <= m }?.mark ?: Mark.ISHA
    // On one line under the stone, where it covers no name.
    Box(Modifier.offset(y = cy + (r * LEAN).dp + 12.dp).width(wide), contentAlignment = Alignment.TopCenter) {
        Row(Modifier.clip(RoundedCornerShape(20.dp)).background(skin.ink).padding(horizontal = 18.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(PrayerComputer.fmt(m, s.use24Hour), style = type.titleMedium.copy(fontFeatureSettings = "tnum"), color = skin.sheet, maxLines = 1)
            Text(if (zone != null) "Makruh" else if (now == Mark.SUNRISE) "Before Dhuhr" else if (now == Mark.TAHAJJUD) "Tahajjud" else "Time of ${now.label}", style = type.bodyMedium, color = skin.sheet.copy(alpha = 0.85f), maxLines = 1)
        }
    }
}
