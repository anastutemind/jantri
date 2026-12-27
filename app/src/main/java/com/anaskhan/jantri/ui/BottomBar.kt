package com.anaskhan.jantri.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** The outline of a mosque's prayer niche: straight sides that rise to a point. The printed sheets use the same arch. */
val Mihrab = androidx.compose.foundation.shape.GenericShape { size, _ ->
    val w = size.width; val h = size.height; val spring = h * 0.42f; val r = w * 0.12f
    moveTo(0f, h - r); lineTo(0f, spring)
    cubicTo(0f, h * 0.08f, w * 0.39f, h * 0.15f, w / 2, 0f); cubicTo(w * 0.61f, h * 0.15f, w, h * 0.08f, w, spring)
    lineTo(w, h - r); quadraticTo(w, h, w - r, h); lineTo(r, h); quadraticTo(0f, h, 0f, h - r); close()
}

/** The five pages. The one you are on stands in an arch. */
@Composable
fun BottomBar(tabs: List<Pair<String, ImageVector>>, selected: Int, onPick: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme; val hair = scheme.outlineVariant
    Row(
        Modifier.fillMaxWidth().background(scheme.surface).drawBehind { drawLine(hair, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }.navigationBarsPadding().padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        tabs.forEachIndexed { i, (label, icon) ->
            val on = i == selected; val rise by animateFloatAsState(if (on) 1f else 0f, tween(220), label = "arch")
            val tint by animateColorAsState(if (on) scheme.onPrimary else scheme.onSurfaceVariant, tween(180), label = "icon")
            Column(
                Modifier.weight(1f).selectable(on, role = Role.Tab) { onPick(i) }.padding(top = 7.dp, bottom = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box(Modifier.size(width = 42.dp, height = 40.dp), contentAlignment = Alignment.Center) {
                    if (rise > 0f) Box(Modifier.matchParentSize().background(scheme.primary.copy(alpha = rise), Mihrab))
                    Icon(icon, null, Modifier.padding(top = 7.dp).size(23.dp), tint = tint)
                }
                Text(
                    label, style = MaterialTheme.typography.labelMedium, fontSize = MaterialTheme.typography.labelMedium.fontSize / LocalDensity.current.fontScale.coerceAtLeast(1f),
                    color = if (on) scheme.primary else scheme.onSurfaceVariant, maxLines = 1, softWrap = false,
                )
            }
        }
    }
}
