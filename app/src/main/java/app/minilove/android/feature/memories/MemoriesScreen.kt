package app.minilove.android.feature.memories

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.minilove.android.R
import app.minilove.android.core.model.MediaType
import app.minilove.android.core.model.Memory
import app.minilove.android.core.ui.components.EmptyState
import app.minilove.android.core.ui.components.LoveScreen
import app.minilove.android.core.ui.components.PrimaryButton
import coil3.compose.AsyncImage
import java.io.File
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun MemoriesScreen(
    memories: List<Memory>,
    file: (String) -> File,
    onBack: () -> Unit,
    onAdd: (List<Uri>) -> Unit,
    onRemove: (String) -> Unit,
    onOpenMedia: (String) -> Unit,
) {
    val picker = rememberLauncherForActivityResult(PickMultipleVisualMedia(maxItems = 10), onAdd)
    val pick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageAndVideo)) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    val months = remember(memories) {
        memories.sortedByDescending { it.addedAt }
            .groupBy { YearMonth.from(Instant.ofEpochMilli(it.addedAt).atZone(ZoneId.systemDefault())) }
    }
    LoveScreen(
        title = stringResource(R.string.memories_title),
        onBack = onBack,
        actions = {
            IconButton(pick) { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.memories_add)) }
        },
    ) { padding ->
        if (memories.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                EmptyState(stringResource(R.string.memories_empty)) {
                    PrimaryButton(stringResource(R.string.memories_add), pick)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(112.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                months.forEach { (month, items) ->
                    item(key = month.toString(), span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            DateTimeFormatter.ofPattern("LLLL yyyy").format(month),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        )
                    }
                    items(items, key = { it.id }) { memory ->
                        val description = stringResource(
                            if (memory.media.type == MediaType.PHOTO) R.string.media_photo else R.string.media_video,
                        )
                        Box(
                            Modifier.aspectRatio(1f).combinedClickable(
                                onLongClickLabel = stringResource(R.string.memories_remove),
                                onLongClick = { removing = memory.id },
                                onClick = { onOpenMedia(memory.media.file) },
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                file(memory.media.thumbnail),
                                description,
                                Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                            if (memory.media.type == MediaType.VIDEO) {
                                Icon(painterResource(R.drawable.ic_play_arrow), null, tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
    removing?.let { id ->
        AlertDialog(
            onDismissRequest = { removing = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.memories_remove_title), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.memories_remove_body)) },
            confirmButton = {
                TextButton({
                    onRemove(id)
                    removing = null
                }) { Text(stringResource(R.string.memories_remove), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton({ removing = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
