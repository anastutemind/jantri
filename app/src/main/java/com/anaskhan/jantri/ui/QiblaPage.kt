package com.anaskhan.jantri.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Compass
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.Overhead
import com.anaskhan.jantri.core.Qibla
import com.anaskhan.jantri.core.Settings
import java.time.Instant
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** What the page can say just now. */
private enum class Say { FACING, TURN, UNSURE, WAITING, NONE, PLACE, HERE }

/** Which way to turn for the qibla, drawn with the design's own object. Straight up on the screen is straight ahead. */
@Composable
internal fun QiblaPage(s: Settings, compass: State<Compass>, onBack: () -> Unit, onPlace: () -> Unit, top: Dp, clock: () -> Instant = { Instant.now() }) {
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val page = page(); val density = LocalDensity.current; val play = LocalPlay.current; val grow = density.fontScale.coerceIn(1f, 1.4f)
    val way = remember(s.lat, s.lng) { Qibla.bearing(s.lat, s.lng) }; val far = remember(s.lat, s.lng) { Qibla.kilometres(s.lat, s.lng) }; val known = !s.placeIsGuess && Qibla.hasDirection(s.lat, s.lng)
    val say by remember(way, known, s.placeIsGuess) { derivedStateOf {
        val c = compass.value
        when { s.placeIsGuess -> Say.PLACE; !known -> Say.HERE; c.state == Compass.State.NONE -> Say.NONE; c.state == Compass.State.WAITING -> Say.WAITING; c.state == Compass.State.UNSURE -> Say.UNSURE; Qibla.facing(Qibla.turn(c.heading, way)) -> Say.FACING; else -> Say.TURN }
    } }
    // One light tap when the phone comes to face it.
    LaunchedEffect(say == Say.FACING) { if (say == Say.FACING) play.hit(when (skin.design) { Design.TASBIH -> Sfx.BEADS; Design.ZEENA -> Sfx.BALL; Design.SAAYA -> Sfx.STONE; Design.SAAHUL -> Sfx.CLAY; Design.ZAMEEN -> Sfx.TOUCH }, 0.8f) }
    val clear by animateFloatAsState(if (say == Say.UNSURE || say == Say.PLACE || say == Say.HERE || say == Say.WAITING) 0.42f else 1f, tween(350), label = "clear")
    // Without a compass the object lies as a map does, north at the top.
    val heading = { compass.value.let { if (it.state == Compass.State.NONE || it.state == Compass.State.WAITING) 0f else it.heading } }

    BoxWithConstraints(Modifier.bleed().fillMaxWidth().heightIn(min = page.height)) {
        val at = rememberStand(maxWidth, top, 158.dp * grow, WORDS)
        QiblaObject(s, way, heading, clock, at, Modifier.matchParentSize().graphicsLayer { alpha = clear }.clearAndSetSemantics { }, say == Say.PLACE || say == Say.HERE || say == Say.WAITING)
        Column(Modifier.fillMaxWidth().padding(top = top, bottom = page.bar + 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(horizontal = 16.dp)) { PageTitle("Qibla", onBack) }
            Spacer(Modifier.height((with(density) { at.y(WORDS).toDp() } - top - 52.dp).coerceAtLeast(0.dp)))
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val small = type.bodyLarge.copy(fontSize = 18.sp, lineHeight = 25.sp).lifted(); val lead = type.headlineSmall.copy(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Medium).lifted()
                val large = type.displaySmall.copy(fontSize = 38.sp, lineHeight = 45.sp, fontWeight = skin.heavy, letterSpacing = (-0.8).sp, textAlign = TextAlign.Center).lifted()
                @Composable fun big(text: String) = Text(text, Modifier.even().semantics { liveRegion = LiveRegionMode.Polite }, style = large, color = skin.key, textAlign = TextAlign.Center)
                @Composable fun note(text: String) = Text(text, Modifier.even().padding(top = 4.dp), style = small, color = skin.soft, textAlign = TextAlign.Center)
                // Turning and facing stand in the same room, so nothing under them moves.
                Column(Modifier.fillMaxWidth().heightIn(min = 146.dp * grow), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (say) {
                        Say.TURN -> {
                            val turn by remember(way) { derivedStateOf { Qibla.turn(compass.value.heading, way).roundToInt() } }; val n = abs(turn)
                            if (n >= 170) { Spacer(Modifier.height(16.dp)); big("Turn around"); note("Makkah is behind you") }
                            else Column(Modifier.semantics(mergeDescendants = true) { contentDescription = "Turn ${if (turn > 0) "right" else "left"}, ${if (n > 60) "a long way" else if (n > 20) "a little more" else "almost there"}"; liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (turn > 0) "Turn right" else "Turn left", Modifier.clearAndSetSemantics { }, style = lead, color = skin.soft)
                                Figures("$n°", type.displayLarge.copy(fontSize = 74.sp, lineHeight = 80.sp, fontWeight = skin.heavy, letterSpacing = (-2).sp, fontFeatureSettings = "tnum").lifted(), Modifier.clearAndSetSemantics { }, color = skin.key)
                            }
                        }
                        Say.FACING -> { Spacer(Modifier.height(16.dp)); big("Facing the qibla"); note("Makkah is straight ahead") }
                        Say.UNSURE -> { Spacer(Modifier.height(8.dp)); big("Not sure yet"); note("Something near is upsetting the compass. Move away from metal, then wave the phone in a figure of eight.") }
                        Say.WAITING -> { Spacer(Modifier.height(16.dp)); big("One moment"); note("Reading the phone's compass") }
                        Say.NONE -> { Spacer(Modifier.height(8.dp)); big("${way.roundToInt() % 360}° from north"); note("That is ${Qibla.plain(way)}. This phone has no compass, so find north another way and turn clockwise from it.") }
                        Say.PLACE -> { Spacer(Modifier.height(8.dp)); big("Where are you?"); note("The qibla depends on your town, and it isn't set yet.") }
                        Say.HERE -> { Spacer(Modifier.height(8.dp)); big(if (far < 5) "You are in Makkah" else "No one way"); note(if (far < 5) "This point is the Kaaba itself. Use your exact place to find the way to it." else "From the far side of the Earth, every way leads to Makkah.") }
                    }
                }
                Spacer(Modifier.height(4.dp))
                if (say == Say.PLACE || say == Say.HERE) Bar(Modifier.widthIn(max = 320.dp).fillMaxWidth().padding(top = 8.dp), if (say == Say.PLACE) "Set your place" else "Change the place", Icons.Outlined.Place, skin.ink, skin.key, "", onPlace)
                else {
                    val line = type.bodyLarge.copy(fontSize = 17.sp, lineHeight = 24.sp).lifted()
                    Text(buildAnnotatedString { append("From "); withStyle(SpanStyle(color = skin.ink, fontWeight = FontWeight.Bold)) { append(if (s.town == "Your point") "your point" else s.town) }; append(", ${"%,d".format(Locale.ENGLISH, far)} km to Makkah") }, Modifier.even(), style = line, color = skin.soft, textAlign = TextAlign.Center)
                    Text(if (far < 25) "So near Makkah, only your exact place gives the right way. Set it with Use mine on the Place page." else if (say == Say.NONE) "On the picture, north is at the top" else "Hold the phone flat, away from metal", Modifier.padding(top = 14.dp).even(), style = type.bodyMedium.copy(fontSize = 15.sp, lineHeight = 21.sp).lifted(), color = skin.soft, textAlign = TextAlign.Center)
                }
            }
        }
    }
}
private const val WORDS = 502f; private const val MID = 300f

