package com.anaskhan.jantri.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.SkyDay
import com.anaskhan.jantri.notify.AlarmWords
import com.anaskhan.jantri.notify.Scheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateLine = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)

/** The whole screen is the sky outside at this minute, with the alert over it and one large way to stop it. */
@Composable
fun AlarmScreen(kind: String, settings: Settings, at: LocalDateTime? = null, onStop: () -> Unit, onSnooze: () -> Unit) {
    val res = LocalContext.current.resources
    var now by remember { mutableStateOf(at ?: LocalDateTime.now(settings.zone)) }
    LaunchedEffect(at) { while (at == null) { delay(1000); now = LocalDateTime.now(settings.zone) } }
    val minute = now.hour * 60 + now.minute
    val words = remember(kind, minute) { AlarmWords.of(kind, now, settings) }
    val scene = remember { now }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF0B1326))) {
        val shape = maxWidth / maxHeight
        val sky by produceState<ImageBitmap?>(null) {
            value = withContext(Dispatchers.Default) {
                val day = SkyDay.of(scene.toLocalDate(), settings.zone, settings.lat, settings.lng)
                val w = if (shape < 1f) 420 else 760
                SkyRender.moment(day, scene.hour * 60.0 + scene.minute, w, settings.lat, settings.lng, MoonRender.moonTexture(res), (w / shape).toInt()).asImageBitmap()
            }
        }
        sky?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        // Keeps white words readable over a noon sky as well as a night one.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x99060B18), 0.5f to Color(0x33060B18), 1f to Color(0xCC060B18))))

        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).heightIn(min = maxHeight - 72.dp).padding(horizontal = 28.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(20.dp))
                Text(PrayerComputer.fmt(minute, settings.use24Hour), color = Color.White, fontSize = 64.sp, lineHeight = 68.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.5).sp, maxLines = 1)
                Text(now.format(dateLine), color = Color.White, fontSize = 17.sp)
                Text("${HijriCalendar.label(HijriCalendar.dayAt(now, settings), settings)}, ${settings.placeName}", color = Color(0xFFE8EDF8), fontSize = 15.sp, textAlign = TextAlign.Center)
            }
            Column(Modifier.padding(vertical = 32.dp).widthIn(max = 460.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(words?.title.orEmpty(), color = Color(0xFFFFDF9A), fontSize = 38.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Text(words?.body.orEmpty(), color = Color.White, fontSize = 18.sp, lineHeight = 26.sp, textAlign = TextAlign.Center)
            }
            Column(Modifier.widthIn(max = 460.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val beat by if (at == null) rememberInfiniteTransition(label = "ring").animateFloat(1f, 1.03f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "beat")
                else remember { mutableStateOf(1f) }
                if (words?.canSnooze == true) {
                    OutlinedButton(onSnooze, Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = CircleShape, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
                        Text("Snooze ${Scheduler.SNOOZE_MINUTES} minutes", fontSize = 17.sp)
                    }
                }
                Button(onStop, Modifier.fillMaxWidth().heightIn(min = 72.dp).scale(beat), shape = CircleShape, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF2C462), contentColor = Color(0xFF241A03))) {
                    Text("Stop", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
