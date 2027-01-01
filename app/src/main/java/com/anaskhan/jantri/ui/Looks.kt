package com.anaskhan.jantri.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as GraphicsCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.Overhead
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.SunLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.roundToInt

// What the two designs draw behind and beside the pages other than Today.

/** The Earth at the very minute a time comes, its line lying over the user's place. [you] is how far down the screen that place stands. */
@Composable
internal fun EarthAt(mark: Mark, date: LocalDate, s: Settings, modifier: Modifier = Modifier, you: Dp = 244.dp, across: Dp = 600.dp, moving: Boolean = true, fade: Dp = 470.dp, east: Double = -9.5, side: Boolean = true) {
    val res = LocalContext.current.resources; val density = LocalDensity.current; val skin = LocalSkin.current; val base = skin.base
    BoxWithConstraints(modifier.fillMaxSize().background(space(skin))) {
        val wide = maxWidth; val tall = minOf(maxHeight, fade + 90.dp); val px = with(density) { wide.roundToPx() }.coerceAtMost(1080) / wide.value; val w = (wide.value * px).roundToInt(); val h = (tall.value * px).roundToInt()
        val r = across.value * (wide.value / 412f).coerceIn(0.85f, 1.4f) * px
        // Its edge shows as a low arch above the place.
        val cy = (you.value - 150f).coerceAtLeast(70f) * px + r
        val eye = remember(w, h, s.lat, s.lng) { EarthEye.over(s.lat, s.lng, (you.value * px).toDouble(), r.toDouble(), w * 0.5, cy.toDouble(), east) }
        val art by produceState<EarthArt?>(null, eye) { value = EarthArt.of(res, w, h, eye) }
        val run = remember(mark) { Animatable(if (moving) 0f else 1f) }; var picture by remember { mutableStateOf<ImageBitmap?>(null) }; val seen = remember { Animatable(if (moving) 0f else 1f) }
        fun Density.down() = Brush.verticalGradient(0f to skin.veil(0.30f), 0.22f to Color.Transparent, (if (skin.dark) 0.62f else 0.50f) to Color.Transparent, (if (skin.dark) 0.75f else 0.68f) to base.copy(alpha = if (skin.dark) 0.34f else 0.62f), 1f to base, endY = fade.toPx())
        // The shades the words stand on are painted into the picture once; over it, they would be worked out again in every frame.
        suspend fun shaded(earth: ImageBitmap, px: Float): ImageBitmap = withContext(Dispatchers.Default) {
            val out = ImageBitmap(earth.width, earth.height)
            CanvasDrawScope().draw(Density(px * earth.width / w), LayoutDirection.Ltr, GraphicsCanvas(out), Size(earth.width.toFloat(), earth.height.toFloat())) {
                drawImage(earth)
                drawRect(down())
                // The words stand on the left.
                if (side) drawRect(Brush.horizontalGradient(0f to skin.veil(if (skin.dark) 0.62f else 0.88f), 0.62f to Color.Transparent), size = size.copy(height = minOf(fade.toPx(), size.height)))
            }
            out
        }
        LaunchedEffect(art != null, mark) { if (art != null) run.animateTo(1f, tween(1700, easing = FastOutSlowInEasing)) }
        LaunchedEffect(picture != null) { if (picture != null) seen.animateTo(1f, tween(500)) }
        LaunchedEffect(art, mark, date, s, skin.dark) {
            val a = art ?: return@LaunchedEffect; val all = Moments.of(date, s); val here = all.first { it.mark == mark }
            val at = PrayerComputer.at(date, here.minute, s.zone).toInstant(); val lines = SunLine.around(at, s); val kind = lineOf(mark)
            snapshotFlow { run.value }.conflate().collect { k ->
                // It comes in from the east over the last three quarters of an hour.
                val sun = Overhead.at(at.minusSeconds((2700 * (1 - k)).toLong())); val dark = ((-4 - sun.height(s.lat, s.lng)) / 14).coerceIn(0.0, 1.0)
                picture = a.lit(sun, lines.map { Glow(it, if (it.kind == kind) 1.15 else 0.35) }, bandsOf(all, lines, kind ?: SunLine.Kind.FAJR, s, date), 1.15 + 0.55 * dark, if (k < 1f) 2 else 1, !skin.dark).asImageBitmap().let { shaded(it, px) }
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            picture?.let { drawImage(it, dstSize = IntSize(size.width.roundToInt(), tall.toPx().roundToInt()), alpha = seen.value, filterQuality = FilterQuality.Medium) }
            // Until the picture stands, the sky still has to run into the page below it.
            (if (picture == null) 1f else 1 - seen.value).let { if (it > 0f) drawRect(down(), alpha = it) }
            drawRect(base, Offset(0f, fade.toPx() - 1))
        }
        val spot = eye.spot(s.lat, s.lng); val x = (spot[0] / px).toFloat().dp; val y = (spot[1] / px).toFloat().dp
        if (moving) Pulse(Modifier.offset(x - 44.dp, y - 44.dp).size(88.dp))
        Canvas(Modifier.offset(x - 13.dp, y - 13.dp).size(26.dp)) { if (!skin.dark) drawCircle(skin.ink.copy(alpha = seen.value), size.width * 0.36f); drawCircle((if (skin.dark) Color.White else skin.ink).copy(alpha = 0.26f * seen.value)); drawCircle(Color.White.copy(alpha = seen.value), size.width * 0.29f) }
    }
}

/** A stone of the string by itself, large, on its cord. It settles as if just let go. [across] lays the string on its side, running off to the right. */
@Composable
internal fun OneStone(mark: Mark, side: Dp, modifier: Modifier = Modifier, moving: Boolean = true, swing: Float = 1f, tail: Boolean = true, across: Boolean = false) {
    val dusk = dusk(); val res = LocalContext.current.resources; val stone = remember(mark) { decode(res, stones[mark.ordinal]) }; val shade = remember { decode(res, R.drawable.shade_stone) }
    val cord = remember { decode(res, R.drawable.bead_cord) }; val seed = remember { decode(res, R.drawable.bead_seed) }; val little = remember { decode(res, R.drawable.shade_seed) }
    val drop = remember(mark) { Animatable(if (moving) -swing else 0f) }
    LaunchedEffect(mark) { drop.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessVeryLow)) }
    Canvas(modifier.graphicsLayer { val d = drop.value * side.toPx() * 0.55f; if (across) translationX = -d else translationY = d }) {
        val r = side.toPx() / 2; val c = Offset(size.width / 2, size.height / 2); val unit = r / 0.46f; val far = size.maxDimension * 1.4f
        // Along the string: up is off the top of the page, or off its right side when it lies across.
        fun on(d: Float) = if (across) Offset(c.x + d, c.y) else Offset(c.x, c.y - d)
        shade?.let { shadow(it, c, r * 9.565f, dusk) }
        if (across) cord?.let { val twist = 0.1848f * unit; var d = 0f; while (d < far) { put(it, on(d), 0.1215f * unit, twist + 1.5f, turn = 90f); d += twist } }
        else { hang(c.copy(y = -size.height), c.y, unit, cord, null); if (tail) hang(c, size.height * 2, unit, cord, null) }
        for (way in if (tail) listOf(1, -1) else listOf(1)) for (i in 0 until 9) { val p = on(way * (r * 1.30f + unit * 0.085f * (1 + 2 * i))); little?.let { shadow(it, p, 1.4f * unit, dusk) }; seed?.let { put(it, p, 0.24f * unit) } }
        stone?.let { put(it, c, r * 3.043f, turn = if (across) 90f else 0f) }
    }
}

