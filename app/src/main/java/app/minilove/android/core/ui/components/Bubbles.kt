package app.minilove.android.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import app.minilove.android.R
import app.minilove.android.core.model.MediaType
import app.minilove.android.core.model.MessageStatus
import app.minilove.android.core.model.SeenSymbol
import app.minilove.android.core.ui.theme.LoveTheme

/** Where a bubble sits in a run of messages from the same person. */
enum class GroupPosition(val joinsAbove: Boolean, val joinsBelow: Boolean) {
    SINGLE(false, false), FIRST(false, true), MIDDLE(true, true), LAST(true, false)
}

internal fun bubbleShape(isMine: Boolean, position: GroupPosition): Shape {
    val above = if (position.joinsAbove) 6.dp else 20.dp
    val below = if (position.joinsBelow) 6.dp else 20.dp
    return if (isMine) {
        RoundedCornerShape(topStart = 20.dp, topEnd = above, bottomEnd = below, bottomStart = 20.dp)
    } else {
        RoundedCornerShape(topStart = above, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = below)
    }
}

/** Aligns a message, limits its width and puts the metadata under it. */
@Composable
private fun MessageFrame(
    isMine: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    meta: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val side = if (isMine) Alignment.End else Alignment.Start
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .then(
                if (onClick != null || onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = null,
                        indication = null,
                        onLongClick = onLongClick,
                        onClick = onClick ?: {},
                    )
                } else {
                    Modifier
                },
            )
            .semantics(mergeDescendants = true) {},
    ) {
        val limit = min(maxWidth * 0.78f, 420.dp)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = side) {
            Box(Modifier.widthIn(max = limit)) { content() }
            meta?.invoke()
        }
    }
}

