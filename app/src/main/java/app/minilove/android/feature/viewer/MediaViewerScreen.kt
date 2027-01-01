@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package app.minilove.android.feature.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.PlayerSurface
import app.minilove.android.R
import app.minilove.android.core.model.LocalMedia
import app.minilove.android.core.model.MediaType
import coil3.compose.AsyncImage
import java.io.File

@Composable
fun MediaViewerScreen(media: LocalMedia, file: File, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        if (media.type == MediaType.VIDEO) Video(media, file) else Photo(file)
        IconButton(onBack, Modifier.align(Alignment.TopStart).safeDrawingPadding()) {
            Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back), tint = Color.White)
        }
    }
}

@Composable
private fun Photo(file: File) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transform = rememberTransformableState { _, zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 4f)
        offset = if (scale == 1f) Offset.Zero else offset + pan * scale
    }
    AsyncImage(
        file,
        stringResource(R.string.media_photo),
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = {
                    scale = if (scale > 1f) 1f else 2f
                    offset = Offset.Zero
                })
            }
            .transformable(transform)
            .graphicsLayer {
                // Stop at the edges, so the picture can't be dragged out of sight.
                val limitX = size.width * (scale - 1) / 2
                val limitY = size.height * (scale - 1) / 2
                scaleX = scale
                scaleY = scale
                translationX = offset.x.coerceIn(-limitX, limitX)
                translationY = offset.y.coerceIn(-limitY, limitY)
            },
    )
}

@Composable
private fun Video(media: LocalMedia, file: File) {
    val context = LocalContext.current
    val player = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(file.toUri()))
            prepare()
            play()
        }
    }
    var playing by remember { mutableStateOf(true) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }
        }
        player.addListener(listener)
        onDispose { player.release() }
    }
    LifecycleResumeEffect(player) { onPauseOrDispose { player.pause() } }
    Box(
        Modifier.aspectRatio(media.aspectRatio).clickable(
            onClickLabel = stringResource(if (playing) R.string.video_pause else R.string.video_play),
        ) {
            if (playing) {
                player.pause()
            } else {
                if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                player.play()
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        PlayerSurface(player, Modifier.fillMaxSize())
        if (!playing) {
            Box(Modifier.size(64.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape), Alignment.Center) {
                Icon(painterResource(R.drawable.ic_play_arrow), null, tint = Color.White)
            }
        }
    }
}