/** How deep a shadow falls on the cloth: softer on the pale one. */
@Composable
internal fun dusk() = if (LocalSkin.current.dark) 0.92f else 0.55f

internal fun DrawScope.put(im: ImageBitmap, c: Offset, side: Float, high: Float = side, alpha: Float = 1f, turn: Float = 0f) = rotate(turn, c) {
    drawImage(im, dstOffset = IntOffset((c.x - side / 2).roundToInt(), (c.y - high / 2).roundToInt()), dstSize = IntSize(side.roundToInt(), high.roundToInt()), alpha = alpha, filterQuality = FilterQuality.Medium)
}
internal fun DrawScope.shadow(im: ImageBitmap, c: Offset, side: Float, alpha: Float) = put(im, c, side, alpha = alpha)

/** A straight length of cord from [from] down to [to]. [unit] is the size the pictures were made at. */
internal fun DrawScope.hang(from: Offset, to: Float, unit: Float, cord: ImageBitmap?, shade: ImageBitmap?) {
    val twist = 0.1848f * unit; var y = from.y
    if (shade != null) { var a = from.y; while (a < to) { val y0 = a.roundToInt(); val y1 = (a + twist).coerceAtMost(to).roundToInt(); drawImage(shade, dstOffset = IntOffset((from.x - 0.4915f * unit).roundToInt(), y0), dstSize = IntSize((0.983f * unit).roundToInt(), y1 - y0), alpha = 0.92f, filterQuality = FilterQuality.Low); a += twist } }
    if (cord != null) while (y < to) { put(cord, Offset(from.x, y + twist / 2), 0.1215f * unit, twist + 1.5f); y += twist }
}

