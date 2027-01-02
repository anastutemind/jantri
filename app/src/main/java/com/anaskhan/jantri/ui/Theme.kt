package com.anaskhan.jantri.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.anaskhan.jantri.R
import com.anaskhan.jantri.core.Design
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp

val JantriGold = Color(0xFFC9A227)
val JantriGoldLight = Color(0xFFEBC873)

/**
 * Everything a design paints with, once for the dark and once for the light. Every page, sheet, button, dialog and
 * widget takes its colours from here and nowhere else, so nothing can be left behind when the switch is pressed.
 */
class Skin(
    val design: Design, val dark: Boolean,
    /** Words on the picture and on the sheets, and the quieter ones beside them. */
    val ink: Color, val soft: Color,
    /** What is on or comes next, where it stands on the picture. */
    val accent: Color,
    /** The same on a sheet: buttons, switches, chosen things, and the words on them. */
    val key: Color, val onKey: Color,
    /** The page itself, and the bed the tabs stand on. */
    val base: Color, val foot: Color,
    val sheet: Color, val field: Color, val line: Color, val edge: Color, val tint: Color, val onTint: Color,
    val glass: Color,
    /** Makruh in words, on the picture and on a sheet; never the colour alone. */
    val red: Color, val redSheet: Color,
    val makruhFrom: Color, val makruhTo: Color,
    val error: Color,
    /** Lettering that lies on a photograph has a soft edge of its own, so that nothing swallows it. */
    val lift: Shadow? = null,
    val light: FontWeight = FontWeight.Light, val heavy: FontWeight = FontWeight.Bold,
) {
    val rim: Color = if (dark) Color.White.copy(alpha = 0.13f) else ink.copy(alpha = 0.12f)
    val on: Color get() = key
    val onInk: Color get() = onKey
    /** A shade that keeps words readable over a busy part of the picture. */
    fun veil(alpha: Float) = (if (dark) Color.Black else base).copy(alpha = alpha)
}

private val night = Shadow(Color.Black.copy(alpha = 0.62f), Offset(0f, 2f), 9f)
private val mist = Shadow(Color(0xFFF2F7FD).copy(alpha = 0.95f), Offset.Zero, 14f)

