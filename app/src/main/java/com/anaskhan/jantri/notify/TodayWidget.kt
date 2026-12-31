package com.anaskhan.jantri.notify

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.anaskhan.jantri.MainActivity
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.Store
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.Executors

/** Shared by all of Jantri's widgets: each only says what it looks like at its size. */
abstract class PictureWidget : AppWidgetProvider() {
    protected abstract fun views(context: Context, s: Settings, w: Int, h: Int): RemoteViews

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = later(context) { show(it, manager, ids) }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = later(context) { show(it, manager, intArrayOf(id)) }

    /** A sky takes longer to draw than a receiver may hold up the phone for. */
    private fun later(context: Context, work: (Context) -> Unit) {
        val wait = goAsync()
        worker.execute { try { work(context.applicationContext) } finally { wait?.finish() } }
    }

    private fun show(context: Context, manager: AppWidgetManager, ids: IntArray, s: Settings = Store(context).load()) {
        for (id in ids) runCatching {
            val o = manager.getAppWidgetOptions(id)
            // Upright, a widget is as narrow and as tall as it gets.
            val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 320
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 150
            manager.updateAppWidget(id, views(context, s, w, h))
        }
    }

    /** The live countdown can only have the lettering its layout was made with, so each lettering has a layout. */
    private fun layout(s: Settings) = when (s.design) { Design.ZAMEEN -> R.layout.today_widget; Design.TASBIH -> R.layout.today_widget_beads; Design.SAAYA -> R.layout.today_widget_dial; Design.ZEENA, Design.SAAHUL -> R.layout.today_widget_stairs }

    protected fun picture(context: Context, s: Settings, art: Bitmap, words: String) = RemoteViews(context.packageName, layout(s)).apply {
        setImageViewBitmap(R.id.widget_art, art)
        setContentDescription(R.id.widget_art, words)
        setViewVisibility(R.id.widget_count, View.GONE)
        setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, 1, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
    }

    companion object {
        private val worker = Executors.newSingleThreadExecutor()
        private val all get() = listOf(TodayWidget(), PrayersWidget(), MoonWidget(), NextWidget(), WeekWidget(), RamadanWidget())

        fun refresh(context: Context, s: Settings) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            for (kind in all) manager.getAppWidgetIds(ComponentName(context, kind.javaClass)).takeIf { it.isNotEmpty() }?.let { kind.show(context, manager, it, s) }
        }
    }
}

/** The sky now, and the time to the next of sehri and iftar. */
class TodayWidget : PictureWidget() {
    override fun views(context: Context, s: Settings, w: Int, h: Int): RemoteViews {
        val at = LocalDateTime.now(s.zone); val t = WidgetWords.of(s, at)
        return picture(context, s, WidgetArt(context, s).today(w, h, at, t), "${t.date}, ${t.place}. ${t.first} ${t.firstTime}. ${t.second} ${t.secondTime}.").apply {
            if (h >= WidgetArt.TALL) {
                setViewVisibility(R.id.widget_count, View.VISIBLE)
                setChronometer(R.id.widget_count, SystemClock.elapsedRealtime() + ChronoUnit.MILLIS.between(ZonedDateTime.now(s.zone), t.firstAt), "in %s", true)
                setChronometerCountDown(R.id.widget_count, true); setTextColor(R.id.widget_count, WidgetArt(context, s).accent)
                setViewPadding(R.id.widget_count, ((18 + WidgetArt(context, s).wide(t.first, 14f) + 5) * context.resources.displayMetrics.density).toInt(), 0, 0, 0)
            }
        }
    }
}

class PrayersWidget : PictureWidget() {
    override fun views(context: Context, s: Settings, w: Int, h: Int): RemoteViews {
        val at = LocalDateTime.now(s.zone); val t = WidgetWords.of(s, at)
        return picture(context, s, WidgetArt(context, s).prayers(w, h, at, t), "${t.date}. " + t.prayers.joinToString(", ") { "${it.first} ${it.second}" } + ". Next is ${t.prayers[t.next].first}.")
    }
}

class MoonWidget : PictureWidget() {
    override fun views(context: Context, s: Settings, w: Int, h: Int): RemoteViews {
        val at = LocalDateTime.now(s.zone); val t = WidgetWords.of(s, at)
        return picture(context, s, WidgetArt(context, s).moon(w, h, at, t), "The moon tonight. ${t.date}. ${t.ramadan}.")
    }
}

class NextWidget : PictureWidget() {
    override fun views(context: Context, s: Settings, w: Int, h: Int): RemoteViews {
        val at = LocalDateTime.now(s.zone); val t = WidgetWords.of(s, at); val (name, time) = t.prayers[t.next]
        return picture(context, s, WidgetArt(context, s).next(w, h, at, t), "Next prayer: $name at $time. ${t.date}.")
    }
}

class WeekWidget : PictureWidget() {
    override fun views(context: Context, s: Settings, w: Int, h: Int): RemoteViews {
        val days = WidgetWords.week(s, LocalDateTime.now(s.zone))
        return picture(context, s, WidgetArt(context, s).week(w, h, days), days.joinToString(". ") { "${it.day} ${it.date}: sehri ends ${it.sehri}, iftar ${it.iftar}" })
    }
}

class RamadanWidget : PictureWidget() {
    override fun views(context: Context, s: Settings, w: Int, h: Int): RemoteViews {
        val r = WidgetWords.countdown(s, LocalDateTime.now(s.zone))
        return picture(context, s, WidgetArt(context, s).ramadan(w, h, r), "${r.top} ${r.big} ${r.under}. ${r.foot}.")
    }
}