/** A short length of the string let down from the top of a page. */
@Composable
internal fun Strand(marks: List<Mark>, modifier: Modifier, tasselled: Boolean = true) {
    val dusk = dusk(); val res = LocalContext.current.resources; val pictures = remember(marks) { marks.map { decode(res, stones[it.ordinal]) } }; val shade = remember { decode(res, R.drawable.shade_stone) }
    val cord = remember { decode(res, R.drawable.bead_cord) }; val seed = remember { decode(res, R.drawable.bead_seed) }; val little = remember { decode(res, R.drawable.shade_seed) }; val tassel = remember { decode(res, R.drawable.bead_tassel) }; val under = remember { decode(res, R.drawable.shade_tassel) }
    val drop = remember { Animatable(-0.5f) }; LaunchedEffect(Unit) { drop.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessVeryLow)) }
    Canvas(modifier.graphicsLayer { translationY = drop.value * size.height }) {
        val x = size.width / 2; val unit = 66.dp.toPx(); val r = 0.255f * unit; val foot = size.height - (if (tasselled) 1.55f else 0f) * unit
        if (tasselled) under?.let { shadow(it, Offset(x, foot + 0.8f * unit), 3.2f * unit, dusk) }
        val all = marks.indices.map { Offset(x, foot - (0.42f + 0.60f * it) * unit) }; var y = all.last().y - 0.42f * unit; val high = size.height; val small = buildList { while (y > -high) { add(Offset(x, y)); y -= 0.166f * unit } }
        all.forEach { p -> shade?.let { shadow(it, p, r * 9.565f, dusk) } }; small.forEach { p -> little?.let { shadow(it, p, 1.4f * unit, dusk) } }
        hang(Offset(x, -size.height), if (tasselled) foot else all.first().y, unit, cord, null)
        if (tasselled) tassel?.let { put(it, Offset(x, foot + 0.8f * unit), unit, 2 * unit) }
        small.forEach { p -> seed?.let { put(it, p, 0.24f * unit) } }; all.forEachIndexed { i, p -> pictures[i]?.let { put(it, p, r * 3.043f) } }
    }
}

