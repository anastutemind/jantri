package com.anaskhan.jantri

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.anaskhan.jantri.ui.Sfx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlayTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private fun take(what: Sfx, n: Int) = app.resources.getIdentifier("play_${what.name.lowercase()}_$n", "raw", app.packageName)

    /** Every switch in Settings has a recording behind it, and a sound with no recording has no switch. */
    @Test fun everySwitchHasASound() {
        for (x in Sfx.entries) assertEquals("$x", x in Sfx.heard, take(x, 1) != 0)
        for (x in Sfx.heard) app.resources.openRawResource(take(x, 1)).use { assertTrue("$x", it.readBytes().copyOf(4).contentEquals("OggS".toByteArray())) }
    }
}