/** The object that turns. [heading] is where the phone points; the qibla lies [way] degrees from north. [blank] leaves the qibla off it. */
@Composable
private fun QiblaObject(s: Settings, way: Double, heading: () -> Float, clock: () -> Instant, at: Stand, modifier: Modifier, blank: Boolean) {
    val skin = LocalSkin.current; val dark = skin.dark; val res = LocalContext.current.resources; val px = at.u; val measurer = rememberTextMeasurer(); val type = MaterialTheme.typography; val density = LocalDensity.current; val turning by rememberUpdatedState(heading)
    @Composable fun sprite(id: Int) = remember(id) { decode(res, id) }
    // Letters on the object keep its own scale, whatever size the phone's words are.
    fun letters(size: Float, weight: FontWeight = FontWeight.Bold) = type.titleMedium.copy(fontSize = (size * px / density.density / density.fontScale).sp, lineHeight = (size * 1.1f * px / density.density / density.fontScale).sp, fontWeight = weight, letterSpacing = 0.sp)
    fun DrawScope.round(c: Offset, angle: Double, r: Float, lean: Float = 1f) = c + Offset((sin(Math.toRadians(angle)) * r).toFloat(), (-cos(Math.toRadians(angle)) * r * lean).toFloat())
    val middle = { Offset(at.x(206f), at.y(MID)) }
    when (skin.design) {
        Design.TASBIH -> {
            val seed = sprite(R.drawable.bead_seed); val shade = sprite(R.drawable.shade_seed); val north = sprite(R.drawable.bead_dhuhr); val gold = sprite(R.drawable.qibla_gold); val cap = sprite(R.drawable.qibla_cap); val under = sprite(R.drawable.shade_stone); val dusk = dusk()
            val big = letters(36f); val little = letters(15f, FontWeight.Medium)
            Canvas(modifier) {
                val c = middle(); val r = 142 * px; val h = turning().toDouble(); val to = way - h
                // Thirty three small beads between the gold one's two sides, as on a tasbih; the one nearest north is blue.
                val free = if (blank) 0.0 else Math.toDegrees(0.44 / 1.42); val last = if (blank) 39 else 32; val step = if (blank) 9.0 else (360 - 2 * free) / 32; val k0 = (0..last).minBy { abs(((to + free + it * step + h + 180).mod(360.0)) - 180) }
                fun spot(k: Int) = round(c, to + free + k * step, r)
                val all = (0..last).map { spot(it) }
                all.forEachIndexed { k, p -> shade?.let { shadow(it, p, (if (k == k0) 26f else 21f) * px, dusk) } }; val g = round(c, to, r); if (!blank) under?.let { shadow(it, g, 30f * 9.565f * px * 0.62f, dusk) }
                // The cord, two strands that wind round each other.
                drawCircle(Color(0xFF8E2A26), r, c, style = Stroke(5.2f * px)); drawCircle(Color(0xFFCB4A42), r, c, style = Stroke(4f * px, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4f * px, 2f * px), 0f)))
                all.forEachIndexed { k, p -> if (k == k0) north?.let { put(it, p, 34f * px * BEAD, turn = (to + free + k * step + 90).toFloat()) } else seed?.let { put(it, p, 30.5f * px) } }
                if (!blank) { cap?.let { for (side in listOf(-1, 1)) { val a = to + side * 12.9; put(it, round(c, a, r), 40 * px, turn = (a + 12.9).toFloat()) } }; gold?.let { put(it, g, 64 * px) } }
                mark(at, skin, 104f)
                if (!blank) centre(measurer, "${way.roundToInt() % 360}°", big, skin.ink, Offset(c.x + 4 * px, at.y(292f))); if (!blank) centre(measurer, "from north", little, skin.soft, Offset(c.x, at.y(322f)))
            }
        }
        Design.ZAMEEN -> {
            val n = (EARTH * 2 * px).roundToInt().coerceAtMost(1100); val eye = remember(n, s.lat, s.lng) { EarthEye(s.lat, s.lng, (n * R_EARTH / EARTH / 2).toDouble(), n * 0.5, n * 0.5) }; val seen = remember(eye) { Animatable(0f) }
            val art by produceState<ImageBitmap?>(null, eye, dark) { while (true) { value = EarthArt.of(res, n, n, eye).lit(Overhead.at(clock()), emptyList(), emptyList(), 1.5, 1, !dark).asImageBitmap(); kotlinx.coroutines.delay(300_000) } }
            LaunchedEffect(art != null, eye) { if (art != null) seen.animateTo(1f, tween(500)) }
            val label = letters(14.5f)
            val kaaba = remember(eye) { eye.spot(Qibla.KAABA_LAT, Qibla.KAABA_LNG) }; val scale = EARTH * 2 * px / n
            Canvas(modifier) {
                val c = middle(); val h = turning(); val to = way - h; rotate(-h, c) { earth(c, EARTH * 2 * px, art, dark, seen.value) }; val edge = R_EARTH * px
                mark(at, skin, 106f)
                if (!blank) {
                    // Over the curve of the Earth the way to Makkah is a straight line from here; where it lies past the edge, or under this very mark, only the line is left.
                    val along = (kotlin.math.hypot(kaaba[0] - n / 2.0, kaaba[1] - n / 2.0) * scale).toFloat(); val near = kaaba[2] > 0.10 && along > 34 * px; val reach = if (near) along else edge * 0.965f; val end = round(c, to, reach); val rim = round(c, to, edge + 12 * px); val warm = Color(0xFFFFB45E)
                    drawLine(warm.copy(alpha = 0.22f), c, end, 11 * px, StrokeCap.Round); drawLine(warm.copy(alpha = 0.35f), c, end, 6.5f * px, StrokeCap.Round); drawLine(Color(0xFFFFE2B4), c, end, 3 * px, StrokeCap.Round)
                    drawLine(if (dark) warm else skin.key, end, rim, 2 * px, StrokeCap.Round, androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(0.5f * px, 6 * px), 0f))
                    if (near) rotate(to.toFloat(), end) { drawRoundRect(Color(0xFF111111), end - Offset(7 * px, 7 * px), Size(14 * px, 14 * px), CornerRadius(2 * px)); drawRoundRect(Color(0xFFFFD9A0), end - Offset(7 * px, 7 * px), Size(14 * px, 14 * px), CornerRadius(2 * px), style = Stroke(2 * px)) }
                    // Names stand beside their marks, on the side away from the line, and off each other.
                    val right = sin(Math.toRadians(to)) < 0.35; val name = measurer.measure("Makkah", label); val sx = if (right) 1 else -1
                    // Each on its own dark slip, since by day the ground under it can be as bright as the letters.
                    fun beside(p: Offset, t: androidx.compose.ui.text.TextLayoutResult, side: Int, down: Float) {
                        val o = Offset(when { side > 0 -> p.x + 24 * px; side < 0 -> p.x - 24 * px - t.size.width; else -> p.x - t.size.width / 2f }, p.y - t.size.height / 2f + down * px); val pad = Offset(8 * px, 2.5f * px); val box = Size(t.size.width + 2 * pad.x, t.size.height + 2 * pad.y)
                        drawRoundRect(Color(0xB3081226), o - pad, box, CornerRadius(box.height / 2)); drawText(t, Color.White, o)
                    }
                    // When the line lies on its side, the names go over and under it instead.
                    val rise = cos(Math.toRadians(to)); val lying = kotlin.math.abs(rise) < 0.7; val spot = if (near) end else round(c, to, edge * 0.80f)
                    val town = measurer.measure(if (s.town == "Your point") "You" else s.town, label, maxLines = 1)
                    if (lying) { val inward = (-sin(Math.toRadians(to)) * kotlin.math.abs(rise) * name.size.width * 0.8).toFloat(); beside(spot + Offset(inward, 0f), name, 0, if (rise > 0) -25f else 25f); beside(c, town, 0, if (rise > 0) 28f else -28f) }
                    else { beside(spot, name, sx, 0f); beside(c, town, sx, if (rise > 0) 17f else -17f) }
                }
                drawCircle(Color.White.copy(alpha = 0.5f), 12 * px, c, style = Stroke(2 * px)); drawCircle(Color.White, 7 * px, c)
            }
        }
        Design.ZEENA -> {
            val plate = sprite(if (dark) R.drawable.qibla_plate else R.drawable.qibla_plate_light); val ball = sprite(if (dark) R.drawable.zeena_ball else R.drawable.zeena_ball_light); val cast = sprite(R.drawable.zeena_cast); val n = measurer.measure("N", letters(30f))
            Canvas(modifier) {
                val c = middle(); val h = turning().toDouble(); plate?.let { drawImage(it, dstOffset = IntOffset(at.x(0f).roundToInt(), at.y(100f).roundToInt()), dstSize = IntSize((Stand.WIDE * px).roundToInt(), (400 * px).roundToInt()), filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium) }
                // The disc in the middle stands a little higher than the channel, so it is seen a little higher too.
                val p = round(c, -h, 83f * px, 0.978f) - Offset(0f, 2.5f * px); drawText(n, if (dark) Color(0xFFEDE3D2) else Color(0xFF2B1C10), Offset(p.x - n.size.width / 2f, p.y - n.size.height / 2f))
                if (!blank) { val b = round(c, way - h, 129.6f * px, 0.978f) + Offset(0f, 0.5f * px); cast?.let { put(it, b + Offset(8 * px, 10 * px), 66 * px, alpha = if (dark) 0.9f else 0.7f) }; ball?.let { put(it, b - Offset(0f, 3 * px), 38 * px) } }
            }
        }
        Design.SAAYA -> {
            val disc = sprite(if (dark) R.drawable.saaya_dial else R.drawable.saaya_dial_light); val pin = sprite(if (dark) R.drawable.saaya_pin else R.drawable.saaya_pin_light); val cast = sprite(R.drawable.saaya_cast); val face = letters(25f); val marks = listOf("N", "E", "S", "W").map { measurer.measure(it, face) }
            Canvas(modifier) {
                val c = middle(); val r = 155 * px; val h = turning().toDouble(); val to = (way - h).mod(360.0); val fall = ((to + 180).mod(360.0) * 4).toFloat()
                peg(at, skin, 117f, 143f); slab(c, r, skin, disc, if (blank) 460f else fall)
                for (k in 0 until 72) { val a = k * 5 - h; val long = k % 9 == 0; drawLine(skin.ink.copy(alpha = if (long) 0.95f else 0.62f), round(c, a, r * if (long) 0.885f else 0.915f, LEAN), round(c, a, r * 0.962f, LEAN), (if (long) 3f else 1.7f) * px) }
                marks.forEachIndexed { k, m -> val p = round(c, k * 90 - h, r * 0.77f, LEAN); drawText(m, if (k == 0) skin.key else skin.ink, Offset(p.x - m.size.width / 2f, p.y - m.size.height / 2f)) }
                if (!blank) pin(c, r, skin, fall, pin, cast, 0.90f) else pin(c, r, skin, 460f, pin, null)
            }
        }
        Design.SAAHUL -> {
            val dot = if (dark) Color(0xFFA06A53) else Color(0xFFF3EDE2); val red = if (dark) Color(0xFFE9AE40) else Color(0xFFCB4630); val tail = if (dark) Color(0xFFDCCBB2) else Color(0xFFF3EDE2)
            Canvas(modifier) {
                val c = middle(); val r = 155 * px; val h = turning().toDouble(); peg(at, skin, 111f, 133f)
                for (k in 0 until 24) { val size = if (k == 0) 10.5f else if (k % 6 == 0) 7.5f else 4.5f; knob(round(c, k * 15 - h, r), size * px, if (k == 0) red else dot, Offset(0.55f, 0.65f), if (dark) 0.5f else 0.30f) }
                if (!blank) needle(c, way - h, r * 0.80f, px, red, tail, dark)
            }
        }
    }
}
/** The bead's picture has a little room around it. */
private const val BEAD = 3.043f / 2

