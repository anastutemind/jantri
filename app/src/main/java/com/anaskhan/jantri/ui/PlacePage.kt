package com.anaskhan.jantri.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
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
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.NextTimes
import com.anaskhan.jantri.core.Overhead
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Qibla
import com.anaskhan.jantri.core.Settings
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * How a page with one large object on it is measured. The pictures were made on a page [WIDE] units wide, whose name
 * stands at [NAME]; [u] is one of those units on this screen and [x] and [y] turn a place on that page into one here.
 */
internal class Stand(val u: Float, private val middle: Float, private val title: Float) {
    fun x(v: Float) = middle + (v - WIDE / 2) * u
    fun y(v: Float) = title + (v - NAME) * u
    companion object { const val WIDE = 412f; const val NAME = 58f }
}

/** How large the object may be: as wide as a phone is, and smaller where the page is low, so that [under] of words and buttons still stand over the tabs. */
internal fun unit(wide: Dp, page: Page, top: Dp, under: Dp, words: Float): Float = minOf(wide.value / Stand.WIDE, 1.25f, (page.height - page.bar - top - 28.dp - under).value / (words - Stand.NAME)).coerceAtLeast(0.55f)

/**
 * A picture of the whole page. Where the screen is wider than it, it melts at its sides into more of its own left part, which holds
 * nothing but wall; where the page is longer, its top and its foot go on as in a mirror.
 */
internal fun DrawScope.whole(im: ImageBitmap, at: Stand, alpha: Float = 1f, fill: Boolean = true, tall: Boolean = false) {
    val x0 = at.x(0f); val y0 = at.y(0f).roundToInt().toFloat(); val w = Stand.WIDE * at.u; val h = (w * im.height / im.width).roundToInt().toFloat(); val q = FilterQuality.Medium; val wide = size.width
    fun row(y: Float, draw: DrawScope.(IntOffset, IntSize) -> Unit) = draw(IntOffset(x0.roundToInt(), y.roundToInt()), IntSize(w.roundToInt() + 1, h.roundToInt()))
    fun DrawScope.line(y: Float) {
        if (x0 <= 1f) return row(y) { o, s -> drawImage(im, dstOffset = o, dstSize = s, alpha = alpha, filterQuality = q) }
        val soft = w * 0.14f; val a = x0 / wide; val b = (x0 + soft) / wide; val c = (x0 + w - soft) / wide; val d = (x0 + w) / wide
        fun DrawScope.part(blend: BlendMode, mask: Brush, draw: DrawScope.() -> Unit) { val paint = Paint().apply { blendMode = blend }; drawContext.canvas.saveLayer(Rect(0f, y, wide, y + h), paint); draw(); drawRect(mask, Offset(0f, y), Size(wide, h), blendMode = BlendMode.DstIn); drawContext.canvas.restore() }
        drawContext.canvas.saveLayer(Rect(0f, y, wide, y + h), Paint().apply { this.alpha = alpha })
        part(BlendMode.SrcOver, Brush.horizontalGradient(a to Color.Transparent, b to Color.Black, c to Color.Black, d to Color.Transparent, endX = wide)) { row(y) { o, s -> drawImage(im, dstOffset = o, dstSize = s, filterQuality = q) } }
        if (fill) part(BlendMode.Plus, Brush.horizontalGradient(a to Color.Black, b to Color.Transparent, c to Color.Transparent, d to Color.Black, endX = wide)) {
            // To and fro over the left fifth, so that no seam shows.
            val n = im.width / 5; val piece = w / 5; var k = 0
            while (k * piece < wide) { val x = (k * piece).roundToInt(); val s = ((k + 1) * piece).roundToInt() - x; withTransform({ if (k % 2 == 1) scale(-1f, 1f, Offset(x + s / 2f, 0f)) }) { drawImage(im, IntOffset(0, 0), IntSize(n, im.height), IntOffset(x, y.roundToInt()), IntSize(s, h.roundToInt()), filterQuality = q) }; k++ }
        }
        drawContext.canvas.restore()
    }
    if (tall && y0 > 0) withTransform({ scale(1f, -1f, Offset(0f, y0)) }) { line(y0) }
    // Under it the last strip goes on, to and fro, so that what stands higher up is not seen a second time.
    val foot = y0 + h; val strip = (h * 0.16f).roundToInt().toFloat(); var k = 0
    while (tall && foot + k * strip < size.height) { val n = k; withTransform({ translate(0f, (if (n % 2 == 0) n else n + 1) * strip); if (n % 2 == 0) scale(1f, -1f, Offset(0f, foot)) }) { clipRect(0f, foot - strip, wide, foot) { line(y0) } }; k++ }
    line(y0)
}

