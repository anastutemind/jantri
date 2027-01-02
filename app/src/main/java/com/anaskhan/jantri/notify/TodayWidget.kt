package com.anaskhan.jantri.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.anaskhan.jantri.MainActivity
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.Look
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.Store
import com.anaskhan.jantri.ui.EarthArt
import com.anaskhan.jantri.ui.Live
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/** Shared by all of Jantri's widgets: each only says which it is. */
abstract class PictureWidget(val kind: WidgetKind) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = later(context) { show(it, manager, ids) }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = later(context) { show(it, manager, intArrayOf(id)) }

    override fun onDeleted(context: Context, ids: IntArray) = WidgetLooks(context, javaClass).forget(ids)
    override fun onRestored(context: Context, old: IntArray, new: IntArray) = WidgetLooks(context, javaClass).move(old, new)

    /** A sky takes longer to draw than a receiver may hold up the phone for. */
    private fun later(context: Context, work: (Context) -> Unit) {
        val wait = goAsync()
        worker.execute { try { work(context.applicationContext) } finally { wait?.finish() } }
    }

    private fun show(context: Context, manager: AppWidgetManager, ids: IntArray, s: Settings = Store(context).load()) = synchronized(worker) {
        val looks = WidgetLooks(context, javaClass); val at = LocalDateTime.now(s.zone)
        for (id in ids) runCatching {
            looks.met(id); val (w, h) = room(manager.getAppWidgetOptions(id)); manager.updateAppWidget(id, views(context, looks.of(id)?.on(s) ?: s, w, h, at))
        }
        WidgetTurn.set(context, s, at)
    }

    /** Upright, a widget is as narrow and as tall as it gets. */
    internal fun room(o: Bundle): Pair<Int, Int> =
        (o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: kind.w) to (o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: kind.h)

    /** A home screen can't change the lettering of a view, only a layout can, so each design has a layout. It can only name the phone's own letters: an app's are left out there. */
    private fun layout(s: Settings) = when (s.design) { Design.ZAMEEN -> R.layout.today_widget; Design.TASBIH -> R.layout.today_widget_beads; Design.SAAYA -> R.layout.today_widget_dial; Design.ZEENA -> R.layout.today_widget_stairs; Design.SAAHUL -> R.layout.today_widget_weights }

    internal fun views(context: Context, s: Settings, w: Int, h: Int, at: LocalDateTime) = RemoteViews(context.packageName, layout(s)).apply {
        // The home screen is given both and turns with the phone by itself; before Android 12 it can only be given one.
        val both = s.look == Look.SYSTEM && Build.VERSION.SDK_INT >= 31
        val (day, night) = if (both) WidgetArt(context, s.copy(look = Look.LIGHT)).draw(kind, w, h, at, of = 2) to WidgetArt(context, s.copy(look = Look.DARK)).draw(kind, w, h, at, of = 2) else WidgetArt(context, s).draw(kind, w, h, at).let { it to it }
        if (both && Build.VERSION.SDK_INT >= 31) setIcon(R.id.widget_art, "setImageIcon", Icon.createWithBitmap(day.picture), Icon.createWithBitmap(night.picture)) else setImageViewBitmap(R.id.widget_art, day.picture)
        setContentDescription(R.id.widget_art, kind.words(s, at))
        val dp = context.resources.displayMetrics.density; val to = lazy { WidgetDay(s, at).let { if (kind == WidgetKind.NEXT) it.prayer.second else it.next.at } }
        for ((what, id, ids) in listOf(Triple(Live.Kind.COUNT, R.id.widget_count, R.id.widget_count_at to R.id.widget_count_line), Triple(Live.Kind.SMALL, R.id.widget_small, R.id.widget_small_at to R.id.widget_small_line), Triple(Live.Kind.CLOCK, R.id.widget_clock, R.id.widget_clock_at to R.id.widget_clock_line))) {
            val i = day.live.indexOfFirst { it.kind == what }; val (row, line) = ids
            setViewVisibility(row, View.GONE); val v = day.live.getOrNull(i) ?: continue
            // A home screen is seldom exactly as large as it says, and the picture is stretched to what it is. So the line stands in the middle of
            // a box that reaches from the top to twice as far down, as a share of the real height. Going away and coming back has it laid out again.
            setFloat(row, "setWeightSum", h / (2 * v.mid)); setViewVisibility(row, View.VISIBLE)
            val (left, right) = when (v.at) { Live.At.LEFT -> v.x to 0f; Live.At.RIGHT -> 0f to w - v.x; Live.At.MIDDLE -> maxOf(0f, 2 * v.x - w) to maxOf(0f, w - 2 * v.x) }
            setViewPadding(line, (left * dp).roundToInt(), 0, (right * dp).roundToInt(), 0)
            // Older phones let a home screen say where a row keeps its views, but not where a view keeps its words.
            setInt(line, "setGravity", Gravity.CENTER_VERTICAL or when (v.at) { Live.At.LEFT -> Gravity.LEFT; Live.At.RIGHT -> Gravity.RIGHT; Live.At.MIDDLE -> Gravity.CENTER_HORIZONTAL }); setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_PX, v.size * dp)
            if (both && Build.VERSION.SDK_INT >= 31) setColorInt(id, "setTextColor", v.ink.toArgb(), night.live[i].ink.toArgb()) else setTextColor(id, v.ink.toArgb())
            if (what == Live.Kind.CLOCK) { val format = if (s.use24Hour) "'Now' HH:mm" else "'Now' h:mm"; setCharSequence(id, "setFormat12Hour", format); setCharSequence(id, "setFormat24Hour", format); setString(id, "setTimeZone", s.zone.id) }
            else { setChronometerCountDown(id, true); setChronometer(id, SystemClock.elapsedRealtime() + ChronoUnit.MILLIS.between(ZonedDateTime.now(s.zone), to.value), if (what == Live.Kind.SMALL) "in %s" else null, true) }
        }
        setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, 1, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
    }

    companion object {
        private val worker = Executors.newSingleThreadExecutor()
        /** Every kind there is, in the order they are offered. */
        val all by lazy { listOf(FullWidget(), TodayWidget(), NextWidget(), PrayersWidget(), HijriDateWidget(), HijriMonthWidget(), MoonWidget(), WeekWidget(), RamadanWidget()) }

        fun ids(context: Context, kind: PictureWidget): IntArray = AppWidgetManager.getInstance(context)?.getAppWidgetIds(ComponentName(context, kind.javaClass)) ?: IntArray(0)

        /** Which of them the widget numbered [id] is, or null if it is not one of this app's. */
        fun of(context: Context, id: Int): PictureWidget? = AppWidgetManager.getInstance(context)?.getAppWidgetInfo(id)?.provider?.let { p -> all.find { p.packageName == context.packageName && p.className == it.javaClass.name } }

        /** Draws one widget, in the look just chosen for it. */
        fun redraw(context: Context, kind: PictureWidget, id: Int) { val app = context.applicationContext; worker.execute { AppWidgetManager.getInstance(app)?.let { kind.show(app, it, intArrayOf(id)) } } }

        fun refresh(context: Context, s: Settings) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            for (kind in all) ids(context, kind).takeIf { it.isNotEmpty() }?.let { kind.show(context, manager, it, s) }
            // The maps of the Earth are large, and nobody needs them until the next time.
            EarthArt.Maps.drop()
        }

        /** [refresh] away from the screen's own thread, and [done] when it is finished. */
        fun later(context: Context, done: () -> Unit = {}) { val app = context.applicationContext; worker.execute { try { refresh(app, Store(app).load()) } finally { done() } } }
    }
}

