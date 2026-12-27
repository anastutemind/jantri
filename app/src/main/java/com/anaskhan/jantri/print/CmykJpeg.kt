package com.anaskhan.jantri.print

import kotlin.math.abs

/**
 * A baseline JPEG encoder for four inks, which Android has none of. It takes the picture a band at a time, so a wall
 * calendar is never in memory whole. [photo] keeps light apart from colour and stores the colour at half the detail, as
 * cameras do: about half the size, and nothing the eye can see. Without it every ink is kept whole, which small type needs.
 */
class CmykJpeg(private val width: Int, height: Int, quality: Int, private val photo: Boolean = false) {
    private var out = ByteArray(1 shl 20)
    private var at = 0
    private var bits = 0
    private var held = 0
    private val last = IntArray(4)
    private val divide: Array<FloatArray>
    private val block = FloatArray(64)
    private val coded = IntArray(64)
    private val wide = (width + 15) / 16 * 16
    private val planes = if (photo) Array(4) { FloatArray(if (it == 1 || it == 2) wide * 4 else wide * 16) } else emptyArray()

    init {
        val s = if (quality < 50) 5000 / quality else 200 - quality * 2
        val tables = listOf(LUMA, CHROMA).map { t -> t.map { ((it * s + 50) / 100).coerceIn(1, 255) } }
        divide = Array(2) { n -> FloatArray(64) { 1f / (tables[n][it] * SCALE[it shr 3] * SCALE[it and 7] * 8) } }
        fun huff(kind: Int, count: IntArray, value: IntArray) = listOf(0xff, 0xc4, 0, 19 + value.size, kind) + count.toList() + value.toList()
        val full = if (photo) 0x22 else 0x11; val tint = if (photo) 1 else 0
        val head = listOf(0xff, 0xd8, 0xff, 0xee, 0, 14, 65, 100, 111, 98, 101, 0, 100, 0, 0, 0, 0, if (photo) 2 else 0) +
            listOf(0xff, 0xdb, 0, 67, 0) + ZIGZAG.map { tables[0][it] } + listOf(0xff, 0xdb, 0, 67, 1) + ZIGZAG.map { tables[1][it] } +
            listOf(0xff, 0xc0, 0, 20, 8, height shr 8, height and 255, width shr 8, width and 255, 4, 1, full, 0, 2, 0x11, tint, 3, 0x11, tint, 4, full, 0) +
            huff(0, DC_COUNT, DC_VALUE) + huff(0x10, AC_COUNT, AC_VALUE) + listOf(0xff, 0xda, 0, 14, 4, 1, 0, 2, 0, 3, 0, 4, 0, 0, 63, 0)
        head.forEach { out[at++] = it.toByte() }
    }

    /** [rows] lines of C, M, Y, K. Every band but the last must be a multiple of sixteen lines. */
    fun band(ink: ByteArray, rows: Int) { if (photo) picture(ink, rows) else type(ink, rows) }

    private fun type(ink: ByteArray, rows: Int) {
        val line = width * 4
        for (y in 0 until rows step 8) {
            room()
            for (x in 0 until width step 8) {
                val flat = y + 8 <= rows && x + 8 <= width && even(ink, y * line + x * 4, line)
                for (c in 0..3) {
                    // Bare paper and plain colour need no transform.
                    if (flat) { step(c, Math.round(((ink[y * line + x * 4 + c].toInt() and 255) - 128) * 64 * divide[0][0])); put(AC.code[0], AC.size[0]); continue }
                    var i = 0
                    for (v in 0..7) {
                        val row = minOf(y + v, rows - 1) * line + c
                        for (u in 0..7) block[i++] = (ink[row + minOf(x + u, width - 1) * 4].toInt() and 255) - 128f
                    }
                    encode(c, 0)
                }
            }
        }
    }

    private fun even(ink: ByteArray, from: Int, line: Int): Boolean {
        for (v in 0..7) { val row = from + v * line; for (i in 0 until 32) if (ink[row + i] != ink[from + (i and 3)]) return false }
        return true
    }

