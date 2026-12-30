package com.anaskhan.jantri.ui

import androidx.compose.foundation.isSystemInDarkTheme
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

val JantriGold = Color(0xFFC9A227)
val JantriGoldLight = Color(0xFFEBC873)

// A printed almanac: green ink on white by day, brass on slate by night. Rules divide the page, not boxes.
private val LightColors = lightColorScheme(
    primary = Color(0xFF0E5A47), onPrimary = Color.White,
    primaryContainer = Color(0xFFD7EBE2), onPrimaryContainer = Color(0xFF0A4334),
    secondary = Color(0xFF8A5F00), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFBEBC4), onSecondaryContainer = Color(0xFF4A3400),
    background = Color(0xFFF9FBF8), onBackground = Color(0xFF14211C),
    surface = Color.White, onSurface = Color(0xFF14211C),
    surfaceVariant = Color(0xFFE9EEE9), onSurfaceVariant = Color(0xFF55635C),
    outline = Color(0xFFB9C2BC), outlineVariant = Color(0xFFD5DDD6), error = Color(0xFFB3352B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE3C681), onPrimary = Color(0xFF2B2000),
    primaryContainer = Color(0xFF1F3B34), onPrimaryContainer = Color(0xFFCDEBDD),
    secondary = Color(0xFF8FD3BC), onSecondary = Color(0xFF05261C),
    secondaryContainer = Color(0xFF3A301A), onSecondaryContainer = Color(0xFFF6E3B4),
    background = Color(0xFF11181B), onBackground = Color(0xFFE6EBE8),
    surface = Color(0xFF192225), onSurface = Color(0xFFE6EBE8),
    surfaceVariant = Color(0xFF232E31), onSurfaceVariant = Color(0xFFA9B7B5),
    outline = Color(0xFF4C5B5D), outlineVariant = Color(0xFF2D3A3D), error = Color(0xFFFF8F80),
)

/** Colours for the pictures of the sky, which follow the theme like everything else. */
class Scene(
    val dark: Boolean, val top: Color, val mid: Color, val low: Color, val card: Color, val chip: Color, val chipOn: Color,
    val ink: Color, val soft: Color, val accent: Color, val moonRing: Color, val sunRing: Color,
    /** The makruh times. Violet, because the sky itself is orange when the sun rises and sets. */
    val makruh: Color,
)

private val NightScene = Scene(
    true, Color(0xFF04070F), Color(0xFF0A1428), Color(0xFF101D33), Color(0xFF192225), Color(0xFF232E31), Color(0xFF2F3D40),
    Color(0xFFF4F6FA), Color(0xFFB3BFCE), JantriGoldLight, Color(0xFFBCD0F0), Color(0xFFF0C666), Color(0xFFC65BE8),
)
private val DayScene = Scene(
    false, Color(0xFFCFE0F5), Color(0xFFE3ECF8), Color(0xFFF8F1E4), Color.White, Color(0xFFF1F4F6), Color(0xFFE1ECE7),
    Color(0xFF14233A), Color(0xFF4D5D74), Color(0xFF8A5F00), Color(0xFF5B7198), Color(0xFFC08400), Color(0xFF8E24AA),
)

val LocalScene = staticCompositionLocalOf { NightScene }

private val AlegreyaSans = FontFamily(
    Font(R.font.alegreya_regular, FontWeight.Normal), Font(R.font.alegreya_medium, FontWeight.Medium), Font(R.font.alegreya_bold, FontWeight.Bold),
)

private fun type(size: Int, line: Int, weight: FontWeight, spacing: TextUnit = 0.sp) = TextStyle(
    fontFamily = AlegreyaSans, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = spacing, fontFeatureSettings = "lnum, tnum",
)

private val JantriTypography = Typography(
    displaySmall = type(40, 44, FontWeight.Bold, (-0.4).sp),
    headlineMedium = type(30, 34, FontWeight.Bold, (-0.2).sp),
    titleLarge = type(23, 28, FontWeight.Bold),
    titleMedium = type(18, 23, FontWeight.Bold),
    bodyLarge = type(18, 25, FontWeight.Normal),
    bodyMedium = type(16, 21, FontWeight.Normal),
    bodySmall = type(14, 18, FontWeight.Normal),
    labelLarge = type(16, 20, FontWeight.Bold),
    labelMedium = type(14, 18, FontWeight.Medium),
    labelSmall = type(13, 16, FontWeight.Medium),
)

@Composable
fun JantriTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalScene provides if (dark) NightScene else DayScene) {
        MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, typography = JantriTypography, content = content)
    }
}
