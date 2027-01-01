package app.minilove.android.data

import app.minilove.android.core.model.Mood
import app.minilove.android.core.model.SeenSymbol
import java.nio.ByteBuffer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal val payloadJson = Json { ignoreUnknownKeys = true; coerceInputValues = true }

@Serializable
internal data class PhotoSize(val width: Int, val height: Int)

@Serializable
internal data class MessageContent(val text: String = "", val photo: PhotoSize? = null)

@Serializable
internal data class MemoryContent(val addedAt: Long, val photo: PhotoSize)

@Serializable
internal data class ProfileContent(val name: String, val mood: Mood? = null, val picture: PhotoSize? = null)

@Serializable
internal data class SettingsContent(val startEpochDay: Long? = null, val seenSymbol: SeenSymbol = SeenSymbol.HEART)

/** One encrypted value is a short JSON header followed by the photo, if there is one. */
internal inline fun <reified T> pack(content: T, photo: ByteArray? = null): ByteArray {
    val header = payloadJson.encodeToString(content).encodeToByteArray()
    return ByteBuffer.allocate(4 + header.size + (photo?.size ?: 0)).putInt(header.size).put(header).apply {
        if (photo != null) put(photo)
    }.array()
}

internal inline fun <reified T> unpack(bytes: ByteArray): Pair<T, ByteArray> {
    val buffer = ByteBuffer.wrap(bytes)
    val size = buffer.getInt()
    require(size in 0..buffer.remaining()) { "Broken payload" }
    val header = ByteArray(size).also(buffer::get)
    return payloadJson.decodeFromString<T>(header.decodeToString()) to ByteArray(buffer.remaining()).also(buffer::get)
}
