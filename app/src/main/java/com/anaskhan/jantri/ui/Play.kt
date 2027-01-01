package com.anaskhan.jantri.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.anaskhan.jantri.core.Design

/** The small sounds of the app. Each has a switch of its own in Settings. */
enum class Sfx(val label: String, val detail: String, val of: Design? = null) {
    EARTH("The Earth turning", "Zameen, when you spin it", Design.ZAMEEN),
    BEADS("Beads", "Tasbih, when two stones touch", Design.TASBIH),
    BALL("The ball", "Zeena, when it lands on a step", Design.ZEENA),
    STONE("The shadow", "Saaya, when it passes a mark", Design.SAAYA),
    CLAY("The weights", "Saahul, when one touches the shelf", Design.SAAHUL),
    TOUCH("Bells and the light switch", "Every design"),
    ;

    companion object {
        /** Those with a recording. The Earth turns in silence until it has one of its own size. */
        val heard = entries - EARTH
    }
}

/** What a finger can do on Today, in words. */
internal val Design.play get() = when (this) {
    Design.ZAMEEN -> "Spin the Earth with a finger. It slows down and comes back to you."
    Design.TASBIH -> "Slide a stone and it pushes the next. Let go and the string settles."
    Design.ZEENA -> "Tap the ball and it bounces down the steps, then comes back."
    Design.SAAYA -> "Carry the shadow to any time of the day. Let go and it returns to now."
    Design.SAAHUL -> "Touch a weight and it swings, then hangs at its true height again."
}

/** What a touch sounds and feels like. Nothing here in previews and tests. */
interface Play {
    /** One sound and one light tap, from barely there at nought to full at one. */
    fun hit(what: Sfx, strength: Float = 1f)
    object None : Play { override fun hit(what: Sfx, strength: Float) = Unit }
}

val LocalPlay = staticCompositionLocalOf<Play> { Play.None }

/** Whether the phone is set to remove animations: then nothing moves by itself. */
val LocalStill = staticCompositionLocalOf { false }
