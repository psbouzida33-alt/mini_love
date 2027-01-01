package app.minilove.android.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.minilove.android.R
import app.minilove.android.core.model.MessageStatus
import app.minilove.android.core.model.SeenSymbol
import app.minilove.android.core.ui.theme.LoveTheme

@get:DrawableRes
val SeenSymbol.icon: Int
    get() = when (this) {
        SeenSymbol.HEART -> R.drawable.ic_favorite_filled
        SeenSymbol.STAR -> R.drawable.ic_star_filled
        SeenSymbol.MOON -> R.drawable.ic_bedtime_filled
        SeenSymbol.SPARKLE -> R.drawable.ic_sparkle_filled
    }

@Composable
fun MessageStatus.label(): String = stringResource(
    when (this) {
        MessageStatus.SENDING -> R.string.status_sending
        MessageStatus.SENT -> R.string.status_sent
        MessageStatus.DELIVERED -> R.string.status_delivered
        MessageStatus.SEEN -> R.string.status_seen
        MessageStatus.FAILED -> R.string.status_failed
    },
)

/** The "vu" state. Each status has its own shape, so it never depends on color alone. */
@Composable
fun SeenIndicator(
    status: MessageStatus,
    symbol: SeenSymbol,
    modifier: Modifier = Modifier,
    contentDescription: String? = status.label(),
) {
    val scale = remember { Animatable(1f) }
    var previous by remember { mutableStateOf(status) }
    LaunchedEffect(status) {
        // Pop only on a live change to Seen, never when an old message scrolls into view.
        if (status == MessageStatus.SEEN && previous != MessageStatus.SEEN) {
            previous = status
            scale.snapTo(0.6f)
            scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
        }
        previous = status
    }
    Icon(
        painter = painterResource(
            when (status) {
                MessageStatus.SENDING -> R.drawable.ic_schedule
                MessageStatus.SENT -> R.drawable.ic_check
                MessageStatus.DELIVERED -> R.drawable.ic_done_all
                MessageStatus.SEEN -> symbol.icon
                MessageStatus.FAILED -> R.drawable.ic_error
            },
        ),
        contentDescription = contentDescription,
        tint = when (status) {
            MessageStatus.SEEN -> MaterialTheme.colorScheme.tertiary
            MessageStatus.FAILED -> MaterialTheme.colorScheme.error
            else -> LoveTheme.colors.metaMine
        },
        modifier = modifier
            .size(16.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
    )
}
