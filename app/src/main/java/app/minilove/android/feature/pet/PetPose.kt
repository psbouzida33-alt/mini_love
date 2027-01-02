package app.minilove.android.feature.pet

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** How the limbs are held at this instant. Feet [f] and hands [h] are x,y pairs, left then right. */
internal class Pose {
    var dy = 0f
    var tilt = 0f
    var elbow = 1f
    var head = "plain"
    var front = false
    var bag = false
    var scale = 1f
    var up = 0f
    var f = floatArrayOf(-8f, 0f, 8f, 0f)
    var knee = floatArrayOf(1f, -1f)
    var h = floatArrayOf(-21f, -30f, 21f, -30f)

    fun feet(a: Float, b: Float, c: Float, d: Float) { f = floatArrayOf(a, b, c, d) }
    fun hands(a: Float, b: Float, c: Float, d: Float) { h = floatArrayOf(a, b, c, d) }
}

internal fun Pet.pose(): Pose {
    val p = Pose()
    val breath = sin(t * 3) * 0.8f
    p.dy = breath
    val back = if (dir > 0) -1f else 1f
    when {
        isIn("ride") -> {
            p.scale = 0.8f
            p.up = 38f
            p.elbow = -1f
            p.dy = breath + 3
            p.feet(-14f, 0f, 13f, 0f)
            val swing = sin(t * 5) * 9
            p.hands(-38f, -60 + swing, 38f, -60 - swing)
            p.tilt = sin(t * 5) * 0.06f
        }
        isIn("fly") -> {
            p.scale = 0.8f
            p.up = 34f
            p.elbow = -1f
            p.dy = 17f
            p.feet(-20f, 0f, 20f, 0f)
            val flap = sin(t * 3) * 8
            p.hands(-38f, -72 + flap, 38f, -72 - flap)
        }
        isIn("juggle") || isIn("ball") -> {
            val beat = (t * 1.4f) % 1
            val kick = max(0f, 1 - min(beat, 1 - beat) * 7)
            p.feet(-9f, 0f, 9 + 9 * kick, -kick * 13)
            p.hands(-34f, -46 + 6 * kick, 34f, -46 - 6 * kick)
            p.elbow = -1f
        }
        isIn("carry") -> {
            val a = sin(t * 7)
            val b = cos(t * 7)
            p.dy = 2 - abs(a)
            p.front = true
            p.knee = floatArrayOf(back, back)
            p.hands(-17f, -38f, 17f, -38f)
            p.tilt = 0.03f * a
            p.feet(10 * a, -max(0f, b) * 5, -a * 10, -max(0f, -b) * 5)
        }
        isIn("run") -> {
            val a = sin(t * 17)
            val b = cos(t * 17)
            p.dy = -abs(a) * 5
            p.knee = floatArrayOf(back, back)
            p.tilt = dir * 0.12f
            p.feet(19 * a, -max(0f, b) * 13, -a * 19, -max(0f, -b) * 13)
            p.hands(-14 - 18 * a, -40f, 14 + 18 * a, -40f)
        }
        isIn("box") -> {
            val left = max(0f, sin(t * 9))
            val right = max(0f, -sin(t * 9))
            p.front = true
            dir = 1f
            p.feet(-13f, 0f, 11f, 0f)
            p.hands(-2 + 22 * left, -56f, 24 + 20 * right, -58f)
            p.tilt = (right - left) * 0.05f
        }
        isIn("spin") -> {
            p.hands(-21f, -30f, 42f, -84f)
            p.elbow = -1f
            dir = 1f
        }
        isIn("fish") -> {
            p.dy = 17 + breath * 0.4f
            dir = 1f
            p.front = true
            p.feet(-22f, 0f, 22f, 0f)
            p.hands(8f, -50f, 24f, -52f)
        }
        isIn("guitar") -> {
            p.front = true
            p.hands(-30f, -54f, 8 + sin(t * 16) * 3, -36 + sin(t * 16) * 5)
            p.tilt = sin(t * 5) * 0.08f
        }
        isIn("tea") || isIn("eat") -> {
            val lift = clamp(sin(t * 2.2f) * 1.6f + 0.3f, 0f, 1f)
            p.front = true
            p.hands(-21f, -30f, 27 - 14 * lift, -50 - 18 * lift)
        }
        isIn("book") || isIn("scroll") -> {
            p.front = true
            p.hands(-13f, -42f, 13f, -42 + if (isIn("scroll")) sin(t * 8) * 1.5f else 0f)
            p.tilt = sin(t * 1.5f) * 0.05f
        }
        isIn("rope") -> {
            val hop = max(0f, cos(t * 9))
            p.dy = -hop * 13
            p.feet(-7f, -hop * 13, 7f, -hop * 13)
            p.hands(-31f, -40f, 31f, -40f)
        }
        isIn("zen") -> {
            p.scale = 0.9f
            p.up = min(20f, t * 20) + sin(t * 2) * 4
            p.dy = 17f
            p.feet(12f, -1f, -12f, -1f)
            p.hands(-24f, -24f, 24f, -24f)
        }
        isIn("flip") -> {
            p.scale = 0.82f
            p.dy = 4f
            p.hands(-24f, -38f, 24f, -38f)
            p.feet(-10f, -8f, 10f, -8f)
        }
        isIn("chute") -> {
            p.scale = 0.8f
            p.elbow = -1f
            val sway = 3 * sin(t * 5)
            if (vy < 0) p.hands(-35f, -76f, 35f, -76f) else p.hands(-34f, -50f, 34f, -84f)
            p.feet(-8 + sway, -2f, 8 + sway, -2f)
        }
        isIn("wall") && !walking() -> {
            val a = sin(t * 8)
            p.elbow = -1f
            p.hands(-32f, -72 + 14 * a, 32f, -72 - 14 * a)
            p.feet(-11f, -6 - 6 * a, 11f, -6 + 6 * a)
        }
        isIn("peek") && !walking() -> {
            p.tilt = -dir * 0.16f + sin(t * 3) * 0.05f
            val a = sin(t * 9) * 5
            p.hands(-34f, -72 + a, 34f, -72 - a)
            p.elbow = -1f
        }
        isIn("party") -> {
            val a = sin(t * 8)
            p.dy = -abs(a) * 9
            p.feet(-9f, -abs(a) * 8, 9f, -abs(a) * 8)
            p.hands(-36f, -80 + 6 * a, 36f, -80 - 6 * a)
            p.elbow = -1f
            p.tilt = 0.07f * a
        }
        isIn("chat") -> {
            p.hands(-21f, -30f, 32f, -54 + sin(t * 6) * 9)
            p.elbow = -1f
            p.tilt = sin(t * 4) * 0.05f
        }
        walking() -> {
            val a = sin(t * 9)
            val b = cos(t * 9)
            p.dy = -abs(a) * 2
            p.bag = true
            p.knee = floatArrayOf(back, back)
            p.tilt = 0.04f * a
            p.feet(13 * a, -max(0f, b) * 6, -a * 13, -max(0f, -b) * 6)
            p.hands(-14 - 13 * a, -31f, 14 + 13 * a, -31f)
        }
        isIn("work") -> {
            p.dy = 12 + breath * 0.4f
            p.feet(-19f, 0f, 19f, 0f)
            p.head = "glasses"
            p.front = true
            p.tilt = sin(t * 2) * 0.03f
            p.hands(-10 + sin(t * 22) * 1.5f, -36f, 10 + sin(t * 19) * 1.5f, -36f)
        }
        isIn("train") -> {
            val lift = (sin(t * 4) + 1) / 2
            p.head = "band"
            p.dy = 2 * lift
            p.feet(-12f, 0f, 12f, 0f)
            p.elbow = -1f
            p.hands(-33f, -46 - 32 * lift, 33f, -46 - 32 * lift)
        }
        isIn("selfie") -> {
            p.hands(-31f, -80f, 36f, -76 + sin(t * 2) * 2)
            p.tilt = 0.08f * sin(t * 2)
            p.elbow = -1f
        }
        isIn("wave") -> {
            p.hands(-21f, -30f, 38f, -74 + sin(t * 12) * 7)
            p.tilt = 0.05f
            p.elbow = -1f
        }
        isIn("dance") -> {
            val a = sin(t * 7)
            p.dy = -abs(a) * 5
            p.tilt = 0.13f * a
            p.elbow = -1f
            p.feet(-9 + 3 * a, -max(0f, a) * 9, 9 + 3 * a, -max(0f, -a) * 9)
            p.hands(-34f, -56 + 22 * a, 34f, -56 - 22 * a)
        }
        isIn("hang") || isIn("climb") -> {
            val reach = clamp((y - bar()) / world.scale, 60f, 100f)
            val sway = sin(t * 4) * 4
            p.dy = 0f
            p.elbow = -1f
            p.hands(-35f, -reach, 35f, -reach)
            p.feet(-7 + sway, -2f, 7 + sway, -2f)
        }
        isIn("sit") -> {
            p.dy = 26 + breath * 0.4f
            val swing = sin(t * 4) * 3
            p.hands(-19f, -32f, 19f, -32f)
            if (seated) {
                p.dy = 4 + breath * 0.4f
                p.feet(-10f, swing - 3, 10f, -swing - 3)
            } else {
                p.feet(-22f, 0f, 22f, 0f)
                p.dy = 17 + breath * 0.4f
            }
        }
        isIn("hold") -> {
            val arms = sin(t * 20) * 5
            val legs = sin(t * 16) * 7
            p.elbow = -1f
            p.hands(-36f, -78 + arms, 36f, -78 - arms)
            p.feet(-10 + legs, -1f, 10 + legs, -1f)
        }
        isIn("fall") -> {
            p.hands(-35f, -76f, 35f, -76f)
            p.feet(-13f, -5f, 13f, -3f)
            p.elbow = -1f
        }
    }
    return p
}
