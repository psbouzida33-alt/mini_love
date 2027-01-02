package app.minilove.android.feature.pet

import android.graphics.Bitmap
import android.graphics.PointF
import java.time.LocalDate
import java.time.Month
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/*
 * The Mini Hachim engine: the same states, timings and physics, in Kotlin. All distances are in dp,
 * with a character's position at its feet.
 */

/** Where the characters live: the whole screen, or the stage on Home. */
class PetWorld(var width: Float, var floor: Float, var scale: Float = 0.85f, val random: Random = Random.Default) {
    /** Icons and names of this phone's own apps, which some activities play with. They never leave the phone. */
    var icons: List<Bitmap> = emptyList()
    var names: List<String> = emptyList()

    /** Places a character was put, which a free one sometimes jumps back to. */
    val spots = mutableListOf<PointF>()

    fun remember(x: Float, y: Float) {
        spots.removeAll { kotlin.math.hypot(it.x - x, it.y - y) < 40 }
        spots += PointF(x, y)
        if (spots.size > 10) spots.removeAt(0)
    }
}

internal fun clamp(value: Float, low: Float, high: Float) = max(low, min(value, high))

private val WithApps = listOf("ride", "fly", "juggle", "carry", "box", "spin", "fish")
private val Others = listOf(
    "ball", "guitar", "tea", "eat", "book", "scroll", "rope", "run", "zen", "flip", "chute", "wall", "peek", "party",
    "work", "train", "selfie", "wave", "dance", "sleep", "jump", "hang",
)

/** What a character can do without leaving the place it was put. */
private val InPlace = listOf(
    "ball", "guitar", "tea", "eat", "book", "scroll", "rope", "zen", "selfie", "wave", "dance", "sleep", "work", "train",
    "box", "spin", "fish", "juggle", "party",
)

/** One character. [kind] picks its clothes, 'a' to 'd'. */
class Pet(val kind: Char, val world: PetWorld) {
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var dir = 1f
    var t = 0f
    var until = 1f
    var aim = 0f
    var state = "fall"
    var next = ""
    var say = ""
    var sayTime = 0f
    var seated = false
    var app = 0
    private var announcing = 0f
    var goal: PointF? = null

    /** The person put it here, so it stays until they move or throw it. */
    var anchored = false

    /** Something important that stays in the bubble until it is dealt with. */
    var notice: String? = null

    private val random get() = world.random
    private val w get() = world.width
    private val floor get() = world.floor
    private val s get() = world.scale

    fun isIn(name: String) = state == name
    fun inAir() = y < floor - 2

    /** Height of the bar it hangs from. */
    fun bar() = 78 * s

    fun walking() = state == "walk" || (state == "wall" && y >= floor - 1) ||
        (state == "peek" && (t > until || (x > 0 && x < w)))

    fun anyAct(): String = (if (random.nextInt(5) < 2) WithApps else Others).random(random)

    fun restHere() {
        state = "sit"
        seated = true
        t = 0f
        until = 90f
        talk("sit")
    }

    fun go(wanted: String) {
        var name = wanted
        if (anchored) {
            if (name != "sit" && name != "idle" && name != "chat" && name !in InPlace) name = "idle"
            if (name == "idle" && inAir()) name = "sit"
        }
        t = 0f
        seated = false
        goal = null
        if (world.icons.isNotEmpty()) app = random.nextInt(world.icons.size)
        if (name == "visit") {
            if (world.spots.isNotEmpty()) return leap(world.spots.random(random))
            name = "walk"
        }
        if (name == "jump") {
            val target = 50 + random.nextFloat() * (w - 100)
            vy = -sqrt((random.nextInt(170) + 110) * 3000f)
            vx = (target - x) / (-2 * vy / 1500)
            dir = if (vx < 0) -1f else 1f
            state = "fall"
            next = "idle"
            return
        }
        if (name == "hang") {
            x = clamp(x, 50f, w - 50)
            state = "climb"
            until = 7f
            return
        }
        if (!anchored && inAir()) {
            next = name
            state = "fall"
            vy = 0f
            vx = 0f
            return
        }
        until = when (name) {
            "work" -> 12f
            "train", "dance" -> 7f
            "sleep" -> 20f
            "selfie" -> 4f
            "wave" -> 3f
            "sit" -> 6f
            "walk" -> 2 + random.nextFloat() * 4
            else -> 1.5f + random.nextFloat() * 3
        }
        until = when {
            name == "ride" || name == "fly" || name == "zen" -> 9f
            name == "run" -> 4f
            name == "chat" || name == "peek" -> 5f
            name in WithApps || name in listOf("ball", "guitar", "tea", "eat", "book", "scroll", "rope", "party") -> 8f
            else -> until
        }
        if (name == "fly") aim = floor * (0.3f + random.nextFloat() * 0.35f)
        if (name == "wall" || name == "peek") {
            dir = if (x < w / 2) -1f else 1f
            aim = floor * (0.25f + random.nextFloat() * 0.3f)
        }
        if (name == "flip") vy = -800f
        if (name == "chute") vy = -sqrt(3000 * max(60f, min(floor - 215 * s, 430f)))
        state = name
        if (name == "ride" || name == "run" || name == "carry" || name == "fly") dir = if (x < w / 2) 1f else -1f
        if (name == "walk") {
            dir = when {
                x < 70 -> 1f
                x > w - 70 -> -1f
                random.nextBoolean() -> 1f
                else -> -1f
            }
        }
        seated = anchored && name == "sit" && inAir()
        if (name in PetLines) talk(name)
    }

