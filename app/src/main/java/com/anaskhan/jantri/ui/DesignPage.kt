package com.anaskhan.jantri.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.Settings
import kotlinx.coroutines.launch
import kotlin.math.hypot

/** Changes the design, with the new one opening out from where it was tapped. */
val LocalRestyle = staticCompositionLocalOf<(Design, Offset) -> Unit> { { _, _ -> } }

/** The picture of a design's Today, light or dark like the rest of the app. */
private fun face(d: Design, dark: Boolean) = when (d) {
    Design.ZAMEEN -> if (dark) R.drawable.design_zameen else R.drawable.design_zameen_light
    Design.TASBIH -> if (dark) R.drawable.design_tasbih else R.drawable.design_tasbih_light
    Design.ZEENA -> if (dark) R.drawable.design_zeena else R.drawable.design_zeena_light
    Design.SAAYA -> if (dark) R.drawable.design_saaya else R.drawable.design_saaya_light
    Design.SAAHUL -> if (dark) R.drawable.design_saahul else R.drawable.design_saahul_light
}

/** The designs, as they look on Today. One tap changes every screen. */
@Composable
internal fun DesignPage(s: Settings, onChange: (Settings) -> Unit) {
    val now = s.design
    val skin = LocalSkin.current; val pick = LocalRestyle.current; val play = LocalPlay.current; val scope = rememberCoroutineScope(); val type = MaterialTheme.typography
    Note("Tap one to use it. Your times and alerts stay.", Modifier.padding(start = 6.dp, bottom = 14.dp), strong = true)
    Design.entries.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            pair.forEach { d ->
                val on = d == now; var at by remember { mutableStateOf(Offset.Zero) }; val shape = RoundedCornerShape(26.dp); val gap = 5.dp
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    // The ring stands off the picture by the same gap all round, and its corner is rounder by that much.
                    Box(Modifier.onGloballyPositioned { at = it.boundsInRoot().center }.border(if (on) 2.5.dp else 0.dp, if (on) skin.key else Color.Transparent, RoundedCornerShape(26.dp + gap)).padding(gap)) {
                        Picture(face(d, skin.dark), Modifier.fillMaxWidth().aspectRatio(412f / 860f).clip(shape).border(1.dp, skin.rim, shape).clickable(role = Role.RadioButton) { pick(d, at) }.semantics { selected = on; contentDescription = d.title }, ContentScale.Crop)
                    }
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (on) Icon(Icons.Filled.Check, null, Modifier.padding(end = 5.dp).size(18.dp), tint = skin.accent)
                        Text(d.label, style = type.titleMedium.lifted(), color = if (on) skin.accent else skin.ink)
                    }
                }
            }
            // The odd one out shares its row with a few words on the design in use.
            if (pair.size == 1) Column(Modifier.weight(1f).align(Alignment.CenterVertically).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(now.title, style = type.titleLarge.lifted(), color = skin.ink)
                Text(now.about, style = type.bodyMedium.lifted(), color = skin.ink)
                Text(now.play, style = type.bodyMedium.lifted(), color = skin.soft)
            }
        }
    }
    WidgetsPanel()
    Panel {
        Text("Movement", style = type.titleMedium)
        Text("If your phone is set to remove animations, everything stays still.", Modifier.even(), style = type.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ToggleRow("Light vibration", "A small tap when something moves under your finger", s.touchTaps) { onChange(s.copy(touchTaps = it)) }
    }
    Panel {
        Text("Sounds", style = type.titleMedium)
        Text("They follow the silent switch and never play over the azaan, an alarm or music.", Modifier.even(), style = type.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // The sound of the design in use comes first.
        Sfx.entries.sortedByDescending { it.of == now }.forEach { x -> ToggleRow(x.label, x.detail, x.name !in s.quiet) { on -> onChange(s.copy(quiet = if (on) s.quiet - x.name else s.quiet + x.name)); if (on && x == Sfx.EARTH) scope.launch { play.taste() } else if (on) play.hit(x) } }
    }
}

/**
 * Holds the whole app. When the design changes, a picture of the old one is laid on top and a round
 * opening in it grows from the tap until the new one is all there is.
 */
@Composable
fun Restyling(onDesign: (Design) -> Unit, content: @Composable () -> Unit) {
    val layer = rememberGraphicsLayer(); val scope = rememberCoroutineScope()
    var old by remember { mutableStateOf<ImageBitmap?>(null) }; var from by remember { mutableStateOf(Offset.Zero) }
    val open = remember { Animatable(0f) }
    fun change(d: Design, at: Offset) {
        if (old != null) return
        scope.launch {
            // Where a phone cannot take the picture, the design simply changes.
            val shot = runCatching { layer.toImageBitmap() }.getOrNull()
            from = at; open.snapTo(0f); old = shot
            onDesign(d)
            if (shot != null) try { open.animateTo(1f, tween(780, easing = FastOutSlowInEasing)) } finally { old = null }
        }
    }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().drawWithContent { layer.record { this@drawWithContent.drawContent() }; drawLayer(layer) }) {
            androidx.compose.runtime.CompositionLocalProvider(LocalRestyle provides ::change) { content() }
        }
        val edge = LocalSkin.current.ink
        old?.let { shot ->
            Canvas(Modifier.fillMaxSize()) {
                val far = hypot(maxOf(from.x, size.width - from.x), maxOf(from.y, size.height - from.y)); val r = far * open.value
                val hole = Path().apply { addOval(Rect(from, r)) }
                clipPath(hole, ClipOp.Difference) { drawImage(shot) }
                drawCircle(edge.copy(alpha = 0.5f * (1 - open.value)), r, from, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
            }
        }
    }
}
