package com.anaskhan.jantri.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * A page that a sideways swipe turns. It follows the finger, and however the swipe ends, cut short or taken over
 * by a scroll, it comes to rest in the middle: on the next page after a clear swipe, on this one after any other.
 */
@Composable
internal fun Modifier.turns(back: Boolean, on: Boolean, turn: (Int) -> Unit): Modifier {
    val scope = rememberCoroutineScope(); val at = remember { Animatable(0f) }; val now by rememberUpdatedState(Triple(back, on, turn))
    val rest = spring<Float>(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
    return pointerInput(Unit) {
        val far = 64.dp.toPx(); val flick = 420.dp.toPx(); val speed = VelocityTracker()
        // Where the finger has pulled the page to, and how far it went. The page on the screen can lag behind on a slow phone.
        var pulled = 0f; var gone = 0f
        // A turn that is under way; a new swipe finishes it at once, so none is lost.
        var owed = 0
        fun settle() { val by = owed; owed = 0; if (by != 0) now.third(by) }
        detectHorizontalDragGestures(
            onDragStart = {
                speed.resetTracking(); gone = 0f; pulled = if (owed != 0) 0f else at.value
                if (owed != 0) { settle(); scope.launch { at.snapTo(0f) } }
            },
            onDragCancel = { scope.launch { at.animateTo(0f, rest) } },
            onDragEnd = {
                val v = speed.calculateVelocity().x; val x = gone
                val by = if (x < -far || (x < 0 && v < -flick)) 1 else if (x > far || (x > 0 && v > flick)) -1 else 0
                if (by != 0 && (if (by > 0) now.second else now.first)) owed = by
                scope.launch {
                    if (owed != 0) { at.animateTo(-by * size.width * 0.6f, tween(130)); settle(); at.snapTo(by * size.width * 0.3f) }
                    at.animateTo(0f, rest)
                }
            },
        ) { c, dx ->
            c.consume(); gone += dx; speed.addPosition(c.uptimeMillis, c.position)
            // With no page that way the sheet gives only a little.
            val free = if (pulled + dx < 0) now.second else now.first
            pulled += if (free) dx else dx * 0.25f; val to = pulled
            scope.launch { at.snapTo(to) }
        }
    }.graphicsLayer { translationX = at.value; alpha = 1f - (abs(at.value) / size.width.coerceAtLeast(1f)).coerceIn(0f, 1f) }
}