/** The moon set in brass, lying on the cloth on a string that runs off both sides of the page. */
@Composable
internal fun Amulet(moon: ImageBitmap?, center: Float, modifier: Modifier) {
    val pale = !LocalSkin.current.dark; val dusk = dusk(); val res = LocalContext.current.resources; val whole by produceState<ImageBitmap?>(null) { value = withContext(Dispatchers.Default) { MoonRender.disc(MoonRender.moonTexture(res), 300, 178.0, 0.0, 0.0).asImageBitmap() } }; val shade = remember { decode(res, R.drawable.shade_stone) }; val seed = remember { decode(res, R.drawable.bead_seed) }; val little = remember { decode(res, R.drawable.shade_seed) }
    val sides = remember { listOf(Mark.ISHA, Mark.IFTAR, Mark.MAGHRIB).map { decode(res, stones[it.ordinal]) } }
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height * center); val r = 82.dp.toPx(); val unit = 92.dp.toPx(); val small = 0.235f * unit
        // A shallow bow: it hangs lowest where the moon is.
        fun bow(x: Float) = Offset(x, c.y - r * 0.92f - ((x - c.x) / c.x).let { it * it } * 44.dp.toPx())
        val wide = size.width
        val at = buildList {
            for (way in listOf(-1, 1)) { var x = c.x + way * r * 0.52f; var i = 0; while (x > -unit && x < wide + unit) { val big = i in 3..5; val half = (if (big) small * 1.32f else 0.083f * unit); x += way * half; add(Triple(bow(x), if (big) i - 3 else -1, way)); x += way * half; i++ } }
        }
        at.forEach { (p, k, _) -> if (k < 0) little?.let { shadow(it, p, 1.4f * unit, dusk) } else shade?.let { shadow(it, p, small * 9.565f, dusk) } }
        shade?.let { shadow(it, c, r * 8.6f, dusk) }
        var last: Offset? = null; var x = -10f; while (x < size.width + 10) { val p = bow(x); last?.let { drawLine(Color(0xFFB4423A), it, p, 0.035f * unit) }; last = p; x += 6f }
        at.forEach { (p, k, _) -> if (k < 0) seed?.let { put(it, p, 0.24f * unit) } else sides[k]?.let { put(it, p, small * 3.043f, turn = 90f + (c.x - p.x) / c.x * 14f) } }
        // The bail, the brass and the moon.
        drawCircle(Color(0xFF6B4A1C), 9.dp.toPx(), Offset(c.x, c.y - r - 4.dp.toPx())); drawCircle(Color(0xFFC79A4B), 7.dp.toPx(), Offset(c.x - 0.6.dp.toPx(), c.y - r - 4.8.dp.toPx())); drawCircle(Color(0xFF14241C), 3.2.dp.toPx(), Offset(c.x, c.y - r - 4.4.dp.toPx()))
        drawCircle(Brush.linearGradient(listOf(Color(0xFFE2BE79), Color(0xFFB4863C), Color(0xFF6E4B1B)), Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r)), r, c)
        drawCircle(Brush.linearGradient(listOf(Color(0xFF6A481A), Color(0xFFA97C36), Color(0xFFD9B26B)), Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r)), r - 3.dp.toPx(), c)
        drawCircle(if (pale) evening(false, c, r) else androidx.compose.ui.graphics.SolidColor(Color(0xFF05070A)), r - 6.dp.toPx(), c)
        if (!pale) whole?.let { val q = 2 * (r - 7.dp.toPx()); put(it, c, q, alpha = 0.30f) }
        moon?.let { val q = 2 * (r - (if (pale) 20 else 7).dp.toPx()); drawImage(it, dstOffset = IntOffset((c.x - q / 2).roundToInt(), (c.y - q / 2).roundToInt()), dstSize = IntSize(q.roundToInt(), q.roundToInt()), filterQuality = FilterQuality.Medium, blendMode = if (pale) androidx.compose.ui.graphics.BlendMode.SrcOver else androidx.compose.ui.graphics.BlendMode.Screen) }
    }
}

