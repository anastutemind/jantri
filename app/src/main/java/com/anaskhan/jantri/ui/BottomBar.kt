package com.anaskhan.jantri.ui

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

/** The five pages: a glass pill over the sky, or a dark bed at the garden's foot. */
@Composable
fun BottomBar(tabs: List<Pair<String, ImageVector>>, selected: Int, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    val skin = LocalSkin.current; val sky = skin.sky; val pill = RoundedCornerShape(34.dp)
    val small = MaterialTheme.typography.labelMedium.let { it.copy(fontSize = (if (sky) 11.5.sp else 12.5.sp) / LocalDensity.current.fontScale.coerceAtLeast(1f)) }
    Row(
        modifier.fillMaxWidth()
            .then(if (sky && !skin.bare) Modifier else Modifier.background(Brush.verticalGradient(listOf(Color.Transparent, skin.base.copy(alpha = if (skin.bare) 0.92f else 0.98f), skin.base, skin.base))))
            .navigationBarsPadding()
            .then(if (sky && !skin.bare) Modifier.padding(horizontal = 14.dp, vertical = 8.dp).clip(pill).background(Color(0xEB0A0E22)).border(1.dp, skin.rim, pill).padding(6.dp) else Modifier.padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 6.dp)),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        tabs.forEachIndexed { i, (label, icon) ->
            val on = i == selected; val rise by animateFloatAsState(if (on) 1f else 0f, tween(260), label = "tab")
            val ink = if (skin.bare) lerp(skin.soft.copy(alpha = 0.82f), skin.accent, rise) else if (sky) lerp(Color.White.copy(alpha = 0.76f), skin.onInk, rise) else lerp(Color(0xFFCFE0D6), Color.White, rise)
            Column(
                Modifier.weight(1f).then(if (sky && !skin.bare) Modifier.clip(RoundedCornerShape(28.dp)).background(Color.White.copy(alpha = rise)) else Modifier.clip(RoundedCornerShape(18.dp)))
                    .selectable(on, role = Role.Tab) { onPick(i) }.padding(vertical = if (sky) 8.dp else 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Box(Modifier.size(width = 56.dp, height = if (sky) 24.dp else 34.dp), contentAlignment = Alignment.Center) {
                    if (!sky && rise > 0f) Box(Modifier.matchParentSize().padding(horizontal = (10 * (1 - rise)).dp).background(Color(0xFFD63A6E).copy(alpha = rise), RoundedCornerShape(17.dp)))
                    Icon(icon, null, Modifier.size(22.dp), tint = ink)
                }
                Text(label, style = small, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = ink, maxLines = 1, softWrap = false)
            }
        }
    }
}
