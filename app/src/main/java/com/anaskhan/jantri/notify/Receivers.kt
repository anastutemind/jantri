package com.anaskhan.jantri.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.anaskhan.jantri.core.Store
import java.time.LocalDateTime
import android.app.AlarmManager

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val store = Store(context)
        val s = store.load()
        val kind = intent.getStringExtra(Scheduler.EXTRA_KIND) ?: return
        when (intent.action) {
            ACTION_STOP -> return AlarmActivity.stop(context, kind)
            ACTION_SNOOZE -> return AlarmActivity.snooze(context, kind)
        }
        val words = AlarmWords.of(kind, LocalDateTime.now(s.zone), s) ?: return
        Notifications.post(context, kind, words, s, ring = s.ringAsAlarm || kind == Scheduler.KIND_TEST)
        if (kind == Scheduler.KIND_TEST) return
        // Roll the window forward so the next alerts stay armed.
        Scheduler.scheduleNext(context, s, draw = false); widgets(context)
    }

    companion object {
        const val ACTION_STOP = "com.anaskhan.jantri.STOP"
        const val ACTION_SNOOZE = "com.anaskhan.jantri.SNOOZE"
    }
}

/** The alerts are set at once, but the widgets' pictures take longer than a receiver may hold up the phone for. */
private fun BroadcastReceiver.widgets(context: Context) { val wait = goAsync(); PictureWidget.later(context) { wait?.finish() } }

/** Re-arm everything after a reboot, an app update, or the clock/timezone changing. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            -> { Scheduler.rescheduleFromSettings(context, draw = false); widgets(context) }
        }
    }
}
