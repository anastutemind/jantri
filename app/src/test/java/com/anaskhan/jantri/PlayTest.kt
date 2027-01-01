package com.anaskhan.jantri

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.anaskhan.jantri.ui.Sfx
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlayTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private fun take(what: Sfx) = app.resources.getIdentifier(if (what == Sfx.EARTH) "turn_earth" else "play_${what.name.lowercase()}_1", "raw", app.packageName)

    /** Every switch in Settings has a recording behind it. */
    @Test fun everySwitchHasASound() {
        for (x in Sfx.entries) { assertTrue("$x", take(x) != 0); app.resources.openRawResource(take(x)).use { assertTrue("$x", it.readBytes().copyOf(4).contentEquals("OggS".toByteArray())) } }
    }
}