private val EarthDark = Skin(
    Design.ZAMEEN, true, Color.White, Color(0xFFC9D2E3), Color(0xFFFFB45E), Color(0xFFFFB45E), Color(0xFF1A0E04), Color(0xFF02050D), Color(0xFF02050D),
    Color(0xFF0D1424), Color(0xFF1C263B), Color(0xFF2A364F), Color(0xFF667592), Color(0xFF202C45), Color(0xFFEAF0FC), Color(0xCC090E1A),
    Color(0xFFFF9C86), Color(0xFFFF9C86), Color(0xFFA5301A), Color(0xFF842211), Color(0xFFFF9D8E), night,
)
private val EarthLight = Skin(
    Design.ZAMEEN, false, Color(0xFF0B1A35), Color(0xFF3F4F6B), Color(0xFFA83A0A), Color(0xFFB0420E), Color.White, Color(0xFFE8EFF8), Color(0xFFE8EFF8),
    Color(0xFFFBFCFE), Color(0xFFE6EDF7), Color(0xFFD5DEEB), Color(0xFF7F8DA6), Color(0xFFFFE6D5), Color(0xFF5A1F02), Color(0xE0FBFCFE),
    Color(0xFFA62B12), Color(0xFFA62B12), Color(0xFFB23A1E), Color(0xFF962A12), Color(0xFFB3261E), mist,
)
private val BeadsDark = Skin(
    Design.TASBIH, true, Color(0xFFF6EEDC), Color(0xFFCFE0D3), Color(0xFFFFB07A), Color(0xFFFFB07A), Color(0xFF2A1206), Color(0xFF03170F), Color(0xFF03170F),
    Color(0xFF082C22), Color(0xFF14463A), Color(0xFF1F5244), Color(0xFF6D9384), Color(0xFF17503F), Color(0xFFF6EEDC), Color(0xB3062A20),
    Color(0xFFE6B791), Color(0xFFFFA489), Color(0xFF9A4A26), Color(0xFF7E3718), Color(0xFFFF9D8E), night,
)
private val BeadsLight = Skin(
    Design.TASBIH, false, Color(0xFF2B2012), Color(0xFF5F5138), Color(0xFF963512), Color(0xFF963512), Color.White, Color(0xFFEADFCB), Color(0xFFEADFCB),
    Color(0xFFFCF7EC), Color(0xFFEEE4D1), Color(0xFFDFD2BA), Color(0xFF9C8C70), Color(0xFFDCE8DE), Color(0xFF0B3A2D), Color(0xD9FCF7EC),
    Color(0xFF9A3414), Color(0xFF9A3414), Color(0xFF9A4A26), Color(0xFF7E3718), Color(0xFFB3261E),
)
private val StairsDark = Skin(
    Design.ZEENA, true, Color(0xFFF3EBDD), Color(0xFFC3CED2), Color(0xFFF5976B), Color(0xFFF5976B), Color(0xFF2A0E02), Color(0xFF1C2A33), Color(0xFF2C3E49),
    Color(0xFF2A3B45), Color(0xFF3A4E5A), Color(0xFF435966), Color(0xFF7F949F), Color(0xFF4A4646), Color(0xFFFFE6D9), Color(0xD92A3B45),
    Color(0xFFFFB08C), Color(0xFFFFB08C), Color(0xFFB04E2C), Color(0xFF953C1E), Color(0xFFFF9D8E), light = FontWeight.SemiBold,
)
private val StairsLight = Skin(
    Design.ZEENA, false, Color(0xFF2E1B10), Color(0xFF4A2D1C), Color(0xFF123756), Color(0xFFA33A1E), Color(0xFFFFF6EC), Color(0xFFD8B195), Color(0xFFE9DCCA),
    Color(0xFFF3E9DB), Color(0xFFE6D8C5), Color(0xFFD9C7AF), Color(0xFF9A846C), Color(0xFFF5DACA), Color(0xFF6A2008), Color(0xD9F3E9DB),
    Color(0xFF6A1E08), Color(0xFF7E2812), Color(0xFFB5472A), Color(0xFF9A381C), Color(0xFFA81F14), light = FontWeight.SemiBold,
)
private val DialDark = Skin(
    Design.SAAYA, true, Color(0xFFEDE7DA), Color(0xFFBDB9AF), Color(0xFFF2895F), Color(0xFFF2895F), Color(0xFF2A0E02), Color(0xFF1B1D1F), Color(0xFF1B1D1F),
    Color(0xFF2A2D30), Color(0xFF3A3E41), Color(0xFF45494C), Color(0xFF888B8D), Color(0xFF4A3B35), Color(0xFFFFE6D9), Color(0xD92A2D30),
    Color(0xFFF2895F), Color(0xFFF5936C), Color(0xFFB04E2C), Color(0xFF953C1E), Color(0xFFFF9D8E), light = FontWeight.Normal, heavy = FontWeight.SemiBold,
)
private val DialLight = Skin(
    Design.SAAYA, false, Color(0xFF2A2722), Color(0xFF5B554B), Color(0xFF9E3318), Color(0xFFA5381C), Color.White, Color(0xFFDFD9CD), Color(0xFFDFD9CD),
    Color(0xFFF7F3EB), Color(0xFFE9E3D7), Color(0xFFD8D0C2), Color(0xFF968E80), Color(0xFFF4DDD2), Color(0xFF6A210C), Color(0xD9F7F3EB),
    Color(0xFF9E3318), Color(0xFF9E3318), Color(0xFFB5472A), Color(0xFF9A381C), Color(0xFFB3261E), light = FontWeight.Normal, heavy = FontWeight.SemiBold,
)

