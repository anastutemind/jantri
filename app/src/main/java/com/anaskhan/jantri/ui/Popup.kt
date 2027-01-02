package com.anaskhan.jantri.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.anaskhan.jantri.core.Design

/** A pop-up in the design's own dress: its wall and its small object along the top, the question under them. */
@Composable
internal fun Popup(title: String, onDismiss: () -> Unit, yes: String, onYes: () -> Unit = onDismiss, no: String? = null, i: Int = 0, content: @Composable ColumnScope.() -> Unit) =
    Dialog(onDismissRequest = onDismiss) { PopupCard(title, yes, onYes, no, onDismiss, i, content) }

@Composable
internal fun PopupCard(title: String, yes: String, onYes: () -> Unit, no: String?, onNo: () -> Unit, i: Int = 0, content: @Composable ColumnScope.() -> Unit) {
    val skin = LocalSkin.current; val type = MaterialTheme.typography; val shape = RoundedCornerShape(28.dp)
    Column(Modifier.widthIn(max = 420.dp).fillMaxWidth().clip(shape).background(skin.sheet).border(1.dp, skin.rim, shape)) {
        Box(Modifier.fillMaxWidth().height(92.dp).clip(shape.copy(bottomStart = androidx.compose.foundation.shape.CornerSize(0.dp), bottomEnd = androidx.compose.foundation.shape.CornerSize(0.dp)))) {
            Backdrop()
            Ornament(i, Modifier.align(Alignment.TopEnd).offset(x = (-22).dp).size(width = 64.dp, height = if (skin.design == Design.ZEENA) 92.dp else 80.dp))
            Text(title, Modifier.align(Alignment.CenterStart).padding(start = 24.dp, end = 100.dp).semantics { heading() }, style = type.headlineSmall.lifted(), color = skin.ink)
        }
        Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.End) {
            if (no != null) TextButton(onNo) { Text(no, style = type.titleMedium, color = skin.ink) }
            TextButton(onYes) { Text(yes, style = type.titleMedium, color = MaterialTheme.colorScheme.primary) }
        }
    }
}

/** One of a list of answers, wide and tall enough for a thumb. */
@Composable
internal fun Pick(name: String, note: String? = null, onClick: () -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 2.dp, vertical = 9.dp), verticalArrangement = Arrangement.Center) {
    Text(name, style = MaterialTheme.typography.bodyLarge); if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The widgets there are, by name. */
@Composable
internal fun WidgetChooser(names: List<String>, onDismiss: () -> Unit, onPick: (Int) -> Unit) = Popup("Add a widget", onDismiss, "Cancel") {
    Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) { names.forEachIndexed { i, n -> Pick(n) { onPick(i) } } }
}

/**
 * Keeps a line or two of words from ending on a single one: the words are set as narrow as they can be without taking
 * another line. Long paragraphs give up only a little width.
 */
internal fun Modifier.even(): Modifier = layout { words, limits ->
    var wide = limits.maxWidth
    if (limits.hasBoundedWidth && words.maxIntrinsicWidth(Constraints.Infinity) > wide) {
        val tall = words.minIntrinsicHeight(wide); var low = if (tall > 4 * 24.dp.roundToPx()) (wide * 0.86f).toInt() else wide / 2
        low = low.coerceAtLeast(minOf(wide, words.minIntrinsicWidth(Constraints.Infinity) - 1)) // never narrower than its longest word
        while (wide - low > 2) { val mid = (low + wide) / 2; if (words.minIntrinsicHeight(mid) > tall) low = mid else wide = mid }
    }
    val p = words.measure(if (wide == limits.maxWidth) limits else limits.copy(minWidth = 0, maxWidth = wide)); layout(p.width.coerceIn(limits.minWidth, limits.maxWidth), p.height) { p.place(0, 0) }
}
