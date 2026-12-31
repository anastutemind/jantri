package com.anaskhan.jantri.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Design

/** The room a page has: the whole window, less what the bar of tabs covers at its foot. */
class Page(val height: Dp, val bar: Dp)

val LocalPage = compositionLocalOf<Page?> { null }

@Composable
internal fun page(): Page = LocalPage.current ?: Page(LocalConfiguration.current.screenHeightDp.dp, 0.dp)

/** Lettering that lies on a picture carries a soft shade of its own, so no cloud or petal swallows it. */
internal val onPicture = Shadow(Color.Black.copy(alpha = 0.62f), Offset(0f, 2f), 9f)
internal fun TextStyle.lifted() = copy(shadow = onPicture)

/** The still picture behind a page. */
@Composable
fun Backdrop(kind: Int, modifier: Modifier = Modifier) {
    val skin = LocalSkin.current; val sky = skin.sky
    if (skin.bare) return Box(modifier.fillMaxSize().background(skin.base)) {
        Picture(if (skin.design == Design.TASBIH) R.drawable.tasbih_cloth else R.drawable.zameen_page, Modifier.fillMaxSize(), alpha = if (skin.design == Design.TASBIH) 0.86f else 1f)
    }
    val picture = if (sky) when (kind) { 2 -> R.drawable.aasman_night; 4 -> R.drawable.aasman_page; else -> R.drawable.aasman_night } else R.drawable.bagh_page
    Box(modifier.fillMaxSize().background(Color(if (sky) 0xFF04081C else 0xFF050B08))) {
        Picture(picture, Modifier.fillMaxSize())
        if (!sky) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x3306100A), Color(0x4D06100A), Color(0xB3050B08)))))
    }
}

@Composable
internal fun Picture(@DrawableRes id: Int, modifier: Modifier, scale: ContentScale = ContentScale.Crop, align: Alignment = Alignment.TopCenter, alpha: Float = 1f, says: String? = null) =
    Image(painterResource(id), says, modifier, alignment = align, contentScale = scale, alpha = alpha)

/** A sheet lying on the picture. Everything that has to be read at length goes on one. */
@Composable
fun Panel(modifier: Modifier = Modifier, container: Color = MaterialTheme.colorScheme.surface, inside: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    val scene = LocalScene.current; val shape = RoundedCornerShape(26.dp)
    Column(
        modifier.fillMaxWidth().padding(vertical = 6.dp).clip(shape).background(if (scene.dark) container.copy(alpha = container.alpha * 0.90f) else container)
            .border(1.dp, if (scene.dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.05f), shape).padding(inside),
    ) { CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) { content() } }
}

/** A round button on a picture. */
@Composable
fun GlassButton(icon: ImageVector, says: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val skin = LocalSkin.current
    Box(
        modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).padding(2.dp).clip(CircleShape).background(skin.glass).border(1.dp, skin.rim, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, says, Modifier.size(22.dp), tint = skin.ink) }
}

/** Words on the picture's own glass; the one that is on is filled. */
@Composable
internal fun GlassChip(text: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val skin = LocalSkin.current; val shape = RoundedCornerShape(22.dp)
    Box(
        modifier.clip(shape).background(if (on) skin.on else skin.glass).border(1.dp, if (on) Color.Transparent else skin.rim, shape)
            .clickable(role = Role.Tab, onClick = onClick).semantics { this[androidx.compose.ui.semantics.SemanticsProperties.Selected] = on }.padding(horizontal = 17.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.titleSmall, color = if (on) skin.onInk else skin.ink, maxLines = 1) }
}

