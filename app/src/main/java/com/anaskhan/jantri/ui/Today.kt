package com.anaskhan.jantri.ui

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Crescent
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

internal val headDate = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

/** What the first screen shows, worked out once a minute at most. */
internal class TodayView(
    val s: Settings, val now: ZonedDateTime, val hijri: String, val label: String, val left: String,
    val onOpen: (Mark, LocalDate) -> Unit, val onSky: () -> Unit, val onChange: (Settings) -> Unit,
    val animate: Boolean, val top: Dp,
)

/** The first screen: every time of the day on one picture, and how long to the next. */
@Composable
internal fun TodayHero(v: TodayView) {
    when (LocalSkin.current.design) {
        Design.ZAMEEN -> EarthToday(v)
        Design.TASBIH -> BeadsToday(v)
        Design.ZEENA -> StairsToday(v)
        Design.SAAYA -> DialToday(v)
        Design.SAAHUL -> WeightsToday(v)
    }
}

internal fun smooth(t: Float): Float { val x = t.coerceIn(0f, 1f); return x * x * (3 - 2 * x) }

internal fun decode(res: Resources, id: Int): ImageBitmap? = BitmapFactory.decodeResource(res, id, BitmapFactory.Options().apply { inScaled = false })?.asImageBitmap()

/** The moon's real face at this hour. */
@Composable
internal fun moonNow(s: Settings, now: ZonedDateTime, size: Int = 160): ImageBitmap? {
    val res = LocalContext.current.resources; val hour = now.toEpochSecond() / 3600
    val moon by produceState<ImageBitmap?>(null, hour, s.lat, s.lng) {
        value = withContext(Dispatchers.Default) {
            val (gap, north, limb) = Crescent.face(now.toInstant(), s.lat, s.lng)
            MoonRender.disc(MoonRender.moonTexture(res), size, gap, north, limb).asImageBitmap()
        }
    }
    return moon
}
