package com.anaskhan.jantri

import android.app.Activity
import android.app.Application
import android.graphics.Bitmap
import android.view.View
import android.widget.Chronometer
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.Look
import com.anaskhan.jantri.core.PrayerComputer
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.notify.FullWidget
import com.anaskhan.jantri.notify.HijriMonthWidget
import com.anaskhan.jantri.notify.MoonWidget
import com.anaskhan.jantri.notify.NextWidget
import com.anaskhan.jantri.notify.WidgetArt
import com.anaskhan.jantri.notify.WidgetDay
import com.anaskhan.jantri.notify.WidgetDesignActivity
import com.anaskhan.jantri.notify.WidgetKind
import com.anaskhan.jantri.notify.WidgetLook
import com.anaskhan.jantri.notify.WidgetLooks
import com.anaskhan.jantri.notify.WidgetTurn
import com.anaskhan.jantri.notify.WidgetWords
import com.anaskhan.jantri.ui.Live
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h731dp-xxhdpi")
class WidgetTest {
    private val s = Settings(); private val day = LocalDate.of(2026, 12, 27)
    private fun at(m: Int) = day.atStartOfDay().plusMinutes(m.toLong())
    private fun save(name: String, b: Bitmap) = File("build/screenshots").apply { mkdirs() }.resolve("w-${name.lowercase()}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    @Test fun `the next time is always ahead and never more than a day away`() {
        for (m in 0 until 1440 step 7) {
            val t = WidgetWords.of(s, at(m)); val left = ChronoUnit.MINUTES.between(at(m).atZone(s.zone), t.firstAt)
            assertTrue("$m: $left", left in 1..1440)
        }
    }

    @Test fun `it turns over exactly at sehri and iftar`() {
        val t = PrayerComputer.compute(day, s); val sehri = PrayerComputer.sehriEnd(t, s); val iftar = PrayerComputer.iftar(t, s)
        assertEquals("Sehri ends", WidgetWords.of(s, at(sehri - 1)).first); assertEquals("Iftar", WidgetWords.of(s, at(sehri)).first)
        assertEquals("Iftar", WidgetWords.of(s, at(iftar - 1)).first); assertEquals("Sehri ends", WidgetWords.of(s, at(iftar)).first)
    }

    /** Without leave for exact times the phone calls when it likes within the stretch it is given. However it does, the counter must not run on below zero. */
    @Test fun `a phone that keeps no exact times still turns the widget on time`() {
        for (wait in listOf(1L, 900L, 9_999L, 10_001L, 40_000L, 60_000L, 300_000L, 900_000L)) for (share in listOf(0.0, 0.3, 0.9, 1.0)) {
            val due = 1_000_000_000L + wait; var now = 1_000_000_000L; var asked = 0
            do {
                val c = WidgetTurn.call(now, due); asked++
                assertTrue("$wait: Android would stretch this", c.within >= minOf(600_000L, (c.from - now) * 3 / 4))
                now = c.from + (c.within * share).toLong()
            } while (now < due && asked < 50)
            assertTrue("$wait $share: ${now - due} late", now - due in 0L..7_501L); assertTrue("$wait $share: asked $asked times", asked <= 10)
        }
    }

    @Test fun `after Isha the next prayer is Fajr`() {
        val t = PrayerComputer.compute(day, s)
        assertEquals(4, WidgetWords.of(s, at(t.isha - 1)).next); assertEquals(0, WidgetWords.of(s, at(t.isha)).next)
    }

    @Test fun `the countdown reaches one and then counts the fasts`() {
        val start = (0L..400L).map { day.plusDays(it) }.first { WidgetWords.countdown(s, it.atTime(12, 0)).under == "first day" }
        assertEquals("1 day to go", WidgetWords.countdown(s, start.minusDays(1).atTime(12, 0)).let { "${it.big} ${it.under}" })
        assertEquals("2 day of Ramadan", WidgetWords.countdown(s, start.plusDays(1).atTime(12, 0)).let { "${it.big} ${it.under}" })
    }

    @Test fun `the week moves on after iftar`() {
        val iftar = PrayerComputer.iftar(PrayerComputer.compute(day, s), s)
        assertEquals("27 Dec", WidgetWords.week(s, at(iftar - 1))[0].date); assertEquals("28 Dec", WidgetWords.week(s, at(iftar))[0].date); assertEquals(7, WidgetWords.week(s, at(iftar)).size)
    }

