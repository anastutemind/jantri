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

/** Once a page is scrolled, its lettering must not run into the clock and battery: it fades out under them, with no edge to be seen. */
@Composable
fun StatusStrip(top: Dp, scrolled: () -> Int) {
    val page = LocalSkin.current.let { if (it.design == com.anaskhan.jantri.core.Design.ZEENA) it.base else it.foot }
    Box(Modifier.fillMaxWidth().height(top + 18.dp).drawBehind {
        val k = (scrolled() / 48.dp.toPx()).coerceIn(0f, 1f); val solid = top.toPx() / size.height
        drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(0f to page.copy(alpha = k), solid * 0.9f to page.copy(alpha = 0.97f * k), solid + (1 - solid) * 0.45f to page.copy(alpha = 0.55f * k), 1f to page.copy(alpha = 0f)))
    })
}

/** Takes [top] and [bottom] off the room something asks for, without moving it: a word to press may have a large ground and still sit on the sheet's own margin. */
fun Modifier.tuck(top: Dp = 0.dp, bottom: Dp = 0.dp, side: Dp = 0.dp): Modifier = layout { m, c ->
    val s = side.roundToPx(); val p = m.measure(c.copy(maxWidth = if (c.hasBoundedWidth) c.maxWidth + 2 * s else c.maxWidth))
    layout((p.width - 2 * s).coerceAtLeast(0), (p.height - top.roundToPx() - bottom.roundToPx()).coerceAtLeast(0)) { p.place(-s, -top.roundToPx()) }
}
