package com.anaskhan.jantri

import com.anaskhan.jantri.core.HijriCalendar
import com.anaskhan.jantri.core.MonthRule
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HijriCalendarTest {
    private val s = Settings()

    @Test
    fun everyMonthOfFifteenYearsHas29Or30Days() {
        val odd = ArrayList<String>()
        for (y in 1445..1459) for (m in 1..12) {
            val x = HijriCalendar.month(y, m, s)
            if (x.days !in 29..30) odd += "$m/$y ${x.days}"
        }
        println("odd months: $odd")
        assertTrue("$odd", odd.isEmpty())
    }

    @Test
    fun eidAlAdhaIsDayTenAndItsMoonIsTenEveningsEarlier() {
        val m = HijriCalendar.month(1448, 12, s)
        assertEquals(LocalDate.of(2027, 5, 8), m.start)
        assertEquals("Eid al-Adha", m.headline.title)
        assertEquals(LocalDate.of(2027, 5, 17), m.headline.date)
        assertEquals(m.headline.date.minusDays(10), m.lookOn)
        assertTrue("opens at maghrib, ${m.opensAt}", m.opensAt in 18 * 60 + 30..19 * 60 + 10)
    }

    @Test
    fun aMonthCanBeMovedTwoDaysAndOnlyThatMonthMoves() {
        val before = HijriCalendar.month(1448, 10, s)
        val moved = HijriCalendar.shifted(s, 1448, 10, 5)
        assertEquals(before.start.plusDays(2), HijriCalendar.month(1448, 10, moved).start)
        assertEquals(2, HijriCalendar.month(1448, 10, moved).shift)
        assertEquals(HijriCalendar.month(1448, 12, s).start, HijriCalendar.month(1448, 12, moved).start)
        assertEquals(s, HijriCalendar.shifted(moved, 1448, 10, 0))
        val ramadan = HijriCalendar.shifted(s, 1448, 9, -1)
        assertEquals("2027-02-07", ramadan.ramadanStartOverride)
        assertEquals("1 Ramadan 1448", HijriCalendar.label(LocalDate.of(2027, 2, 7), ramadan))
    }

    @Test
    fun labelsNeverSkipOrRepeatADay() {
        var day = LocalDate.of(2026, 1, 1)
        var last = HijriCalendar.label(day, s).substringBefore(' ').toInt()
        repeat(420) {
            day = day.plusDays(1)
            val d = HijriCalendar.label(day, s).substringBefore(' ').toInt()
            assertTrue("$day: $last then $d", d == last + 1 || (d == 1 && last in 29..30))
            last = d
        }
    }

    @Test
    fun choicesSurviveBeingSaved() {
        val store = Store(RuntimeEnvironment.getApplication())
        val x = s.copy(monthRule = MonthRule.OPTICAL, monthShifts = mapOf("1448-10" to -1), notifyOutsideRamadan = true, design = com.anaskhan.jantri.core.Design.TASBIH)
        store.save(x)
        assertEquals(x, store.load())
    }

    /** What version 2.7.3 wrote on a phone, word for word: an update must read all of it, and give the design it never knew. */
    @Test
    fun settingsFromTheVersionBeforeTheDesignsAreKept() {
        val old = """{"placeName":"Panjim, Goa","lat":15.4989,"lng":73.8278,"elevationMetres":0,"zoneId":"Asia/Kolkata","methodId":"karachi","customFajrAngle":null,"customIshaAngle":null,"asr":"HANAFI","highLatitudeRule":"${s.highLatitudeRule.name}","adjFajr":3,"adjSunrise":0,"adjDhuhr":0,"adjAsr":0,"adjMaghrib":0,"adjIsha":-4,"sehriSafetyMin":5,"iftarSafetyMin":2,"ramadanStartOverride":null,"monthRule":"OPTICAL","monthShifts":{"1448-9":1},"notifySehriLeadMinutes":20,"notifySehriLeadEnabled":true,"notifySehriEndEnabled":true,"notifyIftarLeadMinutes":10,"notifyIftarLeadEnabled":true,"notifyIftarEnabled":true,"notifyAdhanEnabled":false,"notifyOutsideRamadan":true,"prayerAlerts":["FAJR","ASR"],"ringAsAlarm":true,"alarmSound":"","alarmSoundName":"","use24Hour":true,"fadePast":true,"sunMarginMin":20,"look":"LIGHT","skyFromGround":true,"placeAsked":true,"placeIsGuess":false}"""
        val store = Store(RuntimeEnvironment.getApplication()); val read = store.decode(org.json.JSONObject(old))
        assertEquals(com.anaskhan.jantri.core.Design.ZAMEEN, read.design)
        val again = store.encode(read); val was = org.json.JSONObject(old)
        was.keys().forEach { assertEquals(it, was.get(it).toString(), again.get(it).toString()) }

        // Version 3.0.0 wrote the same with a design of its own: that one is swapped, and nothing else.
        for ((had, gets) in mapOf("AASMAN" to com.anaskhan.jantri.core.Design.ZAMEEN, "BAGH" to com.anaskhan.jantri.core.Design.TASBIH, "TASBIH" to com.anaskhan.jantri.core.Design.TASBIH, "SAAYA" to com.anaskhan.jantri.core.Design.SAAYA)) {
            val now = store.decode(org.json.JSONObject(old).put("design", had))
            assertEquals(gets, now.design); assertEquals(read, now.copy(design = read.design))
        }

        // Sounds and the light tap are new: an older phone starts with them on, and what is switched off stays off.
        assertEquals(emptySet<String>(), read.quiet); assertEquals(true, read.touchTaps)
        val hushed = read.copy(quiet = setOf("BEADS", "EARTH"), touchTaps = false); assertEquals(hushed, store.decode(store.encode(hushed)))
    }

    /** A new phone opens in the beads. One that had the app, and never chose, keeps the Earth, now and after every later update. */
    @Test
    fun theFirstDesignIsSettledOnce() {
        val app = RuntimeEnvironment.getApplication(); val prefs = app.getSharedPreferences("jantri", 0); val beads = com.anaskhan.jantri.core.Design.TASBIH; val earth = com.anaskhan.jantri.core.Design.ZAMEEN
        fun installed(first: Long, last: Long) = org.robolectric.Shadows.shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).let { it.firstInstallTime = first; it.lastUpdateTime = last }
        prefs.edit().clear().commit(); installed(5, 5); assertEquals(beads, Store(app).load().design); installed(5, 9); assertEquals(beads, Store(app).load().design)
        prefs.edit().clear().commit(); installed(5, 9); assertEquals(earth, Store(app).load().design); installed(5, 12); assertEquals(earth, Store(app).load().design)
        // What was chosen always wins.
        Store(app).save(Settings(design = com.anaskhan.jantri.core.Design.SAAHUL)); assertEquals(com.anaskhan.jantri.core.Design.SAAHUL, Store(app).load().design)
        prefs.edit().clear().commit(); installed(5, 5)
    }
}