    @Test fun `a widget keeps the design chosen for it, and goes with the app until one is`() {
        val context = ApplicationProvider.getApplicationContext<Application>(); val looks = WidgetLooks(context, MoonWidget::class.java); val app = Settings(design = Design.SAAYA, look = Look.LIGHT)
        assertEquals(null, looks.of(7))
        looks.keep(7, WidgetLook(Design.TASBIH, Look.DARK)); looks.keep(8, WidgetLook(Design.ZEENA, Look.SYSTEM))
        looks.of(7)!!.on(app).let { assertEquals(Design.TASBIH, it.design); assertEquals(Look.DARK, it.look); assertEquals(app, it.copy(design = app.design, look = app.look)) }
        // A new phone hands out the numbers again: what was 8 is now 7.
        looks.move(intArrayOf(7, 8), intArrayOf(9, 7))
        assertEquals(Design.TASBIH, looks.of(9)!!.design); assertEquals(Design.ZEENA, looks.of(7)!!.design); assertEquals(null, looks.of(8))
        assertEquals(null, WidgetLooks(context, NextWidget::class.java).of(7))
        looks.keep(9, null); looks.forget(intArrayOf(7)); assertEquals(null, looks.of(9)); assertEquals(null, looks.of(7))
    }

    private val panjim = Settings(placeName = "Panjim, Goa", placeAsked = true, lat = 15.4909, lng = 73.8278); private val morning = LocalDate.of(2027, 1, 2).atTime(9, 41)
    private fun context() = ApplicationProvider.getApplicationContext<Application>()
    /** How light a picture is as a whole, from nought to one, its clear corners left out. */
    private fun light(b: Bitmap): Double { var sum = 0.0; var n = 0; for (y in 4 until b.height step 9) for (x in 4 until b.width step 9) { val c = b.getPixel(x, y); if (c ushr 24 == 255) { sum += ((c shr 16 and 255) * 0.3 + (c shr 8 and 255) * 0.59 + (c and 255) * 0.11) / 255; n++ } }; return sum / n }

    /** Light is light and dark is dark in all of them, and each leaves the counter exactly the room its layout takes. */
    @Test fun `every widget in every design, light and dark`() {
        for (k in WidgetKind.entries) for (d in Design.entries) for (l in listOf(Look.LIGHT, Look.DARK)) {
            val drawn = WidgetArt(context(), panjim.copy(design = d, look = l)).draw(k, k.w, k.h, morning, still = true, density = 2f); val b = drawn.picture; val name = "$k-$d-$l"; save(name, b)
            assertEquals(name, k.w * 2, b.width); assertEquals(name, k.h * 2, b.height); assertEquals(name, 0, b.getPixel(0, 0) ushr 24)
            val bright = light(b); assertTrue("$name $bright", if (l == Look.LIGHT) bright > 0.45 else bright < 0.42)
            val live = drawn.live.map { it.kind }; assertEquals(name, live.distinct(), live)
            assertEquals(name, when (k) { WidgetKind.NEXT -> listOf(Live.Kind.SMALL); WidgetKind.TODAY -> listOf(Live.Kind.COUNT); WidgetKind.FULL -> if (d == Design.TASBIH) listOf(Live.Kind.CLOCK, Live.Kind.COUNT) else listOf(Live.Kind.COUNT); else -> emptyList() }, live)
            for (v in drawn.live) assertTrue("$name ${v.x} ${v.mid}", v.x in 0f..k.w.toFloat() && v.mid > v.size / 2 && v.mid + v.size / 2 < k.h)
        }
    }

    @Test fun `every size a widget can be pulled to`() {
        val sizes = mapOf(
            WidgetKind.NEXT to listOf(110 to 100, 110 to 230, 250 to 110, 400 to 300), WidgetKind.HIJRI to listOf(110 to 100, 110 to 230, 250 to 110, 400 to 300), WidgetKind.PRAYERS to listOf(220 to 50, 344 to 110, 344 to 160, 300 to 280, 600 to 90),
            WidgetKind.TODAY to listOf(180 to 60, 180 to 180, 344 to 90, 300 to 140, 344 to 260, 600 to 300), WidgetKind.MONTH to listOf(250 to 230, 344 to 500, 600 to 400), WidgetKind.FULL to listOf(250 to 320, 280 to 400, 300 to 720, 400 to 700, 800 to 600),
            WidgetKind.WEEK to listOf(220 to 110, 344 to 300), WidgetKind.MOON to listOf(110 to 110, 300 to 200), WidgetKind.RAMADAN to listOf(110 to 100, 300 to 200),
        )
        for (d in Design.entries) for ((k, all) in sizes) for ((w, h) in all) {
            val drawn = WidgetArt(context(), panjim.copy(design = d, look = Look.DARK)).draw(k, w, h, morning, density = 1.5f)
            for (v in drawn.live) assertTrue("$k $d $w $h: ${v.x} ${v.mid} ${v.size}", v.x in 0f..w.toFloat() && v.mid >= v.size / 2 && v.mid + v.size / 2 <= h)
        }
    }

