package com.anaskhan.jantri.notify

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.ui.Play
import com.anaskhan.jantri.ui.Sfx

/**
 * The recordings behind the small sounds, a few takes of each so that no two in a row are the same.
 * They follow the phone's silent switch, and keep quiet while anything else is heard: the azaan, an alarm, a dua or music.
 */
class Sounds(private val context: Context, private val view: View, private val settings: () -> Settings) : Play {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val pool = SoundPool.Builder().setMaxStreams(4)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    // By name, so that a sound is changed by changing its files. res/raw/keep.xml keeps them in the released app.
    @android.annotation.SuppressLint("DiscouragedApi")
    private val takes: Map<Sfx, List<Int>> = Sfx.entries.associateWith { what ->
        generateSequence(1) { it + 1 }.map { context.resources.getIdentifier("play_${what.name.lowercase()}_$it", "raw", context.packageName) }.takeWhile { it != 0 }.map { pool.load(context, it, 1) }.toList()
    }
    private val last = HashMap<Sfx, Int>(); private var tapped = 0L

    override fun hit(what: Sfx, strength: Float) {
        val s = settings(); val now = SystemClock.uptimeMillis()
        if (s.touchTaps && strength > 0.12f && now - tapped > 28) { tapped = now; view.performHapticFeedback(if (strength > 0.75f) HapticFeedbackConstants.VIRTUAL_KEY else HapticFeedbackConstants.CLOCK_TICK) }
        if (what.name in s.quiet || audio.ringerMode != AudioManager.RINGER_MODE_NORMAL || AlarmActivity.ringing.value != null || audio.isMusicActive) return
        val of = takes[what].orEmpty().ifEmpty { return }; val i = ((last[what] ?: -1) + 1) % of.size; last[what] = i
        val loud = (strength * strength * 0.75f + 0.10f).coerceIn(0f, 0.85f); pool.play(of[i], loud, loud, 1, 0, 0.97f + 0.06f * ((now / 7) % 10) / 10f)
    }

    fun close() = pool.release()
}
