package com.anaskhan.jantri.print

import java.io.OutputStream
import java.util.Locale

/** A sheet in millimetres; [bleed] is the extra on every side that the printer cuts away. */
data class Sheet(val width: Double, val height: Double, val bleed: Double)

/** A picture on a page: [top] and [tall] are parts of the page's height, from its upper edge. */
class Laid(val jpeg: ByteArray, val photo: Boolean, val width: Int, val height: Int, val top: Double, val tall: Double)

/** A PDF of full-page CMYK pictures at their true printed size, marked with the press their colours were made for. */
class CmykPdf(private val sink: OutputStream, private val sheet: Sheet, private val title: String) {
    private var at = 0L
    private val places = ArrayList<Long>()
    private val fixed = LongArray(5)
    private val pages = ArrayList<Int>()
    private var profile = 0

    private fun write(b: ByteArray) { sink.write(b); at += b.size }
    private fun write(s: String) = write(s.toByteArray(Charsets.ISO_8859_1))
    private fun n(v: Double) = String.format(Locale.ENGLISH, "%.3f", v)

    /** Objects 1 to 4 are the catalogue, page list, press and description, written last. */
    private fun make(body: String, stream: ByteArray? = null, fixedId: Int = 0): Int {
        val id = if (fixedId > 0) { fixed[fixedId] = at; fixedId } else { places += at; places.size + 4 }
        write("$id 0 obj\n$body\n")
        if (stream != null) { write("stream\n"); write(stream); write("\nendstream\n") }
        write("endobj\n")
        return id
    }

    fun begin(icc: ByteArray) {
        write("%PDF-1.6\n%\u00e2\u00e3\u00cf\u00d3\n")
        profile = make("<< /N 4 /Alternate /DeviceCMYK /Length ${icc.size} >>", icc)
    }

    fun page(laid: List<Laid>) {
        val k = 72 / 25.4; val b = sheet.bleed * k; val w = (sheet.width + sheet.bleed * 2) * k; val h = (sheet.height + sheet.bleed * 2) * k
        val images = laid.map { l -> make("<< /Type /XObject /Subtype /Image /Width ${l.width} /Height ${l.height} /ColorSpace [/ICCBased $profile 0 R] /BitsPerComponent 8 /Filter /DCTDecode /DecodeParms << /ColorTransform ${if (l.photo) 1 else 0} >> /Length ${l.jpeg.size} >>", l.jpeg) }
        val draw = laid.mapIndexed { i, l -> "q ${n(w)} 0 0 ${n(h * l.tall)} 0 ${n(h * (1 - l.top - l.tall))} cm /P$i Do Q" }.joinToString("\n").toByteArray()
        val content = make("<< /Length ${draw.size} >>", draw)
        val all = "[0 0 ${n(w)} ${n(h)}]"; val trim = "[${n(b)} ${n(b)} ${n(w - b)} ${n(h - b)}]"
        pages += make("<< /Type /Page /Parent 2 0 R /MediaBox $all /BleedBox $all /TrimBox $trim /Resources << /XObject << ${images.withIndex().joinToString(" ") { (i, o) -> "/P$i $o 0 R" }} >> >> /Contents $content 0 R >>")
    }

    fun end() {
        make("<< /Type /Catalog /Pages 2 0 R /OutputIntents [3 0 R] >>", fixedId = 1)
        make("<< /Type /Pages /Count ${pages.size} /Kids [${pages.joinToString(" ") { "$it 0 R" }}] >>", fixedId = 2)
        make("<< /Type /OutputIntent /S /GTS_PDFX /OutputConditionIdentifier (FOGRA39) /RegistryName (http://www.color.org) /Info (Offset printing on coated paper, ISO 12647-2) >>", fixedId = 3)
        make("<< /Title (${title.filter { it in ' '..'~' && it !in "()\\" }}) /Producer (Jantri) /Trapped /False >>", fixedId = 4)
        val all = fixed.drop(1) + places; val start = at
        write("xref\n0 ${all.size + 1}\n0000000000 65535 f \n" + all.joinToString("") { String.format(Locale.ENGLISH, "%010d 00000 n \n", it) })
        write("trailer\n<< /Size ${all.size + 1} /Root 1 0 R /Info 4 0 R >>\nstartxref\n$start\n%%EOF\n")
    }
}
