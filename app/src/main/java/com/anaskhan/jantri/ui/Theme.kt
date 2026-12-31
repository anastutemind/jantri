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
import com.anaskhan.jantri.core.Design

val JantriGold = Color(0xFFC9A227)
val JantriGoldLight = Color(0xFFEBC873)

/*
 * Two designs, each in a dark and a light dress. The pictures behind the pages stay the same in both;
 * the dress changes the sheets that lie on them.
 */
private val SkyDark = darkColorScheme(
    primary = Color(0xFFFFD98C), onPrimary = Color(0xFF2E1F00),
    primaryContainer = Color(0xFF2B3566), onPrimaryContainer = Color(0xFFE4E9FF),
    secondary = Color(0xFFFFB98A), onSecondary = Color(0xFF3A1600),
    secondaryContainer = Color(0xFF33407A), onSecondaryContainer = Color(0xFFE8ECFF),
    background = Color(0xFF070C22), onBackground = Color.White,
    surface = Color(0xFF121A3C), onSurface = Color(0xFFF7F8FF),
    surfaceVariant = Color(0xFF263059), onSurfaceVariant = Color(0xFFBFC7E6),
    surfaceContainer = Color(0xFF18214A), surfaceContainerHigh = Color(0xFF1B2550), surfaceContainerHighest = Color(0xFF263059), surfaceContainerLow = Color(0xFF141C42),
    outline = Color(0xFF6673A6), outlineVariant = Color(0xFF344072), error = Color(0xFFFF9D8E),
)
private val SkyLight = lightColorScheme(
    primary = Color(0xFF14306E), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE6FA), onPrimaryContainer = Color(0xFF0C2358),
    secondary = Color(0xFFA34A12), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE9C9), onSecondaryContainer = Color(0xFF4A2A00),
    background = Color(0xFFF3F6FD), onBackground = Color(0xFF0D1836),
    surface = Color.White, onSurface = Color(0xFF0D1836),
    surfaceVariant = Color(0xFFE8EDF8), onSurfaceVariant = Color(0xFF4C587A),
    surfaceContainer = Color(0xFFF3F6FD), surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFE8EDF8), surfaceContainerLow = Color.White,
    outline = Color(0xFF9AA6C4), outlineVariant = Color(0xFFD6DDEE), error = Color(0xFFB3352B),
)
private val GardenDark = darkColorScheme(
    primary = Color(0xFFFFB6CF), onPrimary = Color(0xFF3A0A1E),
    primaryContainer = Color(0xFF24443A), onPrimaryContainer = Color(0xFFE4F2E8),
    secondary = Color(0xFFFFD45A), onSecondary = Color(0xFF2A1E00),
    secondaryContainer = Color(0xFF2C4A3C), onSecondaryContainer = Color(0xFFF3F7EE),
    background = Color(0xFF060D09), onBackground = Color(0xFFF6F1E4),
    surface = Color(0xFF0F1D16), onSurface = Color(0xFFF6F1E4),
    surfaceVariant = Color(0xFF1F3329), onSurfaceVariant = Color(0xFFC6D3C7),
    surfaceContainer = Color(0xFF14241C), surfaceContainerHigh = Color(0xFF172A20), surfaceContainerHighest = Color(0xFF1F3329), surfaceContainerLow = Color(0xFF111F18),
    outline = Color(0xFF6E8577), outlineVariant = Color(0xFF2E463A), error = Color(0xFFFF9D8E),
)
private val GardenLight = lightColorScheme(
    primary = Color(0xFFA81F54), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE0E9), onPrimaryContainer = Color(0xFF5E0F2E),
    secondary = Color(0xFF7A5600), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFEBC2), onSecondaryContainer = Color(0xFF442F00),
    background = Color(0xFFFFF7EF), onBackground = Color(0xFF1E1A12),
    surface = Color(0xFFFFF7EF), onSurface = Color(0xFF1E1A12),
    surfaceVariant = Color(0xFFF3E7DA), onSurfaceVariant = Color(0xFF5E564A),
    surfaceContainer = Color(0xFFFFF7EF), surfaceContainerHigh = Color(0xFFFFF7EF), surfaceContainerHighest = Color(0xFFF3E7DA), surfaceContainerLow = Color(0xFFFFF7EF),
    outline = Color(0xFFB8AB9A), outlineVariant = Color(0xFFE6D9CA), error = Color(0xFFB3352B),
)

