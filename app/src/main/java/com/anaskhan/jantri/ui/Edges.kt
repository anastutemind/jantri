package com.anaskhan.jantri.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.core.Design

/** Runs a picture out to both edges of the screen from inside a page with [side] margins. */
fun Modifier.bleed(side: Dp = 16.dp): Modifier = layout { m, c ->
    val more = side.roundToPx() * 2
    val p = m.measure(c.copy(minWidth = c.maxWidth + more, maxWidth = c.maxWidth + more))
    layout(p.width - more, p.height) { p.place(-more / 2, 0) }
}

/** Once a page under a full-width picture is scrolled, its lettering must not run into the clock and battery. */
@Composable
fun StatusStrip(top: Dp, scrolled: () -> Int) {
    val page = Color(if (LocalSkin.current.design == Design.AASMAN) 0xFF04081C else 0xFF050B08)
    Box(Modifier.fillMaxWidth().height(top).drawBehind { drawRect(page.copy(alpha = 0.92f * (scrolled() / 48.dp.toPx()).coerceIn(0f, 1f))) })
}