private val ClayDark = Skin(
    Design.SAAHUL, true, Color(0xFFF6E9D6), Color(0xFFD6C2AE), Color(0xFFF0B04A), Color(0xFFF0B04A), Color(0xFF2A1604), Color(0xFF3A211B), Color(0xFF4F2F25),
    Color(0xFF52332A), Color(0xFF66443A), Color(0xFF704D42), Color(0xFFA98A7C), Color(0xFF6A4A2C), Color(0xFFFFE9CF), Color(0xD952332A),
    Color(0xFFFF9676), Color(0xFFFFA58A), Color(0xFFD9583A), Color(0xFFB5432A), Color(0xFFFFB0A0),
)
private val ClayLight = Skin(
    Design.SAAHUL, false, Color(0xFF2C2A28), Color(0xFF55514C), Color(0xFF882912), Color(0xFFA93420), Color.White, Color(0xFFB9C9CC), Color(0xFFD9D4C9),
    Color(0xFFF6F2EA), Color(0xFFE8E2D6), Color(0xFFD8D1C3), Color(0xFF8F887C), Color(0xFFF4DAD2), Color(0xFF6A1C0E), Color(0xD9F6F2EA),
    Color(0xFF882912), Color(0xFF962B16), Color(0xFFC2412B), Color(0xFF9E3420), Color(0xFFB3261E),
)

fun skinOf(design: Design, dark: Boolean): Skin = when (design) {
    Design.ZAMEEN -> if (dark) EarthDark else EarthLight
    Design.TASBIH -> if (dark) BeadsDark else BeadsLight
    Design.ZEENA -> if (dark) StairsDark else StairsLight
    Design.SAAYA -> if (dark) DialDark else DialLight
    Design.SAAHUL -> if (dark) ClayDark else ClayLight
}

/** The same colours under the names the system's own dialogs, switches, fields and pickers ask for. */
private fun Skin.scheme() = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = key, onPrimary = onKey, primaryContainer = tint, onPrimaryContainer = onTint, inversePrimary = key,
    secondary = key, onSecondary = onKey, secondaryContainer = tint, onSecondaryContainer = onTint,
    tertiary = redSheet, onTertiary = onKey, tertiaryContainer = tint, onTertiaryContainer = onTint,
    background = base, onBackground = ink, surface = sheet, onSurface = ink, surfaceVariant = field, onSurfaceVariant = soft, surfaceTint = sheet,
    surfaceBright = sheet, surfaceDim = field, surfaceContainerLowest = sheet, surfaceContainerLow = sheet, surfaceContainer = sheet, surfaceContainerHigh = sheet, surfaceContainerHighest = field,
    inverseSurface = ink, inverseOnSurface = sheet, outline = edge, outlineVariant = line, error = error, onError = if (dark) Color(0xFF3A0905) else Color.White,
    errorContainer = tint, onErrorContainer = onTint, scrim = Color.Black,
)

/** Colours for the drawn pictures of the sky, the sun's path and the moon's chart. */
class Scene(
    val dark: Boolean, val top: Color, val mid: Color, val low: Color, val card: Color, val chip: Color, val chipOn: Color,
    val ink: Color, val soft: Color, val accent: Color, val moonRing: Color, val sunRing: Color,
    /** The makruh times. Never the colour alone; a word stands with it. */
    val makruh: Color,
)

private fun Skin.scene(): Scene {
    val top = when (design) {
        Design.ZAMEEN -> if (dark) Color(0xFF04070F) else Color(0xFFD3E2F4)
        else -> lerp(base, if (dark) Color.Black else Color.White, if (dark) 0.30f else 0.22f)
    }
    val low = when (design) { Design.ZAMEEN -> if (dark) Color(0xFF101D33) else Color(0xFFF6F2EA); else -> lerp(base, sheet, 0.45f) }
    return Scene(
        dark, top, lerp(top, low, 0.5f), low, sheet, field, tint, ink, soft, key,
        if (dark) Color(0xFFBCD0F0) else Color(0xFF52688F), if (dark) Color(0xFFF0C666) else Color(0xFFB07400), redSheet,
    )
}

