package com.anaskhan.jantri.notify

import android.app.Activity
import android.app.UiModeManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import com.anaskhan.jantri.core.Look
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.core.Store
import com.anaskhan.jantri.ui.JantriTheme
import com.anaskhan.jantri.ui.PlacedWidget
import com.anaskhan.jantri.ui.PlacedWidgets
import com.anaskhan.jantri.ui.WidgetDesignPage
import com.anaskhan.jantri.ui.skinOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

/**
 * Chooses what one widget wears. The home screen opens it when a widget is put down or when it is held and changed, and
 * so does the app's own list of widgets. Left without saving, everything stays as it was.
 */
class WidgetDesignActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID); val answer = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(Activity.RESULT_CANCELED, answer)
        // Any app may open this page, so it only works for a widget that is there and is Jantri's.
        val widget = PictureWidget.of(this, id) ?: return finish()
        val s = Store(this).load(); val looks = WidgetLooks(this, widget.javaClass); val size = widget.room(AppWidgetManager.getInstance(this).getAppWidgetOptions(id)); val fresh = looks.fresh(id)
        val dark = WidgetArt(this, s).dark; val clear = android.graphics.Color.TRANSPARENT; val bars = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        enableEdgeToEdge(bars, bars); window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(skinOf(s.design, dark).base.toArgb()))
        setContent {
            JantriTheme(dark = dark, design = s.design) {
                WidgetDesignPage(s, size, looks.of(id), fresh, phoneDark(this, s), WindowInsets.safeDrawing.asPaddingValues(), onBack = ::finish, onKeep = { look ->
                    looks.keep(id, look); PictureWidget.redraw(this, widget, id); setResult(Activity.RESULT_OK, answer); finish()
                }) { shown -> Preview(widget, shown, size) }
            }
        }
    }

    /** The widget itself, as the home screen will have it, with its counter running. */
    @Composable
    private fun Preview(widget: PictureWidget, s: Settings, size: Pair<Int, Int>) {
        val views by produceState<RemoteViews?>(null, s) { value = withContext(Dispatchers.Default) { runCatching { widget.views(this@WidgetDesignActivity, s, size.first, size.second, LocalDateTime.now(s.zone)) }.getOrNull() } }
        AndroidView({ FrameLayout(it) }, Modifier.fillMaxSize()) { frame ->
            val v = views ?: return@AndroidView; if (frame.tag === v) return@AndroidView
            // It is looked at, not pressed: a tap would leave the page for the app.
            val made = v.apply(this, frame).apply { setOnClickListener(null); isClickable = false }; frame.removeAllViews(); frame.addView(made); frame.tag = v
        }
    }

    companion object {
        fun intent(context: Context, id: Int): Intent = Intent(context, WidgetDesignActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)

        /** Whether the phone itself is dark. Where the app is set to light or dark it is told only its own, so the phone is asked. */
        private fun phoneDark(context: Context, s: Settings): Boolean {
            val told = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            if (s.look == Look.SYSTEM || Build.VERSION.SDK_INT < 31) return told
            return when (context.getSystemService(UiModeManager::class.java).nightMode) { UiModeManager.MODE_NIGHT_YES -> true; UiModeManager.MODE_NIGHT_NO -> false; else -> told }
        }
    }
}

/** The widgets on the home screen, for the app's own list of them. */
class WidgetsHere(private val context: Context, private val offer: () -> Unit) : PlacedWidgets {
    override fun all() = PictureWidget.all.flatMap { w -> val looks = WidgetLooks(context, w.javaClass); PictureWidget.ids(context, w).map { PlacedWidget(it, w.kind.title, looks.of(it)) } }
    override fun open(id: Int) = context.startActivity(WidgetDesignActivity.intent(context, id))
    override fun add() = offer()
}
