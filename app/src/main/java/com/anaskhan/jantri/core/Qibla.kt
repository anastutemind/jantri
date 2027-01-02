package com.anaskhan.jantri.core

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/** Which way the Kaaba lies from a place, along the shortest way over the Earth, and how far to turn for it. */
object Qibla {
    const val KAABA_LAT = 21.422487
    const val KAABA_LNG = 39.826206
    private const val EARTH_KM = 6371.0088

    /** Within this many degrees the phone counts as facing it. */
    const val FACING = 3f

    /** Degrees clockwise from true north, 0 up to 360. */
    fun bearing(lat: Double, lng: Double): Double {
        val a = Math.toRadians(lat); val k = Math.toRadians(KAABA_LAT); val d = Math.toRadians(KAABA_LNG - lng)
        return (Math.toDegrees(atan2(sin(d), cos(a) * tan(k) - sin(a) * cos(d))) + 360) % 360
    }

    fun kilometres(lat: Double, lng: Double): Int {
        val a = Math.toRadians(lat); val k = Math.toRadians(KAABA_LAT); val d = Math.toRadians(KAABA_LNG - lng)
        return (acos((sin(a) * sin(k) + cos(a) * cos(k) * cos(d)).coerceIn(-1.0, 1.0)) * EARTH_KM).roundToInt()
    }

    /** At the Kaaba, or exactly opposite it, every way is as good as any other. */
    fun hasDirection(lat: Double, lng: Double) = kilometres(lat, lng).let { it >= 1 && it <= 20_010 }

    /** How far to turn from [heading], both from true north: to the right above zero, to the left below it. */
    fun turn(heading: Float, bearing: Double): Float {
        val t = ((bearing - heading) % 360 + 540) % 360 - 180
        return (if (t == -180.0) 180.0 else t).toFloat()
    }

    fun facing(turn: Float) = abs(turn) <= FACING

    /** The phone's compass points to magnetic north; [declination] is how far that lies east of the true one. */
    fun trueHeading(magnetic: Float, declination: Float) = ((magnetic + declination) % 360 + 360) % 360

    fun words(turn: Float): String {
        val n = abs(turn).roundToInt()
        return when { facing(turn) -> "Facing the qibla"; n >= 170 -> "Turn around"; turn > 0 -> "Turn right $n°"; else -> "Turn left $n°" }
    }

    /**
     * Where the phone points, clockwise from magnetic north, from the matrix of its rotation (the phone's own axes to east, north and up).
     * Lying flat it is the top edge of the screen that points; held upright it is the back of the phone, and between the two both agree.
     */
    fun pointing(r: FloatArray): Float {
        val east = r[1] - r[2]; val north = r[4] - r[5]
        return ((Math.toDegrees(atan2(east.toDouble(), north.toDouble())) + 360) % 360).toFloat()
    }

    /** The way in plain words, for finding it without a compass: "a little north of west". */
    fun plain(bearing: Double): String {
        val b = (bearing % 360 + 360) % 360; val names = listOf("north", "east", "south", "west"); val k = ((b + 45) / 90).toInt() % 4; val off = ((b - k * 90 + 540) % 360) - 180
        val side = names[(k + if (off > 0) 1 else 3) % 4]; val n = abs(off)
        if (n < 2) return "due ${names[k]}"
        if (n > 30) { val pair = listOf(names[k], side).sortedBy { if (it == "north" || it == "south") 0 else 1 }; return pair.joinToString("") }
        return "${if (n < 23) "a little " else ""}$side of ${names[k]}"
    }

    /** The steadying of a needle: [from] moves part of the shorter way to [to]. */
    fun ease(from: Float, to: Float, part: Float): Float = ((from + turn(from, to.toDouble()) * part) % 360 + 360) % 360
}

/** What the phone's compass knows: [heading] clockwise from true north, and whether it can be trusted just now. */
class Compass(val state: State, val heading: Float = 0f) {
    enum class State { WAITING, NONE, UNSURE, SURE }
}
