package app.minilove.android.feature.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import app.minilove.android.R
import app.minilove.android.core.model.Photo
import app.minilove.android.core.ui.components.LovePhoto
import app.minilove.android.core.ui.components.PhotoLoader

@Composable
fun PhotoViewerScreen(photo: Photo, load: PhotoLoader, onBack: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transform = rememberTransformableState { _, zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 4f)
        offset = if (scale == 1f) Offset.Zero else offset + pan * scale
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        LovePhoto(
            photo,
            load,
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
            contentScale = ContentScale.Fit,
        )
        IconButton(onBack, Modifier.align(Alignment.TopStart).safeDrawingPadding()) {
            Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back), tint = Color.White)
        }
    }
}