private val EarthDark = SkyDark.copy(
    primary = Color(0xFFFFB45E), onPrimary = Color(0xFF1A0E04), primaryContainer = Color(0xFF1B2437), onPrimaryContainer = Color(0xFFEAF0FC),
    secondaryContainer = Color(0xFF1C2639), onSecondaryContainer = Color(0xFFEAF0FC), background = Color(0xFF02050D), surface = Color(0xFF0B1120),
    surfaceVariant = Color(0xFF1A2336), onSurfaceVariant = Color(0xFFC9D2E3), surfaceContainer = Color(0xFF0E1526), surfaceContainerHigh = Color(0xFF121A2C),
    surfaceContainerHighest = Color(0xFF1A2336), surfaceContainerLow = Color(0xFF0C1322), outline = Color(0xFF61708D), outlineVariant = Color(0xFF27324A),
)
private val BeadsLight = GardenLight.copy(
    primary = Color(0xFF8A3A17), onPrimary = Color.White, primaryContainer = Color(0xFFDDEBE2), onPrimaryContainer = Color(0xFF0B3A2D),
    secondary = Color(0xFF0F5A47), secondaryContainer = Color(0xFFDDEBE2), onSecondaryContainer = Color(0xFF0B3A2D),
    surface = Color(0xFFFBF5E9), background = Color(0xFFFBF5E9), surfaceVariant = Color(0xFFEDE5D3), surfaceContainer = Color(0xFFFBF5E9), surfaceContainerHigh = Color(0xFFFBF5E9),
    surfaceContainerHighest = Color(0xFFEDE5D3), surfaceContainerLow = Color(0xFFFBF5E9), outline = Color(0xFFA9A08C), outlineVariant = Color(0xFFDDD4C0),
)
private val BeadsDark = GardenDark.copy(
    primary = Color(0xFFFFB07A), onPrimary = Color(0xFF2A1206), primaryContainer = Color(0xFF12463A), onPrimaryContainer = Color(0xFFF6EEDC),
    secondary = Color(0xFFE9C27A), secondaryContainer = Color(0xFF14493C), onSecondaryContainer = Color(0xFFF6EEDC), background = Color(0xFF03170F), onBackground = Color(0xFFF6EEDC),
    surface = Color(0xFF07291F), onSurface = Color(0xFFF6EEDC), surfaceVariant = Color(0xFF123F33), onSurfaceVariant = Color(0xFFCFE0D3),
    surfaceContainer = Color(0xFF093026), surfaceContainerHigh = Color(0xFF0C382C), surfaceContainerHighest = Color(0xFF123F33), surfaceContainerLow = Color(0xFF082C22),
    outline = Color(0xFF6D9384), outlineVariant = Color(0xFF1F5244),
)

/** Colours for the pictures of the sky, which follow the theme like everything else. */
class Scene(
    val dark: Boolean, val top: Color, val mid: Color, val low: Color, val card: Color, val chip: Color, val chipOn: Color,
    val ink: Color, val soft: Color, val accent: Color, val moonRing: Color, val sunRing: Color,
    /** The makruh times: the red of a low sun through dust in the sky, a dry leaf in the garden. Never the colour alone; a word stands with it. */
    val makruh: Color,
)

private val SkyDarkScene = Scene(
    true, Color(0xFF04070F), Color(0xFF0A1428), Color(0xFF101D33), Color(0xFF121A3C), Color(0xFF263059), Color(0xFF3A4785),
    Color(0xFFF7F8FF), Color(0xFFBFC7E6), Color(0xFFFFD98C), Color(0xFFBCD0F0), Color(0xFFF0C666), Color(0xFFFF7A52),
)
private val SkyLightScene = Scene(
    false, Color(0xFFCFE0F5), Color(0xFFE3ECF8), Color(0xFFF8F1E4), Color.White, Color(0xFFE8EDF8), Color(0xFFD3DEF6),
    Color(0xFF0D1836), Color(0xFF4C587A), Color(0xFF14306E), Color(0xFF5B7198), Color(0xFFC08400), Color(0xFFA8361C),
)
private val GardenDarkScene = Scene(
    true, Color(0xFF040A07), Color(0xFF0A1710), Color(0xFF102018), Color(0xFF0F1D16), Color(0xFF1F3329), Color(0xFF34543F),
    Color(0xFFF6F1E4), Color(0xFFC6D3C7), Color(0xFFFFB6CF), Color(0xFFBCD0F0), Color(0xFFFFD45A), Color(0xFFF0874A),
)
private val GardenLightScene = Scene(
    false, Color(0xFFDDEBDC), Color(0xFFEFF1E2), Color(0xFFFBF1E2), Color(0xFFFFF7EF), Color(0xFFF3E7DA), Color(0xFFFFDCE7),
    Color(0xFF1E1A12), Color(0xFF5E564A), Color(0xFFA81F54), Color(0xFF5B7198), Color(0xFFB87A00), Color(0xFF9A3F14),
)

val LocalScene = staticCompositionLocalOf { SkyDarkScene }