/** The day, the counter to the next time, the fast and the makruh time. */
class TodayWidget : PictureWidget(WidgetKind.TODAY)
class PrayersWidget : PictureWidget(WidgetKind.PRAYERS)
class MoonWidget : PictureWidget(WidgetKind.MOON)
class NextWidget : PictureWidget(WidgetKind.NEXT)
class WeekWidget : PictureWidget(WidgetKind.WEEK)
class RamadanWidget : PictureWidget(WidgetKind.RAMADAN)
class HijriDateWidget : PictureWidget(WidgetKind.HIJRI)
class HijriMonthWidget : PictureWidget(WidgetKind.MONTH)
class FullWidget : PictureWidget(WidgetKind.FULL)

/**
 * Draws the widgets again when something on them changes: a time comes, a makruh stretch begins or ends, the Islamic day
 * turns at maghrib or the other one at midnight. In between it does so every quarter of an hour, for what moves with the
 * day, like a shadow or the Earth. It never wakes a sleeping phone; what is due then is drawn as soon as the phone wakes.
 */
class WidgetTurn : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val due = intent.getLongExtra(DUE, 0L)
        // Called a little before the time: nothing has changed yet, so only ask again, now closer to it.
        if (System.currentTimeMillis() < due) return arm(context, due)
        val wait = goAsync(); PictureWidget.later(context) { wait?.finish() }
    }

    /** The phone may call at any moment in the [within] milliseconds after [from]. */
    data class Call(val from: Long, val within: Long)

    companion object {
        private const val EVERY = 15L
        private const val DUE = "due"
        private const val LONGEST = 10 * 60 * 1000L

        /**
         * What to ask of a phone that has not let the app keep exact times. It mostly calls at the end of the stretch it is
         * given, so the stretch ends at [due] and not after it, or a counter would run on below zero. Android wants the stretch
         * to be ten minutes or three quarters of the wait, whichever is less, so one that is called early asks again.
         */
        fun call(now: Long, due: Long): Call {
            val left = (due - now).coerceAtLeast(0)
            if (left <= 10_000) return Call(due, left * 3 / 4 + 1)
            val within = minOf(LONGEST, left * 3 / 7 + 1)
            return Call(due - within, within)
        }

        /** When to draw again, seen from [at]. */
        fun after(s: Settings, at: LocalDateTime): LocalDateTime = minOf(WidgetDay.turn(s, at), at.plusMinutes(EVERY))

        fun set(context: Context, s: Settings, at: LocalDateTime) {
            // A moment after the minute has begun, so that the time has really come.
            arm(context, after(s, at).atZone(s.zone).toInstant().toEpochMilli() + 400)
        }

        private fun arm(context: Context, due: Long) {
            val am = context.getSystemService(AlarmManager::class.java) ?: return
            val pi = PendingIntent.getBroadcast(context, 0, Intent(context, WidgetTurn::class.java).putExtra(DUE, due), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val call = call(System.currentTimeMillis(), due)
            runCatching { if (Scheduler.canScheduleExact(context)) am.setExact(AlarmManager.RTC, due, pi) else am.setWindow(AlarmManager.RTC, call.from, call.within, pi) }
        }
    }
}
