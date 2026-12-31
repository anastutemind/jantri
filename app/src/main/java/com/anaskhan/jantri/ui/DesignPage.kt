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
import kotlinx.coroutines.launch
import kotlin.math.hypot

/** Changes the design, with the new one opening out from where it was tapped. */
val LocalRestyle = staticCompositionLocalOf<(Design, Offset) -> Unit> { { _, _ -> } }

/** The two designs, as they look on Today. One tap changes every screen. */
@Composable
internal fun DesignPage(now: Design) {
    val skin = LocalSkin.current; val pick = LocalRestyle.current; val type = MaterialTheme.typography
    Note("Tap one to use it. Your times and alerts stay.", Modifier.padding(start = 4.dp, bottom = 14.dp), strong = true)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Design.offered.forEach { d ->
            val on = d == now; var at by remember { mutableStateOf(Offset.Zero) }; val shape = RoundedCornerShape(24.dp)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.onGloballyPositioned { at = it.boundsInRoot().center }) {
                    Picture(
                        when (d) { Design.AASMAN -> R.drawable.design_aasman; Design.BAGH -> R.drawable.design_bagh; Design.ZAMEEN -> R.drawable.design_zameen; Design.TASBIH -> R.drawable.design_tasbih },
                        Modifier.fillMaxWidth().aspectRatio(412f / 860f).clip(shape).border(if (on) 4.dp else 1.dp, if (on) skin.on else skin.rim, shape)
                            .clickable(role = Role.RadioButton) { pick(d, at) }.semantics { selected = on; contentDescription = d.title }, ContentScale.Crop,
                    )
                    if (on) Box(Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-8).dp).size(36.dp).background(skin.on, CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Check, null, Modifier.size(22.dp), tint = skin.onInk) }
                }
                Text(d.label, Modifier.padding(top = 10.dp), style = type.titleMedium.lifted(), color = if (on) skin.ink else skin.soft)
            }
        }
    }
    Panel(Modifier.padding(top = 14.dp)) {
        Text(now.title, style = type.titleMedium)
        Text(now.about, style = type.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Panel {
        Text("Movement", style = type.titleMedium)
        Text("If your phone is set to remove animations, everything stays still.", style = type.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        old?.let { shot ->
            Canvas(Modifier.fillMaxSize()) {
                val far = hypot(maxOf(from.x, size.width - from.x), maxOf(from.y, size.height - from.y)); val r = far * open.value
                val hole = Path().apply { addOval(Rect(from, r)) }
                clipPath(hole, ClipOp.Difference) { drawImage(shot) }
                drawCircle(Color.White.copy(alpha = 0.5f * (1 - open.value)), r, from, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
            }
        }
    }
}
