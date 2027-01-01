package app.minilove.android

import app.minilove.android.core.ui.components.isShortEmoji
import org.junit.Assert.assertEquals
import org.junit.Test

class ShortEmojiTest {
    private fun check(expected: Boolean, vararg texts: String) =
        texts.forEach { assertEquals("\"$it\"", expected, isShortEmoji(it)) }

    @Test
    fun oneToThreeEmojiAreShownLarge() =
        check(true, "❤️", "😀😀", "😀😀😀", " 🥰 ", "👍🏽", "👨‍👩‍👧", "🇹🇳🇫🇷", "1️⃣", "❤️‍🔥")

    @Test
    fun anythingElseIsANormalMessage() =
        check(false, "", "  ", "ok", "1", "12", "😀😀😀😀", "😀 ok", "love ❤️", "#", "🇹")
}
