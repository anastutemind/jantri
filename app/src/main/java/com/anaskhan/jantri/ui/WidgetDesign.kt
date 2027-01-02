package com.anaskhan.jantri.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.anaskhan.jantri.core.Design
import com.anaskhan.jantri.core.Look
import com.anaskhan.jantri.core.Settings
import com.anaskhan.jantri.notify.WidgetArt
import com.anaskhan.jantri.notify.WidgetKind
import com.anaskhan.jantri.notify.WidgetLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

/** One widget on the home screen: its number, its name and what was chosen for it. */
data class PlacedWidget(val id: Int, val title: String, val look: WidgetLook?)
/** What the list of widgets can ask of the phone. */
interface PlacedWidgets { fun all(): List<PlacedWidget>; fun open(id: Int); fun add() }
val LocalWidgets = staticCompositionLocalOf<PlacedWidgets?> { null }

private val lights = listOf("As the phone", "Light", "Dark")

/** Lets large text grow no further than [most] times, where a line has only so much room. */
@Composable
private fun TextStyle.held(most: Float): TextStyle { val now = LocalDensity.current.fontScale; return if (now <= most) this else copy(fontSize = fontSize * (most / now), lineHeight = lineHeight * (most / now)) }

/** The widgets on the home screen and the design of each. */
@Composable
internal fun WidgetsPanel() {
    val here = LocalWidgets.current ?: return; val type = MaterialTheme.typography
    var placed by remember { mutableStateOf(emptyList<PlacedWidget>()) }; LifecycleResumeEffect(here) { placed = here.all(); onPauseOrDispose { } }
    Panel {
        Text("Widgets", style = type.titleMedium)
        Text(if (placed.isEmpty()) "You have none on your home screen yet. Each can have a design of its own." else "Tap one to give it a design of its own.", Modifier.even(), style = type.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        placed.forEach { w -> SettingRow(w.title, w.look?.let { "${it.design.label}, ${lights[it.look.ordinal].lowercase()}" } ?: "Same as the app", onClick = { here.open(w.id) }) }
        Link("Add a widget", onClick = here::add)
    }
}

/**
 * The design of one widget, [size] dp on the home screen. [preview] shows it as it would be there, and [dark] says whether
 * the phone itself is dark. [fresh] is a widget that is only now being put down.
 */
@Composable
internal fun WidgetDesignPage(app: Settings, size: Pair<Int, Int>, start: WidgetLook?, fresh: Boolean, dark: Boolean, room: PaddingValues, onBack: () -> Unit, onKeep: (WidgetLook?) -> Unit, preview: @Composable (Settings) -> Unit) {
    var same by rememberSaveable { mutableStateOf(start == null) }; var picked by rememberSaveable { mutableStateOf(start?.design ?: app.design) }; var lit by rememberSaveable { mutableStateOf(start?.look ?: app.look) }
    val design = if (same) app.design else picked; val look = if (same) app.look else lit
    // The first choice made here starts from what the app wears.
    fun choose(d: Design = design, l: Look = look) { picked = d; lit = l; same = false }
    val night = if (look == Look.SYSTEM) dark else look == Look.DARK; val shown = app.copy(design = design, look = if (night) Look.DARK else Look.LIGHT)
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val context = LocalContext.current
    val faces by produceState(emptyMap<Design, ImageBitmap>(), night) {
        val at = LocalDateTime.now(app.zone)
        for (d in listOf(design) + (Design.entries - design)) { withContext(Dispatchers.Default) { runCatching { WidgetArt(context, app.copy(design = d, look = if (night) Look.DARK else Look.LIGHT)).draw(WidgetKind.FULL, WidgetKind.FULL.w, WidgetKind.FULL.h, at, still = true, density = 1.25f).picture.asImageBitmap() }.getOrNull() }?.let { value = value + (d to it) } }
    }
    Box(Modifier.fillMaxSize()) {
        Backdrop()
        BoxWithConstraints(Modifier.fillMaxSize().padding(room), contentAlignment = Alignment.TopCenter) {
            // The widget gets whatever height the choices leave it, and on a low screen the page scrolls.
            val words = LocalDensity.current.fontScale.coerceAtLeast(1f); val high = (maxHeight - 236.dp - 190.dp * words).coerceIn(170.dp, 520.dp)
            Column(Modifier.widthIn(max = 560.dp).fillMaxSize().padding(horizontal = 16.dp)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Row(Modifier.fillMaxWidth().padding(top = TOP).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, Modifier.offset(x = (-8).dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = skin.ink) }
                        Text("Widget design", style = type.headlineLarge.held(1.2f).lifted(), color = skin.ink)
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 16.dp).height(high), contentAlignment = Alignment.Center) {
                        val (w, h) = size.first.dp to size.second.dp; val k = minOf(maxWidth / w, maxHeight / h, 1f); val shape = RoundedCornerShape(24.dp)
                        Box(Modifier.size(w * k, h * k), contentAlignment = Alignment.Center) { Box(Modifier.requiredSize(w, h).scale(k).shadow(10.dp, shape).background(skinOf(design, night).base, shape).clip(shape)) { preview(shown) } }
                    }
                    Panel(inside = 0.dp, gap = 0.dp) { Box(Modifier.padding(horizontal = 18.dp, vertical = 3.dp)) { ToggleRow("Same as the app", null, same) { same = it } } }
                    Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Design.entries.forEach { d ->
                            val on = d == design; val round = RoundedCornerShape(10.dp); val gap = 4.dp
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(role = Role.RadioButton) { choose(d) }.semantics { selected = on; contentDescription = d.title }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.border(if (on) 2.dp else 0.dp, if (on) skin.key else Color.Transparent, RoundedCornerShape(10.dp + gap)).padding(gap)) {
                                    Box(Modifier.fillMaxWidth().aspectRatio(344f / 500f).clip(round).background(skinOf(d, night).base).border(1.dp, skin.rim, round)) { faces[d]?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.High) } }
                                }
                                Fit(Modifier.padding(top = 4.dp, bottom = 4.dp)) { Text(d.label, style = type.labelLarge.held(1.1f).lifted(), color = if (on) skin.accent else skin.ink, maxLines = 1, softWrap = false) }
                            }
                        }
                    }
                    Choice(lights, look.ordinal, Modifier.fillMaxWidth().padding(top = 12.dp)) { choose(l = Look.entries[it]) }
                    Spacer(Modifier.height(14.dp))
                }
                Button(onClick = { onKeep(if (same) null else WidgetLook(picked, lit)) }, Modifier.fillMaxWidth().padding(bottom = 14.dp).heightIn(min = 54.dp), shape = RoundedCornerShape(22.dp)) { Text(if (fresh) "Add widget" else "Save", style = type.titleMedium) }
            }
        }
    }
}
