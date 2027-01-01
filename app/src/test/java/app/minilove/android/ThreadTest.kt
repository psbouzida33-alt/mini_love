package app.minilove.android

import app.minilove.android.core.model.Message
import app.minilove.android.core.model.MessageStatus
import app.minilove.android.core.ui.components.GroupPosition
import app.minilove.android.feature.chat.ThreadItem
import app.minilove.android.feature.chat.buildThread
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class ThreadTest {
    private val minute = 60_000L
    private fun message(id: String, mine: Boolean, at: Long, status: MessageStatus = MessageStatus.SENT) =
        Message(id, mine, at, id, status = status)

    private fun thread(vararg messages: Message, unread: String? = null) =
        buildThread(messages.toList(), unread, ZoneOffset.UTC).asReversed()

    private fun positions(items: List<ThreadItem>) = items.filterIsInstance<ThreadItem.Bubble>().map { it.position }

    @Test
    fun groupsOnePersonWithinFiveMinutes() = assertEquals(
        listOf(GroupPosition.FIRST, GroupPosition.MIDDLE, GroupPosition.LAST, GroupPosition.SINGLE, GroupPosition.SINGLE),
        positions(
            thread(
                message("a", true, 0), message("b", true, minute), message("c", true, 6 * minute),
                message("d", false, 7 * minute), message("e", false, 13 * minute),
            ),
        ),
    )

    @Test
    fun startsEachDayWithASeparatorAndSplitsTheGroup() {
        val midnight = 24 * 60 * minute
        val items = thread(message("a", true, midnight - 1), message("b", true, midnight + 1))
        assertEquals(listOf("day-1970-01-01", "a", "day-1970-01-02", "b"), items.map { it.key })
        assertEquals(listOf(GroupPosition.SINGLE, GroupPosition.SINGLE), positions(items))
    }

    @Test
    fun marksTheFirstUnreadMessage() = assertEquals(
        listOf("day-1970-01-01", "a", "new", "b"),
        thread(message("a", false, 0), message("b", false, 1), unread = "b").map { it.key },
    )

    @Test
    fun spellsOutSeenOnlyOnTheNewestSeenMessage() {
        val items = thread(
            message("a", true, 0, MessageStatus.SEEN), message("b", true, 1, MessageStatus.SEEN),
            message("c", true, 2, MessageStatus.DELIVERED),
        )
        assertEquals(listOf("b"), items.filterIsInstance<ThreadItem.Bubble>().filter { it.showSeenLabel }.map { it.message.id })
    }
}
