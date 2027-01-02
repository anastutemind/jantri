package com.anaskhan.jantri.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.shadow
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

/** Where the user is, for pictures that turn to their place. */
val LocalPlaceNow = compositionLocalOf { 23.26 to 77.41 }
val LocalPage = compositionLocalOf<Page?> { null }

@Composable
internal fun page(): Page = LocalPage.current ?: Page(LocalConfiguration.current.screenHeightDp.dp, 0.dp)

/** Lettering on a picture: dark mist behind white words, pale mist behind dark ones, and nothing on plain stone. */
internal fun TextStyle.lifted(skin: Skin) = copy(shadow = skin.lift)
@Composable
internal fun TextStyle.lifted() = lifted(LocalSkin.current)

/** The still picture behind a page. */
@Composable
fun Backdrop(modifier: Modifier = Modifier) {
    val skin = LocalSkin.current; val dark = skin.dark
    Box(modifier.fillMaxSize().background(skin.base)) {
        Picture(
            when (skin.design) {
                Design.ZAMEEN -> if (dark) R.drawable.zameen_page else R.drawable.zameen_page_light
                Design.TASBIH -> if (dark) R.drawable.tasbih_cloth else R.drawable.tasbih_cloth_light
                Design.ZEENA -> if (dark) R.drawable.zeena_wall else R.drawable.zeena_wall_light
                Design.SAAYA -> if (dark) R.drawable.saaya_stone else R.drawable.saaya_stone_light
                Design.SAAHUL -> if (dark) R.drawable.saahul_wall else R.drawable.saahul_wall_light
            }, Modifier.fillMaxSize(), if (skin.design == Design.TASBIH) ContentScale.Crop else ContentScale.FillBounds, alpha = if (skin.design == Design.TASBIH && dark) 0.86f else 1f,
        )
    }
}

@Composable
internal fun Picture(@DrawableRes id: Int, modifier: Modifier, scale: ContentScale = ContentScale.Crop, align: Alignment = Alignment.TopCenter, alpha: Float = 1f, says: String? = null) =
    Image(painterResource(id), says, modifier, alignment = align, contentScale = scale, alpha = alpha)

private fun shade(skin: Skin) = if (skin.dark) Color.Black else skin.ink

/** A sheet lying on the picture. Everything that has to be read at length goes on one. */
@Composable
fun Panel(modifier: Modifier = Modifier, container: Color = MaterialTheme.colorScheme.surface, inside: Dp = 18.dp, gap: Dp = 6.dp, content: @Composable ColumnScope.() -> Unit) {
    val skin = LocalSkin.current; val shape = RoundedCornerShape(26.dp)
    // Over the Earth and the cloth a dark sheet lets a little of the picture through; on a wall or on stone it is a slab with a shadow.
    val clear = skin.dark && (skin.design == Design.ZAMEEN || skin.design == Design.TASBIH)
    Column(
        modifier.fillMaxWidth().padding(vertical = gap).then(if (clear) Modifier else Modifier.shadow(if (skin.dark) 5.dp else 3.dp, shape, ambientColor = shade(skin), spotColor = shade(skin)))
            .clip(shape).background(if (clear) container.copy(alpha = container.alpha * 0.90f) else container)
            .border(1.dp, if (skin.dark) Color.White.copy(alpha = if (clear) 0.10f else 0.06f) else skin.ink.copy(alpha = 0.06f), shape).padding(inside),
    ) { CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) { content() } }
}

