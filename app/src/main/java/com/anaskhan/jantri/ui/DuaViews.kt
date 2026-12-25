package com.anaskhan.jantri.ui

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.foundation.background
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Dua
import com.anaskhan.jantri.core.Grade
import com.anaskhan.jantri.core.Tajweed
import com.anaskhan.jantri.core.TajweedRule
import java.util.Locale

private val IndoPak = FontFamily(Font(R.font.indopak))

@Composable
internal fun isDark() = MaterialTheme.colorScheme.background.luminance() < 0.5f

private fun ink(rule: TajweedRule, dark: Boolean): Color = when (rule) {
    TajweedRule.GHUNNAH -> if (dark) Color(0xFFFF9B6A) else Color(0xFFC2410C)
    TajweedRule.IKHFA -> if (dark) Color(0xFF6FD08C) else Color(0xFF15803D)
    TajweedRule.IDGHAM -> if (dark) Color(0xFFC9A0FF) else Color(0xFF7E22CE)
    TajweedRule.IQLAB -> if (dark) Color(0xFF5CCFE0) else Color(0xFF0E7490)
    TajweedRule.QALQALAH -> if (dark) Color(0xFF7DB2FF) else Color(0xFF1D4ED8)
    TajweedRule.MADD -> if (dark) Color(0xFFFF8FA8) else Color(0xFFBE123C)
}

/** Vowelled Arabic in Indo-Pak lettering, with the reading rules in colour. */
@Composable
internal fun ArabicText(text: String, modifier: Modifier = Modifier) {
    val dark = isDark()
    val coloured = remember(text, dark) {
        AnnotatedString(text, Tajweed.spans(text).map { AnnotatedString.Range(SpanStyle(color = ink(it.rule, dark)), it.start, it.end) })
    }
    Text(
        coloured, modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onSurface,
        style = TextStyle(fontFamily = IndoPak, fontSize = 30.sp, lineHeight = 60.sp, textAlign = TextAlign.Start, textDirection = TextDirection.Rtl),
    )
}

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

/** Reads a dua aloud with the phone's own Arabic voice. Nothing is started until the first press. */
internal class Speaker(private val context: Context) {
    var speaking by mutableStateOf<String?>(null); private set
    /** The dua that was asked for when no Arabic voice was found, so the help shows there alone. */
    var noVoice by mutableStateOf<String?>(null); private set
    private var engine: TextToSpeech? = null
    private val main = Handler(Looper.getMainLooper())

    fun toggle(d: Dua) {
        if (speaking == d.id) return stop()
        speaking = d.id
        val ready = engine
        if (ready != null) say(ready, d)
        else engine = TextToSpeech(context.applicationContext) { status ->
            main.post {
                val e = engine
                if (e == null || status != TextToSpeech.SUCCESS) missing() else { listen(e); if (speaking == d.id) say(e, d) }
            }
        }
    }

    private fun say(e: TextToSpeech, d: Dua) {
        if (e.setLanguage(Locale("ar")) < TextToSpeech.LANG_AVAILABLE) return missing()
        // A voice that lives on the phone, so the words are not sent anywhere.
        val offline = runCatching { e.voices.orEmpty().filter { it.locale.language == "ar" && !it.isNetworkConnectionRequired && "notInstalled" !in it.features } }.getOrDefault(emptyList())
        if (offline.isEmpty()) return missing()
        if (e.voice?.isNetworkConnectionRequired != false) e.voice = offline.maxBy { it.quality }
        noVoice = null
        e.setSpeechRate(0.75f)
        if (e.speak(d.arabic, TextToSpeech.QUEUE_FLUSH, null, d.id) != TextToSpeech.SUCCESS) missing()
    }

    private fun listen(e: TextToSpeech) = e.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
        override fun onStart(id: String?) {}
        override fun onDone(id: String?) = over(id)
        @Deprecated("Deprecated in Java") override fun onError(id: String?) = over(id)
        private fun over(id: String?) { main.post { if (speaking == id) speaking = null } }
    })

    private fun missing() {
        noVoice = speaking; speaking = null
        // Start afresh next time, in case a voice has been installed since.
        engine?.shutdown(); engine = null
    }

    fun stop() { engine?.stop(); speaking = null }
    fun close() { engine?.shutdown(); engine = null; speaking = null }
}

@Composable
internal fun rememberSpeaker(): Speaker {
    val context = LocalContext.current
    val speaker = remember { Speaker(context) }
    DisposableEffect(Unit) { onDispose { speaker.close() } }
    return speaker
}

@Composable
internal fun DuaBody(d: Dua, speaker: Speaker, showTitle: Boolean = true) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (showTitle) Text(d.title, style = MaterialTheme.typography.titleLarge)
            Text(d.whenToSay, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
        val on = speaker.speaking == d.id
        FilledTonalIconButton(onClick = { speaker.toggle(d) }) {
            Icon(if (on) Icons.Filled.Stop else Icons.Filled.PlayArrow, if (on) "Stop" else "Hear ${d.title}")
        }
    }
    Spacer(Modifier.height(6.dp))
    ArabicText(d.arabic)
    Spacer(Modifier.height(8.dp))
    Text(d.transliteration, style = MaterialTheme.typography.bodyLarge, color = scheme.primary)
    Spacer(Modifier.height(6.dp))
    Text(d.translation, style = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.height(10.dp))
    SourceLine(d.source, d.grade)
    d.note?.let {
        Spacer(Modifier.height(4.dp))
        Text(it, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
    }
    if (speaker.noVoice == d.id) VoiceHelp()
}

/** Where it comes from, and how strong that is, in words as well as colour. */
@Composable
internal fun SourceLine(source: String, grade: Grade) {
    val dark = isDark()
    val tint = when {
        grade.sound -> if (dark) Color(0xFF8FD6B0) else Color(0xFF0B5D42)
        else -> if (dark) Color(0xFFF0B27A) else Color(0xFF9A4A00)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            grade.label, color = tint, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
            modifier = Modifier.clip(CircleShape).background(tint.copy(alpha = 0.13f)).padding(horizontal = 10.dp, vertical = 3.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(source, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun VoiceHelp() {
    val context = LocalContext.current
    Spacer(Modifier.height(8.dp))
    Text("This phone has no Arabic voice yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    TextButton(onClick = {
        runCatching { context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }) { Text("Add an Arabic voice") }
}