    private fun picture(ink: ByteArray, rows: Int) {
        val (light, blue, red, black) = planes; val half = wide / 2
        for (y in 0 until rows step 16) {
            room(); blue.fill(0f); red.fill(0f)
            for (v in 0..15) {
                val row = minOf(y + v, rows - 1) * width; val low = (v shr 1) * half
                for (x in 0 until wide) {
                    val i = (row + minOf(x, width - 1)) * 4; val r = 255 - (ink[i].toInt() and 255); val g = 255 - (ink[i + 1].toInt() and 255); val b = 255 - (ink[i + 2].toInt() and 255); val o = v * wide + x; val h = low + (x shr 1)
                    light[o] = 0.299f * r + 0.587f * g + 0.114f * b - 128; black[o] = (ink[i + 3].toInt() and 255) - 128f
                    blue[h] += (-0.168736f * r - 0.331264f * g + 0.5f * b) * 0.25f; red[h] += (0.5f * r - 0.418688f * g - 0.081312f * b) * 0.25f
                }
            }
            for (x in 0 until wide step 16) for (c in 0..3) {
                val less = c == 1 || c == 2; val plane = planes[c]; val line = if (less) half else wide
                for (n in 0 until if (less) 1 else 4) {
                    val from = if (less) x shr 1 else (n shr 1) * 8 * line + x + (n and 1) * 8; var i = 0
                    for (v in 0..7) { var p = from + v * line; repeat(8) { block[i++] = plane[p++] } }
                    encode(c, if (less) 1 else 0)
                }
            }
        }
    }

    fun finish(): ByteArray {
        room(); if (held > 0) put(0x7f, 7)
        out[at++] = 0xff.toByte(); out[at++] = 0xd9.toByte()
        return out.copyOf(at)
    }

    /** Space for the next line of blocks, whatever is in it. */
    private fun room() { val need = at + width * 80 + 1000; if (need > out.size) out = out.copyOf(maxOf(need, out.size * 2)) }

    private fun put(code: Int, size: Int) {
        bits = (bits shl size) or (code and ((1 shl size) - 1)); held += size
        while (held >= 8) {
            val b = bits shr (held - 8) and 255
            out[at++] = b.toByte(); if (b == 255) out[at++] = 0
            held -= 8
        }
        bits = bits and ((1 shl held) - 1)
    }

    private fun step(component: Int, now: Int) {
        val step = now - last[component]; last[component] = now
        val n = 32 - Integer.numberOfLeadingZeros(abs(step))
        put(DC.code[n], DC.size[n])
        if (n > 0) put(if (step < 0) step - 1 else step, n)
    }

    private fun encode(component: Int, table: Int) {
        val divide = divide[table]; var end = 0
        for (i in 0 until 64 step 8) dct(block, i, 1)
        for (i in 0..7) dct(block, i, 8)
        for (i in 0..63) { val z = ZIGZAG[i]; val v = Math.round(block[z] * divide[z]); coded[i] = v; if (v != 0) end = i }
        step(component, coded[0])
        var run = 0
        for (i in 1..end) {
            val v = coded[i]
            if (v == 0) { run++; continue }
            while (run > 15) { put(AC.code[240], AC.size[240]); run -= 16 }
            val m = 32 - Integer.numberOfLeadingZeros(abs(v)); val k = (run shl 4) or m
            put(AC.code[k], AC.size[k]); put(if (v < 0) v - 1 else v, m)
            run = 0
        }
        if (end < 63) put(AC.code[0], AC.size[0])
    }

    private class Codes(count: IntArray, value: IntArray) {
        val code = IntArray(256); val size = IntArray(256)
        init { var c = 0; var k = 0; for (l in 1..16) { repeat(count[l - 1]) { code[value[k]] = c++; size[value[k++]] = l }; c = c shl 1 } }
    }

