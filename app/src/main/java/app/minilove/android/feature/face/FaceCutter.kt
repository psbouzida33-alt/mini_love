package app.minilove.android.feature.face

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.media.FaceDetector
import android.net.Uri
import android.os.Build
import androidx.core.graphics.createBitmap
import app.minilove.android.data.ImportedPhoto
import app.minilove.android.data.PhotoImporter
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/** The head shape people line their face up with. Its box is 4 wide and 5 high. */
internal fun headPath(width: Float, height: Float) = Path().apply {
    moveTo(0.5f * width, 0f)
    cubicTo(0.84f * width, 0f, 1.02f * width, 0.22f * height, 0.97f * width, 0.52f * height)
    cubicTo(0.93f * width, 0.78f * height, 0.72f * width, height, 0.5f * width, height)
    cubicTo(0.28f * width, height, 0.07f * width, 0.78f * height, 0.03f * width, 0.52f * height)
    cubicTo(-0.02f * width, 0.22f * height, 0.16f * width, 0f, 0.5f * width, 0f)
    close()
}

/** How much of each pixel belongs to the person, from 0 to 1. */
internal class PersonMask(val width: Int, val height: Int, val values: FloatArray)

/** Cuts a head out of a photo and gives it a white sticker edge. Everything happens on this phone. */
class FaceCutter(private val context: Context) {
    suspend fun load(uri: Uri): Bitmap? = withContext(Dispatchers.IO) { PhotoImporter(context).decode(uri, maxSide = 1600) }

    /** [frame] is the part of the photo inside the head shape's box. */
    suspend fun cut(photo: Bitmap, frame: RectF): ImportedPhoto = withContext(Dispatchers.Default) {
        // The detector finds people better when it also sees the shoulders and some background.
        val around = RectF(frame).apply { inset(-frame.width() * AROUND, -frame.height() * AROUND) }
        val scene = render(photo, around, 512, 640)
        cutOut(render(photo, frame, WIDTH, HEIGHT), findPerson(scene))
    }

