package app.minilove.android.core.model

import kotlinx.serialization.Serializable

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

/** Mini Hachim's three sizes. */
enum class PetSize(val scale: Float) { SMALL(0.62f), MEDIUM(0.85f), LARGE(1.1f) }

/** A photo in this phone's encrypted storage. */
@Serializable
data class Photo(val file: String, val width: Int, val height: Int) {
    val aspectRatio: Float get() = if (width > 0 && height > 0) width.toFloat() / height else 1f
}

@Serializable
data class Message(
    val id: String,
    val isMine: Boolean,
    val sentAt: Long,
    val text: String = "",
    val photo: Photo? = null,
    val status: MessageStatus = MessageStatus.SENDING,
    val deliveredAt: Long? = null,
    val seenAt: Long? = null,
    val deleted: Boolean = false,
    /** Arrived, but this phone's key cannot open it. */
    val unreadable: Boolean = false,
    /** The server already knows what this phone did last: seen it, or deleted it. */
    val reported: Boolean = true,
)

@Serializable
data class Memory(val id: String, val addedAt: Long, val photo: Photo, val uploaded: Boolean = true)

@Serializable
data class Mood(val emoji: String, val text: String, val setAt: Long)

@Serializable
data class CoupleState(
    val myName: String = "",
    val partnerName: String = "",
    val startEpochDay: Long? = null,
    val mood: Mood? = null,
    val partnerMood: Mood? = null,
    val myPicture: Photo? = null,
    val partnerPicture: Photo? = null,
    val seenSymbol: SeenSymbol = SeenSymbol.HEART,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val showPet: Boolean = true,
    /** The characters also walk over other apps. */
    val outside: Boolean = false,
    val petSize: PetSize = PetSize.MEDIUM,
    val lastNudgeAt: Long? = null,
    val partnerNudgeAt: Long? = null,
    val messages: List<Message> = emptyList(),
    val memories: List<Memory> = emptyList(),
) {
    val unread: Int get() = messages.count { !it.isMine && !it.deleted && !it.unreadable && it.seenAt == null }
}