/** A round head of [r] with the light on its upper left, and the small shadow it throws. */
internal fun DrawScope.knob(c: Offset, r: Float, color: Color, shade: Offset = Offset(0.35f, 0.45f), dark: Float = 0.34f) {
    val s = c + Offset(shade.x * r, shade.y * r)
    if (dark > 0) drawCircle(Brush.radialGradient(0f to Color.Black.copy(alpha = dark), 0.55f to Color.Black.copy(alpha = dark * 0.8f), 1f to Color.Transparent, center = s, radius = r * 1.5f), r * 1.5f, s)
    fun mix(k: Float) = if (k > 0) androidx.compose.ui.graphics.lerp(color, Color.White, k) else androidx.compose.ui.graphics.lerp(color, Color.Black, -k)
    drawCircle(Brush.radialGradient(0f to mix(0.24f), 0.45f to mix(0.04f), 0.85f to mix(-0.24f), 1f to mix(-0.36f), center = c - Offset(r * 0.32f, r * 0.38f), radius = r * 1.42f), r, c)
}

internal fun red(skin: Skin) = when (skin.design) { Design.TASBIH -> Color(0xFFE8622F); Design.ZEENA -> if (skin.dark) Color(0xFFE2663C) else Color(0xFFC94F2E); Design.SAAYA -> if (skin.dark) Color(0xFFE0704A) else Color(0xFFC04E30); else -> Color(0xFFFF7A3C) }

/** What a page with one object shows first: the page's name on top, and the object standing under it. */
@Composable
internal fun rememberStand(full: Dp, top: Dp, under: Dp, words: Float): Stand {
    val page = page(); val density = LocalDensity.current
    return remember(full, page.height, page.bar, density, top, under) { Stand(unit(full, page, top, under, words) * density.density, full.value / 2 * density.density, with(density) { (top + 28.dp).toPx() }) }
}

