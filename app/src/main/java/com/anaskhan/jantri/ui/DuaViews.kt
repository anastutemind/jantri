package com.anaskhan.jantri.ui

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Dua
import com.anaskhan.jantri.core.Grade
import com.anaskhan.jantri.core.Tajweed
import com.anaskhan.jantri.core.TajweedRule

private val IndoPak = FontFamily(Font(R.font.indopak))

@Composable
internal fun isDark() = LocalScene.current.dark

private fun ink(rule: TajweedRule, dark: Boolean): Color = when (rule) {
    TajweedRule.GHUNNAH -> if (dark) Color(0xFFFF9B6A) else Color(0xFFC2410C)
    TajweedRule.IKHFA -> if (dark) Color(0xFF6FD08C) else Color(0xFF15803D)
    TajweedRule.IDGHAM -> if (dark) Color(0xFFE8C86E) else Color(0xFF855600)
    TajweedRule.IQLAB -> if (dark) Color(0xFF5CCFE0) else Color(0xFF0E7490)
    TajweedRule.QALQALAH -> if (dark) Color(0xFF7DB2FF) else Color(0xFF1D4ED8)
    TajweedRule.MADD -> if (dark) Color(0xFFFF8FA8) else Color(0xFFBE123C)
}

/** Vowelled Arabic in Indo-Pak lettering, with the reading rules in colour. */
@Composable
internal fun ArabicText(text: String, modifier: Modifier = Modifier, centre: Boolean = false) {
    val dark = isDark()
    val spans = remember(text) { Tajweed.spans(text) }
    var laid by remember { mutableStateOf<TextLayoutResult?>(null) }
    // The line is shaped and drawn whole, then tinted where it lies. Giving letters their own
    // colour in the text would draw each one apart, and their joins would no longer meet.
    Text(
        text,
        modifier.fillMaxWidth().drawWithContent {
            // A layer of its own, so the tint falls on the letters and not on the page behind them.
            drawContext.canvas.saveLayer(Rect(0f, -size.height, size.width, size.height * 2), Paint())
            drawContent()
            laid?.takeIf { it.layoutInput.text.text == text }?.let { l ->
                spans.forEach { drawPath(l.getPathForRange(it.start, it.end), ink(it.rule, dark), blendMode = BlendMode.SrcAtop) }
            }
            drawContext.canvas.restore()
        },
        color = androidx.compose.material3.LocalContentColor.current, onTextLayout = { laid = it },
        style = TextStyle(
            fontFamily = IndoPak, fontSize = if (centre) 31.sp else 30.sp, lineHeight = 60.sp, textAlign = if (centre) TextAlign.Center else TextAlign.Start, textDirection = TextDirection.Rtl,
            // Letters may stand between pixels, so none is nudged off its neighbour.
            textMotion = TextMotion.Animated,
        ),
    )
}

/** One Arabic word beside its English name. */
@Composable
internal fun ArabicWord(text: String) = Text(text, style = TextStyle(fontFamily = IndoPak, fontSize = 17.sp, lineHeight = 30.sp, textMotion = TextMotion.Animated), color = MaterialTheme.colorScheme.onSurface)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TajweedKey() {
    val dark = isDark()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TajweedRule.entries.forEach { r ->
            Row(Modifier.width(156.dp)) {
                Box(Modifier.padding(top = 5.dp).size(10.dp).clip(CircleShape).background(ink(r, dark)))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(r.label, style = MaterialTheme.typography.titleMedium)
                    Text(r.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Plays the recording of a dua. One at a time, and nothing is opened until the first press. */
internal class Speaker(private val context: Context) {
    var speaking by mutableStateOf<String?>(null); private set
    private var player: MediaPlayer? = null

    fun toggle(d: Dua) {
        val again = speaking == d.id
        stop()
        if (again) return
        player = MediaPlayer.create(context.applicationContext, d.recitation ?: return)?.apply {
            setOnCompletionListener { stop() }
            start()
            speaking = d.id
        }
    }

    fun stop() { player?.release(); player = null; speaking = null }
}

@Composable
internal fun rememberSpeaker(): Speaker {
    val context = LocalContext.current
    val speaker = remember { Speaker(context) }
    DisposableEffect(Unit) { onDispose { speaker.stop() } }
    return speaker
}

@Composable
internal fun DuaBody(d: Dua, speaker: Speaker, showTitle: Boolean = true) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (showTitle) Text(d.title, style = MaterialTheme.typography.titleLarge)
            Text(d.whenToSay, Modifier.even(), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
        val on = speaker.speaking == d.id
        if (d.recitation != null) FilledTonalIconButton(onClick = { speaker.toggle(d) }) {
            Icon(if (on) Icons.Filled.Stop else Icons.Filled.PlayArrow, if (on) "Stop" else "Hear ${d.title}")
        }
    }
    Spacer(Modifier.height(6.dp))
    ArabicText(d.arabic)
    Spacer(Modifier.height(8.dp))
    Text(d.transliteration, style = MaterialTheme.typography.bodyLarge, color = scheme.primary)
    Spacer(Modifier.height(6.dp))
    Text(d.translation, Modifier.even(), style = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.height(10.dp))
    SourceLine(d.source, d.grade)
    d.note?.let {
        Spacer(Modifier.height(4.dp))
        Text(it, Modifier.even(), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
    }
}

/** Where it comes from, and how strong that is, in words as well as colour. */
@Composable
internal fun SourceLine(source: String, grade: Grade) {
    val dark = isDark()
    val tint = if (dark) Color(0xFF8FD6B0) else Color(0xFF0B5D42)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            grade.label, color = tint, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
            modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp)).background(tint.copy(alpha = 0.13f)).padding(horizontal = 8.dp, vertical = 2.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(source, Modifier.even(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A dua by itself on the page, large and in the middle, the way a card in a frame would hold it. */
@Composable
internal fun OpenDua(d: Dua, speaker: Speaker) {
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val mid = androidx.compose.ui.text.style.TextAlign.Center; val on = speaker.speaking == d.id
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(d.title, style = type.headlineSmall.lifted(), color = skin.ink, textAlign = mid)
        Text(d.whenToSay, Modifier.padding(top = 2.dp).even(), style = type.bodyMedium.lifted(), color = skin.soft, textAlign = mid)
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides skin.ink) { ArabicText(d.arabic, Modifier.padding(top = 14.dp), centre = true) }
        if (d.recitation != null) Box(
            Modifier.padding(top = 8.dp, bottom = 12.dp).size(60.dp).clip(androidx.compose.foundation.shape.CircleShape).background(skin.key).clickable(role = androidx.compose.ui.semantics.Role.Button) { speaker.toggle(d) }, contentAlignment = Alignment.Center,
        ) { Icon(if (on) Icons.Filled.Stop else Icons.Filled.PlayArrow, if (on) "Stop" else "Hear ${d.title}", Modifier.size(32.dp), tint = skin.onKey) } else Spacer(Modifier.height(14.dp))
        Text(d.transliteration, style = type.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium).lifted(), color = skin.accent, textAlign = mid)
        Text(d.translation, Modifier.padding(top = 8.dp).even(), style = type.bodyLarge.lifted(), color = skin.ink, textAlign = mid)
        Text("${d.source}, ${d.grade.label}", Modifier.padding(top = 10.dp), style = type.labelLarge.lifted(), color = skin.soft, textAlign = mid)
        d.note?.let { Text(it, Modifier.padding(top = 6.dp).even(), style = type.bodyMedium.lifted(), color = skin.soft, textAlign = mid) }
    }
}
