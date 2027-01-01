package app.minilove.android

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Density
import app.minilove.android.core.model.CoupleState
import app.minilove.android.core.model.Message
import app.minilove.android.core.model.MessageStatus
import app.minilove.android.core.model.Mood
import app.minilove.android.core.ui.theme.MiniLoveTheme
import app.minilove.android.data.PairingProblem
import app.minilove.android.data.PairingState
import app.minilove.android.feature.chat.ChatScreen
import app.minilove.android.feature.home.HomeScreen
import app.minilove.android.feature.memories.MemoriesScreen
import app.minilove.android.feature.settings.SettingsScreen
import app.minilove.android.feature.pairing.PairingActions
import app.minilove.android.feature.pairing.PairingScreens
import app.minilove.android.feature.settings.SettingsActions
import com.github.takahirom.roborazzi.captureRoboImage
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
        partnerMood = Mood("☕", "slow morning", System.currentTimeMillis()),
        partnerNudgeAt = System.currentTimeMillis() - 60_000,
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
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale), LocalInspectionMode provides true) {
                    MiniLoveTheme(dark, screen)
                }
            }
        }
    }

    @Test fun welcome() = capture("welcome") { PairingScreens(PairingState.SignedOut, PairingActions()) }
    private fun pairing(name: String, state: PairingState) = capture(name) { PairingScreens(state, PairingActions()) }

    @Test fun name() = pairing("name", PairingState.NeedsName)
    @Test fun pair() = pairing("pair", PairingState.Unpaired("Alex", problem = PairingProblem.INVITE_GONE))
    @Test fun invite() = pairing("invite", PairingState.Inviting("minilove://pair/" + "a".repeat(24) + "/alex/" + "b".repeat(43), System.currentTimeMillis() + 1_799_500))
    @Test fun confirm() = pairing("confirm", PairingState.ConfirmPartner("Sam"))
    @Test fun home() = capture("home") { HomeScreen(state, {}, {}, {}, {}, {}) }
    @Test fun homeEmpty() = capture("home_empty") { HomeScreen(CoupleState("Alex", "Sam"), {}, {}, {}, {}, {}) }
    @Test fun chat() = capture("chat") { ChatScreen(state, { null }, true, {}, {}, {}, {}, {}, {}, {}, {}, {}) }
    @Test fun memories() = capture("memories") { MemoriesScreen(emptyList(), { null }, {}, {}, {}, {}) }
    @Test fun settings() = capture("settings") { SettingsScreen(state, SettingsActions(), {}) }
}