    fun talk(key: String) {
        if (announcing > 0) return
        val line = PetLines.getValue(key).random(random)
        val appName = world.names.getOrNull(app % world.names.size.coerceAtLeast(1)) ?: "l'application"
        say = line.replace("%s", appName)
        val today = LocalDate.now()
        val newYear = (today.month == Month.DECEMBER && today.dayOfMonth == 31) || (today.month == Month.JANUARY && today.dayOfMonth == 1)
        if (key == "party" && newYear) say = "3am jdid mabrouk!"
        sayTime = 2.6f
    }

    /** Says something that did not come from what it is doing, such as a nudge. */
    fun announce(text: String, seconds: Float = 5f) {
        say = text
        sayTime = seconds
        announcing = seconds
    }

    fun drop(sideways: Float, up: Float) {
        state = "fall"
        vx = sideways
        vy = up
        next = "idle"
        goal = null
    }

    private fun leap(spot: PointF) {
        val landing = min(spot.y, floor)
        val top = min(y, landing) - 50
        val up = sqrt(3000 * (y - top))
        val time = up / 1500 + sqrt((landing - top) / 750)
        vy = -up
        val targetX = clamp(spot.x, 34f, w - 34)
        vx = (targetX - x) / time
        dir = if (vx < 0) -1f else 1f
        goal = PointF(targetX, landing)
        next = "idle"
        state = "fall"
    }

    fun step(dt: Float) {
        t += dt
        sayTime -= dt
        announcing -= dt
        if (state == "hold") return
        if (anchored) {
            // Nothing below moves it, so only the next activity needs choosing.
            if (t > until) {
                go(
                    when {
                        state != "idle" && state != "sit" -> "idle"
                        random.nextInt(10) < 5 -> "sit"
                        else -> InPlace.random(random)
                    },
                )
            }
            return
        }
        when {
            state == "climb" -> {
                val target = bar() + 100 * s
                y += (target - y) * min(1f, 7 * dt)
                if (abs(y - target) < 2) {
                    y = target
                    state = "hang"
                    t = 0f
                    talk("hang")
                }
            }
            state == "hang" -> {
                y = bar() + (100 - 18 * max(0f, sin(t * 3))) * s
                if (t > until) {
                    drop(0f, 0f)
                }
            }
            state == "fall" -> fall(dt)
            seated -> if (t > until) {
                seated = false
                drop(0f, 0f)
            }
            state == "fly" -> {
                y += (aim + sin(t * 1.7f) * 26 - y) * min(1f, 1.6f * dt)
                x += dir * 85 * s * dt
                if (x < 40 || x > w - 40) {
                    x = clamp(x, 40f, w - 40)
                    dir = -dir
                }
                if (t > until) drop(0f, 0f)
            }
            state == "flip" -> {
                vy += 1500 * dt
                y += vy * dt
                if (y >= floor && vy > 0) {
                    y = floor
                    vy = 0f
                    go("idle")
                    talk("land")
                }
            }
            state == "chute" -> {
                if (vy < 0) {
                    vy += 1500 * dt
                    y += vy * dt
                } else {
                    y += 62 * dt
                    x = clamp(x + sin(t * 1.8f) * 38 * dt, 34f, w - 34)
                }
                if (y >= floor && vy >= 0) {
                    y = floor
                    vy = 0f
                    go("idle")
                }
            }
            state == "wall" -> climbWall(dt)
            else -> walkAbout(dt)
        }
    }

