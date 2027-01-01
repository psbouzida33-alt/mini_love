package app.minilove.android

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.minilove.android.core.ui.theme.MiniLoveTheme
import app.minilove.android.feature.gallery.GalleryScreen
import app.minilove.android.feature.gallery.UpdateSamples
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws the whole component gallery in the four conditions DESIGN asks for. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class, qualifiers = "w411dp-h4900dp-xhdpi")
class GalleryScreenshotTest {
    private fun capture(
        name: String,
        dark: Boolean = false,
        fontScale: Float = 1f,
        direction: LayoutDirection = LayoutDirection.Ltr,
    ) = captureRoboImage("src/test/screenshots/gallery_$name.png") {
        WithSettings(fontScale, direction) { MiniLoveTheme(dark) { GalleryScreen(bottom = { UpdateSamples() }) } }
    }

    @Composable
    private fun WithSettings(fontScale: Float, direction: LayoutDirection, content: @Composable () -> Unit) {
        CompositionLocalProvider(
            LocalDensity provides Density(LocalDensity.current.density, fontScale),
            LocalLayoutDirection provides direction,
            content = content,
        )
    }

    @Test fun light() = capture("light")
    @Test fun dark() = capture("dark", dark = true)
    @Test fun rightToLeft() = capture("rtl", direction = LayoutDirection.Rtl)

    @Test
    @Config(qualifiers = "w411dp-h7000dp-xhdpi")
    fun largeText() = capture("large_text", fontScale = 2f)
}