/** The place, as the design's own object: the Earth, a globe on the string, a ball of clay, a map under the pin or behind the weight. */
@Composable
private fun PlaceObject(s: Settings, now: ZonedDateTime, at: Stand, modifier: Modifier) {
    val skin = LocalSkin.current; val dark = skin.dark; val res = LocalContext.current.resources; val px = at.u; val lat = s.lat; val lng = s.lng
    fun side(units: Float) = (units * px).roundToInt().coerceAtMost(1100)
    val seen = remember(lat, lng, skin.design) { Animatable(0f) }
    @Composable fun sprite(id: Int) = remember(id) { decode(res, id) }
    when (skin.design) {
        Design.ZAMEEN -> {
            val n = side(EARTH * 2); val r = n * R_EARTH / EARTH / 2; val eye = remember(n, lat, lng) { EarthEye.over(lat, lng, (n / 2f - 15.7f * n / (EARTH * 2)).toDouble(), r.toDouble(), n * 0.5, n * 0.5, 0.0) }; val minute = now.toEpochSecond() / 300
            val art by produceState<ImageBitmap?>(null, eye, minute, dark) { value = EarthArt.of(res, n, n, eye).lit(Overhead.at(now.toInstant()), emptyList(), emptyList(), 1.5, 1, !dark).asImageBitmap() }
            LaunchedEffect(art != null, lat, lng) { if (art != null) seen.animateTo(1f, tween(500)) }
            Canvas(modifier) {
                earth(Offset(at.x(206f), at.y(262f)), EARTH * 2 * px, art, dark, seen.value)
                val p = Offset(at.x(206f), at.y(246.3f)); drawCircle(Color.White.copy(alpha = 0.55f), 13 * px, p, style = Stroke(1.5f * px)); drawCircle(Color.White, 7.5f * px, p); drawCircle(red(skin), 5.5f * px, p)
            }
        }
        Design.TASBIH -> {
            val n = side(260f); val art by produceState<ImageBitmap?>(null, n, lat, lng) { value = PlaceArt.globe(res, PlaceArt.lapis, lat, lng, n).asImageBitmap() }; val front = sprite(R.drawable.place_front_t); val shade = sprite(R.drawable.place_shade_t); val dusk = dusk()
            LaunchedEffect(art != null, lat, lng) { if (art != null) seen.animateTo(1f, tween(500)) }
            Canvas(modifier) {
                shade?.let { whole(it, at, dusk, fill = false, tall = at.y(0f) > 0) }; art?.let { put(it, Offset(at.x(206f), at.y(262f)), 260 * px, alpha = seen.value) }
                // The cord goes on up, past the top of the picture, where the clock and battery stand high.
                front?.let { f -> 
                    val turn = f.width / Stand.WIDE; val piece = 60f; var y = -piece
                    while (at.y(y + piece) > 0) { drawImage(f, IntOffset((196 * turn).toInt(), 0), IntSize((20 * turn).toInt(), (piece * turn).toInt()), IntOffset(at.x(196f).roundToInt(), at.y(y).roundToInt()), IntSize((20 * px).roundToInt(), (piece * px).roundToInt() + 1)); y -= piece }
                    f.let { drawImage(it, dstOffset = IntOffset(at.x(0f).roundToInt(), at.y(0f).roundToInt()), dstSize = IntSize((Stand.WIDE * px).roundToInt() + 1, (Stand.WIDE * px * it.height / it.width).roundToInt() + 1), filterQuality = FilterQuality.Medium) }
                }
                knob(Offset(at.x(206f), at.y(262f - 13.6f)), 8.8f * px, red(skin))
            }
        }
        Design.ZEENA -> {
            val n = side(264f); val art by produceState<ImageBitmap?>(null, n, lat, lng, dark) { value = PlaceArt.globe(res, if (dark) PlaceArt.clayDark else PlaceArt.clay, lat, lng, n).asImageBitmap() }; val back = sprite(if (dark) R.drawable.place_back_z else R.drawable.place_back_z_light)
            LaunchedEffect(art != null, lat, lng) { if (art != null) seen.animateTo(1f, tween(500)) }
            Canvas(modifier) {
                back?.let { whole(it, at, tall = true) }
                art?.let { put(it, Offset(at.x(206f), at.y(262f)), 264 * px, alpha = seen.value) }; knob(Offset(at.x(206f), at.y(262f - 9.2f)), 8.5f * px, red(skin))
            }
        }
        Design.SAAYA -> {
            val n = side(2 * (MAP_S + PlaceArt.PAD)); val art by produceState<ImageBitmap?>(null, n, lat, lng, dark) { value = PlaceArt.map(res, if (dark) PlaceArt.stoneDark else PlaceArt.stone, lat, lng, n, px).asImageBitmap() }
            val disc = sprite(if (dark) R.drawable.saaya_dial else R.drawable.saaya_dial_light); val pin = sprite(if (dark) R.drawable.saaya_pin else R.drawable.saaya_pin_light); val cast = sprite(R.drawable.saaya_cast)
            LaunchedEffect(art != null, lat, lng) { if (art != null) seen.animateTo(1f, tween(500)) }
            Canvas(modifier) {
                val c = Offset(at.x(206f), at.y(262f)); val r = DIAL * px; slab(c, r, skin, disc, SIDE)
                art?.let { withLean(c) { put(it, c, 2 * (MAP_S + PlaceArt.PAD) * px, alpha = seen.value) } }
                for (k in 0 until 36) {
                    val a = Math.toRadians(k * 10.0); fun p(q: Float) = c + Offset((sin(a) * r * q).toFloat(), (-cos(a) * r * q * LEAN).toFloat())
                    val long = k % 9 == 0; drawLine(if (k == 0) red(skin) else skin.ink.copy(alpha = if (long) 0.95f else 0.72f), p(if (long) 0.915f else 0.935f), p(0.968f), (if (long) 3.6f else 2f) * px) }
                // Its head stands over the pin and falls with the shadow.
                val end = dial(SIDE, r * 0.60f); drawCircle(Brush.radialGradient(0f to Color.Black.copy(alpha = if (dark) 0.5f else 0.30f), 0.5f to Color.Black.copy(alpha = if (dark) 0.42f else 0.25f), 1f to Color.Transparent, center = c + end, radius = 12 * px), 12 * px, c + end)
                pin(c, r, skin, SIDE, pin, cast, 0.60f); knob(c - Offset(0f, r * 0.19f), 8.6f * px, red(skin), dark = 0f)
            }
        }
        Design.SAAHUL -> {
            val n = side(2 * (MAP_H + PlaceArt.PAD)); val art by produceState<ImageBitmap?>(null, n, lat, lng, dark) { value = PlaceArt.map(res, if (dark) PlaceArt.wallDark else PlaceArt.wall, lat, lng, n, px).asImageBitmap() }; val front = sprite(if (dark) R.drawable.place_front_h else R.drawable.place_front_h_light)
            LaunchedEffect(art != null, lat, lng) { if (art != null) seen.animateTo(1f, tween(500)) }
            Canvas(modifier) { art?.let { put(it, Offset(at.x(206f), at.y(300f)), 2 * (MAP_H + PlaceArt.PAD) * px, alpha = seen.value) }; front?.let { whole(it, at) } }
        }
    }
}
/** The Earth over the page's own sky. In the dark its picture is black where there is no Earth, so its light is laid over the stars. */
internal fun DrawScope.earth(c: Offset, side: Float, art: ImageBitmap?, dark: Boolean, seen: Float) {
    if (art == null) return
    if (!dark) return put(art, c, side, alpha = seen)
    drawCircle(Color.Black.copy(alpha = seen), side / 2 * R_EARTH / EARTH, c)
    // Its air thins out to nothing before the picture ends, so that no edge of it shows.
    val box = Rect(c, side / 2); drawContext.canvas.saveLayer(box, Paint().apply { blendMode = BlendMode.Plus; alpha = seen }); put(art, c, side)
    drawRect(Brush.radialGradient(0f to Color.Black, 0.90f to Color.Black, 0.995f to Color.Transparent, center = c, radius = side / 2), box.topLeft, box.size, blendMode = BlendMode.DstIn); drawContext.canvas.restore()
}
internal const val EARTH = 176f; internal const val R_EARTH = 146f; private const val DIAL = 146f; private const val MAP_S = 131.5f; private const val MAP_H = 172f
/** The minute on the dial its shadows fall towards: up and to the left. */
private const val SIDE = 460f

