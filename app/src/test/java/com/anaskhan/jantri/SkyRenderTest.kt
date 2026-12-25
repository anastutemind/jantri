package com.anaskhan.jantri

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.anaskhan.jantri.core.SkyDay
import com.anaskhan.jantri.ui.MoonRender
import com.anaskhan.jantri.ui.SkyRender
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** The painted view has to follow the real light: bright by day, dark by night, warm at the ends. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class SkyRenderTest {
    private val moon by lazy { MoonRender.moonTexture(ApplicationProvider.getApplicationContext<Application>().resources) }
    private fun view(date: LocalDate, minute: Int): Bitmap {
        val day = SkyDay.of(date, ZoneId.of("Asia/Kolkata"), 28.6, 77.2)
        val from = System.nanoTime()
        val b = SkyRender.moment(day, minute.toDouble(), 540, 28.6, 77.2, moon)
        println("view $minute took ${(System.nanoTime() - from) / 1_000_000} ms")
        val dir = File(System.getenv("JANTRI_SHOTS") ?: "build/screenshots").apply { mkdirs() }
        File(dir, "view-%s-%04d.png".format(date, minute)).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return b
    }
    private fun light(b: Bitmap): Double {
        var sum = 0.0; var n = 0
        for (y in 0 until b.height / 2 step 7) for (x in 0 until b.width step 7) { sum += Color.luminance(b.getPixel(x, y)); n++ }
        return sum / n
    }

    @Test fun lightFollowsTheSun() {
        val eve = LocalDate.of(2026, 12, 25)
        val v = listOf(120, 350, 390, 420, 436, 480, 740, 1000, 1045, 1065, 1090, 1260).associateWith { light(view(eve, it)) }
        println(v)
        assertTrue("noon is far brighter than night", v.getValue(740) > v.getValue(120) * 6)
        assertTrue("light grows through dawn", v.getValue(350) < v.getValue(420) && v.getValue(420) < v.getValue(480))
        assertTrue("light goes through dusk", v.getValue(1045) > v.getValue(1065) && v.getValue(1065) > v.getValue(1090))
    }

    @Test fun summerNoonFits() { view(LocalDate.of(2026, 6, 20), 740) }
    @Test fun crescentAtDusk() { view(LocalDate.of(2027, 2, 9), 1125) }
}
