package app.minilove.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Uses the real application, including Hilt, navigation and saving. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class AppStartTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String) = compose.waitUntil(15_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Before
    fun finishWelcome() {
        waitFor("Just the two of you")
        compose.onNodeWithText("Start").assertIsNotEnabled()
        compose.onNodeWithText("Your name").performTextInput("Alex")
        compose.onNodeWithText("Partner's name").performTextInput("Sam")
        compose.onNodeWithText("Start").performScrollTo().performClick()
        waitFor("Thinking of you")
    }

    private fun openChat() {
        compose.onNodeWithText("Say hello").performClick()
        waitFor("Say the first thing")
    }

    private fun send(text: String) {
        compose.onNode(hasSetTextAction()).performTextInput(text)
        compose.onNodeWithContentDescription("Send").performClick()
        waitFor(text)
    }

    @Test
    fun aMessageGoesFromTheComposerToSeen() {
        openChat()
        send("Hello Sam")
        waitFor("Seen")
        compose.onNodeWithContentDescription("Back").performClick()
        waitFor("Thinking of you")
        compose.onNodeWithText("Hello Sam").assertIsDisplayed()
    }

    @Test
    fun anOwnMessageCanBeDeleted() {
        openChat()
        send("Oops")
        compose.onNode(hasText("Oops")).performTouchInput { longClick() }
        waitFor("Delete for both")
        compose.onNodeWithText("Delete for both").performClick()
        waitFor("Message deleted")
        compose.onNodeWithText("Oops").assertDoesNotExist()
    }

    @Test
    fun aReplyArrivesInTheChat() {
        openChat()
        compose.onNodeWithText("Get a reply").performClick()
        waitFor("❤️")
    }

    @Test
    fun theNudgeStartsItsCooldown() {
        compose.onNodeWithText("Thinking of you").performClick()
        waitFor("Sent")
        compose.onNode(hasText("Sent", substring = true)).assertIsNotEnabled()
    }

    @Test
    fun settingsChangeThePartnerName() {
        compose.onNode(hasContentDescription("Settings")).performClick()
        waitFor("Together since")
        compose.onNodeWithText("Partner's name").performClick()
        waitFor("Save")
        compose.onNode(hasSetTextAction()).performTextReplacement("Robin")
        compose.onNodeWithText("Save").performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Save").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Robin").assertIsDisplayed()
    }

    @Test
    fun theMoodShowsOnHome() {
        compose.onNodeWithText("Set your mood").performClick()
        waitFor("How are you feeling?")
        compose.onNode(hasSetTextAction()).performTextInput("sleepy")
        compose.onNodeWithText("Save").performClick()
        waitFor("\uD83D\uDE0A sleepy")
    }

    @Test
    fun noSampleContentIsShown() {
        compose.onNodeWithText("Update available", substring = true).assertDoesNotExist()
        compose.onNodeWithText("slow morning", substring = true).assertDoesNotExist()
    }
}
