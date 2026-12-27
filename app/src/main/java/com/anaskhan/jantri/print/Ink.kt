package com.anaskhan.jantri.print

import android.content.Context
import com.anaskhan.jantri.R

/** Screen colours to the four printing inks, from a table measured for coated paper (FOGRA39). */
class Ink(private val context: Context) {
    private fun table(id: Int): ByteArray = context.resources.openRawResource(id).use { it.readBytes() }
    private val inks = table(R.raw.ink_cube)
    private val black = table(R.raw.ink_black)
    private val proof = table(R.raw.ink_proof)
    val profile = table(R.raw.press_profile)

    /** C, M, Y, K for each pixel, 255 being solid. From pixel [dates] on, greys are black ink alone, so small type prints sharp. */
    fun toInk(pixels: IntArray, count: Int, dates: Int, out: ByteArray) {
        look(pixels, count, inks, 4) { i, v ->
            val o = i * 4
            for (c in 0..3) out[o + c] = v[c].toByte()
        }
        for (i in dates.coerceAtLeast(0) until count) {
            val p = pixels[i]; val r = p shr 16 and 255
            if (r == (p shr 8 and 255) && r == (p and 255)) { val o = i * 4; out[o] = 0; out[o + 1] = 0; out[o + 2] = 0; out[o + 3] = black[r] }
        }
    }

    /** Shows pixels the way their inks will look on paper. */
    fun showAsPrinted(pixels: IntArray) = look(pixels, pixels.size, proof, 3) { i, v -> pixels[i] = (0xFF shl 24) or (v[0] shl 16) or (v[1] shl 8) or v[2] }

    /** Between the nearest colours of the table, along tetrahedra, so greys stay on the grey line. */
    private inline fun look(from: IntArray, count: Int, cube: ByteArray, wide: Int, put: (Int, IntArray) -> Unit) {
        val last = STEPS - 1; val dr = STEPS * STEPS * wide; val dg = STEPS * wide; val db = wide
        val v = IntArray(wide); var was = -1; var known = false
        for (i in 0 until count) {
            val p = from[i] and 0xFFFFFF
            if (!known || p != was) {
                was = p; known = true
                val r = (p shr 16) * last / 255f; val g = (p shr 8 and 255) * last / 255f; val b = (p and 255) * last / 255f
                val r0 = r.toInt().coerceAtMost(last - 1); val g0 = g.toInt().coerceAtMost(last - 1); val b0 = b.toInt().coerceAtMost(last - 1)
                val fr = r - r0; val fg = g - g0; val fb = b - b0; val at = r0 * dr + g0 * dg + b0 * db
                val first: Int; val second: Int; val x: Float; val y: Float; val z: Float
                if (fr >= fg) {
                    if (fg >= fb) { first = dr; second = dr + dg; x = fr; y = fg; z = fb }
                    else if (fr >= fb) { first = dr; second = dr + db; x = fr; y = fb; z = fg }
                    else { first = db; second = dr + db; x = fb; y = fr; z = fg }
                } else if (fb > fg) { first = db; second = dg + db; x = fb; y = fg; z = fr }
                else if (fb > fr) { first = dg; second = dg + db; x = fg; y = fb; z = fr }
                else { first = dg; second = dr + dg; x = fg; y = fr; z = fb }
                val end = at + dr + dg + db
                for (c in 0 until wide) {
                    v[c] = ((cube[at + c].toInt() and 255) * (1 - x) + (cube[at + first + c].toInt() and 255) * (x - y) +
                        (cube[at + second + c].toInt() and 255) * (y - z) + (cube[end + c].toInt() and 255) * z + 0.5f).toInt()
                }
            }
            put(i, v)
        }
    }

    private companion object { const val STEPS = 17 }
}
