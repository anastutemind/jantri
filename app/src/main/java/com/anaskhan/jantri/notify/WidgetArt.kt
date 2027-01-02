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
import com.anaskhan.jantri.ui.Live
import com.anaskhan.jantri.ui.WidgetFaces
import com.anaskhan.jantri.ui.skinOf
import java.time.LocalDateTime
import kotlin.math.sqrt

/** The widgets there are: the name each goes by, the size in dp it is meant for, and what it says to someone who cannot see it. */
enum class WidgetKind(val title: String, val w: Int, val h: Int) {
    NEXT("Next prayer", 166, 166), HIJRI("Hijri date", 166, 166), PRAYERS("Five prayers", 344, 84), TODAY("Today", 344, 166), MONTH("Hijri month", 344, 344), FULL("The whole day", 344, 500),
    WEEK("Sehri and iftar this week", 344, 220), MOON("Tonight's moon", 166, 166), RAMADAN("Countdown to Ramadan", 166, 166);

    fun words(s: Settings, at: LocalDateTime): String {
        fun of(m: com.anaskhan.jantri.ui.Moment, d: WidgetDay) = "${m.mark.label} ${d.full(m.minute)}"
        return when (this) {
            NEXT -> WidgetDay(s, at).let { d -> "Next prayer: ${d.prayer.first.mark.label} at ${d.full(d.prayer.first.minute)}. ${d.date}." }
            HIJRI -> WidgetDay(s, at).let { d -> "${d.date}. ${d.west}." }
            PRAYERS -> WidgetDay(s, at).let { d -> "${d.date}. ${d.all.filter { it.mark in WidgetDay.five }.joinToString(", ") { of(it, d) }}. Next is ${d.prayer.first.mark.label}." }
            TODAY -> WidgetDay(s, at).let { d -> "${d.date}, ${d.west}. ${d.next.label.removeSuffix(" in")} at ${d.full(d.of(d.mark).minute)}." }
            MONTH -> WidgetDay(s, at).let { d -> "${d.month.name} ${d.month.year}. Today is the ${d.hijriDay}." + (d.feast?.let { (title, date, far) -> " $title, $date, $far." } ?: "") }
            FULL -> WidgetDay(s, at).let { d -> "${d.date}, ${d.west}. ${d.all.joinToString(", ") { of(it, d) }}. Makruh ${d.makruh.joinToString(", ") { com.anaskhan.jantri.ui.Moments.span(it, s) }}." }
            MOON -> WidgetWords.of(s, at).let { t -> "The moon tonight. ${t.date}. ${t.ramadan}." }
            WEEK -> WidgetWords.week(s, at).joinToString(". ") { "${it.day} ${it.date}: sehri ends ${it.sehri}, iftar ${it.iftar}" }
            RAMADAN -> WidgetWords.countdown(s, at).let { r -> "${r.top} ${r.big} ${r.under}. ${r.foot}." }
        }
    }
}

/** The pictures the widgets are made of. A home screen can only show a picture, so each is drawn whole. */
class WidgetArt(private val context: Context, private val s: Settings) {
    val dark = when (s.look) {
        Look.LIGHT -> false
        Look.DARK -> true
        Look.SYSTEM -> context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }

    /** What is on or comes next, for the small mark on a notification. */
    val accent: Int get() = skinOf(s.design, dark).accent.toArgb()

    /** One widget's picture, and the counter or clock that has to be laid over it. */
    internal class Drawn(val picture: Bitmap, val live: List<Live>)

    /**
     * Draws [kind] on a [w] by [h] dp card with rounded corners. It is one of [of] pictures handed over together. With
     * [still], the counter is painted into it, for a picture that is only looked at.
     */
    internal fun draw(kind: WidgetKind, w: Int, h: Int, at: LocalDateTime, of: Int = 1, still: Boolean = false, density: Float = context.resources.displayMetrics.density): Drawn {
        // A launcher takes no more than one and a half screens of pictures, so large widgets are drawn a little under full sharpness.
        val m = context.resources.displayMetrics; val most = 1.2f * m.widthPixels * m.heightPixels / of
        val d = minOf(density, 2000f / maxOf(w, h), sqrt(most / (w * h)))
        val out = Bitmap.createBitmap((w * d).toInt(), (h * d).toInt(), Bitmap.Config.ARGB_8888); val size = Size(out.width.toFloat(), out.height.toFloat())
        val paint = WidgetFaces(context.resources, s, skinOf(s.design, dark), TextMeasurer(createFontFamilyResolver(context), Density(d, 1f), LayoutDirection.Ltr, 0), if (still) at else null)
        CanvasDrawScope().draw(Density(d, 1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(out.asImageBitmap()), size) {
            clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(24 * d))) }) { paint(kind, paint, at) }
        }
        return Drawn(out, paint.live)
    }

    private fun DrawScope.paint(kind: WidgetKind, p: WidgetFaces, at: LocalDateTime) = with(p) {
        when (kind) {
            WidgetKind.NEXT -> next(WidgetDay(s, at)); WidgetKind.HIJRI -> hijri(WidgetDay(s, at)); WidgetKind.PRAYERS -> prayers(WidgetDay(s, at))
            WidgetKind.TODAY -> today(WidgetDay(s, at)); WidgetKind.MONTH -> month(WidgetDay(s, at)); WidgetKind.FULL -> full(WidgetDay(s, at))
            WidgetKind.WEEK -> week(WidgetWords.week(s, at)); WidgetKind.MOON -> moon(at, WidgetWords.of(s, at)); WidgetKind.RAMADAN -> ramadan(WidgetWords.countdown(s, at))
        }
    }
}
