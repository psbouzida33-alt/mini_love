package app.minilove.android.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.minilove.android.R
import app.minilove.android.core.model.CoupleState
import app.minilove.android.core.model.MediaType
import app.minilove.android.core.model.Mood
import app.minilove.android.core.ui.components.ConnectionBanner
import app.minilove.android.core.ui.components.CoupleAvatars
import app.minilove.android.core.ui.components.DayCounter
import app.minilove.android.core.ui.components.LoveScreen
import app.minilove.android.core.ui.components.MemoriesRow
import app.minilove.android.core.ui.components.MoodChip
import app.minilove.android.core.ui.components.NudgeButton
import app.minilove.android.core.ui.components.NudgeUiState
import app.minilove.android.core.ui.components.PhotoLoader
import app.minilove.android.core.ui.components.SecondaryButton
import app.minilove.android.core.ui.components.ThreadCard
import app.minilove.android.core.ui.formatTime
import app.minilove.android.feature.pet.ActPicker
import app.minilove.android.feature.pet.CoupleStage
import app.minilove.android.feature.pet.PetCommand
import app.minilove.android.feature.pet.PetLook
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.delay

private const val COOLDOWN_MS = 5 * 60_000L
private const val MOOD_LIFE_MS = 24 * 60 * 60_000L
private const val NUDGE_SHOWN_MS = 60 * 60_000L

internal fun nudgeState(lastNudgeAt: Long?, now: Long): NudgeUiState {
    val passed = now - (lastNudgeAt ?: return NudgeUiState.Ready)
    return when {
        passed !in 0 until COOLDOWN_MS -> NudgeUiState.Ready
        passed < 2000 -> NudgeUiState.JustSent
        else -> NudgeUiState.Cooldown(((COOLDOWN_MS - passed + 59_999) / 60_000).toInt())
    }
}

internal fun Mood?.ifCurrent(now: Long) = this?.takeIf { now - it.setAt < MOOD_LIFE_MS }

@Composable
fun HomeScreen(
    state: CoupleState,
    onNudge: () -> Unit,
    onMood: (Mood?) -> Unit,
    onOpenChat: () -> Unit,
    onOpenMemories: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddFace: () -> Unit = {},
    onGoOutside: () -> Unit = {},
    photo: PhotoLoader = { null },
    online: Boolean = true,
    updateCard: @Composable () -> Unit = {},
) {
    val now by produceState(System.currentTimeMillis(), state.lastNudgeAt) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000)
        }
    }
    var editingMood by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var command by remember { mutableStateOf<PetCommand?>(null) }
    fun ask(act: String) {
        command = PetCommand((command?.id ?: 0) + 1, act)
        picking = false
    }
    LoveScreen(
        title = "",
        actions = {
            IconButton(onOpenSettings) {
                Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings_title))
            }
        },
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = 600.dp)) {
                if (!online) ConnectionBanner()
                Column(
                    Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    updateCard()
                    if (state.showPet) {
                        val nudged = state.partnerNudgeAt != null && now - state.partnerNudgeAt in 0 until NUDGE_SHOWN_MS
                        CoupleStage(
                            PetLook(state.myName, state.myPicture),
                            PetLook(state.partnerName, state.partnerPicture),
                            photo,
                            state.petSize.scale,
                            command = command,
                            greeting = if (nudged) stringResource(R.string.pet_nudge, state.partnerName) else null,
                        )
                        TextButton({ picking = true }) { Text(stringResource(R.string.pet_ask)) }
                        if (state.myPicture == null) {
                            SecondaryButton(stringResource(R.string.face_add), onAddFace)
                        } else if (!state.outside) {
                            SecondaryButton(stringResource(R.string.outside_go), onGoOutside)
                        }
                    } else {
                        CoupleAvatars(
                            state.myName, state.partnerName,
                            myPicture = state.myPicture, partnerPicture = state.partnerPicture, load = photo,
                        )
                    }
                    Text(state.partnerName, style = MaterialTheme.typography.headlineMedium)
                    state.partnerMood.ifCurrent(now)?.let { MoodChip(it.emoji, it.text) }
                    if (!state.showPet && state.partnerNudgeAt != null && now - state.partnerNudgeAt in 0 until NUDGE_SHOWN_MS) {
                        Text(
                            stringResource(R.string.nudge_received, state.partnerName),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    val mood = state.mood.ifCurrent(now)
                    TextButton({ editingMood = true }) {
                        Text(if (mood == null) stringResource(R.string.mood_set) else stringResource(R.string.mood_mine, "${mood.emoji} ${mood.text}".trim()))
                    }
                    state.startEpochDay?.let { start ->
                        val days = ChronoUnit.DAYS.between(LocalDate.ofEpochDay(start), LocalDate.now())
                        DayCounter(days.coerceAtLeast(0).toInt(), Modifier.padding(vertical = 8.dp))
                    }
                    val last = state.messages.lastOrNull()
                    ThreadCard(
                        preview = when {
                            last == null -> stringResource(R.string.chat_start)
                            last.deleted -> stringResource(R.string.message_deleted)
                            else -> last.text
                        },
                        time = last?.let { formatTime(it.sentAt) }.orEmpty(),
                        unread = state.unread,
                        onClick = onOpenChat,
                        media = MediaType.PHOTO.takeIf { last?.photo != null },
                    )
                    NudgeButton(if (online) nudgeState(state.lastNudgeAt, now) else NudgeUiState.Offline, onNudge)
                    MemoriesRow(onOpenMemories)
                }
            }
        }
    }
    if (picking) ActPicker(onPick = ::ask, onDismiss = { picking = false })
    if (editingMood) {
        MoodDialog(
            current = state.mood.ifCurrent(now),
            onSave = {
                onMood(it)
                editingMood = false
            },
            onDismiss = { editingMood = false },
        )
    }
}
