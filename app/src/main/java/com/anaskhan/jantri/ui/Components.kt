package com.anaskhan.jantri.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun SectionCard(
    title: String? = null,
    subtitle: String? = null,
    container: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    Panel(container = container) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
            }
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
            }
            content()
    }
}

@Composable
fun SettingRow(
    title: String,
    value: String = "",
    description: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (description != null) {
                Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        if (trailing != null) trailing() else Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun ToggleRow(title: String, description: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 14.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (description != null) {
                Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun Stepper(
    label: String,
    value: Int,
    onChange: (Int) -> Unit,
    range: IntRange = -60..60,
    suffix: String = "min",
    /** What the number comes to, such as the time it gives. */
    detail: String? = null,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        StepButton(up = false, enabled = value > range.first) { onChange(value - 1) }
        Box(Modifier.width(76.dp), contentAlignment = Alignment.Center) {
            Fit(Modifier.padding(horizontal = 4.dp)) { Text(
                if (value == 0) "0 $suffix" else "${if (value > 0) "+" else ""}$value $suffix",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1, softWrap = false,
                color = if (value == 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
            ) }
        }
        StepButton(up = true, enabled = value < range.last) { onChange(value + 1) }
    }
}

@Composable
internal fun StepButton(up: Boolean, enabled: Boolean, says: String = if (up) "Increase" else "Decrease", onClick: () -> Unit) {
    Box(
        Modifier
            .size(46.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(if (enabled) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (up) Icons.Filled.Add else Icons.Filled.Remove,
            contentDescription = says,
            modifier = Modifier.size(18.dp),
            tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
        )
    }
}

@Composable
fun Chip(
    text: String,
    color: Color = MaterialTheme.colorScheme.primaryContainer,
    textColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = textColor)
    }
}

/** One line that is never cut: where large letters have no room for it, it gets just as much smaller as it must. */
@Composable
internal fun Fit(modifier: Modifier = Modifier, content: @Composable () -> Unit) = Layout(content, modifier) { things, c ->
    val wide = things.first().maxIntrinsicWidth(Constraints.Infinity); val p = things.first().measure(Constraints()); val k = if (c.maxWidth < wide) c.maxWidth / wide.toFloat() else 1f
    layout((wide * k).roundToInt().coerceIn(c.minWidth, c.maxWidth), (p.height * k).roundToInt().coerceAtLeast(c.minHeight)) {
        p.placeWithLayer(0, 0) { scaleX = k; scaleY = k; transformOrigin = TransformOrigin(0f, 0f) }
    }
}

/** Words that may take several lines but are never broken inside one: where the longest has no room, all get just as much smaller as it must. */
@Composable
internal fun Whole(modifier: Modifier = Modifier, content: @Composable () -> Unit) = Layout(content, modifier) { things, c ->
    val word = things.first().minIntrinsicWidth(Constraints.Infinity); val k = if (c.maxWidth < word) c.maxWidth / word.toFloat() else 1f
    val p = things.first().measure(Constraints(maxWidth = if (k < 1f) word else c.maxWidth))
    layout((p.width * k).roundToInt().coerceIn(c.minWidth, c.maxWidth), (p.height * k).roundToInt().coerceAtLeast(c.minHeight)) {
        p.placeWithLayer(0, 0) { scaleX = k; scaleY = k; transformOrigin = TransformOrigin(0f, 0f) }
    }
}

/** A few options side by side, one of them on. */
@Composable
fun Choice(options: List<String>, selected: Int, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier.clip(RoundedCornerShape(22.dp)).background(scheme.surfaceVariant).padding(4.dp)) {
        options.forEachIndexed { i, text ->
            val on = i == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                    .background(if (on) scheme.primary else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onPick(i) }
                    .semantics { this.selected = on }
                    .padding(horizontal = 6.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) { Fit { Text(text, style = MaterialTheme.typography.labelLarge, color = if (on) scheme.onPrimary else scheme.onSurfaceVariant, maxLines = 1, softWrap = false) } }
        }
    }
}

/** A word to press on a sheet. Its ground is 48 high, but the sheet's margin runs to the word itself. */
@Composable
internal fun Link(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, ink: Color = MaterialTheme.colorScheme.primary, onClick: () -> Unit) = Box(
    modifier.padding(top = 12.dp).tuck(top = 14.dp, bottom = 14.dp, side = 10.dp).clip(RoundedCornerShape(14.dp)).clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 10.dp, vertical = 14.dp),
) { Text(text, style = MaterialTheme.typography.labelLarge, color = ink.copy(alpha = if (enabled) 1f else 0.5f)) }
