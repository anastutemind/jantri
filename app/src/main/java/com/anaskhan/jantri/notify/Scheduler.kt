package com.anaskhan.jantri.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.anaskhan.jantri.MainActivity
import com.anaskhan.jantri.core.PrayerAlert
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Ramadan
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.Store
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Arms the sehri and iftar alerts.
 *
 * Exact alarms are set one by one rather than relying on a background service, so the
 * alerts fire when the phone is idle and in Doze. A rolling window of days is armed each
 * time the app opens, after boot, and after every alert that fires.
 */
object Scheduler {

    private const val HORIZON_DAYS = 45

    const val EXTRA_KIND = "kind"
    const val EXTRA_MINUTES = "minutes"

    const val KIND_SEHRI_LEAD = "sehri_lead"
    const val KIND_SEHRI_END = "sehri_end"
    const val KIND_IFTAR_LEAD = "iftar_lead"
    const val KIND_IFTAR = "iftar"
    const val KIND_TEST = "test"

    const val SNOOZE_MINUTES = 5
    private const val SNOOZE_CODE = 2_000_000

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(AlarmManager::class.java) ?: return false
        return am.canScheduleExactAlarms()
    }

    /** One armed alert: when it fires and what it says. */
    data class Planned(val at: LocalDateTime, val kind: String, val minutes: Int, val requestCode: Int)

    /** Pure planning step: every alert that should fire in the window, earliest first. */
    fun plan(settings: Settings, today: LocalDate, now: LocalDateTime): List<Planned> {
        val zone = settings.zone
        val out = ArrayList<Planned>()
        for (i in 0 until HORIZON_DAYS) {
            val date = today.plusDays(i.toLong())
            val fasting = settings.notifyOutsideRamadan ||
                Ramadan.dayOf(date, Ramadan.monthOf(date, settings).start) != null
            val t = PrayerComputer.compute(date, settings)
            val sehri = PrayerComputer.sehriEnd(t, settings)
            val iftar = PrayerComputer.iftar(t, settings)
            val base = baseCode(date)

            fun add(minute: Int, kind: String, minutes: Int, slot: Int) {
                val at = PrayerComputer.at(date, minute, zone).toLocalDateTime()
                if (!at.isAfter(now)) return
                out.add(Planned(at, kind, minutes, base + slot))
            }
            if (fasting && settings.notifySehriLeadEnabled) add(sehri - settings.notifySehriLeadMinutes, KIND_SEHRI_LEAD, settings.notifySehriLeadMinutes, 1)
            if (fasting && settings.notifySehriEndEnabled) add(sehri, KIND_SEHRI_END, 0, 2)
            if (fasting && settings.notifyIftarLeadEnabled) add(iftar - settings.notifyIftarLeadMinutes, KIND_IFTAR_LEAD, settings.notifyIftarLeadMinutes, 3)
            if (fasting && settings.notifyIftarEnabled) add(iftar, KIND_IFTAR, 0, 4)
            for (p in settings.prayerAlerts) {
                val minute = when (p) {
                    PrayerAlert.TAHAJJUD -> PrayerComputer.tahajjud(date, settings)
                    PrayerAlert.FAJR -> t.fajr
                    PrayerAlert.DHUHR -> t.dhuhr
                    PrayerAlert.ASR -> t.asr
                    PrayerAlert.MAGHRIB -> if (fasting && settings.notifyIftarEnabled) continue else t.maghrib
                    PrayerAlert.ISHA -> t.isha
                }
                add(minute, p.name, 0, if (p == PrayerAlert.TAHAJJUD) 0 else 4 + p.ordinal)
            }
        }
        out.sortBy { it.at }
        return out
    }

    private val worker = Executors.newSingleThreadExecutor()
    private val latest = AtomicInteger()

    /**
     * [scheduleNext] away from the screen's own thread, since it sets a few hundred alarms.
     * When several changes come at once only the newest is worked through.
     */
    fun refresh(context: Context, settings: Settings) {
        val app = context.applicationContext; val turn = latest.incrementAndGet()
        worker.execute { if (turn == latest.get()) scheduleNext(app, settings) }
    }

    @Synchronized
    fun scheduleNext(context: Context, settings: Settings, draw: Boolean = true) {
        Notifications.ensureChannels(context)
        if (draw) PictureWidget.refresh(context, settings)
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val zone = settings.zone
        val now = LocalDateTime.now(zone)
        val today = LocalDate.now(zone)
        val items = plan(settings, today, now)
        cancelStale(context, am, today, items.mapTo(HashSet()) { it.requestCode })
        // Cap what we arm per run; the window rolls forward on every open and every fire.
        var armed = 0
        for (p in items) {
            if (armed >= 240) break
            val millis = p.at.atZone(zone).toInstant().toEpochMilli()
            val intent = Intent(context, AlarmReceiver::class.java).apply {
                putExtra(EXTRA_KIND, p.kind)
                putExtra(EXTRA_MINUTES, p.minutes)
            }
            val pi = PendingIntent.getBroadcast(
                context, p.requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            runCatching {
                // A true alarm: Android neither delays nor batches these, and shows the next one by the clock.
                if (settings.ringAsAlarm && canScheduleExact(context)) {
                    am.setAlarmClock(AlarmManager.AlarmClockInfo(millis, openApp(context)), pi)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                    am.setWindow(AlarmManager.RTC_WAKEUP, millis, 10 * 60 * 1000L, pi)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
                } else {
                    am.setExact(AlarmManager.RTC_WAKEUP, millis, pi)
                }
            }
            armed++
        }
    }

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** One alert a little later: a snooze, or a test. */
    fun ringIn(context: Context, kind: String, delayMs: Long) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context, SNOOZE_CODE, Intent(context, AlarmReceiver::class.java).putExtra(EXTRA_KIND, kind),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val at = System.currentTimeMillis() + delayMs
        runCatching {
            if (canScheduleExact(context)) am.setAlarmClock(AlarmManager.AlarmClockInfo(at, openApp(context)), pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun baseCode(date: LocalDate): Int = (date.toEpochDay() % 100000L).toInt() * 10

    /** Drop alarms armed under older settings, or a switched-off alert would still ring. */
    private fun cancelStale(context: Context, am: AlarmManager, today: LocalDate, keep: Set<Int>) {
        for (i in 0 until HORIZON_DAYS) {
            val base = baseCode(today.plusDays(i.toLong()))
            for (slot in 0..9) {
                if (base + slot in keep) continue
                val old = PendingIntent.getBroadcast(
                    context, base + slot, Intent(context, AlarmReceiver::class.java),
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                ) ?: continue
                am.cancel(old)
                old.cancel()
            }
        }
    }

    fun rescheduleFromSettings(context: Context, draw: Boolean = true) {
        val s = Store(context).load()
        scheduleNext(context, s, draw)
    }
}
