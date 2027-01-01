package com.anaskhan.jantri.ui

import androidx.compose.foundation.layout.height
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.core.Design

/** The outline of a mosque's prayer niche: straight sides that rise to a point. The printed sheets use the same arch. */
val Mihrab = androidx.compose.foundation.shape.GenericShape { size, _ ->
    val w = size.width; val h = size.height; val spring = h * 0.42f; val r = w * 0.12f
    moveTo(0f, h - r); lineTo(0f, spring)
    cubicTo(0f, h * 0.08f, w * 0.39f, h * 0.15f, w / 2, 0f); cubicTo(w * 0.61f, h * 0.15f, w, h * 0.08f, w, spring)
    lineTo(w, h - r); quadraticTo(w, h, w - r, h); lineTo(r, h); quadraticTo(0f, h, 0f, h - r); close()
}

/** How much of the page the bar covers, above the phone's own buttons. */
val BAR = 84.dp

/** Whether Today is longer than the screen, as with large letters on a small phone. The tabs then need their own ground, since the page passes under them. */
internal class Room { var long by androidx.compose.runtime.mutableStateOf(false) }
internal val LocalRoom = androidx.compose.runtime.staticCompositionLocalOf { Room() }

@Composable
internal fun LongPage(long: Boolean) { val room = LocalRoom.current; androidx.compose.runtime.SideEffect { room.long = long } }

/** The five pages. The tabs stand on the page's own ground; under the stairs they are the lowest step, with its lit edge on every page but Today, where the stairs run into it. */
@Composable
fun BottomBar(tabs: List<Pair<String, ImageVector>>, selected: Int, modifier: Modifier = Modifier, edge: Boolean = selected != 0, onPick: (Int) -> Unit) {
    val edge = edge || LocalRoom.current.long
    val skin = LocalSkin.current; val step = skin.design == Design.ZEENA || skin.design == Design.SAAHUL
    val small = MaterialTheme.typography.labelMedium.let { it.copy(fontSize = 11.5.sp / LocalDensity.current.fontScale.coerceAtLeast(1f)) }
    Column(modifier.fillMaxWidth()) {
        if (step && edge) Box(Modifier.fillMaxWidth().height(12.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = if (skin.dark) 0.30f else 0.14f)))))
        Row(
            Modifier.fillMaxWidth()
                .then(
                    if (step) Modifier.background(if (edge) Brush.verticalGradient(0f to lerp(skin.foot, Color.White, if (skin.dark) 0.10f else 0.40f), 0.05f to skin.foot, 1f to skin.foot) else Brush.verticalGradient(listOf(Color.Transparent, skin.foot.copy(alpha = 0f))))
                    else Modifier.background(Brush.verticalGradient(0f to skin.foot.copy(alpha = 0f), 0.13f to skin.foot.copy(alpha = 0.75f), 0.24f to skin.foot, 1f to skin.foot)),
                )
                .navigationBarsPadding().padding(start = 8.dp, end = 8.dp, top = if (step && edge) 8.dp else 12.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            tabs.forEachIndexed { i, (label, icon) ->
                val on = i == selected; val rise by animateFloatAsState(if (on) 1f else 0f, tween(260), label = "tab")
                val ink = lerp(skin.soft, skin.key, rise)
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).selectable(on, role = Role.Tab) { onPick(i) }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(Modifier.size(width = 56.dp, height = 24.dp), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), tint = ink) }
                    Text(label, style = small, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = ink, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