@Composable
private fun MessageMeta(
    time: String,
    status: MessageStatus?,
    symbol: SeenSymbol,
    showSeenLabel: Boolean,
) {
    FlowRow(
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        val style = MaterialTheme.typography.labelSmall
        Text(time, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (status != null) {
            val spelledOut = status == MessageStatus.FAILED || (status == MessageStatus.SEEN && showSeenLabel)
            SeenIndicator(status, symbol, contentDescription = if (spelledOut) null else status.label())
            if (spelledOut) {
                Text(
                    status.label(),
                    style = style,
                    color = if (status == MessageStatus.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

/** [time] is null for messages inside a group, where only the last one shows its metadata. */
@Composable
fun TextBubble(
    text: String,
    isMine: Boolean,
    modifier: Modifier = Modifier,
    position: GroupPosition = GroupPosition.SINGLE,
    time: String? = null,
    status: MessageStatus? = null,
    symbol: SeenSymbol = SeenSymbol.HEART,
    showSeenLabel: Boolean = false,
    onRetry: () -> Unit = {},
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    MessageFrame(
        isMine = isMine,
        modifier = modifier,
        onClick = if (status == MessageStatus.FAILED) onRetry else onClick,
        onLongClick = onLongClick,
        meta = time?.let { { MessageMeta(it, status.takeIf { isMine }, symbol, showSeenLabel) } },
    ) {
        if (isShortEmoji(text)) {
            Text(text, fontSize = 40.sp, lineHeight = 52.sp, modifier = Modifier.padding(horizontal = 4.dp))
        } else {
            Surface(
                shape = bubbleShape(isMine, position),
                color = bubbleColor(isMine),
                contentColor = bubbleContentColor(isMine),
            ) {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun bubbleColor(isMine: Boolean) =
    if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh

@Composable
private fun bubbleContentColor(isMine: Boolean) =
    if (isMine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface

@Composable
fun DeletedBubble(isMine: Boolean, modifier: Modifier = Modifier) {
    MessageFrame(isMine, modifier) {
        OutlinedNote {
            Text(
                stringResource(R.string.message_deleted),
                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
            )
        }
    }
}

@Composable
fun UndecryptableBubble(isMine: Boolean, onRestore: () -> Unit, modifier: Modifier = Modifier) {
    MessageFrame(isMine, modifier) {
        OutlinedNote {
            Column {
                Text(stringResource(R.string.message_undecryptable), style = MaterialTheme.typography.bodyLarge)
                TextButton(onClick = onRestore) { Text(stringResource(R.string.message_restore)) }
            }
        }
    }
}

@Composable
private fun OutlinedNote(content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) { content() }
    }
}

sealed interface MediaTileState {
    data object Ready : MediaTileState
    data class Uploading(val progress: Float) : MediaTileState
    data class NotDownloaded(val size: String) : MediaTileState
    data object UploadFailed : MediaTileState
    data object Gone : MediaTileState
}

/** [thumbnail] draws the picture and must fill the space it is given. */
@Composable
fun MediaBubble(
    type: MediaType,
    state: MediaTileState,
    aspectRatio: Float,
    isMine: Boolean,
    description: String,
    modifier: Modifier = Modifier,
    duration: String? = null,
    caption: String? = null,
    time: String? = null,
    status: MessageStatus? = null,
    symbol: SeenSymbol = SeenSymbol.HEART,
    showSeenLabel: Boolean = false,
    onClick: () -> Unit = {},
    onCancel: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    thumbnail: @Composable (Modifier) -> Unit,
) {
    val ratio = aspectRatio.coerceIn(3f / 4f, 16f / 9f)
    // 320 dp is the tallest a tile may be, so tall pictures also get narrower.
    val tileWidth = min(260.dp, 320.dp * ratio)
    MessageFrame(
        isMine = isMine,
        modifier = modifier,
        onLongClick = onLongClick,
        meta = time?.let { { MessageMeta(it, status.takeIf { isMine }, symbol, showSeenLabel) } },
    ) {
        Surface(
            shape = if (caption == null) MaterialTheme.shapes.medium else MaterialTheme.shapes.large,
            color = bubbleColor(isMine),
            contentColor = bubbleContentColor(isMine),
        ) {
            Column(Modifier.width(tileWidth)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(ratio)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .combinedClickable(
                            enabled = state != MediaTileState.Gone && state !is MediaTileState.Uploading,
                            onClickLabel = description,
                            role = Role.Button,
                            onLongClick = onLongClick,
                            onClick = onClick,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state != MediaTileState.Gone) thumbnail(Modifier.matchParentSize())
                    MediaOverlay(type, state, onCancel)
                    if (duration != null && state != MediaTileState.Gone) {
                        ScrimPill(Modifier.align(Alignment.BottomStart).padding(8.dp)) {
                            Text(duration, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (caption != null) {
                    Text(
                        caption,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }
}

private val Scrim = Color.Black.copy(alpha = 0.6f)

@Composable
private fun androidx.compose.foundation.layout.BoxScope.MediaOverlay(
    type: MediaType,
    state: MediaTileState,
    onCancel: () -> Unit,
) {
    when (state) {
        MediaTileState.Ready -> if (type == MediaType.VIDEO) {
            Box(Modifier.size(48.dp).background(Scrim, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_play_arrow), null, tint = Color.White)
            }
        }
        is MediaTileState.Uploading -> {
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.4f)))
            CircularProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.size(48.dp),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.3f),
            )
            IconButton(onClick = onCancel) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.media_cancel), tint = Color.White)
            }
        }
        is MediaTileState.NotDownloaded -> ScrimPill {
            Icon(painterResource(R.drawable.ic_download), null, Modifier.size(20.dp))
            Text(state.size, style = MaterialTheme.typography.labelLarge)
        }
        MediaTileState.UploadFailed -> {
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.4f)))
            ScrimPill {
                Icon(painterResource(R.drawable.ic_refresh), null, Modifier.size(20.dp))
                Text(stringResource(R.string.media_retry), style = MaterialTheme.typography.labelLarge)
            }
        }
        MediaTileState.Gone -> Text(
            stringResource(R.string.media_gone),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun ScrimPill(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(modifier, shape = CircleShape, color = Scrim, contentColor = Color.White) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { content() }
    }
}

@Composable
fun DaySeparator(label: String, modifier: Modifier = Modifier) {
    Text(
        label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth().padding(vertical = 12.dp),
    )
}

@Composable
fun NewDivider(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outline)
        Text(
            stringResource(R.string.thread_new),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
fun NewMessagesPill(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 36.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(
                pluralStringResource(R.plurals.thread_new_count, count, count),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
