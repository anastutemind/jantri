package com.anaskhan.jantri.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Design
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The clays, stones and paints in the order small things take them, so that neighbours always differ. */
internal val ORDER = listOf(Mark.MAGHRIB, Mark.SEHRI, Mark.ISHA, Mark.ASR, Mark.DHUHR, Mark.IFTAR, Mark.FAJR, Mark.SUNRISE)
private val PAINT = listOf(Color(0xFFC4502F), Color(0xFFE0A03C), Color(0xFF2F6F63), Color(0xFF2F5F8F), Color(0xFFEFE3D0), Color(0xFFB8733F), Color(0xFF7E8F6A), Color(0xFFA33A1E))

/** A design's own small object, the [i]th of its kind: a moon, a stone on its string, a ball on a step, a dial, or a weight. It fills its box and hangs from the box's top where it hangs at all. */
@Composable
internal fun Ornament(i: Int, modifier: Modifier) {
    val skin = LocalSkin.current; val res = LocalContext.current.resources
    when (skin.design) {
        Design.ZAMEEN -> if (i == 0) Box(modifier, contentAlignment = Alignment.Center) { SmallEarth(21.dp) } else {
            val moon by produceState<ImageBitmap?>(null, i, skin.dark) { value = withContext(Dispatchers.Default) { val turn = listOf(118.0, 62.0, 178.0, 90.0, 205.0, 268.0, 40.0, 150.0)[i % 8]; MoonRender.disc(MoonRender.moonTexture(res), 200, if (turn > 180) 360 - turn else turn, -12.0, if (turn > 180) 250.0 else 110.0, day = !skin.dark).asImageBitmap() } }
            Canvas(modifier) { moon?.let { put(it, center, size.minDimension * 0.92f) } }
        }
        Design.TASBIH -> {
            val stone = remember(i) { decode(res, stones[ORDER[i % 8].ordinal]) }; val shade = remember { decode(res, R.drawable.shade_stone) }; val cord = remember { decode(res, R.drawable.bead_cord) }; val seed = remember { decode(res, R.drawable.bead_seed) }; val dusk = dusk()
            Canvas(modifier) { val r = size.width * 0.36f; val c = Offset(center.x, size.height - r * 1.12f); shade?.let { shadow(it, c, r * 9.565f, dusk * 0.85f) }; hang(Offset(c.x, 0f), c.y, r / 0.40f, cord, null); seed?.let { s -> var y = c.y - r * 1.42f; while (y > -r * 0.3f) { put(s, Offset(c.x, y), r * 0.62f); y -= r * 0.42f } }; stone?.let { put(it, c, r * 3.043f) } }
        }
        Design.ZEENA -> {
            val ball = remember { decode(res, R.drawable.zeena_ball_white) }; val cast = remember { decode(res, R.drawable.zeena_cast) }
            Canvas(modifier) {
                val y = size.height * 0.80f; val r = size.width * 0.27f; val c = Offset(center.x, y - r - 2.dp.toPx()); slab(Offset(0f, y), Size(size.width, size.height - y), skin)
                cast?.let { put(it, c, r * 5.6f, alpha = if (skin.dark) 0.42f else 0.26f) }; ball?.let { painted(it, c, r * 2.08f, PAINT[i % 8]) }
            }
        }
        Design.SAAYA -> {
            val disc = remember(skin.dark) { decode(res, if (skin.dark) R.drawable.saaya_dial else R.drawable.saaya_dial_light) }; val pin = remember(skin.dark) { decode(res, if (skin.dark) R.drawable.saaya_pin else R.drawable.saaya_pin_light) }; val cast = remember { decode(res, R.drawable.saaya_cast) }
            Canvas(modifier) { val r = size.minDimension * 0.44f; val turn = 300f + i * 137f; stone(center, r, skin, disc, turn, emptyList(), null); pin(center, r, skin, turn, pin, cast) }
        }
        Design.SAAHUL -> {
            val clay = rememberClay()
            Canvas(modifier) { val h = size.width * 0.98f; hung(clay, clay(ORDER[i % 8], skin.dark), Offset(center.x, 0f), Offset(center.x, size.height - 4.dp.toPx()), h, skin.dark) }
        }
    }
}

internal fun DrawScope.painted(im: ImageBitmap, c: Offset, side: Float, tint: Color, alpha: Float = 1f) =
    drawImage(im, dstOffset = IntOffset((c.x - side / 2).toInt(), (c.y - side / 2).toInt()), dstSize = IntSize(side.toInt(), side.toInt()), alpha = alpha, colorFilter = ColorFilter.tint(tint, BlendMode.Modulate))

/** A plain step of the wall's own stuff: a lit top and a face. */
internal fun DrawScope.slab(at: Offset, size: Size, skin: Skin) {
    drawRect(lerp(skin.foot, Color.White, if (skin.dark) 0.14f else 0.42f), at - Offset(0f, 4.dp.toPx()), Size(size.width, 4.5.dp.toPx())); drawRect(skin.foot, at, size)
}

