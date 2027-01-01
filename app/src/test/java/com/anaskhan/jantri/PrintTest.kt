package com.anaskhan.jantri

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.print.Ink
import com.anaskhan.jantri.print.PageArt
import com.anaskhan.jantri.print.Paper
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.print.PrintData
import com.anaskhan.jantri.print.SheetLook
import com.anaskhan.jantri.print.PrintJob
import com.anaskhan.jantri.print.PrintPage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PrintTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val s = Settings()
    private val out = File("build/print").apply { mkdirs() }
    private fun page(m: Int, look: SheetLook, english: Boolean = false, s: Settings = this.s) =
        PrintPage(look) { if (english) PrintData.english(YearMonth.of(2027, m), s) else PrintData.islamic(1448, m, s) }

    @Test fun drawsSheets() {
        val ink = Ink(context); val art = PageArt(context)
        fun save(name: String, p: PrintPage, paper: Paper) { PrintJob.preview(context, p, paper, art, ink, 1000).compress(Bitmap.CompressFormat.PNG, 100, File(out, "s-$name.png").outputStream()) }
        for (l in SheetLook.entries) { save("${l.ordinal}-islamic", page(listOf(1, 8, 12, 5, 7)[l.ordinal], l), Paper.WALL); save("${l.ordinal}-english", page(listOf(5, 2, 3, 5, 8)[l.ordinal], l, true), Paper.A4); save("${l.ordinal}-ramadan", page(9, l), Paper.WALL) }
    }

    @Test fun sheetsHoldTheAppsOwnTimesAndDates() {
        for (m in 1..12) {
            val i = PrintData.islamic(1448, m, s); val e = PrintData.english(YearMonth.of(2027, m), s)
            assertTrue(i.rows.size in 29..30); assertEquals(YearMonth.of(2027, m).lengthOfMonth(), e.rows.size); assertEquals(m == 9, i.ramadan)
            for (r in i.rows) assertTrue(HijriCalendar.label(r.date, s).startsWith("${r.number} ${HijriCalendar.names[m - 1]}"))
            for (r in e.rows) { assertEquals(r.date.dayOfMonth, r.number); assertEquals(HijriCalendar.label(r.date, s).substringBefore(" "), r.beside.substringBefore(" ")) }
            for (r in i.rows + e.rows) { val t = PrayerComputer.compute(r.date, s)
                assertEquals(PrayerComputer.fmt(PrayerComputer.sehriEnd(t, s), false).substringBefore(" "), r.sehri); assertEquals(PrayerComputer.fmt(PrayerComputer.iftar(t, s), false).substringBefore(" "), r.iftar) }
        }
        // A night comes before its day: Shab-e-Barat, the 15th night, begins at the iftar of the 14th.
        assertEquals("Shab-e-Barat", PrintData.islamic(1448, 8, s).rows[13].night); assertEquals("Ashura", PrintData.islamic(1448, 1, s).rows[9].feast)
        assertEquals(listOf(20, 22, 24, 26, 28), PrintData.islamic(1448, 9, s).rows.filter { it.night != null }.map { it.number })
    }

    /** Every month in every look on both papers, by either clock: no two lines touch, and none comes near the edge. */
    @Test fun noWordsTouch() {
        for (look in SheetLook.entries) for (paper in Paper.entries) for (m in 1..12) for (english in listOf(false, true)) {
            val p = page(m, look, english, s.copy(use24Hour = m % 2 == 0)); val art = PageArt(context).apply { written = ArrayList() }
            p.draw(art, android.graphics.Canvas(), PrintJob.scene(context, p, paper, true), paper.tall)
            val all = art.written!!; val name = "$look $paper $m ${if (english) "English" else "Islamic"}"
            all.forEachIndexed { i, a ->
                val x = a.box; assertTrue("$name edge ${a.text}", x.left > 48 && x.right < 1152 && x.top > 28 && x.bottom < paper.tall - 28)
                for (b in all.drop(i + 1)) { val y = b.box
                    // A number on a bead has its own shade under it.
                    if (a.text == b.text && Math.abs(x.left - y.left) < 3) continue
                    assertTrue("$name ${a.text} on ${b.text}", maxOf(x.left, y.left) - minOf(x.right, y.right) > 2 || maxOf(x.top, y.top) - minOf(x.bottom, y.bottom) > 0) }
            }
        }
    }

    @Test fun thePreviewShowsTheExtraEdge() {
        assertEquals(listOf("21 × 29.7 cm", "21.6 × 30.3 cm"), listOf(0.0, 3.0).map { Paper.A4.size(it) })
        val ink = Ink(context); val art = PageArt(context); val p = page(1, SheetLook.TASBIH)
        val (plain, edged) = listOf(0.0, 3.0).map { PrintJob.preview(context, p, Paper.A4, art, ink, 1080, it) }
        assertEquals(303.0 / 216, edged.height / 1080.0, 0.001); assertEquals(297.0 / 210, plain.height / 1080.0, 0.001)
        // 3 of 216 mm is 15 of 1080 dots: red outside the line, untouched inside it.
        val y = edged.height - 60; fun red(x: Int) = edged.getPixel(x, y).let { (it shr 16 and 255) - (it shr 8 and 255) }
        assertTrue(red(5) > 30); assertTrue(red(24) < 30)
        edged.compress(Bitmap.CompressFormat.PNG, 100, File(out, "edge.png").outputStream())
    }

    @Test fun pdfIsWellFormed() = runBlocking {
        val sink = ByteArrayOutputStream(); var last = 0f
        PrintJob.write(context, sink, "Jantri 2027", Paper.A4, 3.0, listOf(page(1, SheetLook.TASBIH), page(9, SheetLook.ZAMEEN), page(4, SheetLook.NAAM, true)), PageArt(context), dpi = 100) { assertTrue(it >= last); last = it }
        assertEquals(1f, last); File(out, "two.pdf").writeBytes(sink.toByteArray())
    }

    @Test fun aPhoneIsNamedAfterTheNearestTown() {
        val list = com.anaskhan.jantri.core.Cities.all(context)
        assertTrue(com.anaskhan.jantri.core.Cities.nameNear(list, 23.26, 77.41).startsWith("Bhopal"))
        assertEquals("0.00, -140.00", com.anaskhan.jantri.core.Cities.nameNear(list, 0.0, -140.0))
    }

    @Test fun citiesAreFoundByOtherNamesAndAbroad() {
        fun first(q: String) = com.anaskhan.jantri.core.Cities.search(context, q).firstOrNull()
        for (q in listOf("panaji", "panjim", "bombay", "bengaluru")) assertTrue(q, first(q) != null)
        assertEquals("Asia/Dubai", first("dubai")!!.zone); assertEquals("Europe/London", first("london")!!.zone); assertEquals("Asia/Riyadh", first("makkah")!!.zone); assertEquals("Doha", first("doha")!!.name)
        for (c in com.anaskhan.jantri.core.Cities.all(context)) java.time.ZoneId.of(c.zone)
    }

    @Test fun theUrduFontHasEveryLetter() {
        // A letter the font lacks is borrowed from another one and cannot join its neighbours.
        val b = java.nio.ByteBuffer.wrap(context.resources.openRawResource(R.font.nastaliq).use { it.readBytes() })
        fun u16(at: Int) = b.getShort(at).toInt() and 0xFFFF
        val cmap = (0 until u16(4)).map { 12 + 16 * it }.first { b.getInt(it) == 0x636D6170 }.let { b.getInt(it + 8) }
        val t = (0 until u16(cmap + 2)).map { cmap + b.getInt(cmap + 4 + 8 * it + 4) }.first { u16(it) == 4 }
        val n = u16(t + 6)
        fun has(c: Char): Boolean {
            val i = (0 until n step 2).first { u16(t + 14 + it) >= c.code }; val start = u16(t + 16 + n + i)
            if (start > c.code) return false
            val delta = u16(t + 16 + 2 * n + i); val far = t + 16 + 3 * n + i; val range = u16(far)
            val glyph = if (range == 0) c.code + delta else u16(far + range + 2 * (c.code - start)).let { if (it == 0) 0 else it + delta }
            return glyph and 0xFFFF != 0
        }
        val missing = "ءآأؤئابپتٹثجچحخدڈذرڑزژسشصضطظعغفقکگلمنںوہۂۃھیےۓ۰۱۲۳۴۵۶۷۸۹،؛؟۔".filter { !has(it) }
        assertEquals("", missing); assertFalse(has('漢'))
    }

    /** No two lines of any page may touch: every month, both scripts, both papers, and Ramadan starting on different weekdays. */
    @Test fun nothingWrittenTouches() {
        val bad = sortedSetOf<String>(); val scene = com.anaskhan.jantri.print.Scene(Bitmap.createBitmap(64, 68, Bitmap.Config.ARGB_8888), 30)
        fun check(where: String, art: PageArt, tall: Float, draw: (android.graphics.Canvas) -> Unit) {
            val list = ArrayList<PageArt.Written>(); art.written = list; draw(android.graphics.Canvas(Bitmap.createBitmap(1200, tall.toInt(), Bitmap.Config.ARGB_8888)))
            assertTrue(where, list.size > 60)
            for (i in list.indices) { val a = list[i]
                if (a.box.left < 24f || a.box.right > 1176f || a.box.top < 8f || a.box.bottom > tall - 8f) bad += "$where: '${a.text}' leaves the page"
                for (j in i + 1 until list.size) { val b = list[j]; val w = minOf(a.box.right, b.box.right) - maxOf(a.box.left, b.box.left); val h = minOf(a.box.bottom, b.box.bottom) - maxOf(a.box.top, b.box.top)
                    if (w > 0.5f && h > 0.5f) bad += "$where: '${a.text}' on '${b.text}' ${w.toInt()}x${h.toInt()}" } }
        }
        val art = PageArt(context)
        for (tall in listOf(1800f, 1697f)) for (l in SheetLook.entries) {
            for (n in 1..12) { check("${l.label} islamic $n $tall", art, tall) { SheetArt(art).draw(it, PrintData.islamic(1448, n, s), scene, tall, l) }; check("${l.label} english $n $tall", art, tall) { SheetArt(art).draw(it, PrintData.english(YearMonth.of(2027, n), s), scene, tall, l) } }
            // Ramadan beginning on other weekdays, and the longest names a place can have.
            for (y in listOf(1449, 1450, 1452, 1455)) check("${l.label} ramadan $y $tall", art, tall) { SheetArt(art).draw(it, PrintData.islamic(y, 9, s.copy(placeName = "Thiruvananthapuram, Kerala")), scene, tall, l) }
        }
        File(out, "touch.txt").writeText(bad.joinToString("\n")); assertTrue("${bad.size} touch, first: ${bad.take(6)}", bad.isEmpty())
    }
}
