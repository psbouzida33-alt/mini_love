package app.minilove.android.feature.pet

import kotlin.math.hypot
import kotlin.math.max

enum class Release { NOTHING, TAP, PLACED, THROWN }

private const val SLOP = 8f
private const val THROW_SPEED = 600f

/** Picking a character up with a finger. Coordinates are in the world's dp. */
class PetGrab(private val pet: Pet) {
    private var offsetX = 0f
    private var offsetY = 0f
    private var startX = 0f
    private var startY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var lastTime = 0L
    private var speedX = 0f
    private var speedY = 0f
    private var down = false
    private var moved = false

    fun down(x: Float, y: Float, time: Long) {
        offsetX = pet.x - x
        offsetY = pet.y - y
        startX = x
        startY = y
        lastX = x
        lastY = y
        lastTime = time
        speedX = 0f
        speedY = 0f
        moved = false
        down = true
    }

    fun move(x: Float, y: Float, time: Long) {
        if (!down) return
        if (!moved && hypot(x - startX, y - startY) > SLOP) {
            moved = true
            pet.state = "hold"
            pet.seated = false
            pet.next = ""
            pet.goal = null
            pet.t = 0f
            pet.talk("hold")
        }
        if (moved) {
            val seconds = max(0.008f, (time - lastTime) / 1000f)
            speedX = speedX * 0.6f + (x - lastX) / seconds * 0.4f
            speedY = speedY * 0.6f + (y - lastY) / seconds * 0.4f
            val world = pet.world
            pet.x = clamp(offsetX + x, 30f, world.width - 30)
            pet.y = clamp(offsetY + y, 100 * world.scale, world.floor)
        }
        lastX = x
        lastY = y
        lastTime = time
    }

    /** A gentle release leaves it there. A quick flick throws it. */
    fun up(time: Long): Release {
        if (!down) return Release.NOTHING
        down = false
        if (!moved) return Release.TAP
        return if (time - lastTime <= 90 && hypot(speedX, speedY) > THROW_SPEED) {
            pet.throwAway(speedX, speedY)
            Release.THROWN
        } else {
            pet.place()
            Release.PLACED
        }
    }

    fun cancel() {
        if (down && moved) pet.place()
        down = false
    }
}