/** Where the name of the town starts, under the object. */
private fun words(d: Design) = when (d) { Design.ZEENA -> 462f; Design.SAAYA -> 446f; else -> 440f }

/** The place everything is worked out for, and the ways to change it. */
@Composable
internal fun PlacePage(s: Settings, onChange: (Settings) -> Unit, onBack: () -> Unit, onQibla: () -> Unit, top: Dp, clock: () -> ZonedDateTime = { ZonedDateTime.now(s.zone) }) {
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val context = LocalContext.current; val page = page(); val density = LocalDensity.current
    var cities by rememberSaveable { mutableStateOf(false) }; var exact by rememberSaveable { mutableStateOf(false) }
    val finder = rememberFinder { onChange(s.at(context, it)) }
    val now by produceState(clock(), s) { while (true) { value = clock(); kotlinx.coroutines.delay(20_000) } }; val today = now.toLocalDate(); val times = remember(today, s) { PrayerComputer.compute(today, s) }
    fun clock(m: Int) = PrayerComputer.fmt(m, s.use24Hour).substringBefore(' ')
    BoxWithConstraints(Modifier.bleed().fillMaxWidth().heightIn(min = page.height)) {
        val at = rememberStand(maxWidth, top, 188.dp * density.fontScale.coerceIn(1f, 1.4f), words(skin.design))
        PlaceObject(s, now, at, Modifier.matchParentSize().clearAndSetSemantics { })
        Column(Modifier.fillMaxWidth().padding(top = top, bottom = page.bar + 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(horizontal = 16.dp)) { PageTitle("Place", onBack) }
            val from = with(density) { at.y(words(skin.design)).toDp() } - top - 52.dp
            Spacer(Modifier.height(from.coerceAtLeast(0.dp)))
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                TownName(s.town)
                if (s.placeIsGuess) Text("A guess. Set your own town below.", Modifier.even(), style = type.titleMedium.lifted(), color = skin.key, textAlign = TextAlign.Center)
                val line = type.bodyLarge.copy(fontSize = 17.sp, lineHeight = 26.sp).lifted(); val bold = SpanStyle(color = skin.ink, fontWeight = FontWeight.Bold)
                Text(buildAnnotatedString { append("Sunrise "); withStyle(bold) { append(clock(times.sunrise)) }; append(", sunset "); withStyle(bold) { append(clock(times.maghrib)) } }, style = line, color = skin.soft, textAlign = TextAlign.Center)
                val next = remember(now, s) { NextTimes.after(now, NextTimes.around(today, s, false)) }
                Text(buildAnnotatedString { append("Next here: "); withStyle(bold.copy(color = skin.key)) { append(next.label.removeSuffix(" in")); append(" "); append(clock(next.at.hour * 60 + next.at.minute)) } }, style = line, color = skin.soft, textAlign = TextAlign.Center)
                Spacer(Modifier.height(13.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Bar(Modifier.weight(1f), "Find your town", Icons.Outlined.Search, skin.soft, skin.soft) { cities = true }
                    Column(Modifier.widthIn(min = 76.dp).clip(RoundedCornerShape(20.dp)).clickable(enabled = !finder.looking, role = Role.Button, onClick = finder.start).semantics(mergeDescendants = true) { contentDescription = "Use my current location" }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(54.dp).clip(CircleShape).background(skin.key.copy(alpha = if (finder.looking) 0.6f else 1f)), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.MyLocation, null, Modifier.size(25.dp), tint = skin.onKey) }
                        Text(if (finder.looking) "Finding you" else "Use mine", Modifier.padding(top = 5.dp, bottom = 4.dp).clearAndSetSemantics { }, style = type.bodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium).lifted(), color = skin.ink, maxLines = 1, softWrap = false)
                    }
                }
                finder.note?.let { Text(it, Modifier.padding(vertical = 4.dp).even(), style = type.bodyMedium.lifted(), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
                Spacer(Modifier.height(10.dp))
                val way = remember(s.lat, s.lng) { if (Qibla.hasDirection(s.lat, s.lng)) "${Qibla.bearing(s.lat, s.lng).roundToInt() % 360}°" else "" }
                Bar(Modifier.fillMaxWidth(), "Qibla from here", Icons.Outlined.Explore, skin.ink, skin.key, way, onQibla)
                Row(Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = "Edit coordinates", role = Role.Button) { exact = true }.heightIn(min = 48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    val state = (if (s.town == "Your point") "" else s.placeName.substringAfter(", ", "")).let { if (it.isEmpty()) "" else "$it, " }
                    Text(buildAnnotatedString { append("$state%.4f, %.4f".format(Locale.ENGLISH, s.lat, s.lng)); append("   "); withStyle(SpanStyle(color = skin.key, fontWeight = FontWeight.Bold)) { append("Edit") } }, Modifier.even(), style = type.bodyMedium.copy(fontSize = 15.sp).lifted(), color = skin.soft, textAlign = TextAlign.Center)
                }
            }
        }
    }
    if (cities) CityPickerDialog(onDismiss = { cities = false }, onPick = { onChange(s.at(it)); cities = false })
    if (exact) CoordinatesDialog(s.lat, s.lng, { exact = false }) { lat, lng -> onChange(s.atPoint(context, lat, lng)); exact = false }
}

