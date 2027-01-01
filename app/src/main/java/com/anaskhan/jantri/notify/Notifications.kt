package com.anaskhan.jantri.notify

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.anaskhan.jantri.MainActivity
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.PrayerAlert
import com.anaskhan.jantri.core.Settings
import java.time.LocalDateTime

object Notifications {

    const val CH_SEHRI = "sehri"
    const val CH_IFTAR = "iftar"
    const val CH_PRAYER = "prayer"
    private const val CH_ALARM = "alarm"
    const val RING_MS = 5 * 60_000L
    private const val SNOOZE_BASE = 2_000_100

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val sehri = NotificationChannel(
            CH_SEHRI, "Sehri alerts", NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Warnings before sehri ends and when Fajr begins"
            enableVibration(true)
            setShowBadge(true)
        }
        val iftar = NotificationChannel(
            CH_IFTAR, "Iftar alerts", NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Reminders before Maghrib and at iftar time"
            enableVibration(true)
            setShowBadge(true)
        }
        nm.createNotificationChannel(sehri)
        nm.createNotificationChannel(iftar)
        nm.createNotificationChannel(
            NotificationChannel(CH_PRAYER, "Prayer alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Tahajjud and the five daily prayers"
                enableVibration(true)
            },
        )
    }

    /** The azaan belongs to a prayer coming in. Warnings, the end of sehri and tahajjud get the chime. */
    fun playsAzaan(kind: String, s: Settings) = s.alarmSound == "" && kind !in
        setOf(Scheduler.KIND_SEHRI_LEAD, Scheduler.KIND_SEHRI_END, Scheduler.KIND_IFTAR_LEAD, PrayerAlert.TAHAJJUD.name)

    /** Jantri's own sounds go by name: their numbers change between versions, and a channel keeps the address for good. */
    private fun own(context: Context, name: String) = Uri.parse("android.resource://${context.packageName}/raw/$name")

    fun soundUri(context: Context, kind: String, s: Settings): Uri = when {
        playsAzaan(kind, s) -> own(context, "alarm_azaan")
        s.alarmSound == "" || s.alarmSound == "chime" -> own(context, "alarm_chime")
        s.alarmSound == "phone" -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        else -> Uri.parse(s.alarmSound)
    }

    /** Android fixes a channel's sound when it is made, so each sound gets a channel and unused ones are cleared away. */
    private fun alarmChannel(context: Context, kind: String, s: Settings): String {
        fun idOf(k: String) = "$CH_ALARM-${Integer.toHexString(soundUri(context, k, s).toString().hashCode())}"
        val id = idOf(kind)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return id
        val nm = context.getSystemService(NotificationManager::class.java) ?: return id
        val used = setOf(idOf(Scheduler.KIND_IFTAR), idOf(Scheduler.KIND_SEHRI_LEAD))
        nm.notificationChannels.filter { it.id.startsWith(CH_ALARM) && it.id !in used }.forEach { nm.deleteNotificationChannel(it.id) }
        nm.createNotificationChannel(
            NotificationChannel(id, if (playsAzaan(kind, s)) "Azaan alarms" else "Full-screen alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Sehri, iftar and prayer alarms that ring until you stop them"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 500, 600, 1200)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(
                    soundUri(context, kind, s),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
            },
        )
        return id
    }

    /** From Android 14 only alarm apps the user or the store has approved may cover the lock screen. */
    fun canFillScreen(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
        context.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() == true

    fun allowed(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun cancel(context: Context, kind: String) {
        AlarmWords.of(kind, LocalDateTime.now(), Settings())?.let { NotificationManagerCompat.from(context).cancel(it.id) }
    }

    @SuppressLint("MissingPermission") // without permission the system refuses and nothing is shown
    fun post(context: Context, kind: String, words: AlarmWords, s: Settings, ring: Boolean) {
        ensureChannels(context)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = if (ring) PendingIntent.getActivity(context, 10 + words.id, AlarmActivity.intent(context, kind), flags)
        else PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags)
        fun act(action: String, code: Int) = PendingIntent.getBroadcast(
            context, SNOOZE_BASE + words.id * 2 + code, Intent(context, AlarmReceiver::class.java).setAction(action).putExtra(Scheduler.EXTRA_KIND, kind), flags,
        )
        val n = NotificationCompat.Builder(context, if (ring) alarmChannel(context, kind, s) else words.channel)
            .setSmallIcon(R.drawable.ic_stat_jantri).setColor(WidgetArt(context, s).accent)
            .setContentTitle(words.title)
            .setContentText(words.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(words.body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (ring) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(!ring)
            .setContentIntent(open)
            .apply {
                if (!ring) return@apply
                // Android opens the full screen when the phone is locked, and a banner while it is in use.
                setFullScreenIntent(open, true)
                setOngoing(true)
                setDeleteIntent(act(AlarmReceiver.ACTION_STOP, 0))
                addAction(0, "Stop", act(AlarmReceiver.ACTION_STOP, 0))
                if (words.canSnooze) addAction(0, "Snooze", act(AlarmReceiver.ACTION_SNOOZE, 1))
                // The sound repeats until it is stopped; five minutes is enough.
                setTimeoutAfter(RING_MS)
            }
            .build()
        if (ring) {
            // The azaan is heard once, whole. Anything else repeats until it is stopped.
            if (!playsAzaan(kind, s)) n.flags = n.flags or Notification.FLAG_INSISTENT
            AlarmActivity.ringing.value = kind
        }
        runCatching { NotificationManagerCompat.from(context).notify(words.id, n) }
    }
}
