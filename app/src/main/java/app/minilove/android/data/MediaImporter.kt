package app.minilove.android.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.exifinterface.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import app.minilove.android.core.model.LocalMedia
import app.minilove.android.core.model.MediaType
import java.io.File
import java.util.UUID

/** Copies a picked photo or video into the app, so it still opens after a restart. */
internal class MediaImporter(private val context: Context, private val folder: File) {
    /** Returns null if the file cannot be read as a photo or video. */
    fun import(uri: Uri): LocalMedia? {
        folder.mkdirs()
        val isVideo = context.contentResolver.getType(uri)?.startsWith("video/") == true
        val target = File(folder, UUID.randomUUID().toString())
        val media = runCatching {
            context.contentResolver.openInputStream(uri)!!.use { input ->
                target.outputStream().use { input.copyTo(it) }
            }
            if (isVideo) video(target) else photo(target)
        }.getOrNull()
        if (media == null) target.delete()
        return media
    }

    private fun photo(file: File): LocalMedia? {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, size)
        if (size.outWidth <= 0 || size.outHeight <= 0) return null
        val rotation = runCatching {
            ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val sideways = rotation in ExifInterface.ORIENTATION_TRANSPOSE..ExifInterface.ORIENTATION_ROTATE_270
        return LocalMedia(
            file = file.name,
            thumbnail = file.name,
            type = MediaType.PHOTO,
            width = if (sideways) size.outHeight else size.outWidth,
            height = if (sideways) size.outWidth else size.outHeight,
        )
    }

    private fun video(file: File): LocalMedia? {
        val reader = MediaMetadataRetriever()
        try {
            reader.setDataSource(file.path)
            // The extracted frame is already turned the right way up, so its size is the real one.
            val frame = reader.getFrameAtTime(0) ?: return null
            val thumbnail = File(folder, "${file.name}.jpg")
            thumbnail.outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            return LocalMedia(
                file = file.name,
                thumbnail = thumbnail.name,
                type = MediaType.VIDEO,
                width = frame.width,
                height = frame.height,
                durationMs = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull(),
            )
        } finally {
            reader.release()
        }
    }
}
