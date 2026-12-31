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
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val sky = skin.sky
    val open = remember { Animatable(if (moving) 0.55f else 1f) }
    LaunchedEffect(Unit) { open.animateTo(1f, tween(1900, easing = FastOutSlowInEasing)) }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF050B08))) {
        val flat = maxWidth > maxHeight
        if (skin.design == Design.ZAMEEN) EarthAt(mark, now.toLocalDate(), settings, you = maxHeight * 0.52f, across = 860.dp, moving = moving, fade = maxHeight * 0.92f, east = 3.0, side = false)
        else if (skin.design == Design.TASBIH) { Backdrop(0); if (!flat) OneStone(mark, maxWidth * 0.62f, Modifier.align(Alignment.Center).offset(y = 34.dp).size(maxWidth, maxWidth), moving, 2.2f) }
        else if (sky) when (mark) {
            Mark.MAGHRIB, Mark.IFTAR -> Picture(R.drawable.aasman_alarm, Modifier.fillMaxSize(), ContentScale.Crop, Alignment.Center)
            Mark.SEHRI, Mark.FAJR, Mark.ISHA -> Picture(R.drawable.aasman_dusk, Modifier.fillMaxSize(), ContentScale.Crop, Alignment.Center)
            else -> SkyBehind(mark)
        } else {
            Backdrop(0)
            if (!flat) Bloom(mark.flower, Modifier.align(Alignment.Center).offset(y = 6.dp).size(maxWidth * 0.98f).scale(open.value), moving)
        }
        // Keeps the words readable over a noon sky as well as a night one.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to skin.base.copy(alpha = if (skin.design == Design.TASBIH) 0.97f else 0.40f), (if (skin.design == Design.TASBIH) 0.27f else 0.10f) to skin.base.copy(alpha = if (skin.design == Design.TASBIH) 0.90f else 0.32f), (if (skin.design == Design.TASBIH) 0.37f else 0.42f) to Color.Transparent, 0.62f to Color.Transparent, 0.86f to skin.base.copy(alpha = 0.85f), 1f to skin.base.copy(alpha = 0.95f))))
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).heightIn(min = maxHeight - 72.dp).padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${HijriCalendar.label(HijriCalendar.dayAt(now, settings), settings)}, ${settings.placeName.substringBefore(',')}", Modifier.padding(top = 10.dp), style = type.titleMedium.lifted(), color = skin.ink, textAlign = TextAlign.Center)
                Text(words?.title.orEmpty(), Modifier.padding(top = 4.dp), style = type.displayMedium.lifted(), color = if (sky) skin.ink else Color(0xFFFFC2B4), textAlign = TextAlign.Center)
                Figures(PrayerComputer.fmt(minute, settings.use24Hour).substringBefore(' '), figures(if (flat) 64f else 104f))
            }
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(words?.body.orEmpty(), Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = type.titleMedium.lifted(), color = skin.ink, textAlign = TextAlign.Center)
                if (words?.canSnooze == true) {
                    OutlinedButton(onSnooze, Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = CircleShape, colors = ButtonDefaults.outlinedButtonColors(containerColor = skin.glass, contentColor = skin.ink)) {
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
        Modifier.fillMaxWidth().height(84.dp).background(if (skin.design == Design.TASBIH) Color(0xE60B3A2D) else if (skin.sky) Color(0xE6262A33) else Color(0xE60F322F), CircleShape).border(1.5.dp, skin.rim, CircleShape)
            .clearAndSetSemantics { contentDescription = "Stop"; role = Role.Button; onClick("Stop") { onStop(); true } },
    ) {
        val far = constraints.maxWidth - with(androidx.compose.ui.platform.LocalDensity.current) { 84.dp.toPx() }
        Text("Slide to stop", Modifier.align(Alignment.Center).padding(start = 48.dp), style = MaterialTheme.typography.titleLarge, color = skin.ink.copy(alpha = (1f - x.value / far * 1.6f).coerceIn(0f, 1f)))
        Box(
            Modifier.offset { IntOffset((x.value + if (x.value == 0f) beat * 9.dp.toPx() else 0f).roundToInt(), 0) }.padding(7.dp).size(70.dp)
                .then(if (skin.design == Design.TASBIH) Modifier else Modifier.background(if (skin.sky) Color(0xFFFFC45C) else Color(0xFFFF6A4A), CircleShape))
                .pointerInput(far) {
                    detectHorizontalDragGestures(
                        onDragEnd = { scope.launch { if (x.value > far * 0.72f) { x.animateTo(far, tween(120)); onStop() } else x.animateTo(0f, tween(260)) } },
                        onDragCancel = { scope.launch { x.animateTo(0f, tween(260)) } },
                    ) { c, dx -> c.consume(); scope.launch { x.snapTo((x.value + dx).coerceIn(0f, far)) } }
                },
            contentAlignment = Alignment.Center,
        ) {
            // The stone itself is what is slid along.
            if (skin.design == Design.TASBIH) Picture(stones[mark.ordinal], Modifier.wrapContentSize(unbounded = true).size(100.dp).graphicsLayer { rotationZ = 90f }, ContentScale.Fit, Alignment.Center)
            else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(34.dp), tint = Color(0xFF2A1000))
        }
    }
}
