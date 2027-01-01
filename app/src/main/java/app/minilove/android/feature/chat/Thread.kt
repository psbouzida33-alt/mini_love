package app.minilove.android.feature.chat

import app.minilove.android.core.model.Message
import app.minilove.android.core.model.MessageStatus
import app.minilove.android.core.ui.components.GroupPosition
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

sealed interface ThreadItem {
    val key: String

    data class Day(val date: LocalDate) : ThreadItem {
        override val key = "day-$date"
    }

    data object New : ThreadItem {
        override val key = "new"
    }

    data class Bubble(val message: Message, val position: GroupPosition, val showSeenLabel: Boolean) : ThreadItem {
        override val key = message.id
    }
}

private const val GROUP_GAP_MS = 5 * 60 * 1000L

/** Turns messages (oldest first) into rows, newest first, as the reversed list needs them. */
internal fun buildThread(messages: List<Message>, firstUnreadId: String?, zone: ZoneId): List<ThreadItem> {
    fun day(message: Message) = Instant.ofEpochMilli(message.sentAt).atZone(zone).toLocalDate()
    fun joined(above: Message?, below: Message?) = above != null && below != null &&
        above.isMine == below.isMine && below.sentAt - above.sentAt <= GROUP_GAP_MS &&
        day(above) == day(below) && below.id != firstUnreadId

    val newestSeen = messages.lastOrNull { it.isMine && !it.deleted && it.status == MessageStatus.SEEN }?.id
    val rows = mutableListOf<ThreadItem>()
    messages.forEachIndexed { index, message ->
        val above = messages.getOrNull(index - 1)
        if (above == null || day(above) != day(message)) rows += ThreadItem.Day(day(message))
        if (message.id == firstUnreadId) rows += ThreadItem.New
        val position = when (joined(above, message) to joined(message, messages.getOrNull(index + 1))) {
            false to false -> GroupPosition.SINGLE
            false to true -> GroupPosition.FIRST
            true to true -> GroupPosition.MIDDLE
            else -> GroupPosition.LAST
        }
        rows += ThreadItem.Bubble(message, position, showSeenLabel = message.id == newestSeen)
    }
    return rows.asReversed()
}
