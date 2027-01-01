package app.minilove.android.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.dp

private val LoveShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

/** Dynamic color is left out on purpose: wallpaper colors would change the meaning of "seen". */
@Composable
fun MiniLoveTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLoveColors provides if (dark) DarkExtra else LightExtra) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = LoveTypography,
            shapes = LoveShapes,
            content = content,
        )
    }
}

object LoveTheme {
    val colors: LoveColors
        @Composable @ReadOnlyComposable get() = LocalLoveColors.current
}
