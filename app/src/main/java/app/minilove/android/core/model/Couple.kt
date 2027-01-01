package app.minilove.android.core.model

import kotlinx.serialization.Serializable

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

/** A photo or video in the app's own storage. File names are relative to the media folder. */
@Serializable
data class LocalMedia(
    val file: String,
    val thumbnail: String,
    val type: MediaType,
    val width: Int,
    val height: Int,
    val durationMs: Long? = null,
) {
    val aspectRatio: Float get() = if (width > 0 && height > 0) width.toFloat() / height else 1f
}

@Serializable
data class Message(
    val id: String,
    val isMine: Boolean,
    val sentAt: Long,
    val text: String = "",
    val media: LocalMedia? = null,
    val status: MessageStatus = MessageStatus.SENDING,
    val deliveredAt: Long? = null,
    val seenAt: Long? = null,
    val deleted: Boolean = false,
)

@Serializable
data class Memory(val id: String, val addedAt: Long, val media: LocalMedia, val caption: String = "")

@Serializable
data class Mood(val emoji: String, val text: String, val setAt: Long)

@Serializable
data class CoupleState(
    val myName: String = "",
    val partnerName: String = "",
    val startEpochDay: Long? = null,
    val mood: Mood? = null,
    val seenSymbol: SeenSymbol = SeenSymbol.HEART,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val lastNudgeAt: Long? = null,
    val messages: List<Message> = emptyList(),
    val memories: List<Memory> = emptyList(),
) {
    val unread: Int get() = messages.count { !it.isMine && !it.deleted && it.seenAt == null }
}