/** What belongs to a design alone, whatever the dress: how it writes on its pictures and marks what is on. */
class Skin(
    val design: Design,
    val ink: Color, val soft: Color, val accent: Color, val gold: Color,
    val glass: Color, val rim: Color, val on: Color, val onInk: Color, val bell: Color, val bellInk: Color,
    val makruhFrom: Color, val makruhTo: Color,
    val light: FontWeight, val heavy: FontWeight,
    /** The dark that a page runs out into at its foot. */
    val base: Color,
) {
    /** Whether the pages this design has not drawn for itself yet use the sky's pictures. */
    val sky: Boolean get() = design != Design.BAGH
    /** The tabs stand straight on the picture, with no glass or bed under them. */
    val bare: Boolean get() = design == Design.ZAMEEN || design == Design.TASBIH
}

private val SkySkin = Skin(
    Design.AASMAN, Color.White, Color(0xD9FFFFFF), Color(0xFFFFD98C), Color(0xFFFFD98C),
    Color(0x8C0A0E22), Color(0x24FFFFFF), Color.White, Color(0xFF0B1440), Color.White, Color(0xFF0B1440),
    Color(0xFF942612), Color(0xFF7A1C0E), FontWeight.Light, FontWeight.Bold, Color(0xFF04081C),
)
private val GardenSkin = Skin(
    Design.BAGH, Color(0xFFF6F1E4), Color(0xFFDCE6DC), Color(0xFFFFB3A6), Color(0xFFFFD45A),
    Color(0xA612221A), Color(0x26FFFFFF), Color(0xFFFFB6CF), Color(0xFF2A0E18), Color(0xFFFFD45A), Color(0xFF2A1E00),
    Color(0xFFA5471A), Color(0xFF823410), FontWeight.Normal, FontWeight.SemiBold, Color(0xFF050B08),
)
private val EarthSkin = Skin(
    Design.ZAMEEN, Color.White, Color(0xFFC9D2E3), Color(0xFFFFB45E), Color(0xFFFFD98C),
    Color(0xCC090E1A), Color(0x21FFFFFF), Color(0xFFFFB45E), Color(0xFF1A0E04), Color.White, Color(0xFF0A0D16),
    Color(0xFFA5301A), Color(0xFF842211), FontWeight.Light, FontWeight.Bold, Color(0xFF02050D),
)
private val BeadsSkin = Skin(
    Design.TASBIH, Color(0xFFF6EEDC), Color(0xFFCFE0D3), Color(0xFFFFB07A), Color(0xFFE9C27A),
    Color(0xB3062A20), Color(0x24F6EEDC), Color(0xFFFFB07A), Color(0xFF2A1206), Color(0xFFF6EEDC), Color(0xFF06281F),
    Color(0xFF9A4A26), Color(0xFF7E3718), FontWeight.Light, FontWeight.Bold, Color(0xFF03170F),
)

val LocalSkin = staticCompositionLocalOf { EarthSkin }

private val Hanken = FontFamily(
    Font(R.font.hanken_light, FontWeight.Light), Font(R.font.hanken_regular, FontWeight.Normal), Font(R.font.hanken_medium, FontWeight.Medium), Font(R.font.hanken_medium, FontWeight.SemiBold), Font(R.font.hanken_bold, FontWeight.Bold),
)
private val Laila = FontFamily(
    Font(R.font.laila_regular, FontWeight.Normal), Font(R.font.laila_medium, FontWeight.Medium), Font(R.font.laila_semibold, FontWeight.SemiBold), Font(R.font.laila_bold, FontWeight.Bold),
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
private val SkyType = letters(Hanken, FontWeight.Normal, FontWeight.Bold)
private val GardenType = letters(Laila, FontWeight.Medium, FontWeight.SemiBold)

@Composable
fun JantriTheme(dark: Boolean = isSystemInDarkTheme(), design: Design = Design.ZAMEEN, content: @Composable () -> Unit) {
    val sky = design == Design.AASMAN || design == Design.ZAMEEN
    CompositionLocalProvider(
        LocalScene provides if (sky) { if (dark) SkyDarkScene else SkyLightScene } else if (dark) GardenDarkScene else GardenLightScene,
        LocalSkin provides when (design) { Design.AASMAN -> SkySkin; Design.BAGH -> GardenSkin; Design.ZAMEEN -> EarthSkin; Design.TASBIH -> BeadsSkin },
    ) {
        val colours = when (design) {
            Design.AASMAN -> if (dark) SkyDark else SkyLight
            Design.BAGH -> if (dark) GardenDark else GardenLight
            Design.ZAMEEN -> if (dark) EarthDark else SkyLight
            Design.TASBIH -> if (dark) BeadsDark else BeadsLight
        }
        val type = when (design) { Design.BAGH -> GardenType; Design.ZAMEEN -> EarthType; else -> SkyType }
        MaterialTheme(colorScheme = colours, typography = type, content = content)
    }
}