    private companion object {
        val ZIGZAG = intArrayOf(0, 1, 8, 16, 9, 2, 3, 10, 17, 24, 32, 25, 18, 11, 4, 5, 12, 19, 26, 33, 40, 48, 41, 34, 27, 20, 13, 6, 7, 14, 21, 28, 35, 42, 49, 56, 57, 50, 43, 36, 29, 22, 15, 23, 30, 37, 44, 51, 58, 59, 52, 45, 38, 31, 39, 46, 53, 60, 61, 54, 47, 55, 62, 63)
        val LUMA = intArrayOf(16, 11, 10, 16, 24, 40, 51, 61, 12, 12, 14, 19, 26, 58, 60, 55, 14, 13, 16, 24, 40, 57, 69, 56, 14, 17, 22, 29, 51, 87, 80, 62, 18, 22, 37, 56, 68, 109, 103, 77, 24, 35, 55, 64, 81, 104, 113, 92, 49, 64, 78, 87, 103, 121, 120, 101, 72, 92, 95, 98, 112, 100, 103, 99)
        val CHROMA = intArrayOf(17, 18, 24, 47, 99, 99, 99, 99, 18, 21, 26, 66, 99, 99, 99, 99, 24, 26, 56, 99, 99, 99, 99, 99, 47, 66, 99, 99, 99, 99, 99, 99) + IntArray(32) { 99 }
        val DC_COUNT = intArrayOf(0, 1, 5, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0)
        val DC_VALUE = intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11)
        val AC_COUNT = intArrayOf(0, 2, 1, 3, 3, 2, 4, 3, 5, 5, 4, 4, 0, 0, 1, 125)
        val AC_VALUE = intArrayOf(1, 2, 3, 0, 4, 17, 5, 18, 33, 49, 65, 6, 19, 81, 97, 7, 34, 113, 20, 50, 129, 145, 161, 8, 35, 66, 177, 193, 21, 82, 209, 240, 36, 51, 98, 114, 130, 9, 10, 22, 23, 24, 25, 26, 37, 38, 39, 40, 41, 42, 52, 53, 54, 55, 56, 57, 58, 67, 68, 69, 70, 71, 72, 73, 74, 83, 84, 85, 86, 87, 88, 89, 90, 99, 100, 101, 102, 103, 104, 105, 106, 115, 116, 117, 118, 119, 120, 121, 122, 131, 132, 133, 134, 135, 136, 137, 138, 146, 147, 148, 149, 150, 151, 152, 153, 154, 162, 163, 164, 165, 166, 167, 168, 169, 170, 178, 179, 180, 181, 182, 183, 184, 185, 186, 194, 195, 196, 197, 198, 199, 200, 201, 202, 210, 211, 212, 213, 214, 215, 216, 217, 218, 225, 226, 227, 228, 229, 230, 231, 232, 233, 234, 241, 242, 243, 244, 245, 246, 247, 248, 249, 250)
        val DC = Codes(DC_COUNT, DC_VALUE)
        val AC = Codes(AC_COUNT, AC_VALUE)
        val SCALE = floatArrayOf(1f, 1.387039845f, 1.306562965f, 1.175875602f, 1f, 0.785694958f, 0.541196100f, 0.275899379f)

        /** The fast cosine transform of Arai, Agui and Nakajima, on eight values [s] apart. */
        fun dct(d: FloatArray, o: Int, s: Int) {
            val a = o + s; val b = a + s; val c = b + s; val e = c + s; val f = e + s; val g = f + s; val h = g + s
            val t0 = d[o] + d[h]; val t7 = d[o] - d[h]; val t1 = d[a] + d[g]; val t6 = d[a] - d[g]; val t2 = d[b] + d[f]; val t5 = d[b] - d[f]; val t3 = d[c] + d[e]; val t4 = d[c] - d[e]
            val p0 = t0 + t3; val p3 = t0 - t3; val p1 = t1 + t2; val p2 = t1 - t2; val z1 = (p2 + p3) * 0.707106781f
            d[o] = p0 + p1; d[e] = p0 - p1; d[b] = p3 + z1; d[g] = p3 - z1
            val q0 = t4 + t5; val q1 = t5 + t6; val q2 = t6 + t7
            val z5 = (q0 - q2) * 0.382683433f; val z2 = 0.541196100f * q0 + z5; val z4 = 1.306562965f * q2 + z5; val z3 = q1 * 0.707106781f
            val z11 = t7 + z3; val z13 = t7 - z3
            d[f] = z13 + z2; d[c] = z13 - z2; d[a] = z11 + z4; d[h] = z11 - z4
        }
    }
}