/** The mark at the top of the page: straight ahead. */
private fun DrawScope.mark(at: Stand, skin: Skin, y: Float) {
    val p = Path().apply { moveTo(at.x(206f), at.y(y + 18)); lineTo(at.x(196.2f), at.y(y + 3.4f)); quadraticTo(at.x(195f), at.y(y + 1), at.x(198f), at.y(y + 1)); lineTo(at.x(214f), at.y(y + 1)); quadraticTo(at.x(217f), at.y(y + 1), at.x(215.8f), at.y(y + 3.4f)); close() }
    drawPath(p, skin.key)
}
/** The same as a small piece of clay on the wall. */
private fun DrawScope.peg(at: Stand, skin: Skin, from: Float, to: Float) {
    val px = at.u; val size = Size(7 * px, (to - from) * px); val o = Offset(at.x(206f) - size.width / 2, at.y(from)); val round = CornerRadius(1.4f * px)
    for (k in 1..3) drawRoundRect(Color.Black.copy(alpha = if (skin.dark) 0.22f else 0.12f), o + Offset(k * 1.0f * px, k * 1.1f * px), size, round); drawRoundRect(red(skin).let { if (skin.design == Design.SAAHUL) (if (skin.dark) Color(0xFFE9AE40) else Color(0xFFCB4630)) else it }, o, size, round)
}
private fun DrawScope.centre(measurer: TextMeasurer, text: String, style: TextStyle, color: Color, at: Offset) { val t = measurer.measure(text, style); drawText(t, color, Offset(at.x - t.size.width / 2f, at.y - t.size.height / 2f)) }

