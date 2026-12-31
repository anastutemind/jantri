package com.anaskhan.jantri.notify

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.anaskhan.jantri.core.Look
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.ui.WidgetPaint
import com.anaskhan.jantri.ui.skinOf
import java.time.LocalDateTime

/** The pictures the widgets are made of. A home screen can only show a picture, so each is drawn whole. */
class WidgetArt(private val context: Context, private val s: Settings) {
    val dark = when (s.look) {
        Look.LIGHT -> false
        Look.DARK -> true
        Look.SYSTEM -> context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }
    private val skin = skinOf(s.design, dark)
    /** The colour of the countdown, which is a live view and not part of the picture. */
    val accent: Int get() = skin.accent.toArgb()

    private fun paint(d: Float) = WidgetPaint(context.resources, s, skin, TextMeasurer(createFontFamilyResolver(context), Density(d, 1f), LayoutDirection.Ltr, 0))

    /** Draws on a [w] by [h] dp card with rounded corners. */
    private fun card(w: Int, h: Int, draw: DrawScope.(WidgetPaint) -> Unit): Bitmap {
        // Large widgets on dense screens are drawn a little under full sharpness, to stay inside what a launcher accepts.
        val d = minOf(context.resources.displayMetrics.density, 1100f / w, 1100f / h); val paint = paint(d)
        val out = Bitmap.createBitmap((w * d).toInt(), (h * d).toInt(), Bitmap.Config.ARGB_8888); val size = Size(out.width.toFloat(), out.height.toFloat())
        CanvasDrawScope().draw(Density(d, 1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(out.asImageBitmap()), size) {
            clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(24 * d))) }) { draw(paint) }
        }
        return out
    }

    /** How wide a word comes out, for what is placed after it. */
    fun wide(text: String, size: Float) = paint(2f).wide(text, size)

    fun today(w: Int, h: Int, at: LocalDateTime, t: WidgetWords): Bitmap = card(w, h) { with(it) { today(at, t) } }
    fun prayers(w: Int, h: Int, at: LocalDateTime, t: WidgetWords): Bitmap = card(w, h) { with(it) { prayers(at, t) } }
    fun next(w: Int, h: Int, at: LocalDateTime, t: WidgetWords): Bitmap = card(w, h) { with(it) { next(at, t) } }
    fun week(w: Int, h: Int, days: List<WidgetWords.Companion.Fast>): Bitmap = card(w, h) { with(it) { week(days) } }
    fun ramadan(w: Int, h: Int, r: WidgetWords.Companion.Count): Bitmap = card(w, h) { with(it) { ramadan(r) } }
    fun moon(w: Int, h: Int, at: LocalDateTime, t: WidgetWords): Bitmap = card(w, h) { with(it) { moon(at, t) } }

    companion object { const val TALL = WidgetPaint.TALL }
}