/** Where you are among a few things: as many moons, beads, balls, marks or weights as there are, and the one that is open stands out. */
@Composable
internal fun Places(count: Int, now: Int, names: List<String>, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    val skin = LocalSkin.current; val res = LocalContext.current.resources; val at by animateFloatAsState(now.toFloat(), tween(420), label = "place")
    val moons by produceState<List<ImageBitmap>>(emptyList(), count, skin.dark, skin.design) { if (skin.design == Design.ZAMEEN) value = withContext(Dispatchers.Default) { List(count) { i -> MoonRender.disc(MoonRender.moonTexture(res), 120, 180.0 * (i + 1) / count, -12.0, 110.0, day = !skin.dark).asImageBitmap() } } }
    val stone = remember(skin.design) { if (skin.design == Design.TASBIH) decode(res, stones[Mark.MAGHRIB.ordinal]) else null }; val wood = remember { decode(res, R.drawable.bead_seed) }; val shade = remember { decode(res, R.drawable.shade_stone) }; val cord = remember { decode(res, R.drawable.bead_cord) }; val dusk = dusk()
    val ball = remember { decode(res, R.drawable.zeena_ball_white) }; val cast = remember { decode(res, R.drawable.zeena_cast) }; val clay = rememberClay()
    Box(modifier.fillMaxWidth().height(76.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val step = size.width / count; fun x(i: Float) = step * (i + 0.5f)
            val r = 15.dp.toPx(); val y = size.height / 2
            when (skin.design) {
                Design.ZAMEEN -> { drawLine(skin.rim, Offset(x(0f), y), Offset(x(count - 1f), y), 1.5.dp.toPx()); moons.forEachIndexed { i, m -> put(m, Offset(x(i.toFloat()), y), r * 2) }; drawCircle(skin.accent, r + 5.dp.toPx(), Offset(x(at), y), style = Stroke(2.dp.toPx())) }
                Design.TASBIH -> {
                    val unit = r / 0.30f; val twist = 0.1848f * unit; for (i in 0 until count) shade?.let { shadow(it, Offset(x(i.toFloat()), y), r * 9.565f, dusk * 0.8f) }
                    var c = -twist; cord?.let { while (c < size.width + twist) { put(it, Offset(c, y), 0.1215f * unit, twist + 1.5f, turn = 90f); c += twist } }
                    for (i in 0 until count) wood?.let { put(it, Offset(x(i.toFloat()), y), r * 2.3f, alpha = 1f) }; stone?.let { put(it, Offset(x(at), y), r * 3.6f, turn = 90f) }
                }
                Design.ZEENA -> {
                    val rise = 7.dp.toPx(); for (i in count - 1 downTo 0) slab(Offset(step * i, y + rise * i), Size(step, size.height - y - rise * i), skin); val b = Offset(x(at), y + rise * at - r - 3.dp.toPx())
                    cast?.let { put(it, b, r * 7.4f, alpha = if (skin.dark) 0.55f else 0.40f) }; ball?.let { painted(it, b, r * 2.08f, PAINT[0]) }
                }
                Design.SAAYA -> {
                    val w = 6.dp.toPx(); drawLine(skin.ink.copy(alpha = 0.55f), Offset(x(0f), y), Offset(x(count - 1f), y), 1.5.dp.toPx()); for (i in 0 until count) drawLine(skin.ink, Offset(x(i.toFloat()), y - w), Offset(x(i.toFloat()), y + w), 2.dp.toPx())
                    drawCircle(Color.Black.copy(alpha = if (skin.dark) 0.45f else 0.22f), r * 0.72f, Offset(x(at) + 3.dp.toPx(), y + 5.dp.toPx())); drawCircle(skin.key, r * 0.70f, Offset(x(at), y))
                }
                Design.SAAHUL -> {
                    val h = 40.dp.toPx(); val rail = 5.dp.toPx(); slab(Offset(0f, 4.dp.toPx()), Size(size.width, rail), skin)
                    for (i in 0 until count) { val near = (1 - kotlin.math.abs(at - i)).coerceIn(0f, 1f); hung(clay, clay(ORDER[i % 8], skin.dark), Offset(x(i.toFloat()), rail + 3.dp.toPx()), Offset(x(i.toFloat()), h + rail + 8.dp.toPx() + near * 20.dp.toPx()), h, skin.dark) }
                }
            }
        }
        Row(Modifier.fillMaxSize()) { repeat(count) { i -> Box(Modifier.weight(1f).fillMaxSize().clickable(role = Role.Tab, interactionSource = null, indication = null) { onPick(i) }.semantics { selected = i == now; contentDescription = names[i] }, contentAlignment = Alignment.Center) {} } }
    }
}
