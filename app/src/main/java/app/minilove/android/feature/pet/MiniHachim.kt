package app.minilove.android.feature.pet

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.minilove.android.R
import app.minilove.android.core.model.Photo
import app.minilove.android.core.ui.components.LovePhoto
import app.minilove.android.core.ui.components.PhotoLoader
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PetWidth = 96.dp
private val PetHeight = 132.dp

private val Skin = Color(0xFFE0AC86)
private val Hair = Color(0xFF2B1D18)
private val Ink = Color(0xFF1B1B1F)
private val BandRed = Color(0xFFD92B3A)
private val MaskBlue = Color(0xFF3350B8)

/**
 * A little character who lives on Home. Tap him for something new, or drag him around: he springs back down.
 * His head is the partner's own picture once they have chosen one.
 */
@Composable
fun MiniHachim(
    modifier: Modifier = Modifier,
    face: Photo? = null,
    load: PhotoLoader = { null },
    greeting: String? = null,
    start: PetActivity = PetActivity.REST,
) {
    var activity by rememberSaveable { mutableStateOf(start) }
    var line by rememberSaveable { mutableStateOf<String?>(greeting ?: start.lines.first()) }
    val position = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var held by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun perform(next: PetActivity) {
        activity = next
        line = next.lines[Random.nextInt(next.lines.size)]
    }
    LaunchedEffect(greeting) { if (greeting != null) line = greeting }
    val still = LocalInspectionMode.current // Previews and screenshot tests show him standing still.
    LaunchedEffect(activity, held) {
        if (held || still) return@LaunchedEffect
        delay(4000)
        line = null
        delay(5000)
        perform(PetActivity.next(activity, LocalTime.now().hour, Random::nextInt))
    }

    BoxWithConstraints(modifier.fillMaxWidth().height(200.dp)) {
        val room = with(LocalDensity.current) { ((maxWidth - PetWidth) / 2).toPx() }
        val lift = with(LocalDensity.current) { 48.dp.toPx() }
        val name = stringResource(R.string.pet_name)
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .offset { IntOffset(position.value.x.toInt(), position.value.y.toInt()) }
                .pointerInput(room) {
                    detectDragGestures(
                        onDragStart = {
                            held = true
                            perform(PetActivity.HELD)
                        },
                        onDragEnd = {
                            held = false
                            perform(PetActivity.REST)
                            scope.launch {
                                position.animateTo(Offset(position.value.x, 0f), spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
                            }
                        },
                        onDragCancel = { held = false },
                    ) { change, drag ->
                        change.consume()
                        val to = position.value + drag
                        scope.launch { position.snapTo(Offset(to.x.coerceIn(-room, room), to.y.coerceIn(-lift, 0f))) }
                    }
                }
                .clickable(interactionSource = null, indication = null, onClickLabel = stringResource(R.string.pet_tap)) {
                    perform(PetActivity.next(activity, LocalTime.now().hour, Random::nextInt))
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.heightIn(min = 44.dp), contentAlignment = Alignment.BottomCenter) {
                line?.let {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainer) {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
            Character(activity, face, load, name)
        }
    }
}

@Composable
private fun Character(activity: PetActivity, face: Photo?, load: PhotoLoader, name: String) {
    val beat by if (LocalInspectionMode.current) {
        remember { mutableFloatStateOf(0.1f) }
    } else {
        rememberInfiniteTransition(label = "pet").animateFloat(
            0f, 1f, infiniteRepeatable(tween(if (activity == PetActivity.SLEEP) 2400 else 900, easing = LinearEasing), RepeatMode.Restart), label = "beat",
        )
    }
    val shirt = MaterialTheme.colorScheme.primary
    val trousers = MaterialTheme.colorScheme.onSurfaceVariant
    val rope = MaterialTheme.colorScheme.tertiary
    Box(Modifier.width(PetWidth).height(PetHeight)) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val wave = sin(beat * 2 * PI).toFloat()
                when (activity) {
                    PetActivity.ROPE, PetActivity.PARTY -> translationY = -abs(wave) * 10.dp.toPx()
                    PetActivity.BALL, PetActivity.GUITAR -> rotationZ = wave * 4
                    PetActivity.HELD -> rotationZ = wave * 10
                    else -> translationY = wave * 1.5.dp.toPx()
                }
            },
        ) {
            Canvas(Modifier.fillMaxSize()) { drawBody(activity, shirt, trousers, beat) }
            if (face != null) {
                LovePhoto(face, load, name, Modifier.align(Alignment.TopCenter).offset(y = 4.dp).size(60.dp).clip(CircleShape))
            } else {
                Canvas(Modifier.fillMaxSize()) { drawFace(asleep = activity == PetActivity.SLEEP) }
            }
            Canvas(Modifier.fillMaxSize()) { drawOutfit(activity.outfit) }
        }
        if (activity == PetActivity.ROPE) {
            Canvas(Modifier.fillMaxSize()) {
                val swing = sin(beat * 2 * PI).toFloat()
                val middle = size.height * 0.6f
                drawArc(
                    rope, 0f, if (swing > 0) 180f else -180f, useCenter = false,
                    topLeft = Offset(4.dp.toPx(), middle - abs(swing) * size.height * 0.38f),
                    size = Size(size.width - 8.dp.toPx(), abs(swing) * size.height * 0.76f),
                    style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
        activity.prop?.let { prop ->
            val corner = if (activity == PetActivity.BALL) Alignment.BottomEnd else if (activity == PetActivity.SLEEP || activity == PetActivity.PARTY) Alignment.TopEnd else Alignment.CenterEnd
            Text(prop, fontSize = 26.sp, modifier = Modifier.align(corner).offset(y = if (corner == Alignment.CenterEnd) 20.dp else 0.dp))
        }
    }
}

private fun DrawScope.drawBody(activity: PetActivity, shirt: Color, trousers: Color, beat: Float) {
    val x = center.x
    val limb = 9.dp.toPx()
    val step = if (activity == PetActivity.BALL || activity == PetActivity.HELD) sin(beat * 2 * PI).toFloat() * 8.dp.toPx() else 0f
    val hip = 104.dp.toPx()
    val floor = size.height - limb / 2
    drawLine(trousers, Offset(x - 8.dp.toPx(), hip), Offset(x - 10.dp.toPx() - step, floor), limb, StrokeCap.Round)
    drawLine(trousers, Offset(x + 8.dp.toPx(), hip), Offset(x + 10.dp.toPx() + step, floor), limb, StrokeCap.Round)
    val shoulder = 74.dp.toPx()
    val hands = when (activity) {
        PetActivity.PARTY, PetActivity.HELD -> 50.dp.toPx()
        PetActivity.REST, PetActivity.SLEEP, PetActivity.BALL -> 100.dp.toPx()
        else -> 88.dp.toPx()
    }
    drawLine(Skin, Offset(x - 16.dp.toPx(), shoulder), Offset(x - 32.dp.toPx(), hands), 7.dp.toPx(), StrokeCap.Round)
    drawLine(Skin, Offset(x + 16.dp.toPx(), shoulder), Offset(x + 32.dp.toPx(), hands), 7.dp.toPx(), StrokeCap.Round)
    drawRoundRect(shirt, Offset(x - 19.dp.toPx(), 62.dp.toPx()), Size(38.dp.toPx(), 46.dp.toPx()), CornerRadius(14.dp.toPx()))
}

private fun DrawScope.drawFace(asleep: Boolean) {
    val x = center.x
    val y = 34.dp.toPx()
    val r = 30.dp.toPx()
    drawCircle(Hair, r + 2.dp.toPx(), Offset(x, y - 3.dp.toPx()))
    drawCircle(Skin, 6.dp.toPx(), Offset(x - r, y + 4.dp.toPx()))
    drawCircle(Skin, 6.dp.toPx(), Offset(x + r, y + 4.dp.toPx()))
    drawOval(Skin, Offset(x - r + 3.dp.toPx(), y - r + 12.dp.toPx()), Size(2 * r - 6.dp.toPx(), 2 * r - 12.dp.toPx()))
    for (side in listOf(-1, 1)) {
        val eye = Offset(x + side * 11.dp.toPx(), y + 2.dp.toPx())
        if (!asleep) drawCircle(Ink, 3.2.dp.toPx(), eye)
        drawLine(Hair, eye + Offset(-5.dp.toPx(), -8.dp.toPx()), eye + Offset(5.dp.toPx(), -8.dp.toPx()), 2.5.dp.toPx(), StrokeCap.Round)
    }
    drawArc(Ink, 20f, 140f, false, Offset(x - 9.dp.toPx(), y + 4.dp.toPx()), Size(18.dp.toPx(), 14.dp.toPx()), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
}

private fun DrawScope.drawOutfit(outfit: PetOutfit) {
    val x = center.x
    val y = 34.dp.toPx()
    when (outfit) {
        PetOutfit.NONE -> Unit
        PetOutfit.BAND -> {
            drawLine(Color.White, Offset(x - 27.dp.toPx(), y - 14.dp.toPx()), Offset(x + 27.dp.toPx(), y - 14.dp.toPx()), 10.dp.toPx())
            drawLine(BandRed, Offset(x - 27.dp.toPx(), y - 14.dp.toPx()), Offset(x + 27.dp.toPx(), y - 14.dp.toPx()), 7.dp.toPx())
        }
        PetOutfit.GLASSES -> {
            for (side in listOf(-1, 1)) {
                drawRoundRect(
                    Ink, Offset(x + side * 12.dp.toPx() - 9.dp.toPx(), y - 6.dp.toPx()), Size(18.dp.toPx(), 15.dp.toPx()),
                    CornerRadius(4.dp.toPx()), style = Stroke(2.5.dp.toPx()),
                )
            }
            drawLine(Ink, Offset(x - 3.dp.toPx(), y), Offset(x + 3.dp.toPx(), y), 2.5.dp.toPx())
        }
        PetOutfit.MASK -> {
            drawRoundRect(MaskBlue, Offset(x - 26.dp.toPx(), y - 7.dp.toPx()), Size(52.dp.toPx(), 17.dp.toPx()), CornerRadius(8.dp.toPx()))
            for (side in listOf(-1, 1)) {
                drawArc(
                    Color.White, 20f, 140f, false, Offset(x + side * 11.dp.toPx() - 5.dp.toPx(), y - 4.dp.toPx()), Size(10.dp.toPx(), 8.dp.toPx()),
                    style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}
