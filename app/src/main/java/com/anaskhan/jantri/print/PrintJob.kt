package com.anaskhan.jantri.print

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.lang.ref.SoftReference
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class Paper(val label: String, val note: String, val width: Double, val height: Double) {
    A4("A4", "21 × 29.7 cm", 210.0, 297.0), WALL("Wall", "12 × 18 inches", 304.8, 457.2);

    val tall get() = (PageArt.WIDE * height / width).toFloat()

    /** The sheet with [edge] millimetres more on every side, as people say it: "21.6 × 30.3 cm". */
    fun size(edge: Double) = listOf(width, height).joinToString(" × ") { java.math.BigDecimal((it + edge * 2) / 10).setScale(1, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() } + " cm"
}

/** One page: a month in one of the looks. The month is worked out once, then drawn as many times as the paper needs. */
class PrintPage(val look: SheetLook, month: () -> TimeSheet) {
    val sheet by lazy(month)
    fun draw(art: PageArt, c: Canvas, scene: Scene, tall: Float) = SheetArt(art).draw(c, sheet, scene, tall, look)
}

object PrintJob {
    const val DPI = 300
    /** Pictures already read, shared by the pages of a year and let go when the phone needs the room. */
    private val kept = HashMap<Int, SoftReference<Bitmap>>()
    private fun image(context: Context, id: Int, small: Boolean): Bitmap = synchronized(kept) {
        val key = if (small) -id else id
        kept[key]?.get() ?: BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inScaled = false; if (small) inSampleSize = 2 }).also { kept[key] = SoftReference(it) }
    }

    /** What [page] is put together from. [small] reads a quarter of each picture, enough for the screen. */
    fun scene(context: Context, page: PrintPage, paper: Paper, small: Boolean): Scene = Scene(
        SheetArt.images(page.look, page.sheet).associateWith { image(context, it, small) },
        if (page.look == SheetLook.ZAMEEN) PrintEarth.draw(context, page.sheet, paper.tall, if (small) 0.8f else 2f) else null,
    )

    private fun markEdge(c: Canvas, b: Bitmap, d: Float) {
        val w = b.width.toFloat(); val h = b.height.toFloat(); val line = w / 300
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x4DD6243C }
        c.drawRect(0f, 0f, w, d, p); c.drawRect(0f, h - d, w, h, p); c.drawRect(0f, d, d, h - d, p); c.drawRect(w - d, d, w, h - d, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = line; p.color = 0xFFFFFFFF.toInt(); c.drawRect(d, d, w - d, h - d, p)
        p.pathEffect = DashPathEffect(floatArrayOf(line * 5, line * 4), 0f); p.color = 0xFFB8202F.toInt(); c.drawRect(d, d, w - d, h - d, p)
    }

    /** A page as its inks will look on paper. With an [edge], the part that is cut away lies under a red veil outside a dashed line. */
    fun preview(context: Context, page: PrintPage, paper: Paper, art: PageArt, ink: Ink, width: Int, edge: Double = 0.0): Bitmap {
        val b = Bitmap.createBitmap(width, (width * (paper.height + edge * 2) / (paper.width + edge * 2)).roundToInt(), Bitmap.Config.ARGB_8888); val c = Canvas(b)
        // Grown just as the file is.
        val k = max(width / PageArt.WIDE, b.height / paper.tall)
        c.save(); c.translate((width - PageArt.WIDE * k) / 2, (b.height - paper.tall * k) / 2); c.scale(k, k)
        page.draw(art, c, scene(context, page, paper, true), paper.tall); c.restore()
        val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height); ink.showAsPrinted(px); b.setPixels(px, 0, b.width, 0, 0, b.width, b.height)
        if (edge > 0) markEdge(c, b, (edge / (paper.width + edge * 2) * width).toFloat())
        return b
    }

    /**
     * Writes the PDF. A page is one picture at [dpi], or two where a photograph fills its upper part, which needs fewer
     * dots to print as sharply. Several pages are made side by side, each a strip at a time. [step] hears how far it is, from 0 to 1.
     */
    suspend fun write(context: Context, sink: OutputStream, title: String, paper: Paper, bleedMm: Double, pages: List<PrintPage>, art: PageArt, dpi: Int = DPI, step: (Float) -> Unit) = coroutineScope {
        val ink = Ink(context); val pdf = CmykPdf(sink, Sheet(paper.width, paper.height, bleedMm), title); pdf.begin(ink.profile)
        val lock = Any(); val each = DoubleArray(pages.size)
        fun moved(n: Int, part: Double) = synchronized(lock) { each[n] = part; step((each.sum() / pages.size).toFloat().coerceAtMost(1f)) }
        val waiting = ArrayDeque<Deferred<List<Laid>>>(); val team = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 4)
        pages.forEachIndexed { n, page ->
            if (waiting.size >= team) pdf.page(waiting.removeFirst().await())
            waiting += async(Dispatchers.Default) {
                val own = art.another(); val scene = scene(context, page, paper, false)
                // Drawn once without paper, only to hear whether a photograph fills its upper part.
                page.draw(own, Canvas(), scene, paper.tall)
                val from = own.typeFrom; val share = if (from > 0) 0.4 else 0.0
                val high = if (from > 0) part(ink, page, own, scene, paper, bleedMm, (dpi * PHOTO).roundToInt(), from, true) { moved(n, it * share) } else null
                val low = part(ink, page, own, scene, paper, bleedMm, dpi, from, false) { moved(n, share + it * (1 - share)) }
                moved(n, 1.0); listOfNotNull(high, low)
            }
        }
        while (waiting.isNotEmpty()) pdf.page(waiting.removeFirst().await())
        pdf.end()
    }

    /** The page above [from] as a photograph, or below it as type. The photograph runs a little under, so no hairline shows. */
    private suspend fun part(ink: Ink, page: PrintPage, art: PageArt, scene: Scene, paper: Paper, bleedMm: Double, dpi: Int, from: Float, photo: Boolean, step: (Double) -> Unit): Laid {
        val width = ((paper.width + bleedMm * 2) / 25.4 * dpi).roundToInt(); val height = ((paper.height + bleedMm * 2) / 25.4 * dpi).roundToInt()
        // The page grows a hair to reach into the part that is cut away.
        val k = max(width / PageArt.WIDE, height / paper.tall); val left = (width - PageArt.WIDE * k) / 2; val lift = (height - paper.tall * k) / 2
        val cut = if (from > 0) (from * k + lift).toInt().coerceIn(1, height - 1) else 0; val top = if (photo) 0 else cut; val end = if (photo) min(height, cut + height / 250 + 1) else height
        val strip = Bitmap.createBitmap(width, STRIP, Bitmap.Config.ARGB_8888); val px = IntArray(width * STRIP); val cmyk = ByteArray(px.size * 4); val jpeg = CmykJpeg(width, end - top, if (photo) 86 else 80, photo)
        for (y in top until end step STRIP) {
            currentCoroutineContext().ensureActive()
            val rows = min(STRIP, end - y); val c = Canvas(strip)
            c.translate(left, lift - y); c.scale(k, k); page.draw(art, c, scene, paper.tall)
            strip.getPixels(px, 0, width, 0, 0, width, rows)
            // Black type lies partly on the photograph, so greys keep the full mix of inks all the way down.
            ink.toInk(px, width * rows, width * rows, cmyk); jpeg.band(cmyk, rows)
            step((y + rows - top) / (end - top).toDouble())
        }
        strip.recycle()
        return Laid(jpeg.finish(), photo, width, end - top, top / height.toDouble(), (end - top) / height.toDouble())
    }

    /** Saves into Downloads. Nothing half-written is left if it fails or is stopped. */
    suspend fun save(context: Context, name: String, paper: Paper, bleedMm: Double, pages: List<PrintPage>, art: PageArt, step: (Float) -> Unit): Uri = withContext(Dispatchers.Default) {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= 29) {
            val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name); put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS); put(MediaStore.MediaColumns.IS_PENDING, 1)
            }))
            try {
                checkNotNull(resolver.openOutputStream(uri)).buffered(1 shl 16).use { write(context, it, name.removeSuffix(".pdf"), paper, bleedMm, pages, art, step = step) }
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null); uri
            } catch (e: Throwable) { runCatching { resolver.delete(uri, null, null) }; throw e }
        } else {
            val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir, name)
            try { file.outputStream().buffered(1 shl 16).use { write(context, it, name.removeSuffix(".pdf"), paper, bleedMm, pages, art, step = step) }; Uri.fromFile(file) }
            catch (e: Throwable) { file.delete(); throw e }
        }
    }

    private const val STRIP = 256
    private const val PHOTO = 0.8
}
