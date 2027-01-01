package com.anaskhan.jantri.notify

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.ui.Play
import com.anaskhan.jantri.ui.Sfx
import kotlin.math.exp
import kotlin.math.pow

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
    private val rumble = pool.load(context, R.raw.turn_earth, 1); private var stream = 0; private var swell = 0f; private var pace = LOW; private var turned = 0L

    private fun quiet(what: Sfx) = what.name in settings().quiet || audio.ringerMode != AudioManager.RINGER_MODE_NORMAL || AlarmActivity.ringing.value != null || audio.isMusicActive

    override fun turn(speed: Float): Boolean {
        if (speed < 0 || quiet(Sfx.EARTH)) { if (stream != 0) pool.stop(stream); stream = 0; swell = 0f; return false }
        val now = SystemClock.uptimeMillis(); val dt = ((now - turned) / 1000f).coerceIn(0.001f, 0.1f); turned = now
        // Something this heavy takes a moment to get going and longer to come to rest, and sounds a little lower when it is slow.
        val want = (speed / 150f).coerceIn(0f, 1f).pow(0.55f); swell += (want - swell) * (1 - exp(-dt / if (want > swell) 0.13f else 0.60f))
        pace += (LOW + 0.26f * (speed / 260f).coerceIn(0f, 1f) - pace) * (1 - exp(-dt / 0.35f))
        if (swell < 0.012f && want == 0f) { if (stream != 0) pool.stop(stream); stream = 0; return false }
        if (stream == 0) { pace = LOW; stream = pool.play(rumble, swell, swell, 2, -1, pace) } else { pool.setVolume(stream, swell, swell); pool.setRate(stream, pace) }
        return true
    }

    override fun hit(what: Sfx, strength: Float) {
        val s = settings(); val now = SystemClock.uptimeMillis()
        if (s.touchTaps && strength > 0.12f && now - tapped > 28) { tapped = now; view.performHapticFeedback(if (strength > 0.75f) HapticFeedbackConstants.VIRTUAL_KEY else HapticFeedbackConstants.CLOCK_TICK) }
        if (what == Sfx.EARTH || quiet(what)) return
        val of = takes[what].orEmpty().ifEmpty { return }; val i = ((last[what] ?: -1) + 1) % of.size; last[what] = i
        val loud = (strength * strength * 0.75f + 0.10f).coerceIn(0f, 0.85f); pool.play(of[i], loud, loud, 1, 0, 0.97f + 0.06f * ((now / 7) % 10) / 10f)
    }

    fun close() = pool.release()

    private companion object { const val LOW = 0.86f }
}
