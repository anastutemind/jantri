package com.anaskhan.jantri

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.print.Ink
import com.anaskhan.jantri.print.Join
import com.anaskhan.jantri.print.PageArt
import com.anaskhan.jantri.print.Paper
import com.anaskhan.jantri.print.PrintData
import com.anaskhan.jantri.print.PrintJob
import com.anaskhan.jantri.print.PrintPage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
    private fun page(m: Int, join: Join) = PrintPage(m, join) { art, c, scene, j, tall -> art.month(c, PrintData.month(YearMonth.of(2027, m), s), scene, j, tall) }

    @Test fun drawsEveryMonth() {
        val ink = Ink(context); val art = PageArt(context, urdu = true, times = true)
        PrintJob.shuffled(3).forEachIndexed { i, j ->
            PrintJob.preview(context, page(i + 1, j), if (i % 3 == 2) Paper.A4 else Paper.WALL, art, ink, 900).compress(Bitmap.CompressFormat.PNG, 100, File(out, "m%02d.png".format(i + 1)).outputStream())
        }
    }

    @Test fun everyDayOfAYearHasTheAppsOwnIslamicDate() {
        for (m in 1..12) for (d in PrintData.month(YearMonth.of(2027, m), s).days.filter { it.inside }) {
            assertEquals(HijriCalendar.label(d.date, s).substringBefore(" ").toInt(), d.hijri)
            assertEquals(d.hijri == 1, d.starts > 0)
            assertEquals(HijriCalendar.label(d.date.plusDays(1), s).startsWith("1 "), d.ends)
        }
    }

    @Test fun ramadanTimetableIsTheWholeMonth() {
        val r = PrintData.ramadan(LocalDate.of(2027, 1, 5), s)
        assertTrue(r.rows.size in 29..30)
        assertTrue(HijriCalendar.label(r.rows.first().date, s).startsWith("1 Ramadan")); assertTrue(HijriCalendar.label(r.rows.last().date.plusDays(1), s).startsWith("1 Shawwal"))
    }

    @Test fun shufflingUsesEveryStyleAndNeverTwiceRunning() {
        for (seed in 0..20) { val l = PrintJob.shuffled(seed); assertEquals(Join.entries.toSet(), l.toSet()); assertTrue(l.zipWithNext().none { (a, b) -> a == b }); assertEquals(l, PrintJob.shuffled(seed)) }
    }

    @Test fun pdfIsWellFormed() = runBlocking {
        val sink = ByteArrayOutputStream(); var last = 0f
        PrintJob.write(context, sink, "Jantri 2027", Paper.A4, 3.0, listOf(page(1, Join.MIST), page(9, Join.TORN)), PageArt(context, true, true), dpi = 100) { assertTrue(it >= last); last = it }
        assertEquals(1f, last); File(out, "two.pdf").writeBytes(sink.toByteArray())
    }

    @Test fun aPhoneIsNamedAfterTheNearestTown() {
        val list = com.anaskhan.jantri.core.Cities.all(context)
        assertTrue(com.anaskhan.jantri.core.Cities.nameNear(list, 23.26, 77.41).startsWith("Bhopal"))
        assertEquals("0.00, -140.00", com.anaskhan.jantri.core.Cities.nameNear(list, 0.0, -140.0))
    }

    @Test fun drawsTheRamadanSheets() {
        val ink = Ink(context); val art = PageArt(context, urdu = true, times = true); val r = PrintData.ramadan(LocalDate.of(2027, 1, 5), s)
        for (l in com.anaskhan.jantri.print.FastLayout.entries) for (p in Paper.entries) {
            val page = PrintPage(if (l.ordinal == 0) 1 else 2, Join.MIST) { a, c, scene, _, tall -> com.anaskhan.jantri.print.RamadanArt(a).draw(c, r, scene, tall, l) }
            PrintJob.preview(context, page, p, art, ink, 1200).compress(Bitmap.CompressFormat.PNG, 100, File(out, "r-${l.name}-${p.name}.png").outputStream())
        }
    }

    @Test fun citiesAreFoundByOtherNamesAndAbroad() {
        fun first(q: String) = com.anaskhan.jantri.core.Cities.search(context, q).firstOrNull()
        for (q in listOf("panaji", "panjim", "bombay", "bengaluru")) assertTrue(q, first(q) != null)
        assertEquals("Asia/Dubai", first("dubai")!!.zone); assertEquals("Europe/London", first("london")!!.zone); assertEquals("Asia/Riyadh", first("makkah")!!.zone); assertEquals("Doha", first("doha")!!.name)
        for (c in com.anaskhan.jantri.core.Cities.all(context)) java.time.ZoneId.of(c.zone)
    }
}
