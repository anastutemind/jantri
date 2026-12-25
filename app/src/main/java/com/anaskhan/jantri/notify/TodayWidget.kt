package com.anaskhan.jantri.notify

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.anaskhan.jantri.MainActivity
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.Store
import java.time.LocalDate
import java.time.LocalTime

/** The two times that matter, on the home screen, whichever comes next first. */
class TodayWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        refresh(context, Store(context).load())

    companion object {
        fun refresh(context: Context, s: Settings) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val self = ComponentName(context, TodayWidget::class.java)
            if (manager.getAppWidgetIds(self).isEmpty()) return

            val today = LocalDate.now(s.zone)
            val now = LocalTime.now(s.zone).let { it.hour * 60 + it.minute }
            val t = PrayerComputer.compute(today, s)
            val sehri = "Sehri ends" to PrayerComputer.sehriEnd(t, s)
            val iftar = "Iftar" to PrayerComputer.iftar(t, s)
            val next = "Sehri ends tomorrow" to
                PrayerComputer.sehriEnd(PrayerComputer.compute(today.plusDays(1), s), s)
            val (first, second) = when {
                now < sehri.second -> sehri to iftar
                now < iftar.second -> iftar to next
                else -> next to ("Iftar today" to iftar.second)
            }
            val views = RemoteViews(context.packageName, R.layout.today_widget).apply {
                setTextViewText(R.id.widget_date, "${HijriCalendar.label(today, s)} · ${s.placeName}")
                setTextViewText(R.id.widget_first_label, first.first)
                setTextViewText(R.id.widget_first, PrayerComputer.fmt(first.second, s.use24Hour))
                setTextViewText(R.id.widget_second_label, second.first)
                setTextViewText(R.id.widget_second, PrayerComputer.fmt(second.second, s.use24Hour))
                setOnClickPendingIntent(
                    R.id.widget_root,
                    PendingIntent.getActivity(
                        context, 1, Intent(context, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
            }
            manager.updateAppWidget(self, views)
        }
    }
}