/** The town, as large as its name lets it be. */
@Composable
private fun TownName(name: String) = BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    val measurer = rememberTextMeasurer(); val room = constraints.maxWidth; val base = MaterialTheme.typography.displaySmall.lifted(); val heavy = LocalSkin.current.heavy
    fun of(size: Int) = base.copy(fontSize = size.sp, lineHeight = (size * 1.12f).sp, fontWeight = heavy, letterSpacing = (-size * 0.02f).sp)
    val size = remember(name, room, base) { (44 downTo 28 step 2).firstOrNull { measurer.measure(name, of(it), maxLines = 1, softWrap = false).size.width <= room } ?: 28 }
    Whole { Text(name, Modifier.even().semantics { heading() }, style = of(size), color = LocalSkin.current.ink, textAlign = TextAlign.Center) }
}

/** One long rounded bar to press. */
@Composable
internal fun Bar(modifier: Modifier, text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, ink: Color, tint: Color, end: String? = null, onClick: () -> Unit) {
    val skin = LocalSkin.current; val shape = RoundedCornerShape(27.dp); val type = MaterialTheme.typography
    Row(modifier.heightIn(min = 54.dp).clip(shape).background(skin.sheet).border(1.dp, skin.rim, shape).clickable(role = Role.Button, onClick = onClick).padding(start = 17.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(22.dp), tint = tint); Spacer(Modifier.width(12.dp))
        Text(text, Modifier.weight(1f), style = type.bodyLarge.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium), color = ink)
        if (end != null) { Text(end, Modifier.padding(start = 8.dp), style = type.bodyLarge.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"), color = skin.soft, maxLines = 1, softWrap = false); Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.padding(start = 4.dp).size(22.dp), tint = skin.soft) }
    }
}