/** A round button on a picture. */
@Composable
fun GlassButton(icon: ImageVector, says: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val skin = LocalSkin.current
    Box(
        modifier.size(48.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(2.dp).clip(CircleShape).background(skin.glass).border(1.dp, skin.rim, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, says, Modifier.size(22.dp), tint = skin.ink.copy(alpha = if (enabled) 1f else 0.4f)) }
}

/** Words on the picture's own glass; the one that is on is filled. */
@Composable
internal fun GlassChip(text: String, on: Boolean, modifier: Modifier = Modifier, tight: Boolean = false, onClick: () -> Unit) {
    val skin = LocalSkin.current; val shape = RoundedCornerShape(22.dp)
    Box(
        modifier.clip(shape).background(if (on) skin.on else skin.glass).border(1.dp, if (on) Color.Transparent else skin.rim, shape)
            .clickable(role = Role.Tab, onClick = onClick).semantics { this[androidx.compose.ui.semantics.SemanticsProperties.Selected] = on }.padding(horizontal = if (tight) 6.dp else 17.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) { Fit { Text(text, style = MaterialTheme.typography.titleSmall, color = if (on) skin.onInk else skin.ink, maxLines = 1, softWrap = false) } }
}

/** The colour of a makruh time, always with diagonal strokes, so it can be told apart without seeing the colour. */
@Composable
internal fun Modifier.makruh(shape: RoundedCornerShape = RoundedCornerShape(12.dp)): Modifier {
    val skin = LocalSkin.current
    return clip(shape).drawBehind {
        drawRect(Brush.horizontalGradient(listOf(skin.makruhFrom, skin.makruhTo)))
        val step = 7.dp.toPx(); val line = Color(0xFFFFC09A).copy(alpha = 0.18f); var x = -size.height
        while (x < size.width) { drawLine(line, Offset(x, size.height), Offset(x + size.height, 0f), 1.5.dp.toPx()); x += step }
    }.border(1.dp, Color(0xFFFFC79A).copy(alpha = if (skin.dark) 0.28f else 0f), shape)
}

@Composable
internal fun MakruhTag(text: String, modifier: Modifier = Modifier, size: Float = 12.5f) = Text(
    text, modifier.makruh().padding(horizontal = 8.dp, vertical = 2.dp), color = Color.White, maxLines = 1, softWrap = false,
    style = MaterialTheme.typography.labelLarge.copy(fontSize = size.sp, lineHeight = (size * 1.4f).sp, letterSpacing = (-0.1).sp),
)

/** Figures that change every second. Each has a place of its own width, so the rest never shift. */
@Composable
internal fun Figures(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = LocalSkin.current.ink) {
    val measurer = rememberTextMeasurer()
    val wide = androidx.compose.runtime.remember(style) { "0123456789".maxOf { measurer.measure(it.toString(), style).size.width } }
    val cell = with(androidx.compose.ui.platform.LocalDensity.current) { (wide * when (LocalSkin.current.design) { Design.ZAMEEN -> 0.955f; Design.TASBIH -> 0.94f; else -> 0.97f }).toDp() }
    Row(modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }, horizontalArrangement = Arrangement.Start) {
        text.forEach { c ->
            if (c.isDigit()) Box(Modifier.width(cell).wrapContentWidth(unbounded = true)) { Text(c.toString(), style = style, color = color, maxLines = 1, softWrap = false) }
            else Text(c.toString(), style = style, color = color, maxLines = 1, softWrap = false)
        }
    }
}

/** The large figures of a design. */
@Composable
internal fun figures(size: Float): TextStyle {
    val skin = LocalSkin.current; val face = MaterialTheme.typography.displaySmall
    fun set(family: androidx.compose.ui.text.font.FontFamily?, part: Float, tight: Float) = TextStyle(fontFamily = family, fontWeight = skin.light, fontSize = (size * part).sp, lineHeight = (size * part * 1.02f).sp, letterSpacing = (-size * part * tight).sp, fontFeatureSettings = "tnum")
    return when (skin.design) {
        Design.TASBIH -> set(Fraunces, 0.84f, 0.02f).copy(fontWeight = FontWeight.SemiBold)
        Design.ZAMEEN -> face.copy(fontSize = size.sp, lineHeight = (size * 0.98f).sp, fontWeight = skin.light, letterSpacing = (-size * 0.035f).sp).lifted()
        Design.ZEENA -> set(face.fontFamily, 1f, 0.045f)
        Design.SAAYA -> set(face.fontFamily, 1.02f, 0.03f)
        Design.SAAHUL -> set(face.fontFamily, 1f, 0.045f)
    }
}

/** A line of small words over a picture. */
@Composable
internal fun Note(text: String, modifier: Modifier = Modifier, strong: Boolean = false, color: Color = if (strong) LocalSkin.current.ink else LocalSkin.current.soft) =
    Text(text, modifier.even(), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (strong) FontWeight.SemiBold else null).lifted(), color = color)

/** Where the light and dark switch stands on every page: at the right end of the first line, [TOP] under the clock and battery. */
internal val TOP = 4.dp

/** The first line of a page. Whatever else is on it, the switch is last and always in the same spot. */
@Composable
internal fun TopLine(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth().padding(top = TOP).heightIn(min = 48.dp), verticalAlignment = Alignment.Top) {
        Row(Modifier.weight(1f).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, content = content); ThemeButton()
    }