    private fun fall(dt: Float) {
        vy += 1500 * dt
        x += vx * dt
        y += vy * dt
        if (x < 34 || x > w - 34) {
            x = clamp(x, 34f, w - 34)
            vx *= -0.5f
        }
        val target = goal
        if (target != null && vy > 0 && y >= target.y) {
            x = target.x
            y = target.y
            goal = null
            vy = 0f
            vx = 0f
            next = ""
            restHere()
            until = 14f
            return
        }
        if (goal == null && y < 130 * s && vy < 0) vy = 0f
        if (y >= floor && vy > 0) {
            val impact = vy
            y = floor
            vy = 0f
            vx = 0f
            val then = next.ifEmpty { "idle" }
            next = ""
            go(then)
            if (impact > 1000) talk("land")
        }
    }

    private fun climbWall(dt: Float) {
        val wall = if (dir < 0) 28 * s else w - 28 * s
        if (abs(x - wall) > 3) {
            y = floor
            x += sign(wall - x) * min(abs(wall - x), s * 130 * dt)
        } else {
            y -= 62 * s * dt
            if (y < aim) {
                val old = dir
                dir = -dir
                drop(-old * 190, -380f)
            }
        }
    }

    private fun walkAbout(dt: Float) {
        y = floor
        if (state == "peek") {
            val edge = if (dir < 0) -6f else w + 6
            if (t < until) {
                x += sign(edge - x) * min(abs(edge - x), s * 130 * dt)
            } else {
                x -= dir * 60 * s * dt
                if (x > 40 && x < w - 40) go("idle")
            }
            return
        }
        if (state == "walk" || state == "carry" || state == "run" || state == "ride") {
            val speed = when (state) {
                "run" -> 190f
                "ride" -> 135f
                "carry" -> 38f
                else -> 55f
            }
            x += speed * dir * s * dt
            if (x < 36 || x > w - 36) {
                x = clamp(x, 36f, w - 36)
                dir = -dir
            }
        }
        if (t > until) {
            val chance = random.nextInt(10)
            go(
                when {
                    state != "idle" -> "idle"
                    chance < 3 -> "walk"
                    chance == 3 && world.spots.isNotEmpty() -> "visit"
                    chance == 4 -> "sit"
                    else -> anyAct()
                },
            )
        }
    }

    /** Put down by hand: it stays exactly here. */
    fun place() {
        anchored = true
        vx = 0f
        vy = 0f
        next = ""
        goal = null
        t = 0f
        until = 8f
        state = if (inAir()) "sit" else "idle"
        seated = inAir()
        talk("sit")
        world.remember(x, y)
    }

    /** Thrown: free again, and gravity takes over. */
    fun throwAway(sideways: Float, up: Float) {
        anchored = false
        seated = false
        drop(clamp(sideways, -1100f, 1100f), clamp(up, -1100f, 1100f))
        next = ""
    }

    /** Lets go of its place, for example because the person asked for something that needs room to move. */
    fun release() {
        if (!anchored) return
        anchored = false
        seated = false
        if (inAir()) drop(0f, 0f)
    }

    /** Does what the person picked. Activities that travel free it from its place first. */
    fun perform(act: String) {
        if (state == "hold") return
        if (act !in InPlace) release()
        if (!anchored && inAir()) {
            drop(0f, 0f)
            next = act
        } else {
            go(act)
        }
    }

    private fun free() = state == "idle" || state == "walk"

    companion object {
        /** Two characters standing near each other sometimes stop for a chat. Returns true if they started one. */
        fun meet(a: Pet, b: Pet): Boolean {
            val (left, right) = if (a.x <= b.x) a to b else b to a
            val gap = right.x - left.x
            if (gap <= 40 || gap >= 95 || !left.free() || !right.free() || left.world.random.nextInt(3) != 0) return false
            left.go("chat")
            right.go("chat")
            left.dir = 1f
            right.dir = -1f
            return true
        }
    }
}
