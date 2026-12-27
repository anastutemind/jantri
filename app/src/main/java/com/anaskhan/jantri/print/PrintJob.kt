package com.anaskhan.jantri.print

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.anaskhan.jantri.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

enum class Paper(val label: String, val note: String, val width: Double, val height: Double) {
    A4("A4", "21 × 29.7 cm", 210.0, 297.0), WALL("Wall", "12 × 18 inches", 304.8, 457.2);

    val tall get() = (PageArt.WIDE * height / width).toFloat()
}

/** One page: what is on it, its picture (1 to 12) and how the picture ends. */
class PrintPage(val scene: Int, val join: Join, val draw: (PageArt, Canvas, Scene, Join, Float) -> Unit)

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

    /** A different edge from month to month, the same again for the same [seed]. */
    fun shuffled(seed: Int): List<Join> {
        val r = Random(seed); val out = ArrayList<Join>()
        while (out.size < 12) { val next = Join.entries.shuffled(r); if (out.isNotEmpty() && next[0] == out.last()) continue; out += next }
        return out.take(12)
    }

    /** A page as its inks will look on paper. */
    fun preview(context: Context, page: PrintPage, paper: Paper, art: PageArt, ink: Ink, width: Int): Bitmap {
        val b = Bitmap.createBitmap(width, (width * paper.height / paper.width).roundToInt(), Bitmap.Config.ARGB_8888); val c = Canvas(b)
        val k = width / PageArt.WIDE; c.scale(k, k)
        page.draw(art, c, scene(context, page.scene, true), page.join, paper.tall)
        val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height); ink.showAsPrinted(px); b.setPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return b
    }

    /** Writes the PDF a strip at a time at 300 dots an inch. [step] hears how far it is, from 0 to 1. */
    suspend fun write(context: Context, sink: OutputStream, title: String, paper: Paper, bleedMm: Double, pages: List<PrintPage>, art: PageArt, dpi: Int = DPI, step: (Float) -> Unit) {
        val ink = Ink(context); val sheet = Sheet(paper.width, paper.height, bleedMm)
        val width = ((paper.width + bleedMm * 2) / 25.4 * dpi).roundToInt(); val height = ((paper.height + bleedMm * 2) / 25.4 * dpi).roundToInt()
        val strip = Bitmap.createBitmap(width, STRIP, Bitmap.Config.ARGB_8888); val px = IntArray(width * STRIP); val cmyk = ByteArray(px.size * 4)
        // The page grows a hair to reach into the part that is cut away.
        val k = max(width / PageArt.WIDE, height / paper.tall); val left = (width - PageArt.WIDE * k) / 2; val lift = (height - paper.tall * k) / 2
        val pdf = CmykPdf(sink, sheet, title); pdf.begin(ink.profile)
        pages.forEachIndexed { n, page ->
            val scene = scene(context, page.scene, false); val jpeg = CmykJpeg(width, height, 93)
            for (top in 0 until height step STRIP) {
                currentCoroutineContext().ensureActive()
                val rows = min(STRIP, height - top); val c = Canvas(strip)
                c.translate(left, lift - top); c.scale(k, k)
                page.draw(art, c, scene, page.join, paper.tall)
                strip.getPixels(px, 0, width, 0, 0, width, rows)
                val from = ((art.datesFrom * k + lift).toInt() + 1 - top).coerceAtLeast(0)
                ink.toInk(px, width * rows, min(rows, from) * width, cmyk)
                jpeg.band(cmyk, rows)
                step((n + (top + rows) / height.toFloat()) / pages.size)
            }
            pdf.page(jpeg.finish(), width, height); scene.image.recycle()
        }
        pdf.end(); strip.recycle()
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

    private const val STRIP = 512
}
