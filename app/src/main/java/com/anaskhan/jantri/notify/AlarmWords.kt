package com.anaskhan.jantri.notify

import com.anaskhan.jantri.core.PrayerAlert
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Ramadan
import com.anaskhan.jantri.core.Settings
import java.time.LocalDateTime

/** What one alert says, the same in the notification and on the full-screen alarm. */
data class AlarmWords(
    val id: Int,
    val channel: String,
    val title: String,
    val body: String,
    /** Another ring in [Scheduler.SNOOZE_MINUTES] still makes sense. */
    val canSnooze: Boolean,
) {
    companion object {
        /** [now] is the clock at the chosen place. A snoozed warning counts from then, not from when it was first set. */
        fun of(kind: String, now: LocalDateTime, s: Settings): AlarmWords? {
            val today = now.toLocalDate()
            val minute = now.hour * 60 + now.minute
            val t = PrayerComputer.compute(today, s)
            val sehri = PrayerComputer.sehriEnd(t, s)
            val iftar = PrayerComputer.iftar(t, s)
            val day = Ramadan.dayOf(today, Ramadan.monthOf(today, s).start)?.let { "Ramadan day $it · " } ?: ""
            fun clock(m: Int) = PrayerComputer.fmt(m, s.use24Hour)
            return when (kind) {
                Scheduler.KIND_SEHRI_LEAD -> {
                    val left = (sehri - minute).coerceAtLeast(0)
                    AlarmWords(1, Notifications.CH_SEHRI, "Sehri ends in $left min", "${day}Finish eating before ${clock(sehri)}.", left > Scheduler.SNOOZE_MINUTES)
                }
                Scheduler.KIND_SEHRI_END ->
                    AlarmWords(1, Notifications.CH_SEHRI, "Sehri time is over", "${day}Stop eating and drinking. Fajr is at ${clock(t.fajr)}.", false)
                Scheduler.KIND_IFTAR_LEAD -> {
                    val left = (iftar - minute).coerceAtLeast(0)
                    AlarmWords(2, Notifications.CH_IFTAR, "Iftar in $left min", "${day}Break the fast at ${clock(iftar)}.", left > Scheduler.SNOOZE_MINUTES)
                }
                Scheduler.KIND_IFTAR ->
                    AlarmWords(2, Notifications.CH_IFTAR, "Iftar time", "${day}Maghrib was at ${clock(t.maghrib)}. You can break your fast.", false)
                Scheduler.KIND_TEST ->
                    AlarmWords(4, Notifications.CH_PRAYER, "Test alarm", "This is how sehri, iftar and prayer alarms will look and sound.", true)
                else -> PrayerAlert.entries.firstOrNull { it.name == kind }?.let { p ->
                    AlarmWords(
                        3, Notifications.CH_PRAYER, p.label,
                        if (p == PrayerAlert.TAHAJJUD) "The last third of the night has begun. Fajr is at ${clock(t.fajr)}." else "It is time for ${p.label} in ${s.placeName}.",
                        true,
                    )
                }
            }
        }
    }
}
