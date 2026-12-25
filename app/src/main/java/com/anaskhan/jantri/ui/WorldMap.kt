package com.anaskhan.jantri.ui

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.core.EveningSky

data class MapPlace(val name: String, val lat: Double, val lng: Double)

/** Enough names to find yourself by. No borders are drawn, so none can be drawn wrongly. */
val worldPlaces = listOf(
    MapPlace("Makkah", 21.42, 39.83), MapPlace("Istanbul", 41.01, 28.98), MapPlace("London", 51.51, -0.13),
    MapPlace("Cairo", 30.04, 31.24), MapPlace("Lagos", 6.52, 3.38), MapPlace("Cape Town", -33.92, 18.42),
    MapPlace("Karachi", 24.86, 67.01), MapPlace("Delhi", 28.61, 77.21), MapPlace("Dhaka", 23.81, 90.41),
    MapPlace("Jakarta", -6.21, 106.85), MapPlace("Sydney", -33.87, 151.21), MapPlace("New York", 40.71, -74.01),
    MapPlace("Los Angeles", 34.05, -118.24), MapPlace("São Paulo", -23.55, -46.63),
)
private val always = setOf("Makkah", "London", "New York", "Jakarta", "Cape Town")

private const val SPAN = EveningSky.NORTH - EveningSky.SOUTH
const val MAP_ASPECT = (360.0 / SPAN).toFloat()

/** The world from orbit with the visibility bands laid over it. Pinch or double tap to zoom. */
@Composable
fun WorldMap(
    earth: Bitmap?,
    bands: Bitmap?,
    home: MapPlace,
    picked: Offset?,
    description: String,
    onPick: (lat: Double, lng: Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val pick by rememberUpdatedState(onPick)
    val measurer = rememberTextMeasurer(64)

    fun clamp(p: Offset, s: Float, w: Float, h: Float) =
        Offset(p.x.coerceIn(w * (1 - s), 0f), p.y.coerceIn(h * (1 - s), 0f))

    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(MAP_ASPECT)
            .clipToBounds()
            .background(LocalScene.current.chip)
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { at ->
                        if (scale > 1.5f) { scale = 1f; pan = Offset.Zero } else {
                            scale = 3f
                            pan = clamp(at * -2f, 3f, size.width.toFloat(), size.height.toFloat())
                        }
                    },
                    onTap = { at ->
                        val x = (at.x - pan.x) / scale / size.width
                        val y = (at.y - pan.y) / scale / size.height
                        pick(EveningSky.NORTH - y * SPAN, -180.0 + x * 360.0)
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        // One finger still scrolls the page until the map is zoomed in.
                        if (fingers > 1 || (fingers == 1 && scale > 1f)) {
                            val zoom = event.calculateZoom()
                            val move = event.calculatePan()
                            val next = (scale * zoom).coerceIn(1f, 8f)
                            if (zoom != 1f || move != Offset.Zero) {
                                val c = event.calculateCentroid(useCurrent = false)
                                val k = next / scale
                                pan = clamp(c - (c - pan) * k + move, next, size.width.toFloat(), size.height.toFloat())
                                scale = next
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        if (earth != null) {
            val photo = remember(earth) { earth.asImageBitmap() }
            Canvas(Modifier.fillMaxSize()) { layer(photo, pan, scale) }
        }
        Crossfade(bands, animationSpec = tween(450), label = "bands") { b ->
            if (b != null) {
                val image = remember(b) { b.asImageBitmap() }
                Canvas(Modifier.fillMaxSize()) { layer(image, pan, scale) }
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            fun at(lat: Double, lng: Double) = Offset(
                ((lng + 180.0) / 360.0 * size.width).toFloat() * scale + pan.x,
                ((EveningSky.NORTH - lat) / SPAN * size.height).toFloat() * scale + pan.y,
            )
            fun label(text: String, p: Offset, bold: Boolean, left: Boolean = false) {
                val laid = measurer.measure(
                    text,
                    TextStyle(
                        color = Color.White, fontSize = if (bold) 11.sp else 9.sp,
                        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
                        shadow = Shadow(Color.Black, blurRadius = 6f),
                    ),
                )
                val gap = 6.dp.toPx()
                val x = if (left || p.x + gap + laid.size.width > size.width) p.x - gap - laid.size.width else p.x + gap
                drawText(laid, topLeft = Offset(x, p.y - laid.size.height / 2f))
            }
            val here = at(home.lat, home.lng)
            for (place in worldPlaces) {
                if (scale < 2f && place.name !in always) continue
                val p = at(place.lat, place.lng)
                if ((p - here).getDistance() < 34.dp.toPx()) continue
                drawCircle(Color.Black.copy(alpha = 0.5f), 2.6.dp.toPx(), p)
                drawCircle(Color.White, 1.6.dp.toPx(), p)
                val crowded = p.x < here.x && here.x - p.x < 80.dp.toPx() && kotlin.math.abs(p.y - here.y) < 14.dp.toPx()
                label(place.name, p, bold = false, left = crowded)
            }
            drawCircle(JantriGoldLight.copy(alpha = 0.30f), 9.dp.toPx(), here)
            drawCircle(Color.White, 4.5.dp.toPx(), here)
            drawCircle(JantriGold, 3.dp.toPx(), here)
            label(home.name, here, bold = true)
            if (picked != null) {
                val p = at(picked.y.toDouble(), picked.x.toDouble())
                drawCircle(Color.White, 7.dp.toPx(), p, style = Stroke(1.8.dp.toPx()))
                drawCircle(Color.White, 1.5.dp.toPx(), p)
            }
        }
    }
}

private fun DrawScope.layer(image: androidx.compose.ui.graphics.ImageBitmap, pan: Offset, scale: Float) {
    drawImage(
        image,
        dstOffset = IntOffset(pan.x.toInt(), pan.y.toInt()),
        dstSize = Size(size.width * scale, size.height * scale).let { IntSize(it.width.toInt(), it.height.toInt()) },
        filterQuality = FilterQuality.Medium,
    )
}
