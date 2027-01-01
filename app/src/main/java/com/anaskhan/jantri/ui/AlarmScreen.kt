package com.anaskhan.jantri.ui

import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.notify.AlarmWords
import com.anaskhan.jantri.notify.Scheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import kotlin.math.roundToInt

/** The time an alert belongs to, which decides its sky or its flower. */
private fun markOf(kind: String): Mark = when (kind) {
    Scheduler.KIND_SEHRI_LEAD, Scheduler.KIND_SEHRI_END -> Mark.SEHRI
    Scheduler.KIND_IFTAR_LEAD, Scheduler.KIND_IFTAR, Scheduler.KIND_TEST -> Mark.IFTAR
    else -> Mark.entries.firstOrNull { it.prayer?.name == kind } ?: Mark.IFTAR
}

/** The alert over its own sky, or its own flower wide open, with one thing to slide to stop it. */
@Composable
fun AlarmScreen(kind: String, settings: Settings, at: LocalDateTime? = null, onStop: () -> Unit, onSnooze: () -> Unit) {
    var now by remember { mutableStateOf(at ?: LocalDateTime.now(settings.zone)) }
    LaunchedEffect(at) { while (at == null) { delay(1000); now = LocalDateTime.now(settings.zone) } }
    val minute = now.hour * 60 + now.minute; val mark = markOf(kind); val moving = at == null
    val words = remember(kind, minute) { AlarmWords.of(kind, now, settings) }
    val skin = LocalSkin.current; val type = MaterialTheme.typography

    BoxWithConstraints(Modifier.fillMaxSize().background(skin.base)) {
        val flat = maxWidth > maxHeight
        when (skin.design) {
            Design.ZAMEEN -> EarthAt(mark, now.toLocalDate(), settings, you = maxHeight * 0.52f, across = 860.dp, moving = moving, fade = maxHeight * 0.92f, east = 3.0, side = false)
            Design.TASBIH -> { Backdrop(); if (!flat) OneStone(mark, maxWidth * 0.62f, Modifier.align(Alignment.Center).offset(y = 34.dp).size(maxWidth, maxWidth), moving, 2.2f) }
            Design.ZEENA -> if (flat) Backdrop() else OneStep(Modifier.fillMaxSize(), mark, moving, ringing = true)
            Design.SAAYA -> { Backdrop(); if (!flat) SmallDial(minute, Moments.of(now.toLocalDate(), settings), mark, Modifier.align(Alignment.Center).offset(y = 26.dp).size(minOf(maxWidth * 0.94f, maxHeight * 0.42f)), moving) }
            Design.SAAHUL -> { Backdrop(); if (!flat) OneWeight(mark, minOf(maxWidth * 0.42f, maxHeight * 0.20f), Modifier.align(Alignment.TopCenter).offset(y = maxHeight * 0.30f).size(maxWidth, maxHeight * 0.38f), moving, ringing = true, rail = true) }
        }
        // Keeps the words readable over a noon sky as well as a night one.
        val cloth = skin.design == Design.TASBIH
        if (cloth || skin.design == Design.ZAMEEN) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to skin.base.copy(alpha = if (cloth) 0.97f else 0.40f), (if (cloth) 0.27f else 0.10f) to skin.base.copy(alpha = if (cloth) 0.90f else 0.32f), (if (cloth) 0.37f else 0.42f) to skin.base.copy(alpha = 0f), 0.62f to skin.base.copy(alpha = 0f), 0.86f to skin.base.copy(alpha = 0.85f), 1f to skin.base.copy(alpha = 0.95f))))
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).heightIn(min = maxHeight - 72.dp).padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${HijriCalendar.label(HijriCalendar.dayAt(now, settings), settings)}, ${settings.placeName.substringBefore(',')}", Modifier.padding(top = 10.dp), style = type.titleMedium.lifted(), color = skin.ink, textAlign = TextAlign.Center)
                Text(words?.title.orEmpty(), Modifier.padding(top = 4.dp), style = type.displayMedium.lifted(), color = skin.ink, textAlign = TextAlign.Center)
                Figures(PrayerComputer.fmt(minute, settings.use24Hour).substringBefore(' '), figures(if (flat) 64f else 104f))
            }
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(words?.body.orEmpty(), Modifier.padding(horizontal = 14.dp, vertical = 8.dp).then(if (skin.design == Design.ZEENA) Modifier.background(skin.sheet, RoundedCornerShape(20.dp)).padding(horizontal = 18.dp, vertical = 10.dp) else Modifier).even(), style = type.titleMedium.lifted(), color = skin.ink, textAlign = TextAlign.Center)
                if (words?.canSnooze == true) {
                    OutlinedButton(onSnooze, Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = CircleShape, colors = ButtonDefaults.outlinedButtonColors(containerColor = skin.sheet, contentColor = skin.ink)) {
                        Text("Snooze ${Scheduler.SNOOZE_MINUTES} minutes", style = type.titleMedium)
                    }
                }
                SlideToStop(mark, moving, onStop)
            }
        }
    }
}

/** Slid across, so that a half-asleep touch or a pocket cannot silence it. A screen reader stops it with one press. */
@Composable
private fun SlideToStop(mark: Mark, moving: Boolean, onStop: () -> Unit) {
    val skin = LocalSkin.current; val scope = rememberCoroutineScope(); val x = remember { Animatable(0f) }
    val beat by if (moving) rememberInfiniteTransition(label = "ring").animateFloat(0f, 1f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "beat") else remember { mutableStateOf(0f) }
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(84.dp).background(skin.field, CircleShape).border(1.5.dp, skin.rim, CircleShape)
            .clearAndSetSemantics { contentDescription = "Stop"; role = Role.Button; onClick("Stop") { onStop(); true } },
    ) {
        val far = constraints.maxWidth - with(androidx.compose.ui.platform.LocalDensity.current) { 84.dp.toPx() }
        Text("Slide to stop", Modifier.align(Alignment.Center).padding(start = 48.dp), style = MaterialTheme.typography.titleLarge, color = skin.ink.copy(alpha = (1f - x.value / far * 1.6f).coerceIn(0f, 1f)))
        Box(
            Modifier.offset { IntOffset((x.value + if (x.value == 0f) beat * 9.dp.toPx() else 0f).roundToInt(), 0) }.padding(7.dp).size(70.dp)
                .then(if (skin.design == Design.TASBIH || skin.design == Design.ZEENA) Modifier else Modifier.background(skin.key, CircleShape))
                .pointerInput(far) {
                    detectHorizontalDragGestures(
                        onDragEnd = { scope.launch { if (x.value > far * 0.72f) { x.animateTo(far, tween(120)); onStop() } else x.animateTo(0f, tween(260)) } },
                        onDragCancel = { scope.launch { x.animateTo(0f, tween(260)) } },
                    ) { c, dx -> c.consume(); scope.launch { x.snapTo((x.value + dx).coerceIn(0f, far)) } }
                },
            contentAlignment = Alignment.Center,
        ) {
            // The stone or the ball itself is what is slid along.
            if (skin.design == Design.TASBIH) Picture(stones[mark.ordinal], Modifier.wrapContentSize(unbounded = true).size(100.dp).graphicsLayer { rotationZ = 90f }, ContentScale.Fit, Alignment.Center)
            else if (skin.design == Design.ZEENA) Picture(if (skin.dark) R.drawable.zeena_ball else R.drawable.zeena_ball_light, Modifier.size(66.dp), ContentScale.Fit, Alignment.Center)
            else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(34.dp), tint = skin.onKey)
        }
    }
}
