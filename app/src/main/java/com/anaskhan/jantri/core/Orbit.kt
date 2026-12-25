package com.anaskhan.jantri.core

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** A direction as a camera sees it: right, up, and towards the camera. */
data class View3(val x: Double, val y: Double, val z: Double)

/**
 * The Earth seen from space with one place always facing the camera. [lat] is that place;
 * the camera hangs over its meridian, [TILT] degrees from the equator on the same side.
 */
class Orbit(private val lat: Double) {
    val tilt: Double = if (lat < 0) -TILT else TILT
    private val st = sin(Math.toRadians(tilt)); private val ct = cos(Math.toRadians(tilt))

    /** Where in space a direction in this place's own sky points. */
    fun view(p: DomePoint): View3 {
        val (meridian, pole) = fixed(p)
        return View3(p.east, pole * ct - meridian * st, pole * st + meridian * ct)
    }

    /** The same direction laid flat on the ring round the equator, so a body is never lost behind the Earth's pole. */
    fun ring(p: DomePoint): View3 {
        val h = Math.toRadians(hourAngle(p))
        return View3(sin(h), -cos(h) * st, cos(h) * ct)
    }

    /** Degrees east of this place where the body stands overhead. Negative once it has crossed to the west. */
    fun hourAngle(p: DomePoint): Double = Math.toDegrees(atan2(p.east, fixed(p).first))

    /** The latitude where the body stands overhead. */
    fun declination(p: DomePoint): Double = Math.toDegrees(asin(fixed(p).second.coerceIn(-1.0, 1.0)))

    /** The place itself on the globe. */
    val home: View3 = Math.toRadians(lat - tilt).let { View3(0.0, sin(it), cos(it)) }

    private fun fixed(p: DomePoint): Pair<Double, Double> {
        val a = Math.toRadians(lat)
        return p.up * cos(a) - p.north * sin(a) to p.up * sin(a) + p.north * cos(a)
    }

    companion object { const val TILT = 45.0 }
}
