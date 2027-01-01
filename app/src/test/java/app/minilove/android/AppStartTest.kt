package app.minilove.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Starts the real application, including Hilt and navigation. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppStartTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun opensOnTheFirstScreen() {
        compose.onNodeWithText("days together").assertIsDisplayed()
        // Sample update cards must never appear in the running app.
        compose.onNodeWithText("Update available", substring = true).assertDoesNotExist()
    }
}
