package app.minilove.android

import app.minilove.android.core.ui.components.NudgeUiState
import app.minilove.android.feature.home.nudgeState
import org.junit.Assert.assertEquals
import org.junit.Test

class NudgeStateTest {
    private fun after(seconds: Long) = nudgeState(lastNudgeAt = 0, now = seconds * 1000)

    @Test
    fun countsDownFromFiveMinutes() {
        assertEquals(NudgeUiState.Ready, nudgeState(null, 0))
        assertEquals(NudgeUiState.JustSent, after(1))
        assertEquals(NudgeUiState.Cooldown(5), after(3))
        assertEquals(NudgeUiState.Cooldown(1), after(299))
        assertEquals(NudgeUiState.Ready, after(300))
    }

    @Test
    fun recoversIfThePhoneClockMovedBack() = assertEquals(NudgeUiState.Ready, nudgeState(lastNudgeAt = 5000, now = 0))
}
