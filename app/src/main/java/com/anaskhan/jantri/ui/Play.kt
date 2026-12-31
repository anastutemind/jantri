package com.anaskhan.jantri.ui

import androidx.compose.runtime.staticCompositionLocalOf

/** The small sounds of the app. Each has a switch of its own in Settings. */
enum class Sfx(val label: String, val detail: String) {
    EARTH("The Earth turning", "Zameen, when you spin it"),
    BEADS("Beads", "Tasbih, when two stones touch"),
    BALL("The ball", "Zeena, when it lands on a step"),
    STONE("The shadow", "Saaya, when it passes a mark"),
    CLAY("The weights", "Saahul, when one touches the shelf"),
    TOUCH("Bells and the light switch", "Every design"),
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