    /** A home screen refuses a widget whose pictures together are larger than one and a half screens. */
    @Test fun `no widget is too large for the home screen to take`() {
        val m = context().resources.displayMetrics; val most = 1.5 * m.widthPixels * m.heightPixels
        for ((w, h) in listOf(344 to 500, 411 to 700, 800 to 800)) for (of in 1..2) { val b = WidgetArt(context(), panjim.copy(look = Look.DARK)).draw(WidgetKind.FULL, w, h, morning, of).picture; assertTrue("$w $h $of: ${b.width} ${b.height}", b.width.toLong() * b.height * of < most && maxOf(b.width, b.height) <= 2000) }
    }

    /** What the home screen is given can be put up there, in every design, also when it has to turn with the phone by itself, on an old phone as on a new one. */
    @Config(sdk = [26, 34]) @Test fun `the home screen can put up every widget`() {
        for (d in Design.entries) for (l in Look.entries) for (w in listOf(FullWidget(), NextWidget(), HijriMonthWidget())) {
            val s = panjim.copy(design = d, look = l); val up = w.views(context(), s, w.kind.w, w.kind.h, LocalDateTime.now(s.zone)).apply(context(), FrameLayout(context())); val name = "${w.kind} $d $l"
            assertEquals(name, if (w is FullWidget) View.VISIBLE else View.GONE, up.findViewById<View>(R.id.widget_count_at).visibility); assertEquals(name, if (w is NextWidget) View.VISIBLE else View.GONE, up.findViewById<View>(R.id.widget_small_at).visibility)
            assertTrue(name, up.findViewById<View>(R.id.widget_art).contentDescription.isNotBlank())
            if (w is FullWidget) assertTrue(name, up.findViewById<Chronometer>(R.id.widget_count).isCountDown)
        }
    }

