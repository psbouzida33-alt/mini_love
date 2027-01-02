package app.minilove.android.data

import android.graphics.Bitmap
import android.net.Uri
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class)
class PhotoImporterTest {
    private val context = RuntimeEnvironment.getApplication()
    private fun import(width: Int, height: Int): Pair<Int, Int> {
        val file = File(context.cacheDir, "p.jpg")
        file.outputStream().use { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val photo = PhotoImporter(context).import(Uri.fromFile(file))!!
        assertTrue(photo.jpeg.size <= 700_000)
        return photo.width to photo.height
    }

    @Test
    fun smallPhotosKeepTheirSizeAndLargeOnesShrink() {
        assertEquals(40 to 30, import(40, 30))
        assertEquals(1280 to 960, import(1280, 960))
        assertEquals(1600 to 1200, import(1600, 1200))
        assertEquals(1200 to 1600, import(3000, 4000))
    }

    @Test
    fun otherFilesAreRefused() {
        val file = File(context.cacheDir, "note.txt").apply { writeText("hello") }
        assertNull(PhotoImporter(context).import(Uri.fromFile(file)))
    }
}
