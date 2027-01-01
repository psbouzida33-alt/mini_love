package app.minilove.android.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

internal val LightColors = lightColorScheme(
    primary = Color(0xFF8C3B5E), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF0D5DF), onPrimaryContainer = Color(0xFF2A1A21),
    tertiary = Color(0xFFAD2857),
    background = Color(0xFFFBF7F8), onBackground = Color(0xFF2A1A21),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF2A1A21),
    surfaceContainer = Color(0xFFF3EBEE), surfaceContainerHigh = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFF6E5A63), outline = Color(0xFF927C86),
    error = Color(0xFFB3261E),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFF0A6C0), onPrimary = Color(0xFF4A1530),
    primaryContainer = Color(0xFF5A2A40), onPrimaryContainer = Color(0xFFFBEAF0),
    tertiary = Color(0xFFFF8FB3),
    background = Color(0xFF171114), onBackground = Color(0xFFF5E9EE),
    surface = Color(0xFF211A1E), onSurface = Color(0xFFF5E9EE),
    surfaceContainer = Color(0xFF2D2429), surfaceContainerHigh = Color(0xFF2D2429),
    onSurfaceVariant = Color(0xFFB9A5AE), outline = Color(0xFF85707A),
    error = Color(0xFFF2B8B5),
)

/** Colors that have no Material 3 role. */
@Immutable
data class LoveColors(val metaMine: Color, val noticeBg: Color, val onNotice: Color)

internal val LightExtra = LoveColors(Color(0xFF6E4657), Color(0xFFFBEBC4), Color(0xFF5C4300))
internal val DarkExtra = LoveColors(Color(0xFFD9B6C5), Color(0xFF3D3010), Color(0xFFF3DFA8))

internal val LocalLoveColors = staticCompositionLocalOf<LoveColors> { error("MiniLoveTheme missing") }
