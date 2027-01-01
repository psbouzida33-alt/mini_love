package app.minilove.android.feature.chat

import android.content.ClipData
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.minilove.android.R
import app.minilove.android.core.model.CoupleState
import app.minilove.android.core.model.MediaType
import app.minilove.android.core.model.Message
import app.minilove.android.core.ui.components.Composer
import app.minilove.android.core.ui.components.DaySeparator
import app.minilove.android.core.ui.components.DeletedBubble
import app.minilove.android.core.ui.components.EmptyState
import app.minilove.android.core.ui.components.LoveScreen
import app.minilove.android.core.ui.components.MediaBubble
import app.minilove.android.core.ui.components.MediaTileState
import app.minilove.android.core.ui.components.NewDivider
import app.minilove.android.core.ui.components.NewMessagesPill
import app.minilove.android.core.ui.components.TestVersionBanner
import app.minilove.android.core.ui.components.TextBubble
import app.minilove.android.core.ui.dayLabel
import app.minilove.android.core.ui.formatDuration
import app.minilove.android.core.ui.formatTime
import coil3.compose.AsyncImage
import java.io.File
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    state: CoupleState,
    file: (String) -> File,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onSendMedia: (List<Uri>) -> Unit,
    onSeen: () -> Unit,
    onDelete: (String) -> Unit,
    onSaveToMemories: (String) -> Unit,
    onOpenMedia: (String) -> Unit,
    onTestReply: () -> Unit,
) {
    val draft = rememberTextFieldState()
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val firstUnread by rememberSaveable {
        mutableStateOf(state.messages.find { !it.isMine && !it.deleted && it.seenAt == null }?.id)
    }
    val rows = remember(state.messages, firstUnread) {
        buildThread(state.messages, firstUnread, ZoneId.systemDefault())
    }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailsId by rememberSaveable { mutableStateOf<String?>(null) }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    var waiting by remember { mutableIntStateOf(0) }
    val picker = rememberLauncherForActivityResult(PickMultipleVisualMedia(maxItems = 10), onSendMedia)

    // Seen means: the chat is in front and the message has been on screen for a moment.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state.unread, waiting) {
        if (state.unread > 0 && waiting == 0) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                delay(500)
                onSeen()
            }
        }
    }
    val newest = state.messages.lastOrNull()
    var lastShown by rememberSaveable { mutableStateOf(newest?.id) }
    LaunchedEffect(newest?.id) {
        if (newest == null || newest.id == lastShown) return@LaunchedEffect
        lastShown = newest.id
        if (newest.isMine || list.firstVisibleItemIndex <= 2) list.animateScrollToItem(0) else waiting++
    }
    LaunchedEffect(list) {
        snapshotFlow { list.firstVisibleItemIndex == 0 }.collect { atBottom -> if (atBottom) waiting = 0 }
    }

    LoveScreen(
        title = state.partnerName,
        onBack = onBack,
        bottomBar = {
            Composer(
                state = draft,
                onSend = {
                    onSend(draft.text.toString())
                    draft.clearText()
                },
                onAttach = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageAndVideo)) },
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TestVersionBanner(actionLabel = stringResource(R.string.test_reply), onAction = onTestReply)
            Box(Modifier.weight(1f).fillMaxSize()) {
                if (rows.isEmpty()) {
                    EmptyState(stringResource(R.string.chat_empty), Modifier.align(Alignment.Center))
                }
                LazyColumn(
                    state = list,
                    reverseLayout = true,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(rows, key = { it.key }, contentType = { it::class }) { row ->
                        when (row) {
                            is ThreadItem.Day -> DaySeparator(dayLabel(row.date))
                            ThreadItem.New -> NewDivider()
                            is ThreadItem.Bubble -> MessageRow(
                                row = row,
                                state = state,
                                expanded = expandedId == row.message.id,
                                file = file,
                                onToggle = { expandedId = row.message.id.takeIf { it != expandedId } },
                                onSelect = { selectedId = row.message.id },
                                onOpenMedia = onOpenMedia,
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
                if (waiting > 0) {
                    NewMessagesPill(
                        waiting,
                        onClick = { scope.launch { list.animateScrollToItem(0) } },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                    )
                }
            }
        }
    }
    state.messages.find { it.id == selectedId && !it.deleted }?.let { message ->
        MessageActions(
            message = message,
            onDismiss = { selectedId = null },
            onDelete = { onDelete(message.id) },
            onSaveToMemories = { onSaveToMemories(message.id) },
            onDetails = { detailsId = message.id },
        )
    }
    state.messages.find { it.id == detailsId }?.let { MessageDetails(it) { detailsId = null } }
}

@Composable
private fun MessageRow(
    row: ThreadItem.Bubble,
    state: CoupleState,
    expanded: Boolean,
    file: (String) -> File,
    onToggle: () -> Unit,
    onSelect: () -> Unit,
    onOpenMedia: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val message = row.message
    val spaced = modifier.padding(top = if (row.position.joinsAbove) 3.dp else 12.dp)
    val time = formatTime(message.sentAt).takeIf { !row.position.joinsBelow || expanded || row.showSeenLabel }
    val haptics = LocalHapticFeedback.current
    val select = {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onSelect()
    }
    val media = message.media
    when {
        message.deleted -> DeletedBubble(message.isMine, spaced)
        media != null -> {
            val kind = stringResource(if (media.type == MediaType.PHOTO) R.string.media_photo else R.string.media_video)
            val sender = if (message.isMine) stringResource(R.string.message_you) else state.partnerName
            val description = stringResource(R.string.media_from, kind, sender)
            MediaBubble(
                type = media.type,
                state = MediaTileState.Ready,
                aspectRatio = media.aspectRatio,
                isMine = message.isMine,
                description = description,
                modifier = spaced,
                duration = media.durationMs?.let(::formatDuration),
                time = time,
                status = message.status,
                symbol = state.seenSymbol,
                showSeenLabel = row.showSeenLabel,
                onClick = { onOpenMedia(media.file) },
                onLongClick = select,
            ) { AsyncImage(file(media.thumbnail), description, it, contentScale = ContentScale.Crop) }
        }
        else -> TextBubble(
            text = message.text,
            isMine = message.isMine,
            modifier = spaced,
            position = row.position,
            time = time,
            status = message.status,
            symbol = state.seenSymbol,
            showSeenLabel = row.showSeenLabel,
            onClick = onToggle,
            onLongClick = select,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageActions(
    message: Message,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSaveToMemories: () -> Unit,
    onDetails: () -> Unit,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        @Composable
        fun Action(label: Int, danger: Boolean = false, action: () -> Unit) = DropdownMenuItem(
            text = {
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
            },
            onClick = {
                action()
                onDismiss()
            },
            contentPadding = PaddingValues(horizontal = 24.dp),
        )
        if (message.media == null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_copy), style = MaterialTheme.typography.labelLarge) },
                onClick = {
                    scope.launch {
                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("", message.text)))
                        onDismiss()
                    }
                },
                contentPadding = PaddingValues(horizontal = 24.dp),
            )
        } else {
            Action(R.string.action_save_memory, action = onSaveToMemories)
        }
        Action(R.string.action_details, action = onDetails)
        if (message.isMine) Action(R.string.action_delete, danger = true, action = onDelete)
    }
}

@Composable
private fun MessageDetails(message: Message, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(R.string.action_details), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                Text(stringResource(R.string.details_sent, formatTime(message.sentAt)))
                message.deliveredAt?.let { Text(stringResource(R.string.details_delivered, formatTime(it))) }
                message.seenAt?.let { Text(stringResource(R.string.details_seen, formatTime(it))) }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
