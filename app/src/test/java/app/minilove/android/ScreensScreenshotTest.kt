package app.minilove.android

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.minilove.android.core.model.CoupleState
import app.minilove.android.core.model.Message
import app.minilove.android.core.model.MessageStatus
import app.minilove.android.core.model.Mood
import app.minilove.android.core.ui.theme.MiniLoveTheme
import app.minilove.android.feature.chat.ChatScreen
import app.minilove.android.feature.home.HomeScreen
import app.minilove.android.feature.memories.MemoriesScreen
import app.minilove.android.feature.settings.SettingsScreen
import app.minilove.android.feature.welcome.WelcomeScreen
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class, qualifiers = "w411dp-h891dp-xhdpi")
class ScreensScreenshotTest {
    private val evening = LocalDate.now().atTime(21, 38).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun message(id: Int, mine: Boolean, text: String, status: MessageStatus = MessageStatus.SEEN) =
        Message("$id", mine, evening + id * 60_000L, text, status = status, seenAt = if (mine) null else 1L)

    private val state = CoupleState(
        myName = "Alex",
        partnerName = "Sam",
        startEpochDay = LocalDate.now().minusDays(412).toEpochDay(),
        mood = Mood("☕", "slow morning", System.currentTimeMillis()),
        messages = listOf(
            message(0, false, "Made it home"),
            message(1, false, "The train was late again"),
            message(2, true, "Good. Miss you"),
            message(3, false, "❤️"),
            message(4, false, "وصلت إلى البيت، اشتقت إليك"),
            message(5, true, "See you at eight, then", MessageStatus.DELIVERED),
        ),
    )

    private fun capture(name: String, screen: @Composable () -> Unit) {
        for ((variant, dark, scale) in listOf(Triple("light", false, 1f), Triple("dark", true, 1f), Triple("large", false, 2f))) {
            captureRoboImage("src/test/screenshots/screen_${name}_$variant.png") {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                    MiniLoveTheme(dark, screen)
                }
            }
        }
    }

    @Test fun welcome() = capture("welcome") { WelcomeScreen { _, _ -> } }
    @Test fun home() = capture("home") { HomeScreen(state, {}, {}, {}, {}, {}) }
    @Test fun homeEmpty() = capture("home_empty") { HomeScreen(CoupleState("Alex", "Sam"), {}, {}, {}, {}, {}) }
    @Test fun chat() = capture("chat") { ChatScreen(state, ::File, {}, {}, {}, {}, {}, {}, {}, {}) }
    @Test fun memories() = capture("memories") { MemoriesScreen(emptyList(), ::File, {}, {}, {}, {}) }
    @Test fun settings() = capture("settings") { SettingsScreen(state, {}, {}) }
}
