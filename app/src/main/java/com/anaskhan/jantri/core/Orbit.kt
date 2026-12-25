package com.anaskhan.jantri.core

import java.time.Instant
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Three numbers for a direction. */
data class View3(val x: Double, val y: Double, val z: Double) {
    fun dot(o: View3) = x * o.x + y * o.y + z * o.z
    fun cross(o: View3) = View3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun unit(): View3 { val r = sqrt(dot(this)); return View3(x / r, y / r, z / r) }
}

/** Where the sun and moon stand round one place, measured from its own meridian and the Earth's axis. */
class Orbit(private val lat: Double, private val lng: Double = 0.0) {
    /** Degrees east of this place where the body stands overhead. Negative once it has crossed to the west. */
    fun hourAngle(p: DomePoint): Double = fixed(p).let { Math.toDegrees(atan2(it.y, it.x)) }

    /** The latitude where the body stands overhead. */
    fun declination(p: DomePoint): Double = Math.toDegrees(asin(fixed(p).z.coerceIn(-1.0, 1.0)))

    /**
     * A camera in space, always [RISE] degrees out of the plane the sun and moon travel in and on
     * this place's side of the Earth. From there their paths are leaning ovals at every hour,
     * never circles, while the Earth turns underneath on its tilted axis.
     */
    fun camera(at: Instant): Camera {
        val sunAxis = star(270.0, 90 - OBLIQUITY, at)
        val here = View3(cos(Math.toRadians(lat)), 0.0, sin(Math.toRadians(lat)))
        val along = here.dot(sunAxis)
        val flat = View3(here.x - along * sunAxis.x, here.y - along * sunAxis.y, here.z - along * sunAxis.z)
        val near = (if (flat.dot(flat) > 1e-4) flat else View3(1.0, 0.0, 0.0).cross(sunAxis)).unit()
        val a = Math.toRadians(if (lat < 0) -RISE else RISE); val c = cos(a); val s = sin(a)
        val out = View3(near.x * c + sunAxis.x * s, near.y * c + sunAxis.y * s, near.z * c + sunAxis.z * s).unit()
        val right = sunAxis.cross(near).unit()
        return Camera(right, out.cross(right), out, here, sunAxis, moonAxis(at))
    }

    /** Right, up and towards the eye, each as a direction fixed to the turning Earth. */
    inner class Camera(val right: View3, val up: View3, val out: View3, here: View3, sun: View3, moon: View3) {
        private fun see(v: View3) = View3(v.dot(right), v.dot(up), v.dot(out))

        fun view(p: DomePoint): View3 = see(fixed(p))
        /** The place itself on the globe. */
        val home: View3 = see(here)
        /** The axis of the sun's yearly path, the ecliptic, and of the moon's monthly orbit. */
        val sunAxis: View3 = see(sun)
        val moonAxis: View3 = see(moon)
    }

    /** The moon's orbit leans 5.1 degrees off the sun's path, and the lean turns round it every 18.6 years. */
    private fun moonAxis(at: Instant): View3 {
        val node = 125.04452 - 0.0529537648 * days(at)
        val l = Math.toRadians(node - 90); val b = Math.toRadians(90 - 5.145); val e = Math.toRadians(OBLIQUITY)
        val x = cos(b) * cos(l); val y = cos(b) * sin(l) * cos(e) - sin(b) * sin(e); val z = cos(b) * sin(l) * sin(e) + sin(b) * cos(e)
        return star(Math.toDegrees(atan2(y, x)), Math.toDegrees(asin(z)), at)
    }

    private fun days(at: Instant) = at.toEpochMilli() / 86_400_000.0 - 10957.5
    private fun star(ra: Double, dec: Double, at: Instant): View3 {
        val h = Math.toRadians(280.46061837 + 360.98564736629 * days(at) + lng - ra); val d = Math.toRadians(dec)
        return View3(cos(d) * cos(h), -cos(d) * sin(h), sin(d))
    }
    private fun fixed(p: DomePoint): View3 {
        val a = Math.toRadians(lat)
        return View3(p.up * cos(a) - p.north * sin(a), p.east, p.up * sin(a) + p.north * cos(a))
    }

    companion object {
        const val RISE = 32.0
        private const val OBLIQUITY = 23.4364

        /** The circle square to [axis]. */
        fun circle(axis: View3, steps: Int = 120): List<View3> {
            val u = axis.cross(if (kotlin.math.abs(axis.x) < 0.8) View3(1.0, 0.0, 0.0) else View3(0.0, 1.0, 0.0)).unit(); val v = axis.cross(u)
            return List(steps + 1) { i ->
                val a = 2 * Math.PI * i / steps; val c = cos(a); val s = sin(a)
                View3(u.x * c + v.x * s, u.y * c + v.y * s, u.z * c + v.z * s)
            }
        }
    }
}