/** One step coming out of the wall, with the ball on it. It drops in when the page opens. */
@Composable
internal fun OneStep(modifier: Modifier, mark: Mark, moving: Boolean, ringing: Boolean = false, lower: Dp = 0.dp) {
    val res = LocalContext.current.resources; val dark = LocalSkin.current.dark
    val wall = remember(dark, ringing) { decode(res, if (ringing) (if (dark) R.drawable.zeena_alarm else R.drawable.zeena_alarm_light) else if (dark) R.drawable.zeena_page else R.drawable.zeena_page_light) }
    val ball = remember(dark) { decode(res, if (dark) R.drawable.zeena_ball else R.drawable.zeena_ball_light) }; val cast = remember { decode(res, R.drawable.zeena_cast) }
    val high = remember(mark) { Animatable(if (moving) 1f else 0f) }; val play = LocalPlay.current
    LaunchedEffect(mark) {
        if (!moving) return@LaunchedEffect
        // Let go from above, it bounces twice and lies still; under an alarm it goes on.
        do {
            high.animateTo(0f, tween(430, easing = { it * it })); if (!ringing) play.hit(Sfx.BALL, 0.8f)
            for ((h, ms) in if (ringing) listOf(0.55f to 420) else listOf(0.22f to 230, 0.06f to 120)) { high.animateTo(h, tween(ms, easing = { 1 - (1 - it) * (1 - it) })); high.animateTo(0f, tween(ms, easing = { it * it })); if (!ringing) play.hit(Sfx.BALL, h * 1.6f) }
        } while (ringing)
    }
    Canvas(modifier) {
        val im = wall ?: return@Canvas; val px = im.width / 412f; val u = size.width / 412f; val w = size.width.roundToInt(); val step = if (ringing) 560f else 252f
        // The part with the step keeps its shape; what is under it only grows longer. For an alarm the step stands where the page has room for it.
        val top = if (ringing) (size.height * 0.60f) else (step * u + lower.toPx()); val cut = step + 70f
        fun strip(from: Float, to: Float, y0: Float, y1: Float) = drawImage(im, IntOffset(0, (from * px).roundToInt()), IntSize(im.width, ((to - from) * px).roundToInt()), IntOffset(0, y0.roundToInt()), IntSize(w, (y1.roundToInt() - y0.roundToInt()).coerceAtLeast(1)), filterQuality = FilterQuality.Medium)
        strip(0f, step - 40, 0f, top - 40 * u); strip(step - 40, cut, top - 40 * u, top + 70 * u); strip(cut, 892f, top + 70 * u, maxOf(size.height, top + 71 * u))
        val r = (if (ringing) 30f else 31f) * u + lower.toPx() * 0.13f; val x = (if (ringing) 206f else 331f) * u; val floor = top - r * 1.558f; val c = Offset(x, floor - high.value * (if (ringing) 150f else 120f) * u)
        cast?.let { put(it, Offset(x + high.value * 60 * u, floor + high.value * 20 * u), r * 7.4f, alpha = (if (dark) 0.66f else 0.55f) * (1 - 0.5f * high.value)) }; ball?.let { put(it, c, r * 2.08f) }
    }
}

/** The dial by itself, its shadow at one time of the day. */
@Composable
internal fun SmallDial(minute: Int, all: List<Moment>, mark: Mark, modifier: Modifier, moving: Boolean = true) {
    val res = LocalContext.current.resources; val skin = LocalSkin.current
    val disc = remember(skin.dark) { decode(res, if (skin.dark) R.drawable.saaya_dial else R.drawable.saaya_dial_light) }; val pin = remember(skin.dark) { decode(res, if (skin.dark) R.drawable.saaya_pin else R.drawable.saaya_pin_light) }; val cast = remember { decode(res, R.drawable.saaya_cast) }
    val turn = remember { Animatable(minute - if (moving) 240f else 0f) }
    LaunchedEffect(minute) { if (moving) turn.animateTo(minute.toFloat(), tween(1300, easing = FastOutSlowInEasing)) }
    Canvas(modifier) { val c = Offset(size.width / 2, size.height / 2); val r = size.width * 0.44f; stone(c, r, skin, disc, turn.value, all, mark); pin(c, r, skin, turn.value, pin, cast) }
}

/** The sky seen through a round opening: dark at night, a pale dusk by day. */
private fun evening(dark: Boolean, c: Offset, r: Float) = if (dark) Brush.linearGradient(listOf(Color(0xFF070B14), Color(0xFF141C2C)), Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r)) else Brush.verticalGradient(listOf(Color(0xFFA9C2E2), Color(0xFFDCE4EC), Color(0xFFF6DDBE)), c.y - r, c.y + r)

/** The moon in a round hollow of the wall or the stone. */
@Composable
internal fun Niche(moon: ImageBitmap?, center: Float, modifier: Modifier) {
    val skin = LocalSkin.current; val res = LocalContext.current.resources
    val disc = remember(skin) { if (skin.design == Design.SAAYA) decode(res, if (skin.dark) R.drawable.saaya_dial else R.drawable.saaya_dial_light) else null }
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height * center); val r = (if (disc != null) 74 else 82).dp.toPx()
        disc?.let { stone(c, 110.dp.toPx(), skin, it, 90f, emptyList(), null) }
        val lip = if (skin.dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.55f)
        drawCircle(Brush.linearGradient(listOf(Color.Black.copy(alpha = if (skin.dark) 0.55f else 0.30f), Color.Transparent, lip), Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r)), r + 2.5.dp.toPx(), c)
        drawCircle(evening(skin.dark, c, r), r, c)
        moon?.let { val q = 2 * (r - (if (skin.dark) 9 else 20).dp.toPx()); put(it, c, q) }
    }
}