/** A needle of clay hanging before the wall: one half in the design's strong colour, which points, and a pale one. The light stays where it is while the needle turns. */
private fun DrawScope.needle(c: Offset, angle: Double, long: Float, px: Float, front: Color, back: Color, dark: Boolean) {
    fun half(ahead: Boolean, grow: Float = 0f): Path {
        val p = Path(); val n = 40; val l = long * (if (ahead) 1f else 0.78f) + grow; val w = 21.5f * px + grow
        fun side(t: Float) = w * (if (ahead) (1 - t.pow(1.9f)).coerceAtLeast(0f).pow(0.72f) else (1 - t.pow(2.6f)).coerceAtLeast(0f).pow(0.6f) * (1 - 0.25f * t))
        val d = if (ahead) -1 else 1
        p.moveTo(c.x - side(0f), c.y); for (i in 1..n) { val t = i / n.toFloat(); p.lineTo(c.x - side(t), c.y + d * l * t) }; for (i in n downTo 0) { val t = i / n.toFloat(); p.lineTo(c.x + side(t), c.y + d * l * t) }; p.close(); return p
    }
    val turn = angle.toFloat()
    translate(38 * px, 44 * px) { rotate(turn, c) { for (k in 6 downTo -4) { val a = (if (dark) 0.085f else 0.052f); drawPath(half(true, k * 1.5f * px), Color.Black.copy(alpha = a)); drawPath(half(false, k * 1.5f * px), Color.Black.copy(alpha = a)) } } }
    // How much of the light, which comes from the upper left, falls on its left flank.
    val a = Math.toRadians(angle); val lit = ((-cos(a)) * -0.64 + (-sin(a)) * -0.77).toFloat()
    rotate(turn, c) {
        for ((ahead, color) in listOf(true to front, false to back)) {
            val p = half(ahead); val w = 21.5f * px; fun shade(v: Float) = if (v > 0) lerp(color, Color.White, (v * 0.30f).coerceAtMost(1f)) else lerp(color, Color.Black, (-v * 0.46f).coerceAtMost(1f))
            clipPath(p) { drawRect(Brush.horizontalGradient(0f to shade(-0.35f + 0.9f * lit), 0.28f to shade(0.20f + 0.55f * lit), 0.5f to shade(0.22f), 0.72f to shade(0.20f - 0.55f * lit), 1f to shade(-0.35f - 0.9f * lit), startX = c.x - w, endX = c.x + w), c - Offset(w, long * 1.1f), Size(w * 2, long * 2.2f)) }
        }
        drawLine(Color.Black.copy(alpha = 0.16f), c - Offset(21f * px, 0f), c + Offset(21f * px, 0f), 1f * px)
    }
    knob(c, 7.5f * px, if (dark) Color(0xFFCDBBA2) else Color(0xFF4A4640), Offset(0.4f, 0.5f), 0.35f)
}
