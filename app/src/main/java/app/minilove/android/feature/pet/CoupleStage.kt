package app.minilove.android.feature.pet

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.minilove.android.R
import app.minilove.android.core.model.Photo
import app.minilove.android.core.ui.components.PhotoLoader
import app.minilove.android.feature.outside.SpotMemory
import kotlin.math.abs
import kotlin.math.min

/** How one partner looks. */
class PetLook(val name: String, val face: Photo?)

/** Something the person asked for. A new [id] means ask again. An empty act forgets the chosen places. */
data class PetCommand(val id: Int, val act: String)

private val StageHeight = 260.dp

@Composable
fun rememberHead(face: Photo?, load: PhotoLoader): Bitmap? {
    val head by produceState<Bitmap?>(null, face?.file) {
        value = face?.let { load(it.file) }?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
    }
    return head
}

/** Both partners as Mini Hachim characters. Tap one for something new, or drag it anywhere: it stays there. */
@Composable
fun CoupleStage(
    me: PetLook,
    partner: PetLook,
    load: PhotoLoader,
    size: Float,
    modifier: Modifier = Modifier,
    greeting: String? = null,
    command: PetCommand? = null,
) {
    val context = LocalContext.current
    val still = LocalInspectionMode.current // Previews and screenshot tests show them standing still.
    val myHead = rememberHead(me.face, load)
    val partnerHead = rememberHead(partner.face, load)
    val description = stringResource(R.string.pet_stage, me.name, partner.name)

    BoxWithConstraints(modifier.fillMaxWidth().height(StageHeight)) {
        val width = maxWidth.value
        val stage = remember(width) {
            val world = PetWorld(width, StageHeight.value - 6, size)
            val memories = listOf(SpotMemory(context, "home-me"), SpotMemory(context, "home-partner"))
            val pets = listOf(Pet('c', world), Pet('a', world))
            pets.forEachIndexed { i, pet ->
                pet.x = width * if (i == 0) 0.25f else 0.75f
                pet.y = world.floor
                pet.state = if (i == 0) "idle" else "wave"
                pet.until = 2f
                memories[i].load()?.let { spot ->
                    pet.x = spot.x * width
                    pet.y = spot.y * world.floor
                    pet.anchored = true
                    pet.state = if (pet.inAir()) "sit" else "idle"
                    pet.seated = pet.inAir()
                }
            }
            Stage(world, pets, memories, listOf(SpotMemory(context, "me"), SpotMemory(context, "partner")))
        }
        stage.world.scale = size
        var frame by remember { mutableLongStateOf(0L) }
        val painter = remember { PetPainter() }

        LaunchedEffect(stage) { if (!still) stage.world.loadApps(context) }
        LaunchedEffect(greeting) { if (greeting != null) stage.pets[1].announce(greeting, 8f) }
        LaunchedEffect(command) { command?.let { stage.run(it.act) } }
        if (!still) {
            LaunchedEffect(stage) {
                var last = 0L
                var meeting = 6f
                while (true) {
                    withFrameNanos { now ->
                        val dt = if (last == 0L) 0.016f else min(0.034f, (now - last) / 1e9f)
                        last = now
                        stage.pets.forEach { it.step(dt) }
                        meeting -= dt
                        if (meeting <= 0) meeting = if (Pet.meet(stage.pets[0], stage.pets[1])) 25f else 1f
                        frame = now
                    }
                }
            }
        }

        Canvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = description }
                .pointerInput(stage) {
                    awaitEachGesture {
                        val press = awaitFirstDown()
                        val x = press.position.x / density
                        val y = press.position.y / density
                        val scale = stage.world.scale
                        val index = stage.pets.indexOfLast { abs(x - it.x) < 40 * scale && y > it.y - 165 * scale && y < it.y + 10 }
                        if (index < 0) return@awaitEachGesture // Let the page scroll.
                        press.consume()
                        val pet = stage.pets[index]
                        val grab = PetGrab(pet)
                        grab.down(x, y, press.uptimeMillis)
                        var lifted = false
                        try {
                            while (!lifted) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == press.id } ?: break
                                change.consume()
                                if (change.pressed) {
                                    grab.move(change.position.x / density, change.position.y / density, change.uptimeMillis)
                                } else {
                                    lifted = true
                                    when (grab.up(change.uptimeMillis)) {
                                        Release.TAP -> pet.perform(pet.anyAct())
                                        Release.PLACED -> stage.save(index)
                                        Release.THROWN -> stage.memories[index].clear()
                                        Release.NOTHING -> Unit
                                    }
                                }
                            }
                        } finally {
                            if (!lifted) grab.cancel()
                        }
                    }
                },
        ) {
            frame // Redraw on every step.
            drawIntoCanvas { target ->
                val canvas = target.nativeCanvas
                canvas.save()
                canvas.scale(density, density)
                stage.pets.forEachIndexed { i, pet ->
                    canvas.save()
                    canvas.translate(pet.x, pet.y)
                    canvas.scale(pet.world.scale, pet.world.scale)
                    painter.draw(canvas, pet, if (i == 0) myHead else partnerHead)
                    canvas.restore()
                }
                canvas.restore()
            }
        }
    }
}

private class Stage(val world: PetWorld, val pets: List<Pet>, val memories: List<SpotMemory>, val outside: List<SpotMemory>) {
    fun save(index: Int) = memories[index].save(pets[index].x / world.width, pets[index].y / world.floor)

    fun run(act: String) {
        if (act.isEmpty()) {
            world.spots.clear()
            memories.forEach { it.clear() }
            outside.forEach { it.clear() } // The ones over other apps let go when they next come out.
            pets.forEach { it.release() }
        } else {
            pets.forEachIndexed { i, pet ->
                val before = pet.anchored
                pet.perform(act)
                if (before && !pet.anchored) memories[i].clear()
            }
        }
    }
}
