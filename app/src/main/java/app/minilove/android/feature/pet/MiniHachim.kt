package app.minilove.android.feature.pet

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.minilove.android.R
import app.minilove.android.core.model.Photo
import app.minilove.android.core.ui.components.PhotoLoader
import java.time.LocalTime
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How one partner looks on stage. */
class PetLook(val name: String, val face: Photo?)

/** Both partners live here as little characters. Tap one for something new, or pick one up: it drops back down. */
@Composable
fun CoupleStage(
    me: PetLook,
    partner: PetLook,
    load: PhotoLoader,
    modifier: Modifier = Modifier,
    greeting: String? = null,
    activities: Pair<PetActivity, PetActivity> = PetActivity.REST to PetActivity.WAVE,
) {
    BoxWithConstraints(modifier.fillMaxWidth().height(276.dp)) {
        val side = (maxWidth / 4).coerceAtMost(110.dp)
        Actor(me, PetColors.MINE, load, -side, maxWidth, null, activities.first)
        Actor(partner, PetColors.PARTNER, load, side, maxWidth, greeting, activities.second)
    }
}

@Composable
private fun BoxScope.Actor(
    look: PetLook, colors: PetColors, load: PhotoLoader, home: Dp, stage: Dp, greeting: String?, start: PetActivity,
) {
    val density = LocalDensity.current
    val homeX = with(density) { home.toPx() }
    val room = with(density) { ((stage - PetWidth) / 2).toPx().coerceAtLeast(0f) }
    val ceiling = with(density) { 40.dp.toPx() }
    val still = LocalInspectionMode.current

    var activity by rememberSaveable { mutableStateOf(start) }
    var line by rememberSaveable { mutableStateOf<String?>(greeting ?: start.lines.first()) }
    var restX by rememberSaveable { mutableFloatStateOf(homeX) }
    var held by remember { mutableStateOf(false) }
    val position = remember { Animatable(Offset(restX, 0f), Offset.VectorConverter) }
    val scope = rememberCoroutineScope()

    fun perform(next: PetActivity) {
        activity = next
        line = next.lines[Random.nextInt(next.lines.size)]
    }
    LaunchedEffect(greeting) { if (greeting != null) line = greeting }
    LaunchedEffect(activity, held) {
        if (held || still) return@LaunchedEffect
        if (activity == PetActivity.WALK) {
            // Stroll somewhere in their own half, so the two do not stand on top of each other.
            restX = (homeX + (Random.nextFloat() - 0.5f) * room).coerceIn(-room, room)
            position.animateTo(Offset(restX, 0f), tween(2600, easing = LinearEasing))
            perform(PetActivity.REST)
            return@LaunchedEffect
        }
        delay(3500 + Random.nextLong(1500))
        line = null
        delay(3000 + Random.nextLong(4000))
        perform(PetActivity.next(activity, LocalTime.now().hour, Random::nextInt))
    }

    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .zIndex(if (held) 1f else 0f)
            .offset { IntOffset(position.value.x.toInt(), position.value.y.toInt()) }
            .pointerInput(room) {
                fun release() {
                    held = false
                    restX = position.value.x
                    perform(PetActivity.REST)
                    scope.launch {
                        position.animateTo(Offset(restX, 0f), spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
                    }
                }
                detectDragGestures(
                    onDragStart = {
                        held = true
                        perform(PetActivity.HELD)
                    },
                    onDragEnd = { release() },
                    onDragCancel = { release() },
                ) { change, drag ->
                    change.consume()
                    scope.launch {
                        val to = position.value + drag
                        position.snapTo(Offset(to.x.coerceIn(-room, room), to.y.coerceIn(-ceiling, 0f)))
                    }
                }
            }
            .clickable(interactionSource = null, indication = null, onClickLabel = stringResource(R.string.pet_tap)) {
                perform(PetActivity.next(activity, LocalTime.now().hour, Random::nextInt))
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(72.dp), contentAlignment = Alignment.BottomCenter) {
            line?.let { SpeechBubble(it) }
        }
        Character(activity, colors, look.face, load, look.name)
    }
}
