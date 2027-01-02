package app.minilove.android.feature.face

import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import app.minilove.android.R
import app.minilove.android.core.model.Photo
import app.minilove.android.core.ui.components.LoveScreen
import app.minilove.android.core.ui.components.PrimaryButton
import app.minilove.android.core.ui.components.SecondaryButton
import app.minilove.android.data.ImportedPhoto
import app.minilove.android.feature.pet.Character
import app.minilove.android.feature.pet.PetActivity
import app.minilove.android.feature.pet.PetColors
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.launch

/** Move and zoom the photo until the face fills the head shape, then see it on the character. */
@Composable
fun FaceMakerScreen(uri: Uri, onDone: (ImportedPhoto) -> Unit, onUnreadable: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val cutter = remember { FaceCutter(context.applicationContext) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var found by remember { mutableStateOf<RectF?>(null) }
    var result by remember { mutableStateOf<ImportedPhoto?>(null) }
    LaunchedEffect(uri) {
        val loaded = cutter.load(uri)
        if (loaded == null) {
            onUnreadable()
        } else {
            found = cutter.findHead(loaded)
            photo = loaded
        }
    }
    LoveScreen(stringResource(R.string.face_title), onBack = { if (result != null) result = null else onBack() }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            val source = photo
            val face = result
            when {
                face != null -> FacePreview(face, onUse = { onDone(face) }, onAgain = { result = null })
                source != null -> FaceFraming(source, found) { frame -> result = cutter.cut(source, frame) }
                else -> CircularProgressIndicator()
            }
        }
    }
}

@Composable
private fun FaceFraming(photo: Bitmap, found: RectF?, onCut: suspend (RectF) -> Unit) {
    val image = remember(photo) { photo.asImageBitmap() }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var area by remember { mutableStateOf(Size.Zero) }
    var scale by remember { mutableFloatStateOf(0f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    // The head shape's box, in the middle of the area.
    val boxWidth = min(area.width * 0.72f, area.height * 0.86f * 0.8f)
    val box = Size(boxWidth, boxWidth * 1.25f)
    val corner = Offset((area.width - box.width) / 2, (area.height - box.height) / 2)
    val smallest = if (area == Size.Zero) 0f else max(box.width / photo.width, box.height / photo.height)

    fun place(newScale: Float, newOffset: Offset) {
        scale = newScale.coerceIn(smallest, smallest * 20)
        // The photo always covers the head shape, so there are no empty corners in the cut-out.
        offset = Offset(
            newOffset.x.coerceIn(corner.x + box.width - photo.width * scale, corner.x),
            newOffset.y.coerceIn(corner.y + box.height - photo.height * scale, corner.y),
        )
    }
    LaunchedEffect(area) {
        if (smallest <= 0f) return@LaunchedEffect
        if (found != null) {
            val fit = box.width / found.width()
            place(fit, corner - Offset(found.left, found.top) * fit)
        } else {
            place(smallest, Offset((area.width - photo.width * smallest) / 2, (area.height - photo.height * smallest) / 2))
        }
    }

    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            stringResource(R.string.face_help),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Canvas(
            Modifier.weight(1f).fillMaxWidth().clipToBounds().onSizeChanged { area = it.toSize() }.pointerInput(photo, area) {
                detectTransformGestures { center, pan, zoom, _ ->
                    val next = (scale * zoom).coerceIn(smallest, smallest * 20)
                    place(next, center - (center - offset) * (next / scale) + pan)
                }
            },
        ) {
            if (scale == 0f) return@Canvas
            withTransform({
                translate(offset.x, offset.y)
                scale(scale, scale, Offset.Zero)
            }) { drawImage(image) }
            val head = headPath(box.width, box.height).asComposePath().apply { translate(corner) }
            clipPath(head, ClipOp.Difference) { drawRect(Color.Black.copy(alpha = 0.6f)) }
            drawPath(head, Color.White, style = Stroke(3.dp.toPx()))
            val eyes = corner.y + box.height * EYE_LINE
            drawLine(
                Color.White, Offset(corner.x + box.width * 0.12f, eyes), Offset(corner.x + box.width * 0.88f, eyes), 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 8.dp.toPx())),
            )
        }
        PrimaryButton(
            stringResource(if (busy) R.string.face_busy else R.string.face_cut),
            onClick = {
                busy = true
                val from = (corner - offset) / scale
                val frame = RectF(from.x, from.y, from.x + box.width / scale, from.y + box.height / scale)
                scope.launch {
                    onCut(frame)
                    busy = false
                }
            },
            enabled = !busy && scale > 0f,
        )
    }
}

/** Where the eyes sit in the head shape. Glasses and sleep mask are drawn there. */
internal const val EYE_LINE = 0.48f

@Composable
private fun FacePreview(face: ImportedPhoto, onUse: () -> Unit, onAgain: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Character(PetActivity.WAVE, PetColors.MINE, Photo("face-${face.jpeg.contentHashCode()}", face.width, face.height), { face.jpeg }, null)
        Text(stringResource(R.string.face_preview), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        PrimaryButton(stringResource(R.string.face_use), onUse)
        SecondaryButton(stringResource(R.string.face_again), onAgain)
    }
}
