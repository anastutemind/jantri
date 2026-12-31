package com.anaskhan.jantri.notify

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import com.anaskhan.jantri.core.Store
import com.anaskhan.jantri.ui.AlarmScreen
import com.anaskhan.jantri.ui.JantriTheme
import com.anaskhan.jantri.ui.skinOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The alarm itself: over the lock screen, with the screen lit. Android opens it from the alert's
 * full-screen intent when the phone is locked or idle; while the phone is in use it shows a ringing
 * banner instead, and tapping that opens this.
 */
class AlarmActivity : ComponentActivity() {

    private var kind by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true); setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        kind = intent.getStringExtra(Scheduler.EXTRA_KIND).orEmpty()
        val settings = Store(this).load()
        // The alarm wears the same design as the app, light or dark.
        val dark = WidgetArt(this, settings).dark; val clear = android.graphics.Color.TRANSPARENT; val bars = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        enableEdgeToEdge(bars, bars); window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(skinOf(settings.design, dark).base.toArgb()))
        setContent {
            JantriTheme(dark = dark, design = settings.design) {
                val ringing by ringing.collectAsStateWithLifecycle()
                // Stopped from the notification, or rung out.
                LaunchedEffect(ringing) { if (ringing == null) finish() }
                LaunchedEffect(kind) { delay(Notifications.RING_MS); stop(this@AlarmActivity, kind) }
                AlarmScreen(kind, settings, onStop = { stop(this, kind) }, onSnooze = { snooze(this, kind) })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        kind = intent.getStringExtra(Scheduler.EXTRA_KIND).orEmpty()
    }

    /** A volume key hushes the sound and leaves the alarm on show, as phone alarms do. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            Notifications.cancel(this, kind)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        /** The alert that is ringing now, so the notification and this screen agree. */
        val ringing = MutableStateFlow<String?>(null)

        fun intent(context: Context, kind: String): Intent = Intent(context, AlarmActivity::class.java)
            .putExtra(Scheduler.EXTRA_KIND, kind).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)

        fun stop(context: Context, kind: String) {
            Notifications.cancel(context, kind)
            ringing.value = null
        }

        fun snooze(context: Context, kind: String) {
            stop(context, kind)
            Scheduler.ringIn(context, kind, Scheduler.SNOOZE_MINUTES * 60_000L)
        }

    }
}