    /** Where the head probably is, so that most people only have to confirm it. Null if no face was found. */
    suspend fun findHead(photo: Bitmap): RectF? = withContext(Dispatchers.Default) {
        val shrink = 640f / max(photo.width, photo.height)
        // Android's built-in detector needs this pixel format and an even width.
        val width = ((photo.width * shrink).toInt() / 2 * 2).coerceAtLeast(2)
        val height = (photo.height * shrink).toInt().coerceAtLeast(2)
        val small = createBitmap(width, height, Bitmap.Config.RGB_565)
        Canvas(small).drawBitmap(photo, null, RectF(0f, 0f, width.toFloat(), height.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
        val faces = arrayOfNulls<FaceDetector.Face>(5)
        FaceDetector(width, height, faces.size).findFaces(small, faces)
        val face = faces.filterNotNull().maxByOrNull { it.eyesDistance() } ?: return@withContext null
        val middle = PointF().also(face::getMidPoint)
        headFrame(middle.x * photo.width / width, middle.y * photo.height / height, face.eyesDistance() * photo.width / width)
    }

    private suspend fun findPerson(scene: Bitmap): PersonMask? = runCatching {
        val options = SelfieSegmenterOptions.Builder().setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE).build()
        Segmentation.getClient(options).use { client ->
            val mask = client.process(InputImage.fromBitmap(scene, 0)).await()
            val values = FloatArray(mask.width * mask.height)
            mask.buffer.rewind()
            mask.buffer.asFloatBuffer().get(values)
            PersonMask(mask.width, mask.height, values)
        }
    }.getOrNull()

    private fun render(photo: Bitmap, part: RectF, width: Int, height: Int) = createBitmap(width, height).also {
        val matrix = Matrix().apply { setRectToRect(part, RectF(0f, 0f, width.toFloat(), height.toFloat()), Matrix.ScaleToFit.FILL) }
        Canvas(it).drawBitmap(photo, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    companion object {
        internal const val WIDTH = 320
        internal const val HEIGHT = 400
        internal const val EDGE = 8

        /** The head shape's box for a face with its eyes around this point. */
        internal fun headFrame(x: Float, y: Float, eyeDistance: Float): RectF {
            val width = eyeDistance * 3.35f // Leaves room for hair. The background beside it is removed anyway.
            val height = width * 1.25f
            return RectF(x - width / 2, y - height * EYE_LINE, x + width / 2, y + height * (1 - EYE_LINE))
        }
        private const val AROUND = 0.4f

        /** Keeps what is inside the head shape and, if [person] is trustworthy, drops the background there too. */
        internal fun cutOut(head: Bitmap, person: PersonMask?): ImportedPhoto {
            val shape = createBitmap(WIDTH, HEIGHT)
            Canvas(shape).drawPath(headPath(WIDTH.toFloat(), HEIGHT.toFloat()), Paint(Paint.ANTI_ALIAS_FLAG))
            val inside = IntArray(WIDTH * HEIGHT).also { shape.getPixels(it, 0, WIDTH, 0, 0, WIDTH, HEIGHT) }
            val pixels = IntArray(WIDTH * HEIGHT).also { head.getPixels(it, 0, WIDTH, 0, 0, WIDTH, HEIGHT) }

            fun person(x: Int, y: Int): Float {
                person ?: return 1f
                // The mask covers the wider scene, so look up where this pixel lies in it.
                val whole = 1 + 2 * AROUND
                val column = ((x + 0.5f) / WIDTH + AROUND) / whole * person.width
                val row = ((y + 0.5f) / HEIGHT + AROUND) / whole * person.height
                val value = person.values[row.toInt().coerceIn(0, person.height - 1) * person.width + column.toInt().coerceIn(0, person.width - 1)]
                return ((value - 0.3f) / 0.4f).coerceIn(0f, 1f)
            }
            val area = inside.count { Color.alpha(it) > 127 }
            val found = inside.indices.count { Color.alpha(inside[it]) > 127 && person(it % WIDTH, it / WIDTH) > 0.5f }
            val useMask = person != null && found > area * 0.5f

            for (i in pixels.indices) {
                val keep = Color.alpha(inside[i]) / 255f * (if (useMask) person(i % WIDTH, i / WIDTH) else 1f)
                val alpha = (Color.alpha(pixels[i]) * keep).toInt()
                pixels[i] = (pixels[i] and 0xFFFFFF) or (alpha shl 24)
            }
            keepMiddlePiece(pixels)
            val face = createBitmap(WIDTH, HEIGHT).apply { setPixels(pixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT) }

            val sticker = createBitmap(WIDTH + 2 * EDGE, HEIGHT + 2 * EDGE)
            val canvas = Canvas(sticker)
            val white = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN) }
            repeat(24) {
                val angle = 2 * PI * it / 24
                canvas.drawBitmap(face, EDGE + (EDGE * cos(angle)).toFloat(), EDGE + (EDGE * sin(angle)).toFloat(), white)
            }
            canvas.drawBitmap(face, EDGE.toFloat(), EDGE.toFloat(), null)
            val output = ByteArrayOutputStream()
            sticker.compress(webp, 88, output)
            return ImportedPhoto(output.toByteArray(), sticker.width, sticker.height)
        }

        /** Removes loose bits, such as part of somebody else, that do not touch the face in the middle. */
        private fun keepMiddlePiece(pixels: IntArray) {
            val seen = BooleanArray(pixels.size)
            val open = ArrayDeque<Int>()
            fun visit(x: Int, y: Int) {
                val i = y * WIDTH + x
                if (x in 0 until WIDTH && y in 0 until HEIGHT && !seen[i] && Color.alpha(pixels[i]) > 40) {
                    seen[i] = true
                    open += i
                }
            }
            for (y in HEIGHT * 2 / 5..HEIGHT * 3 / 5) for (x in WIDTH * 2 / 5..WIDTH * 3 / 5) visit(x, y)
            if (open.isEmpty()) return
            while (open.isNotEmpty()) {
                val i = open.removeLast()
                val x = i % WIDTH
                val y = i / WIDTH
                visit(x - 1, y)
                visit(x + 1, y)
                visit(x, y - 1)
                visit(x, y + 1)
            }
            for (i in pixels.indices) if (!seen[i]) pixels[i] = 0
        }

        @Suppress("DEPRECATION") // The newer names need Android 11.
        private val webp = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
    }
}
