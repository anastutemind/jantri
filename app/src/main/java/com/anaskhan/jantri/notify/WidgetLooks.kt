package com.anaskhan.jantri.notify

import android.content.Context
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.Look
import com.anaskhan.jantri.core.Settings

/** What one widget was asked to wear, whatever the app itself wears. */
data class WidgetLook(val design: Design, val look: Look) {
    fun on(s: Settings) = s.copy(design = design, look = look)
}

/**
 * The choice made for each widget of one [kind] on the home screen. One with none, as all were at first, goes with the app.
 * Kinds are kept apart because on a new phone each is given its new numbers in turn, and one's new may be another's old.
 */
class WidgetLooks(context: Context, private val kind: Class<*>) {
    private val prefs = context.getSharedPreferences("widget_looks", Context.MODE_PRIVATE)
    private fun key(id: Int) = "${kind.simpleName} $id"

    fun of(id: Int): WidgetLook? = prefs.getString(key(id), null)?.split(" ")?.let { kept ->
        val design = Design.entries.find { it.name == kept[0] } ?: return null
        WidgetLook(design, Look.entries.find { it.name == kept.getOrNull(1) } ?: Look.SYSTEM)
    }

    /** Null puts the widget back with the app. */
    fun keep(id: Int, choice: WidgetLook?) = prefs.edit().apply { if (choice == null) remove(key(id)) else putString(key(id), "${choice.design.name} ${choice.look.name}") }.apply()

    /** A widget was drawn: the first time is remembered. */
    fun met(id: Int, now: Long = System.currentTimeMillis()) { if (!prefs.contains("${key(id)} since")) prefs.edit().putLong("${key(id)} since", now).apply() }
    /** Whether the widget is only now being put on the home screen, rather than changed there later. */
    fun fresh(id: Int, now: Long = System.currentTimeMillis()) = now - prefs.getLong("${key(id)} since", now) < 15_000

    fun forget(ids: IntArray) = prefs.edit().apply { ids.forEach { remove(key(it)); remove("${key(it)} since") } }.apply()

    /** On a new phone the widgets come back under other numbers. */
    fun move(old: IntArray, new: IntArray) {
        val kept = old.map { prefs.getString(key(it), null) }
        prefs.edit().apply { old.forEach { remove(key(it)) }; new.forEachIndexed { i, id -> kept.getOrNull(i)?.let { putString(key(id), it) } } }.apply()
    }
}
