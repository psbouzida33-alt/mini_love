package app.minilove.android.feature.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.minilove.android.R
import app.minilove.android.core.model.MediaType
import app.minilove.android.core.model.MessageStatus
import app.minilove.android.core.model.SeenSymbol
import app.minilove.android.core.ui.components.Composer
import app.minilove.android.core.ui.components.ConnectionBanner
import app.minilove.android.core.ui.components.CoupleAvatars
import app.minilove.android.core.ui.components.DayCounter
import app.minilove.android.core.ui.components.DaySeparator
import app.minilove.android.core.ui.components.DeletedBubble
import app.minilove.android.core.ui.components.EmptyState
import app.minilove.android.core.ui.components.GroupPosition
import app.minilove.android.core.ui.components.MediaBubble
import app.minilove.android.core.ui.components.MediaTileState
import app.minilove.android.core.ui.components.MemoriesRow
import app.minilove.android.core.ui.components.MoodChip
import app.minilove.android.core.ui.components.NewDivider
import app.minilove.android.core.ui.components.NewMessagesPill
import app.minilove.android.core.ui.components.NudgeButton
import app.minilove.android.core.ui.components.NudgeUiState
import app.minilove.android.core.ui.components.PrimaryButton
import app.minilove.android.core.ui.components.SecondaryButton
import app.minilove.android.core.ui.components.SkeletonBlock
import app.minilove.android.core.ui.components.TextBubble
import app.minilove.android.core.ui.components.ThreadCard
import app.minilove.android.core.ui.components.UndecryptableBubble
import app.minilove.android.core.ui.theme.MiniLoveTheme
import app.minilove.android.core.update.UpdateInfo
import app.minilove.android.core.update.UpdateProblem
import app.minilove.android.core.update.UpdateState
import app.minilove.android.feature.update.UpdateCard

/** Every component with sample data. Development only; the sample text is not translated. */
@Composable
fun GalleryScreen(bottom: @Composable () -> Unit = {}) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(
            Modifier.verticalScroll(rememberScrollState()).safeDrawingPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = 600.dp).padding(vertical = 16.dp)) {
                HomeSamples()
                ChatSamples()
                bottom()
            }
        }
    }
}

@Composable
fun HomeSamples() {
    ConnectionBanner()
    Column(
        Modifier.fillMaxWidth().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CoupleAvatars("Alex", "Sam")
        Text("Sam", style = MaterialTheme.typography.headlineMedium)
        MoodChip("☕", "slow morning")
        DayCounter(412)
        ThreadCard("", "21:42", unread = 2, onClick = {}, media = MediaType.PHOTO)
        ThreadCard("Good. Miss you", "21:40", unread = 0, onClick = {})
        var nudged by rememberSaveable { mutableStateOf(false) }
        NudgeButton(if (nudged) NudgeUiState.JustSent else NudgeUiState.Ready, onNudge = { nudged = true })
        NudgeButton(NudgeUiState.Cooldown(4), onNudge = {})
        NudgeButton(NudgeUiState.Offline, onNudge = {})
        MemoriesRow(onClick = {})
        PrimaryButton("Yes, pair us", onClick = {})
        SecondaryButton("That's not my partner", onClick = {})
        EmptyState(stringResource(R.string.memories_empty))
        SkeletonBlock(Modifier.fillMaxWidth().height(72.dp))
    }
}

@Composable
fun ChatSamples() {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        DaySeparator("Today")
        TextBubble("Made it home", isMine = false, position = GroupPosition.FIRST)
        TextBubble("The train was late again", isMine = false, position = GroupPosition.LAST, time = "21:38")
        TextBubble("Good. Miss you", true, time = "21:40", status = MessageStatus.SEEN, showSeenLabel = true)
        TextBubble("❤️", isMine = false, time = "21:41")
        NewDivider()
        SeenSymbol.entries.forEach {
            TextBubble("Seen with ${it.name.lowercase()}", true, time = "21:41", status = MessageStatus.SEEN, symbol = it)
        }
        listOf(MessageStatus.DELIVERED, MessageStatus.SENT, MessageStatus.SENDING, MessageStatus.FAILED).forEach {
            TextBubble(it.name.lowercase().replaceFirstChar(Char::uppercase), true, time = "21:42", status = it)
        }
        TextBubble("وصلت إلى البيت، اشتقت إليك", isMine = false, time = "21:43")
        DeletedBubble(isMine = true)
        UndecryptableBubble(isMine = false, onRestore = {})
        MediaSample(MediaType.PHOTO, MediaTileState.Ready, 3f / 4f, caption = "Look at this sky")
        MediaSample(MediaType.VIDEO, MediaTileState.Ready, 16f / 9f)
        MediaSample(MediaType.PHOTO, MediaTileState.Uploading(0.6f), 4f / 3f)
        MediaSample(MediaType.VIDEO, MediaTileState.NotDownloaded("18 MB"), 16f / 9f)
        MediaSample(MediaType.PHOTO, MediaTileState.UploadFailed, 4f / 3f)
        MediaSample(MediaType.PHOTO, MediaTileState.Gone, 16f / 9f)
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.Center) {
            NewMessagesPill(2, onClick = {})
        }
        val draft = rememberTextFieldState("See you at eight")
        Composer(draft, onSend = { draft.clearText() }, onAttach = {})
        Composer(rememberTextFieldState(), onSend = {}, onAttach = {})
    }
}

/** Kept out of the running app, where it would look like a real update. */
@Composable
fun UpdateSamples() {
    val info = UpdateInfo(3, "0.3.0", "", "", 1, "Pairing and messages")
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(
            UpdateState.Available(info),
            UpdateState.NeedsPermission(info),
            UpdateState.Downloading(info, 0.4f),
            UpdateState.Installing(info),
            UpdateState.Available(info, UpdateProblem.FAILED),
            UpdateState.Available(info, UpdateProblem.BLOCKED),
        ).forEach { UpdateCard(it, onUpdate = {}, onAllow = {}) }
    }
}

@Composable
private fun MediaSample(type: MediaType, state: MediaTileState, ratio: Float, caption: String? = null) {
    MediaBubble(
        type = type,
        state = state,
        aspectRatio = ratio,
        isMine = true,
        description = type.name.lowercase(),
        duration = if (type == MediaType.VIDEO) "0:14" else null,
        caption = caption,
        time = "21:44",
        status = MessageStatus.DELIVERED,
    ) { modifier ->
        Box(modifier.background(Brush.verticalGradient(listOf(Color(0xFF6C7FA8), Color(0xFFE8B49A)))))
    }
}

@Preview(name = "Light", heightDp = 2600)
@Composable
private fun LightPreview() = MiniLoveTheme(dark = false) { GalleryScreen(bottom = { UpdateSamples() }) }

@Preview(name = "Dark", heightDp = 2600)
@Composable
private fun DarkPreview() = MiniLoveTheme(dark = true) { GalleryScreen(bottom = { UpdateSamples() }) }

@Preview(name = "Large text", fontScale = 2f, heightDp = 3600)
@Composable
private fun LargeTextPreview() = MiniLoveTheme(dark = false) { GalleryScreen(bottom = { UpdateSamples() }) }

@Preview(name = "Right to left", locale = "ar", heightDp = 2600)
@Composable
private fun RtlPreview() = MiniLoveTheme(dark = false) { GalleryScreen(bottom = { UpdateSamples() }) }
