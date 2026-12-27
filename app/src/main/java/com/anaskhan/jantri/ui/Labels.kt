package com.anaskhan.jantri.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * Finds a place for each label where it touches nothing already drawn. [last] remembers where
 * a label was, so it stays put while it can and does not jump about as the hours move.
 */
internal class Labels(private val last: MutableMap<String, Int>, private val bounds: Rect, private val step: Float) {
    private val points = ArrayList<Offset>()
    private val discs = ArrayList<Pair<Offset, Float>>()
    private val boxes = ArrayList<Rect>()

    fun line(all: List<Offset>) {
        all.zipWithNext { a, b ->
            val long = hypot(a.x - b.x, a.y - b.y)
            if (long < bounds.width / 2) { val n = max(1, (long / step * 2).toInt()); for (k in 0..n) points += Offset(a.x + (b.x - a.x) * k / n, a.y + (b.y - a.y) * k / n) }
        }
    }
    fun disc(c: Offset, r: Float) { discs += c to r }
    fun box(r: Rect) { boxes += r }

    private fun touching(r: Rect): Float {
        var t = 0f
        val near = r.inflate(step * 0.35f)
        for (p in points) if (near.contains(p)) t += 1f
        for ((c, d) in discs) {
            val gap = hypot(c.x - c.x.coerceIn(r.left, r.right), c.y - c.y.coerceIn(r.top, r.bottom))
            if (gap < d) t += 4f + (d - gap) / step * 4
        }
        for (b in boxes) if (near.overlaps(b)) { val i = near.intersect(b); t += 12f + i.width * i.height / (step * step) }
        return t
    }

    /** The clear place nearest [at], at least [gap] from it, or the least crowded one if none is clear. */
    fun place(name: String, at: Offset, w: Float, h: Float, gap: Float, reach: Int = 20): Rect {
        fun spot(k: Int): Rect {
            val angle = k % TURNS * 2 * PI / TURNS; val far = gap + k / TURNS * step
            val dx = cos(angle).toFloat(); val dy = sin(angle).toFloat()
            // The label's edge, not its middle, stands [far] away.
            val x = at.x + dx * far + dx * w / 2; val y = at.y + dy * far + dy * h / 2
            val left = (x - w / 2).coerceIn(bounds.left, max(bounds.left, bounds.right - w)); val top = (y - h / 2).coerceIn(bounds.top, max(bounds.top, bounds.bottom - h))
            return Rect(left, top, left + w, top + h)
        }
        val before = last[name]
        var best = before ?: 0; var least = before?.let { touching(spot(it)) } ?: Float.MAX_VALUE
        if (least > 0f) for (k in 0 until TURNS * reach) {
            val t = touching(spot(k))
            if (t < least) { least = t; best = k }
            if (t == 0f) break
        }
        last[name] = best
        crowded?.let { if (least > 0f) it += "$name ${"%.1f".format(least)}" }
        return spot(best).also { boxes += it }
    }

    companion object {
        private const val TURNS = 24
        /** Filled only by tests: labels that found no clear place. */
        var crowded: MutableList<String>? = null
    }
}
