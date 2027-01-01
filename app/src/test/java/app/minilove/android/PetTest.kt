package app.minilove.android

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import app.minilove.android.core.ui.theme.MiniLoveTheme
import app.minilove.android.feature.pet.MiniHachim
import app.minilove.android.feature.pet.PetActivity
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class, qualifiers = "w800dp-h480dp-xhdpi")
class PetTest {
    @Test
    fun neverRepeatsAndSleepsOnlyAtNight() {
        for (current in PetActivity.entries) for (hour in 0..23) {
            val all = (0 until 20).map { i -> PetActivity.next(current, hour) { size -> i % size } }.toSet()
            assertFalse(current in all || PetActivity.HELD in all)
            assertTrue(PetActivity.SLEEP !in all || hour >= 23 || hour < 7)
        }
    }

    @Test
    fun draw() {
        for (dark in listOf(false, true)) captureRoboImage("src/test/screenshots/pet_${if (dark) "dark" else "light"}.png") {
            CompositionLocalProvider(LocalInspectionMode provides true) { MiniLoveTheme(dark) {
                Column(Modifier.background(MaterialTheme.colorScheme.background)) {
                    PetActivity.entries.chunked(5).forEach { row ->
                        Row { row.forEach { MiniHachim(Modifier.width(160.dp), start = it) } }
                    }
                }
            } }
        }
    }
}
