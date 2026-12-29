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
import com.anaskhan.jantri.R
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class Paper(val label: String, val note: String, val width: Double, val height: Double) {
    A4("A4", "21 × 29.7 cm", 210.0, 297.0), WALL("Wall", "12 × 18 inches", 304.8, 457.2);

    val tall get() = (PageArt.WIDE * height / width).toFloat()

    /** The sheet with [edge] millimetres more on every side, as people say it: "21.6 × 30.3 cm". */
    fun size(edge: Double) = listOf(width, height).joinToString(" × ") { java.math.BigDecimal((it + edge * 2) / 10).setScale(1, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() } + " cm"
}

/** One page: its picture, 1 to 12, and what is on it. */
class PrintPage(val scene: Int, val draw: (PageArt, Canvas, Scene, Float) -> Unit)

object PrintJob {
    const val DPI = 300
    private val scenes = intArrayOf(
        R.drawable.print_01, R.drawable.print_02, R.drawable.print_03, R.drawable.print_04, R.drawable.print_05, R.drawable.print_06,
        R.drawable.print_07, R.drawable.print_08, R.drawable.print_09, R.drawable.print_10, R.drawable.print_11, R.drawable.print_12,
    )

    private val focus = floatArrayOf(0.04f, 0.5f, 0.85f, 0.75f, 0.6f, 0.45f, 0.45f, 0.45f, 0.15f, 0.45f, 0.2f, 1f)

    private val eye = floatArrayOf(0.27f, 0.25f, 0.76f, 0.4f, 0.68f, 0.3f, 0.42f, 0.42f, 0.24f, 0.55f, 0.32f, 0.84f)

    /** [small] reads a quarter of the picture, enough for the screen. */
    fun scene(context: Context, n: Int, small: Boolean): Scene {
        val b = BitmapFactory.decodeResource(context.resources, scenes[(n - 1).mod(12)], BitmapFactory.Options().apply { inScaled = false; if (small) inSampleSize = 2 })
        return Scene(b, PageArt.strongest(b), focus[(n - 1).mod(12)], eye[(n - 1).mod(12)])
    }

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
        page.draw(art, c, scene(context, page.scene, true), paper.tall); c.restore()
        val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height); ink.showAsPrinted(px); b.setPixels(px, 0, b.width, 0, 0, b.width, b.height)
        if (edge > 0) markEdge(c, b, (edge / (paper.width + edge * 2) * width).toFloat())
        return b
    }

    /**
     * Writes the PDF. Each page is two pictures: the photograph, which needs fewer dots to print as sharply, and the lists
     * at [dpi]. Several pages are made side by side, each a strip at a time. [step] hears how far it is, from 0 to 1.
     */
    suspend fun write(context: Context, sink: OutputStream, title: String, paper: Paper, bleedMm: Double, pages: List<PrintPage>, art: PageArt, dpi: Int = DPI, step: (Float) -> Unit) = coroutineScope {
        val ink = Ink(context); val pdf = CmykPdf(sink, Sheet(paper.width, paper.height, bleedMm), title); pdf.begin(ink.profile)
        val lock = Any(); val each = DoubleArray(pages.size)
        fun moved(n: Int, part: Double) = synchronized(lock) { each[n] = part; step((each.sum() / pages.size).toFloat().coerceAtMost(1f)) }
        val waiting = ArrayDeque<Deferred<List<Laid>>>(); val team = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 4)
        pages.forEachIndexed { n, page ->
            if (waiting.size >= team) pdf.page(waiting.removeFirst().await())
            waiting += async(Dispatchers.Default) {
                val own = art.another(); val scene = scene(context, page.scene, false)
                // Drawn once without paper, only to hear where the lists begin.
                page.draw(own, Canvas(), scene, paper.tall)
                val from = own.typeFrom
                val high = part(ink, page, own, scene, paper, bleedMm, (dpi * PHOTO).roundToInt(), from, true) { moved(n, it * 0.4) }
                val low = part(ink, page, own, scene, paper, bleedMm, dpi, from, false) { moved(n, 0.4 + it * 0.6) }
                scene.image.recycle(); moved(n, 1.0); listOf(high, low)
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
        val cut = (from * k + lift).toInt().coerceIn(1, height - 1); val top = if (photo) 0 else cut; val end = if (photo) min(height, cut + height / 250 + 1) else height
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