/** The colour of a makruh time, always with diagonal strokes, so it can be told apart without seeing the colour. */
@Composable
internal fun Modifier.makruh(shape: RoundedCornerShape = RoundedCornerShape(12.dp)): Modifier {
    val skin = LocalSkin.current
    return clip(shape).drawBehind {
        drawRect(Brush.horizontalGradient(listOf(skin.makruhFrom, skin.makruhTo)))
        val step = 7.dp.toPx(); val line = Color(0xFFFFB07A).copy(alpha = 0.17f); var x = -size.height
        while (x < size.width) { drawLine(line, Offset(x, size.height), Offset(x + size.height, 0f), 1.5.dp.toPx()); x += step }
    }.border(1.dp, Color(0xFFFFC79A).copy(alpha = 0.28f), shape)
}

@Composable
internal fun MakruhTag(text: String, modifier: Modifier = Modifier, size: Float = 12.5f) = Text(
    text, modifier.makruh().padding(horizontal = 8.dp, vertical = 2.dp), color = Color.White, maxLines = 1, softWrap = false,
    style = MaterialTheme.typography.labelLarge.copy(fontSize = size.sp, lineHeight = (size * 1.4f).sp, letterSpacing = (-0.1).sp),
)

/** A bell that is on is filled; one that is off is crossed out. */
@Composable
internal fun Bell(on: Boolean, name: String, modifier: Modifier = Modifier, round: Boolean = LocalSkin.current.design == Design.BAGH, onClick: () -> Unit) {
    val skin = LocalSkin.current
    Box(
        modifier.clickable(role = Role.Switch, onClickLabel = if (on) "Turn off the alert for $name" else "Turn on the alert for $name", onClick = onClick)
            .semantics { contentDescription = "Alert for $name, ${if (on) "on" else "off"}" },
        contentAlignment = Alignment.Center,
    ) {
        val icon = if (on) Icons.Filled.Notifications else Icons.Outlined.NotificationsOff
        if (round) Box(
            Modifier.size(29.dp).then(if (on) Modifier.background(skin.bell, CircleShape) else Modifier.border(1.5.dp, skin.ink.copy(alpha = 0.55f), CircleShape)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, Modifier.size(17.dp), tint = if (on) skin.bellInk else skin.ink) }
        else Icon(icon, null, Modifier.size(18.dp), tint = skin.ink.copy(alpha = if (on) 1f else 0.72f))
    }
}

/** Figures that change every second. Each has a place of its own width, so the rest never shift. */
@Composable
internal fun Figures(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = LocalSkin.current.ink) {
    val measurer = rememberTextMeasurer()
    val wide = androidx.compose.runtime.remember(style) { "0123456789".maxOf { measurer.measure(it.toString(), style).size.width } }
    val cell = with(androidx.compose.ui.platform.LocalDensity.current) { (wide * when (LocalSkin.current.design) { Design.BAGH -> 0.93f; Design.AASMAN -> 0.98f; Design.ZAMEEN -> 0.955f; Design.TASBIH -> 0.94f }).toDp() }
    Row(modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }, horizontalArrangement = Arrangement.Start) {
        text.forEach { c ->
            if (c.isDigit()) Box(Modifier.width(cell).wrapContentWidth(unbounded = true)) { Text(c.toString(), style = style, color = color, maxLines = 1, softWrap = false) }
            else Text(c.toString(), style = style, color = color, maxLines = 1, softWrap = false)
        }
    }
}

/** The large thin figures of a design. */
@Composable
internal fun figures(size: Float): TextStyle {
    val skin = LocalSkin.current
    if (skin.design == Design.TASBIH) return TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.SemiBold, fontSize = (size * 0.84f).sp, lineHeight = (size * 0.86f).sp, letterSpacing = (-size * 0.016f).sp)
    return MaterialTheme.typography.displaySmall.copy(fontSize = size.sp, lineHeight = (size * 0.98f).sp, fontWeight = skin.light, letterSpacing = (-size * 0.035f).sp).lifted()
}

/** A line of small words over a picture. */
@Composable
internal fun Note(text: String, modifier: Modifier = Modifier, strong: Boolean = false, color: Color = if (strong) LocalSkin.current.ink else LocalSkin.current.soft) =
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (strong) FontWeight.SemiBold else null).lifted(), color = color)