val LocalSkin = staticCompositionLocalOf { EarthDark }
val LocalScene = staticCompositionLocalOf { EarthDark.scene() }

private val Hanken = FontFamily(
    Font(R.font.hanken_light, FontWeight.Light), Font(R.font.hanken_regular, FontWeight.Normal), Font(R.font.hanken_medium, FontWeight.Medium), Font(R.font.hanken_medium, FontWeight.SemiBold), Font(R.font.hanken_bold, FontWeight.Bold),
)
private val Outfit = FontFamily(
    Font(R.font.outfit_light, FontWeight.Light), Font(R.font.outfit_regular, FontWeight.Normal), Font(R.font.outfit_medium, FontWeight.Medium), Font(R.font.outfit_semibold, FontWeight.SemiBold), Font(R.font.outfit_bold, FontWeight.Bold),
)
private val Jost = FontFamily(
    Font(R.font.jost_regular, FontWeight.Normal), Font(R.font.jost_medium, FontWeight.Medium), Font(R.font.jost_semibold, FontWeight.SemiBold), Font(R.font.jost_semibold, FontWeight.Bold),
)

private fun letters(family: FontFamily, body: FontWeight, strong: FontWeight): Typography {
    fun type(size: Double, line: Int, weight: FontWeight, spacing: TextUnit = 0.sp) = TextStyle(fontFamily = family, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = spacing)
    return Typography(
        displayLarge = type(57.0, 62, strong, (-1).sp), displayMedium = type(45.0, 50, strong, (-0.8).sp), displaySmall = type(36.0, 42, strong, (-0.7).sp),
        headlineLarge = type(31.0, 37, strong, (-0.5).sp), headlineMedium = type(27.0, 33, strong, (-0.4).sp), headlineSmall = type(23.0, 29, strong, (-0.2).sp),
        titleLarge = type(20.0, 26, strong), titleMedium = type(16.5, 22, strong), titleSmall = type(14.5, 19, strong),
        bodyLarge = type(16.5, 23, body), bodyMedium = type(14.5, 20, body), bodySmall = type(13.0, 17, body),
        labelLarge = type(14.5, 19, strong), labelMedium = type(13.0, 17, FontWeight.Medium), labelSmall = type(12.0, 16, FontWeight.Medium),
    )
}
private val Space = FontFamily(
    Font(R.font.space_light, FontWeight.Light), Font(R.font.space_medium, FontWeight.Normal), Font(R.font.space_medium, FontWeight.Medium), Font(R.font.space_bold, FontWeight.SemiBold), Font(R.font.space_bold, FontWeight.Bold),
)
/** Only the figures of the counter on the string of beads. */
internal val Fraunces = FontFamily(Font(R.font.fraunces_figures, FontWeight.SemiBold))
private val EarthType = letters(Space, FontWeight.Normal, FontWeight.Bold)
private val BeadsType = letters(Hanken, FontWeight.Normal, FontWeight.Bold)
private val StairsType = letters(Outfit, FontWeight.Normal, FontWeight.SemiBold)
private val DialType = letters(Jost, FontWeight.Normal, FontWeight.SemiBold)

/** The lettering of a design. */
internal fun lettersOf(d: Design) = when (d) { Design.ZAMEEN -> EarthType; Design.TASBIH -> BeadsType; Design.ZEENA, Design.SAAHUL -> StairsType; Design.SAAYA -> DialType }

@Composable
fun JantriTheme(dark: Boolean = isSystemInDarkTheme(), design: Design = Design.ZAMEEN, content: @Composable () -> Unit) {
    val skin = skinOf(design, dark); val scheme = remember(skin) { skin.scheme() }; val scene = remember(skin) { skin.scene() }
    val type = lettersOf(design)
    CompositionLocalProvider(LocalScene provides scene, LocalSkin provides skin) { MaterialTheme(colorScheme = scheme, typography = type) {
        // Pop-ups and whole pages alike: words that name no colour of their own take the design's, never plain black.
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = content)
    } }
}
