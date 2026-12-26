package com.anaskhan.jantri.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.core.Ashras
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private val full = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)

private val spots = java.util.Random(5).let { r -> List(46) { Offset(r.nextFloat(), r.nextFloat()) } }

/** The month at a glance: how long to wait, or which day it is, and how far through the three tens. */
@Composable
internal fun RamadanHero(year: Int, start: LocalDate, length: Int, today: LocalDate, day: Int?, place: String, meals: Pair<String, String>?) {
    val scene = LocalScene.current; val type = MaterialTheme.typography
    val wait = ChronoUnit.DAYS.between(today, start)
    val res = LocalContext.current.resources
    val moon by produceState<ImageBitmap?>(null) {
        value = withContext(Dispatchers.Default) { MoonRender.disc(MoonRender.moonTexture(res), 260, 62.0, -35.0, 118.0).asImageBitmap() }
    }
    Surface(
        shape = RoundedCornerShape(28.dp), color = scene.card, contentColor = scene.ink,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(236.dp)) {
                Canvas(Modifier.matchParentSize()) { dusk(scene, moon) }
                Column(Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
                    Text("Ramadan $year AH", style = type.titleMedium, color = scene.accent)
                    val big = type.displaySmall.copy(fontSize = 68.sp, lineHeight = 72.sp, letterSpacing = (-2).sp)
                    when {
                        day != null -> { Text("Day $day", style = big); Text("${Ashras.of(day)?.name.orEmpty()}, ${length - day} days left", style = type.titleMedium) }
                        wait == 1L -> { Text("1", style = big); Text("day to go", style = type.titleMedium) }
                        wait > 1 -> { Text("$wait", style = big); Text("days to go", style = type.titleMedium) }
                        else -> { Text("Complete", style = type.displaySmall); Text("This Ramadan has ended", style = type.titleMedium) }
                    }
                }
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                if (meals != null) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for ((name, time) in listOf("Sehri ends" to meals.first, "Iftar" to meals.second)) Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(scene.chipOn).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(name, style = type.labelMedium, color = scene.soft); Text(time, style = type.titleLarge)
                        }
                    }
                }
                Text("First fast", style = type.labelMedium, color = scene.soft)
                Text(start.format(full), style = type.titleMedium)
                if (wait > 0) Text("Expected in $place, until the moon is seen", style = type.bodyMedium, color = scene.soft)
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Ashras.all.forEachIndexed { i, a ->
                        val colour = tens[i].let { if (scene.dark) it else lerp(it, Color.Black, 0.18f) }
                        Column(Modifier.weight(1f)) {
                            Row(Modifier.fillMaxWidth().height(10.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                a.days.filter { it <= length }.forEach { d ->
                                    Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(3.dp)).background(if (wait < 0 && day == null || day != null && d <= day) colour else colour.copy(alpha = 0.26f)))
                                }
                            }
                            Text(a.name.substringBefore(" from"), style = type.labelMedium, modifier = Modifier.padding(top = 5.dp), maxLines = 1)
                            Text("${a.days.first}–${minOf(a.days.last, length)}", style = type.bodySmall, color = scene.soft)
                        }
                    }
                }
            }
        }
    }
}

private val tens = listOf(Color(0xFF6FC7A5), Color(0xFFE9BE5C), Color(0xFFE58B6B))

/** Last light with the first crescent over a quiet town. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.dusk(scene: Scene, moon: ImageBitmap?) {
    val sky = if (scene.dark) listOf(Color(0xFF0A1330), Color(0xFF28305E), Color(0xFF7C4F6D), Color(0xFFD9875B))
    else listOf(Color(0xFFBFD4F5), Color(0xFFDCDDF3), Color(0xFFF8DCD3), Color(0xFFFFD6A6))
    val ground = size.height * 0.90f
    drawRect(Brush.verticalGradient(sky, 0f, ground))
    if (scene.dark) spots.forEach { drawCircle(Color.White.copy(alpha = 0.25f + 0.5f * (1 - it.y)), (0.6f + it.x).dp.toPx(), Offset(it.y * size.width, it.x * size.height * 0.5f)) }
    // The young moon, its real face, lit from the side the sun went down on.
    val r = 39.dp.toPx(); val c = Offset(size.width * 0.75f, size.height * 0.33f)
    val glow = if (scene.dark) Color(0xFFFFE7AE) else Color.White
    drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = if (scene.dark) 0.34f else 0.95f), Color.Transparent), c, r * 3f), r * 3f, c)
    if (moon != null) drawImage(moon, dstOffset = IntOffset((c.x - r).roundToInt(), (c.y - r).roundToInt()), dstSize = IntSize((2 * r).roundToInt(), (2 * r).roundToInt()), filterQuality = FilterQuality.Medium,
        // By night the dark side is only faintly there; by day it takes the blue of the sky.
        blendMode = if (scene.dark) BlendMode.Screen else BlendMode.SrcOver, colorFilter = if (scene.dark) null else ColorFilter.lighting(Color.White, Color(0xFF6A83AD)))
    // Hills and a masjid against the light.
    fun ridge(base: Float, rise: Float, seed: Double) = Path().apply {
        moveTo(0f, size.height)
        for (i in 0..80) { val u = i / 80.0 * 2 * PI; lineTo(size.width * i / 80f, base - rise * (0.5 + 0.3 * sin(u * 1.2 + seed) + 0.2 * sin(u * 2.7 + seed * 2)).toFloat()) }
        lineTo(size.width, size.height); close()
    }
    val near = if (scene.dark) Color(0xFF0B1020) else Color(0xFF6E88A0)
    val far = lerp(near, sky.last(), 0.55f); val mid = lerp(near, sky.last(), 0.28f)
    drawPath(ridge(ground - 8.dp.toPx(), 40.dp.toPx(), 2.2), far)
    drawPath(ridge(ground, 24.dp.toPx(), 5.0), mid)
    drawPath(Path().apply { masjid(size.width * 0.72f, ground + 2.dp.toPx(), 34.dp.toPx()) }, near)
    drawPath(ridge(ground + 10.dp.toPx(), 14.dp.toPx(), 0.6), near)
}
