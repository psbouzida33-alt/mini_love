package app.minilove.android

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import app.minilove.android.core.ui.theme.MiniLoveTheme
import app.minilove.android.feature.face.FaceCutter
import app.minilove.android.feature.face.PersonMask
import app.minilove.android.feature.pet.Character
import app.minilove.android.feature.pet.PetActivity
import app.minilove.android.feature.pet.PetColors
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class, qualifiers = "w800dp-h640dp-xhdpi")
class PetTest {
    @Test
    fun neverRepeatsAndSleepsOnlyAtNight() {
        for (current in PetActivity.entries) for (hour in 0..23) {
            val all = (0 until 30).map { i -> PetActivity.next(current, hour) { size -> i % size } }.toSet()
            assertFalse(current in all || PetActivity.HELD in all)
            assertTrue(PetActivity.SLEEP !in all || hour >= 23 || hour < 7)
        }
    }

    @Test
    fun draw() {
        for (dark in listOf(false, true)) captureRoboImage("src/test/screenshots/pet_${if (dark) "dark" else "light"}.png") {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                MiniLoveTheme(dark) {
                    Column(Modifier.background(MaterialTheme.colorScheme.background).padding(12.dp)) {
                        PetActivity.entries.chunked(5).forEachIndexed { index, row ->
                            Row { row.forEach { Character(it, PetColors.entries[index % 2], null, { null }, null, Modifier.padding(12.dp)) } }
                        }
                    }
                }
            }
        }
    }

    private fun cut(person: PersonMask?): Bitmap {
        val head = Bitmap.createBitmap(320, 400, Bitmap.Config.ARGB_8888)
        Canvas(head).apply {
            drawColor(Color.GREEN)
            drawOval(60f, 60f, 260f, 380f, Paint().apply { color = Color.RED })
        }
        val result = FaceCutter.cutOut(head, person)
        assertTrue("Must fit in a profile", result.jpeg.size < 120_000)
        return BitmapFactory.decodeByteArray(result.jpeg, 0, result.jpeg.size)
    }

    private fun Bitmap.alpha(x: Int, y: Int) = Color.alpha(getPixel(x, y))

    @Test
    fun theCutOutHasClearCornersAndAWhiteEdge() {
        val face = cut(null)
        assertEquals(336 to 416, face.width to face.height)
        assertEquals(0, face.alpha(4, 4))
        assertEquals(255, face.alpha(168, 208))
        val edge = face.getPixel(168, 3)
        assertTrue("White edge, was ${Integer.toHexString(edge)}", Color.red(edge) > 230 && Color.green(edge) > 230 && Color.blue(edge) > 230)
    }

    @Test
    fun theFrameFollowsTheEyes() {
        val frame = FaceCutter.headFrame(x = 500f, y = 400f, eyeDistance = 100f)
        assertEquals(500f, frame.centerX(), 0.1f)
        assertEquals(1.25f, frame.height() / frame.width(), 0.001f)
        assertEquals(0.48f, (400f - frame.top) / frame.height(), 0.001f)
    }

    @Test
    fun theBackgroundInsideTheShapeIsRemovedWhenThePersonIsFound() {
        // The mask covers 1.8 times the head's box. The person is the red oval.
        val mask = PersonMask(180, 180, FloatArray(180 * 180) { i ->
            val x = ((i % 180) / 180f * 1.8f - 0.4f) * 320
            val y = ((i / 180) / 180f * 1.8f - 0.4f) * 400
            if (((x - 160) / 100).let { it * it } + ((y - 220) / 160).let { it * it } < 1) 1f else 0f
        })
        val face = cut(mask)
        assertEquals(255, face.alpha(168, 228))
        assertEquals("Green background beside the face", 0, face.alpha(36, 150))
        // A mask that found almost nobody is ignored rather than deleting the face.
        assertEquals(255, cut(PersonMask(2, 2, FloatArray(4))).alpha(168, 208))
    }
}
