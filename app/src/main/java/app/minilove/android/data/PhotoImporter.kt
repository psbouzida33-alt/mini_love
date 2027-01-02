package app.minilove.android.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import kotlin.math.max

/** A picture ready to be stored. Photos are JPEG, cut-out faces are WebP. */
class ImportedPhoto(val jpeg: ByteArray, val width: Int, val height: Int)

/** Shrinks a picked photo. Re-encoding also removes the location and camera data. */
internal class PhotoImporter(private val context: Context) {
    /** Null if the file is not a readable photo. */
    fun import(uri: Uri, maxSide: Int = 1600, maxBytes: Int = 700_000): ImportedPhoto? = runCatching {
        val bitmap = decode(uri, maxSide) ?: return null
        for (quality in listOf(85, 75, 60, 45, 30)) {
            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
            if (output.size() <= maxBytes) return ImportedPhoto(output.toByteArray(), bitmap.width, bitmap.height)
        }
        null
    }.getOrNull()

    /** Loads a photo the right way up, no larger than [maxSide]. */
    fun decode(uri: Uri, maxSide: Int): Bitmap? = runCatching {
        val source = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(source, 0, source.size, bounds)
        val longest = max(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) return null
        // Decode at reduced size first, so a huge photo does not fill the memory.
        val options = BitmapFactory.Options().apply { inSampleSize = generateSequence(1) { it * 2 }.takeWhile { longest / it >= maxSide }.lastOrNull() ?: 1 }
        var bitmap = BitmapFactory.decodeByteArray(source, 0, source.size, options)
        val turn = Matrix().apply {
            val exif = ExifInterface(source.inputStream())
            if (exif.isFlipped) postScale(-1f, 1f)
            postRotate(exif.rotationDegrees.toFloat())
        }
        bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, turn, true)
        val factor = maxSide.toFloat() / max(bitmap.width, bitmap.height)
        if (factor < 1f) {
            bitmap = bitmap.scale((bitmap.width * factor).toInt().coerceAtLeast(1), (bitmap.height * factor).toInt().coerceAtLeast(1))
        }
        bitmap
    }.getOrNull()
}
