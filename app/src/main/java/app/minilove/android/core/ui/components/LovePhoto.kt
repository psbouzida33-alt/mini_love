package app.minilove.android.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import app.minilove.android.core.model.Photo
import coil3.compose.AsyncImage

typealias PhotoLoader = suspend (String) -> ByteArray?

/** Shows an encrypted photo. It is decrypted in memory only and never written out as a readable file. */
@Composable
fun LovePhoto(
    photo: Photo,
    load: PhotoLoader,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val bytes by produceState<ByteArray?>(null, photo.file) { value = load(photo.file) }
    AsyncImage(bytes, contentDescription, modifier, contentScale = contentScale)
}
