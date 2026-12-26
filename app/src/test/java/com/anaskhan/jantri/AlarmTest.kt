package com.anaskhan.jantri

import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.anaskhan.jantri.core.PrayerAlert
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.Store
import com.anaskhan.jantri.notify.AlarmReceiver
import com.anaskhan.jantri.notify.AlarmWords
import com.anaskhan.jantri.notify.Scheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AlarmTest {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private val s = Settings(ramadanStartOverride = "2026-02-19")
    private val day = LocalDate.of(2026, 3, 4)
    private fun at(minute: Int) = day.atStartOfDay().plusMinutes(minute.toLong())

    private fun fire(kind: String, action: String? = null) =
        AlarmReceiver().onReceive(app, Intent(app, AlarmReceiver::class.java).setAction(action).putExtra(Scheduler.EXTRA_KIND, kind))
    private val shown get() = shadowOf(app.getSystemService(NotificationManager::class.java))

    @Test
    fun aSnoozedWarningSaysTheMinutesThatAreReallyLeft() {
        val sehri = PrayerComputer.sehriEnd(PrayerComputer.compute(day, s), s)
        val first = AlarmWords.of(Scheduler.KIND_SEHRI_LEAD, at(sehri - 15), s)!!
        assertEquals("Sehri ends in 15 min", first.title); assertTrue(first.canSnooze)
        val last = AlarmWords.of(Scheduler.KIND_SEHRI_LEAD, at(sehri - 5), s)!!
        assertEquals("Sehri ends in 5 min", last.title); assertFalse(last.canSnooze)
        assertFalse(AlarmWords.of(Scheduler.KIND_SEHRI_END, at(sehri), s)!!.canSnooze)
    }

    @Test
    fun everyAlertHasWordsAndNoneQuotesADua() {
        val kinds = listOf(Scheduler.KIND_SEHRI_LEAD, Scheduler.KIND_SEHRI_END, Scheduler.KIND_IFTAR_LEAD, Scheduler.KIND_IFTAR, Scheduler.KIND_TEST) + PrayerAlert.entries.map { it.name }
        for (k in kinds) {
            val w = AlarmWords.of(k, at(600), s)
            assertNotNull(k, w); assertFalse(k, w!!.body.contains("allahumma", ignoreCase = true))
        }
        assertNull(AlarmWords.of("unknown", at(600), s))
    }

    @Test
    fun ringingFillsTheScreenAndStopsOnRequest() {
        Store(app).save(s.copy(ringAsAlarm = true))
        fire(PrayerAlert.ASR.name)
        val n = shown.allNotifications.single()
        assertNotNull(n.fullScreenIntent)
        assertEquals("the azaan is heard once", 0, n.flags and Notification.FLAG_INSISTENT)
        assertEquals(listOf("Stop", "Snooze"), n.actions.map { it.title.toString() })
        val sound = app.getSystemService(NotificationManager::class.java).getNotificationChannel(n.channelId).sound.toString()
        assertTrue(sound, sound.endsWith("raw/alarm_azaan"))
        fire(PrayerAlert.ASR.name, AlarmReceiver.ACTION_STOP)
        assertEquals(0, shown.size())
    }

    @Test
    fun sehriRingsWithTheChimeUntilStopped() {
        Store(app).save(s.copy(ringAsAlarm = true))
        fire(Scheduler.KIND_SEHRI_LEAD)
        val n = shown.allNotifications.single()
        assertTrue(n.flags and Notification.FLAG_INSISTENT != 0)
        assertTrue(app.getSystemService(NotificationManager::class.java).getNotificationChannel(n.channelId).sound.toString().endsWith("raw/alarm_chime"))
    }

    @Test
    fun aQuietAlertStaysAPlainNotification() {
        Store(app).save(s)
        fire(PrayerAlert.ASR.name)
        val n = shown.allNotifications.single()
        assertNull(n.fullScreenIntent)
        assertEquals(0, n.flags and Notification.FLAG_INSISTENT)
    }

    @Test
    fun snoozeRingsAgainInFiveMinutes() {
        val before = System.currentTimeMillis()
        fire(PrayerAlert.FAJR.name, AlarmReceiver.ACTION_SNOOZE)
        val next = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.single()
        assertTrue(next.triggerAtTime - before in 299_000L..305_000L)
    }

    @Test
    fun changingTheSoundKeepsOneAlarmChannel() {
        for (sound in listOf("", "chime", "phone", "content://media/1")) {
            Store(app).save(s.copy(ringAsAlarm = true, alarmSound = sound)); fire(PrayerAlert.ASR.name)
        }
        val alarms = app.getSystemService(NotificationManager::class.java).notificationChannels.filter { it.id.startsWith("alarm") }
        assertEquals(listOf("content://media/1"), alarms.map { it.sound.toString() })
    }
}