    /** A home screen is often a little lower or higher than it says, and stretches the picture to fit. The counter has to go with it. */
    @Test fun `the counter stays in its place when the home screen is not as high as it said`() {
        val dp = context().resources.displayMetrics.density; val s = panjim.copy(look = Look.LIGHT)
        for (d in Design.entries) for (w in listOf(FullWidget(), NextWidget())) for (said in listOf(w.kind.w to w.kind.h, 300 to 727)) for (real in listOf(0.94f, 1f, 1.05f)) {
            val at = LocalDateTime.now(s.zone); val (wide, high) = said; val up = w.views(context(), s.copy(design = d), wide, high, at).apply(context(), FrameLayout(context()))
            val W = (wide * dp).toInt(); val H = (high * real * dp).toInt(); up.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY)); up.layout(0, 0, W, H)
            val v = WidgetArt(context(), s.copy(design = d)).draw(w.kind, wide, high, at, density = 1f).live.first { it.kind != Live.Kind.CLOCK }; val t = up.findViewById<Chronometer>(if (w is FullWidget) R.id.widget_count else R.id.widget_small)
            assertTrue("${w.kind} $d", t.width > 0 && t.height > 0)
            val line = generateSequence<View>(t) { q -> (q.parent as? View)?.takeIf { it !== up.parent } }.sumOf { it.top } + t.totalPaddingTop + (t.layout.getLineTop(0) + t.layout.getLineBottom(0)) / 2f
            assertEquals("${w.kind} $d $said $real", v.mid / high * H, line, 2 * dp)
        }
    }

    @Test fun `the whole day always has something to count to`() {
        for (v in listOf(panjim, Settings(lat = 51.51, lng = -0.13, zoneId = "Europe/London"), Settings(lat = -33.87, lng = 151.21, zoneId = "Australia/Sydney"))) for (date in listOf(LocalDate.of(2027, 1, 2), LocalDate.of(2026, 6, 21), LocalDate.of(2027, 2, 20), LocalDate.of(2026, 10, 25))) for (m in 0 until 1440 step 11) {
            val now = date.atStartOfDay().plusMinutes(m.toLong()); val d = WidgetDay(v, now); val name = "${v.zoneId} $now"
            assertTrue(name, d.next.at.isAfter(now.atZone(v.zone))); assertTrue(name, !d.past(d.of(d.mark))); assertEquals(name, 9, d.all.size); assertEquals(name, 3, d.makruh.size)
            assertTrue(name, d.prayer.first.mark in WidgetDay.five && d.prayer.second.isAfter(now.atZone(v.zone))); assertEquals(name, 7, d.week.size); assertEquals(name, d.running, d.week[3].date)
            // Drawn again when something changes, and not so late that it would show what has passed.
            val turn = WidgetDay.turn(v, now); assertTrue("$name $turn", turn.isAfter(now) && !turn.atZone(v.zone).isAfter(d.next.at)); assertTrue(name, !WidgetTurn.after(v, now).isAfter(now.plusMinutes(15)))
        }
    }

    @Test fun `after Isha it shows tomorrow's times and at Maghrib the Islamic day turns`() {
        val today = LocalDate.of(2027, 1, 2); val t = PrayerComputer.compute(today, panjim); fun d(m: Int) = WidgetDay(panjim, today.atStartOfDay().plusMinutes(m.toLong()))
        assertEquals(today, d(t.isha - 1).day); assertEquals(today.plusDays(1), d(t.isha).day); assertTrue(d(t.isha).all.none { q -> d(t.isha).past(q) })
        assertEquals(d(t.maghrib - 1).hijriDay + 1, d(t.maghrib).hijriDay); assertEquals(d(t.maghrib).running, d(t.maghrib).week[3].date)
        // Midnight turns only the other calendar.
        assertEquals(d(1439).hijriDay, d(1440).hijriDay); assertEquals("Sat, 2 January", d(1439).west); assertEquals("Sun, 3 January", d(1440).west)
        assertEquals(today.plusDays(1).atStartOfDay(), WidgetDay.turn(panjim, today.atTime(23, 59)))
    }

    @Test fun `a makruh time is named while it lasts`() {
        val today = LocalDate.of(2027, 1, 2); val z = WidgetDay(panjim, today.atTime(9, 0)).makruh
        for (q in z) { assertTrue(WidgetDay(panjim, today.atStartOfDay().plusMinutes(q.from.toLong())).ahead!!.holds(q.from)); assertTrue(WidgetDay(panjim, today.atStartOfDay().plusMinutes(q.from - 1L)).ahead == q) }
        assertEquals(null, WidgetDay(panjim, today.atStartOfDay().plusMinutes(z.last().to.toLong())).ahead)
        for (q in z) assertEquals(today.atStartOfDay().plusMinutes(q.from.toLong()), WidgetDay.turn(panjim, today.atStartOfDay().plusMinutes(q.from - 1L)))
    }

    @Test fun `a new widget is told from one that has been there`() {
        val looks = WidgetLooks(context(), FullWidget::class.java); assertTrue(looks.fresh(41)); looks.met(41, now = 1_000_000); assertTrue(looks.fresh(41, now = 1_005_000)); looks.met(41, now = 1_090_000)
        assertTrue(!looks.fresh(41, now = 1_100_000)); looks.forget(intArrayOf(41)); assertTrue(looks.fresh(41))
    }

    /** Any app may open the page where a design is chosen, so it must not work for what is not Jantri's. */
    @Test fun `the design page closes for a widget that is not there`() {
        val page = Robolectric.buildActivity(WidgetDesignActivity::class.java, WidgetDesignActivity.intent(context(), 999)).create().get()
        assertTrue(page.isFinishing); assertEquals(Activity.RESULT_CANCELED, shadowOf(page).resultCode)
    }

    @Test fun theIslamicDateChangesAtMaghrib() {
        val day = java.time.LocalDate.of(2026, 12, 27); val s = Settings(); val m = com.anaskhan.jantri.core.PrayerComputer.compute(day, s).maghrib
        val before = WidgetWords.of(s, day.atTime((m - 1) / 60, (m - 1) % 60)).date; val after = WidgetWords.of(s, day.atTime(m / 60, m % 60)).date
        val morning = WidgetWords.of(s, day.plusDays(1).atTime(9, 0)).date
        org.junit.Assert.assertNotEquals(before, after); org.junit.Assert.assertEquals(morning, after)
    }

    @Test fun theEveOfRamadanSaysSo() {
        val s = Settings(); val first = com.anaskhan.jantri.core.HijriCalendar.start(1448, 9, s)
        org.junit.Assert.assertEquals("Ramadan tomorrow", WidgetWords.of(s, first.minusDays(1).atTime(12, 0)).ramadan)
        org.junit.Assert.assertEquals("First fast tomorrow", WidgetWords.of(s, first.minusDays(1).atTime(21, 0)).ramadan)
        org.junit.Assert.assertEquals("Ramadan day 1", WidgetWords.of(s, first.atTime(12, 0)).ramadan)
    }
}
