package app.minilove.android.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.minilove.android.R
import app.minilove.android.core.model.MediaType
import app.minilove.android.core.model.Photo
import app.minilove.android.core.ui.theme.LoveTheme

@Composable
fun CoupleAvatars(
    myName: String,
    partnerName: String,
    modifier: Modifier = Modifier,
    myPicture: Photo? = null,
    partnerPicture: Photo? = null,
    load: PhotoLoader = { null },
) {
    Row(modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy((-12).dp)) {
        Avatar(myName, mine = true, myPicture, load)
        Avatar(partnerName, mine = false, partnerPicture, load)
    }
}

@Composable
private fun Avatar(name: String, mine: Boolean, picture: Photo?, load: PhotoLoader) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(64.dp)
            .background(if (mine) colors.primaryContainer else colors.primary, CircleShape)
            .border(2.dp, colors.background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val first = name.trim().let { if (it.isEmpty()) "" else String(Character.toChars(it.codePointAt(0))) }
        Text(
            first.uppercase(),
            style = MaterialTheme.typography.headlineMedium,
            color = if (mine) colors.onPrimaryContainer else colors.onPrimary,
        )
        if (picture != null) LovePhoto(picture, load, null, Modifier.fillMaxSize().padding(2.dp).clip(CircleShape))
    }
}

@Composable
fun MoodChip(emoji: String, text: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainer) {
        Text(
            if (text.isBlank()) emoji else "$emoji $text",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
fun DayCounter(days: Int, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$days", style = MaterialTheme.typography.displayLarge)
        Text(
            pluralStringResource(R.plurals.days_together, days),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun UnreadBadge(count: Int, modifier: Modifier = Modifier) {
    val spoken = pluralStringResource(R.plurals.thread_unread, count, count)
    Box(
        modifier
            .defaultMinSize(24.dp, 24.dp)
            .background(MaterialTheme.colorScheme.primary, CircleShape)
            .padding(horizontal = 7.dp, vertical = 4.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (count > 99) "99+" else "$count",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/** [media] replaces the preview text with an icon and a word. */
@Composable
fun ThreadCard(
    preview: String,
    time: String,
    unread: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    media: MediaType? = null,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 72.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (media != null) {
                Icon(
                    painterResource(if (media == MediaType.PHOTO) R.drawable.ic_image else R.drawable.ic_videocam),
                    contentDescription = null,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    when (media) {
                        MediaType.PHOTO -> stringResource(R.string.media_photo)
                        MediaType.VIDEO -> stringResource(R.string.media_video)
                        null -> preview
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (unread > 0) FontWeight.SemiBold else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (time.isNotEmpty()) {
                    Text(
                        time,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (unread > 0) UnreadBadge(unread)
        }
    }
}

@Composable
fun MemoriesRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.background,
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_photo_library), contentDescription = null)
            Text(
                stringResource(R.string.memories_title),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ConnectionBanner(modifier: Modifier = Modifier) {
    val colors = LoveTheme.colors
    Surface(modifier.fillMaxWidth(), color = colors.noticeBg, contentColor = colors.onNotice) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_cloud_off), contentDescription = null, Modifier.size(20.dp))
            Text(stringResource(R.string.offline_banner), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(
        modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        action?.invoke()
    }
}
