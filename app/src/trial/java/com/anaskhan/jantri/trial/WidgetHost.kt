package com.anaskhan.jantri.trial

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.FrameLayout

/** A bare home screen for the checks: puts widgets at the places and sizes asked for. board = "Kind,x,y,w,h,DESIGN,LOOK;..." */
class WidgetHost : Activity() {
    private val host by lazy { AppWidgetHost(applicationContext, 77) }
    override fun onCreate(b: Bundle?) { super.onCreate(b); show(intent) }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); show(i) }
    override fun onStart() { super.onStart(); host.startListening() }
    override fun onStop() { super.onStop(); host.stopListening() }

    /** What the widgets say to someone who can't see them, written to the log: a running counter keeps the usual tool from reading the screen. */
    private fun words(v: android.view.View): List<String> = listOfNotNull(v.contentDescription?.toString()) + (if (v is android.view.ViewGroup) (0 until v.childCount).flatMap { words(v.getChildAt(it)) } else emptyList())
    private val tell = object : Runnable {
        override fun run() { Log.i("WidgetHost", "WORDS " + words(window.decorView).joinToString(" | ")); window.decorView.postDelayed(this, 4000) }
    }
    override fun onResume() { super.onResume(); window.decorView.removeCallbacks(tell); window.decorView.postDelayed(tell, 2000) }
    override fun onPause() { super.onPause(); window.decorView.removeCallbacks(tell) }

    private fun show(i: Intent) {
        window.decorView.systemUiVisibility = 0x1706
        val m = AppWidgetManager.getInstance(this); val dp = resources.displayMetrics.density; val kept = getSharedPreferences("host", Context.MODE_PRIVATE)
        val page = FrameLayout(this).apply { setBackgroundColor(0xFF7D8792.toInt()) }; setContentView(page)
        i.getStringExtra("board").orEmpty().split(";").filter { it.isNotEmpty() }.forEachIndexed { n, line ->
            val (kind, x, y, w, h) = line.split(","); val design = line.split(",").getOrNull(5).orEmpty(); val look = line.split(",").getOrNull(6).orEmpty()
            val key = "$n ${line.substringBefore(",")}"; val who = ComponentName(packageName, (i.getStringExtra("pack") ?: "com.anaskhan.jantri.notify") + "." + kind)
            val size = Bundle().apply { putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w.toInt()); putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w.toInt()); putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h.toInt()); putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h.toInt()) }
            var id = kept.getInt(key, 0); val fresh = id == 0 || m.getAppWidgetInfo(id) == null
            if (fresh) id = host.allocateAppWidgetId()
            if (design.isNotEmpty()) getSharedPreferences("widget_looks", Context.MODE_PRIVATE).edit().putString("$kind $id", "$design $look").commit()
            if (fresh) { if (!m.bindAppWidgetIdIfAllowed(id, who, size)) { Log.e("WidgetHost", "REFUSED $who"); return@forEachIndexed }; kept.edit().putInt(key, id).commit() } else m.updateAppWidgetOptions(id, size)
            val v = host.createView(this, id, m.getAppWidgetInfo(id)); v.setPadding(0, 0, 0, 0); v.addOnLayoutChangeListener { w0, _, _, _, _, _, _, _, _ -> if (w0.paddingLeft != 0) w0.post { w0.setPadding(0, 0, 0, 0) } }
            page.addView(v, FrameLayout.LayoutParams((w.toInt() * dp).toInt(), (h.toInt() * dp).toInt()).apply { leftMargin = (x.toInt() * dp).toInt(); topMargin = (y.toInt() * dp).toInt() })
            Log.i("WidgetHost", "PLACED $kind $id")
        }
    }
}
