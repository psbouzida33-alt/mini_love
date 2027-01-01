package app.minilove.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Starts the real application, including Hilt and Firebase, on a phone that has never been used. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class AppStartTest {
    /** On a phone Firebase starts by itself. Robolectric does not run that step. */
    @get:Rule(order = 0)
    val firebase = object : ExternalResource() {
        override fun before() {
            val context = RuntimeEnvironment.getApplication()
            assumeTrue("google-services.json is missing", FirebaseOptions.fromResource(context) != null)
            if (FirebaseApp.getApps(context).isEmpty()) FirebaseApp.initializeApp(context)
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun asksToSignInFirst() {
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Continue with Google").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Just the two of you").assertIsDisplayed()
    }
}
